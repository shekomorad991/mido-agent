package com.sherif.localagent.brain

import com.sherif.localagent.LlamaBridge
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * المخ المحلي — المرحلة 2، الخطوة 2.
 *
 * بيحوّل أمر شريف الحر (بالعربي عادة) لقرار مفهوم: نيّة + خانات (slots).
 * النموذج: Qwen2.5-1.5B-Instruct Q4_K_M (نفس ملف القياس) — بيتحمل مرة
 * واحدة وبيفضل محمّل طول الجلسة. الإعدادات من القياس اللي اتحسم على الهاتف
 * (28 نوفمبر 2026): 4 خيوط هي الأسرع (6.8 كلمة/ثانية، TTFT 1.8 ث،
 * ذاكرة ~1.15 جيجا، بطارية 31° — نفس تكلفة خيطين بالظبط).
 *
 * ليه الناتج موثوق رغم إن النموذج صغير:
 * 1) قالب المحادثة ChatML بتاع Qwen2.5 — من غيره النموذج بيكمل نص خام
 *    وبيخرج عربي مشوّش (اتشاف في أول قياس). القالب هو اللي بيخليه يرد
 *    كمساعد مش كمولّد نص.
 * 2) قواعد GBNF بتقيّد التوليد حرفيًا على شكل JSON واحد ثابت — النموذج
 *    مبيقدرش يخرج عن الشكل ده أصلًا (العينة مقيّدة قبل الاختيار).
 * 3) تعليمات النظام قصيرة وبالإنجليزي (النموذج أقوى فيه) — البرومبت
 *    الكامل حوالي 60 رمز، فأول رد بييجي في ~3 ثواني.
 * 4) أي فشل (ملف مش موجود، تحميل فشل، JSON مش سليم) بيرجع null —
 *    والمتصل بيرجع للمطابقة بالكلمات (المرحلة 1)، فميدو مبيقفش أبدًا.
 *
 * تحسين مؤجل (مكتوب في وثيقة التصميم): تخزين KV للبرومبت الثابت
 * (تعليمات النظام واحدة في كل أمر) — هيختصر زمن أول رد.
 *
 * ملاحظة: شاشة القياس بتحمّل مقبض خاص بيها. لو المخ محمّل والقياس
 * اشتغل في نفس الوقت، الذاكرة بتتضاعف (~2.3 جيجا) — على جهاز 4 جيجا
 * ممكن تحميل القياس يفشل. ده مقبول لأداة تشخيص، مش لطريق الاستخدام.
 */
object LocalBrain {

    /** مسار ملف النموذج — نفس اللي اتحمّل في القياس (في التنزيلات). */
    const val MODEL_PATH = "/sdcard/Download/Qwen2.5-1.5B-Instruct-Q4_K_M.gguf"

    /** سياق 1024 رمز كفاية لأمر + JSON قصير؛ الدفعة 256. */
    private const val N_CTX = 1024
    private const val N_BATCH = 256

    /** 4 خيوط — الأسرع في القياس على M30s (6.8 كلمة/ثانية). */
    private const val N_THREADS = 4

    /** الناتج JSON قصير (~30 رمز) — 64 رمز هامش أمان. */
    private const val MAX_TOKENS = 64

    /**
     * قواعد GBNF للناتج — نفس بنية json.gbnf الرسمية في llama.cpp
     * (قاعدة string منسوخة منها حرفيًا). بتفرض الشكل ده بالظبط:
     * {"intent": "<واحدة من الست نوايا>", "slots": {"key": "value", ...}}
     */
    private val GRAMMAR = """
        root ::= "{" ws "\"intent\"" ws ":" ws intent ws "," ws "\"slots\"" ws ":" ws slots ws "}"
        intent ::= "\"" ("open_gmail" | "cleanup" | "camera_whatsapp" | "morning_report" | "code_help" | "unknown") "\""
        slots ::= "{" ws (string ":" ws string (ws "," ws string ":" ws string)*)? ws "}"
        string ::= "\"" ([^"\\\x7F\x00-\x1F] | "\\" ["\\/bfnrt] | "\\u" [0-9a-fA-F]{4})* "\""
        ws ::= [ \t\n]*
    """.trimIndent()

    /**
     * تعليمات النظام — قصيرة وبالإنجليزي عمدًا (النموذج أقوى فيه،
     * والبرومبت القصير = أول رد أسرع). مثال واحد بس يكفي للمطابقة.
     */
    private const val SYSTEM_PROMPT =
        "You are Mido, Sherif's on-phone assistant. " +
        "Reply with JSON only: {\"intent\": \"...\", \"slots\": {...}}. " +
        "Intents: open_gmail, cleanup, camera_whatsapp (slots: name, message), " +
        "morning_report, code_help (slots: question), unknown. " +
        "Example: \"افتح الجيميل\" -> {\"intent\": \"open_gmail\", \"slots\": {}}"

    /** قرار المخ بعد فهم الأمر. */
    sealed interface BrainDecision {
        /** روتين جاهز — الأمر الكانوني اللي بيفهمه موجّه الكلمات. */
        data class Route(val command: String) : BrainDecision

        /** سؤال برمجة — نص السؤال يروح لمساعد البرمجة. */
        data class Code(val question: String) : BrainDecision

        /** النية مفهومة بس الميزة لسه مش مبنية (تصوير/تقرير الصباح). */
        data class NotReady(val feature: String) : BrainDecision
    }

    private var handle: Long = 0
    private val loadLock = Any()

    /** هل ملف النموذج موجود على الجهاز؟ */
    fun isModelPresent(): Boolean = File(MODEL_PATH).exists()

    /** هل المخ محمّل وجاهز؟ */
    fun isLoaded(): Boolean = synchronized(loadLock) { handle != 0L }

    /** تحرير النموذج (عند إغلاق التطبيق مثلًا). */
    fun free() {
        synchronized(loadLock) {
            if (handle != 0L) {
                LlamaBridge.nativeFreeModel(handle)
                handle = 0
            }
        }
    }

    private fun ensureLoaded(): Long {
        synchronized(loadLock) {
            if (handle != 0L) return handle
            val loaded = LlamaBridge.nativeLoadModel(MODEL_PATH, N_CTX, N_BATCH, N_THREADS)
            handle = loaded
            return loaded
        }
    }

    /**
     * صنّف أمر شريف. بيرجع null لو المخ مش متاح أو فشل — والمتصل
     * يرجع للمطابقة بالكلمات (المرحلة 1). بيشتغل على خيط خلفي.
     */
    suspend fun classify(command: String): BrainDecision? = withContext(Dispatchers.Default) {
        if (!isModelPresent()) return@withContext null
        val h = try {
            ensureLoaded()
        } catch (e: Exception) {
            return@withContext null
        }
        if (h == 0L) return@withContext null

        val prompt = buildPrompt(command)
        val out = StringBuilder()
        val result = try {
            LlamaBridge.nativeGenerateJson(h, prompt, MAX_TOKENS, GRAMMAR) { out.append(it) }
        } catch (e: Exception) {
            return@withContext null
        }
        if (result.isEmpty() || result[0] < 0) return@withContext null
        parse(out.toString())
    }

    /** قالب ChatML بتاع Qwen2.5 — من غيره النموذج بيكمل نص خام. */
    private fun buildPrompt(command: String): String = buildString {
        append("<|im_start|>system\n")
        append(SYSTEM_PROMPT)
        append("<|im_end|>\n")
        append("<|im_start|>user\n")
        append(command.trim())
        append("<|im_end|>\n")
        append("<|im_start|>assistant\n")
    }

    /** حوّل JSON الناتج لقرار. أي شكل مش متوقع → null (رجوع للكلمات). */
    private fun parse(jsonText: String): BrainDecision? {
        val obj = try {
            JSONObject(jsonText.trim())
        } catch (e: Exception) {
            return null
        }
        val slots = obj.optJSONObject("slots") ?: JSONObject()
        return when (obj.optString("intent")) {
            "open_gmail" -> BrainDecision.Route("افتح الجيميل")
            "cleanup" -> BrainDecision.Route("نظّف الملفات المؤقتة")
            "camera_whatsapp" -> BrainDecision.NotReady("صوّر وابعت لصديقي")
            "morning_report" -> BrainDecision.NotReady("تقرير الصباح")
            "code_help" -> BrainDecision.Code(slots.optString("question").ifBlank { "" })
            "unknown" -> null
            else -> null
        }
    }
}
