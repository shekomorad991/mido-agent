package com.sherif.localagent.brain

import android.util.Log
import com.sherif.localagent.BuildConfig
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
 *    الكامل حوالي 140-150 رمز بعد دمج حكم كلود (28 نوفمبر 2026):
 *    تعريفات فئوية + قاعدة سلبية («الرسايل/الإيميلات مش تنظيف أبدًا»)
 *    + 3 أمثلة بس للفئات الملتبسة (الغلط نفسه، التنظيف، البرمجة).
 * 4) أي فشل (ملف مش موجود، تحميل فشل، JSON مش سليم) بيرجع null —
 *    والمتصل بيرجع للمطابقة بالكلمات (المرحلة 1)، فميدو مبيقفش أبدًا.
 * 5) تصحيح حتمي بعد التصنيف (حكم كلود): لو المخ قال «تنظيف» بس
 *    الجملة فيها كلمة بريد من غير كلمة تنظيف، النية بتتفرض جيميل —
 *    بيصلّح فئة الغلط دي مهما انحرف البرومبت.
 * 6) تلخيص حر من غير قواعد (summarizeEmail) لقراية الرسايل — نية
 *    سابعة read_email + روتين ReadFirstEmailRoutine (اختبار إثبات المخ).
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

    /** التلخيص الحر — جملتين بالمصري، 80 رمز هامش أمان. */
    private const val SUMMARY_MAX_TOKENS = 80

    /**
     * قواعد GBNF للناتج — نفس بنية json.gbnf الرسمية في llama.cpp
     * (قاعدة string منسوخة منها حرفيًا). بتفرض الشكل ده بالظبط:
     * {"intent": "<واحدة من السبع نوايا>", "slots": {"key": "value", ...}}
     */
    private val GRAMMAR = """
        root ::= "{" ws "\"intent\"" ws ":" ws intent ws "," ws "\"slots\"" ws ":" ws slots ws "}"
        intent ::= "\"" ("open_gmail" | "read_email" | "cleanup" | "camera_whatsapp" | "morning_report" | "code_help" | "unknown") "\""
        slots ::= "{" ws (string ":" ws string (ws "," ws string ":" ws string)*)? ws "}"
        string ::= "\"" ([^"\\\x7F\x00-\x1F] | "\\" ["\\/bfnrt] | "\\u" [0-9a-fA-F]{4})* "\""
        ws ::= [ \t\n]*
    """.trimIndent()

    /**
     * تعليمات النظام — دمج حكم كلود النهائي (28 نوفمبر 2026) بعد استشارة
     * Gemini وQwen: هيكل Qwen الفئوي + قاعدة Gemini السلبية، مع 3 أمثلة
     * بس للفئات الملتبسة أو الحرجة (الغلط نفسه، التنظيف اللي شغال، البرمجة).
     * الفعل هو اللي بيفصل open_gmail عن read_email.
     */
    private const val SYSTEM_PROMPT =
        "You are Mido. Output ONLY JSON: {\"intent\":\"<intent>\",\"slots\":{}} " +
        "Intents: " +
        "open_gmail: emails, messages, inbox, mail (رسايل, ايميلات, بريد, جيميل) " +
        "read_email: open and read/summarize the first email (اقرأ, افتح أول رسالة, بتتكلم عن إيه) " +
        "cleanup: clean phone storage only (نضف, مسح, cache, junk, تخزين) " +
        "camera_whatsapp: send WhatsApp. slots: name, message " +
        "morning_report: morning briefing " +
        "code_help: programming question. slots: question " +
        "unknown: anything else " +
        "Messages/emails are NEVER cleanup. " +
        "\"وريلي الرسايل\" -> {\"intent\":\"open_gmail\",\"slots\":{}} " +
        "\"نضف الموبايل\" -> {\"intent\":\"cleanup\",\"slots\":{}} " +
        "\"ازاي اعمل loop في كوتلن\" -> {\"intent\":\"code_help\",\"slots\":{\"question\":\"ازاي اعمل loop في كوتلن\"}}"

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

    /**
     * مسار ملف النموذج الحالي — بيبدأ من MODEL_PATH، وممكن يتغير من
     * القناة (المرحلة 3) لملف تاني جوه مجلد models بس — بعد ما يتحرر
     * المحمّل الأول. التبديل من القناة مربوط بفحص canonical-path هناك،
     * فهنا مفيش أي مسار خام بيتقبل.
     */
    @Volatile
    private var modelPath: String = MODEL_PATH

    /** مسار النموذج الحالي (للعرض في /status). */
    fun currentModelPath(): String = modelPath

    /**
     * بدّل ملف النموذج — بيحرر المحمّل الأول لو كان شغال. بيرجع false
     * لو الملف مش موجود (والمسار القديم بيفضل زي ما هو).
     */
    fun setModelFile(file: File): Boolean {
        if (!file.isFile) return false
        synchronized(loadLock) {
            if (handle != 0L) {
                LlamaBridge.nativeFreeModel(handle)
                handle = 0
            }
            modelPath = try {
                file.canonicalPath
            } catch (_: Exception) {
                file.absolutePath
            }
        }
        return true
    }

    /** هل ملف النموذج موجود على الجهاز؟ */
    fun isModelPresent(): Boolean = File(modelPath).exists()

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
            val loaded = LlamaBridge.nativeLoadModel(modelPath, N_CTX, N_BATCH, N_THREADS)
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

        val prompt = buildPrompt(normalizeForBrain(command))
        val out = StringBuilder()
        val result = try {
            LlamaBridge.nativeGenerateJson(h, prompt, MAX_TOKENS, GRAMMAR) { out.append(it) }
        } catch (e: Exception) {
            return@withContext null
        }
        if (result.isEmpty() || result[0] < 0) return@withContext null
        // سجل التشخيص — في نسخ الديبج بس، عشان محتوى الرسايل ميتسربش في نسخة الإصدار.
        if (BuildConfig.DEBUG) Log.d("MIDO_DEBUG", "In: $command | Out: ${out}")
        parse(out.toString(), command)
    }

    /**
     * تطبيع نص الأمر قبل ما يدخل المخ (حكم كلود — بحدود):
     * شيل التشكيل والتطويل، وحّد أشكال الألف والألف المقصورة.
     * من غير تحويل ة↔ه — التحويل ده بيعمل تصادمات جديدة.
     * (تطبيع موجّه الكلمات مختلف عنه عمدًا: هناك ة→ه مثبّت ومُتحقق منه
     * على الهاتف، فمحدش يلمسه.)
     */
    private fun normalizeForBrain(command: String): String {
        var t = command.trim()
        t = t.replace(Regex("[\\u064B-\\u0652\\u0640]"), "")
        t = t.replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
            .replace('ى', 'ي')
        return t
    }

    /**
     * لخّص رسالة في جملتين بالمصري — المسار الحر من غير قواعد
     * (حكم كلود: برومبت عربي قصير، النص مقصوص 500 حرف، 80 رمز كحد أقصى).
     * بيرجع null لو المخ مش متاح أو فشل — والمتصل يعرض المرسل والموضوع بس.
     */
    suspend fun summarizeEmail(sender: String, subject: String, body: String): String? =
        withContext(Dispatchers.Default) {
            if (!isModelPresent()) return@withContext null
            val h = try {
                ensureLoaded()
            } catch (e: Exception) {
                return@withContext null
            }
            if (h == 0L) return@withContext null
            val userText = "لخّص الرسالة دي في جملتين بالمصري. " +
                "المرسل: $sender. الموضوع: $subject. النص: ${body.take(500)}"
            val prompt = buildString {
                append("<|im_start|>system\n")
                append("You are Mido. Answer in Arabic, briefly.")
                append("<|im_end|>\n")
                append("<|im_start|>user\n")
                append(userText)
                append("<|im_end|>\n")
                append("<|im_start|>assistant\n")
            }
            val out = StringBuilder()
            val result = try {
                LlamaBridge.nativeGenerate(h, prompt, SUMMARY_MAX_TOKENS) { out.append(it) }
            } catch (e: Exception) {
                return@withContext null
            }
            if (result.isEmpty() || result[0] < 0) return@withContext null
            out.toString().trim().ifBlank { null }
        }

    /**
     * اسأل المخ سؤال حر (من غير قواعد GBNF) — لمسار /brain/ask في القناة.
     * لازم يتنده تحت نفس الـ slot بتاع TaskRunner (withSlot) — سياقات
     * llama.cpp مش آمنة للخيوط المتزامنة. بيرجع null لو المخ مش متاح أو فشل.
     */
    suspend fun ask(question: String): String? = withContext(Dispatchers.Default) {
        if (!isModelPresent()) return@withContext null
        val h = try {
            ensureLoaded()
        } catch (e: Exception) {
            return@withContext null
        }
        if (h == 0L) return@withContext null
        val prompt = buildString {
            append("<|im_start|>system\n")
            append("You are Mido. Answer in Arabic, briefly.")
            append("<|im_end|>\n")
            append("<|im_start|>user\n")
            append(question.trim())
            append("<|im_end|>\n")
            append("<|im_start|>assistant\n")
        }
        val out = StringBuilder()
        val result = try {
            LlamaBridge.nativeGenerate(h, prompt, 128) { out.append(it) }
        } catch (e: Exception) {
            return@withContext null
        }
        if (result.isEmpty() || result[0] < 0) return@withContext null
        out.toString().trim().ifBlank { null }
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
    private fun parse(jsonText: String, rawCommand: String): BrainDecision? {
        val obj = try {
            JSONObject(jsonText.trim())
        } catch (e: Exception) {
            return null
        }
        val slots = obj.optJSONObject("slots") ?: JSONObject()
        val intent = obj.optString("intent")
        // تصحيح حتمي (حكم كلود): المخ قال «تنظيف» بس الجملة فيها كلمة بريد
        // من غير كلمة تنظيف → افرض جيميل. بيصلّح فئة الغلط دي مهما انحرف البرومبت.
        // ملحوظة: «نظف» بالظاء — بعد شيل التشكيل «نظّف» بتبقى «نظف»، مش «نضف».
        if (intent == "cleanup") {
            val norm = normalizeForBrain(rawCommand)
            val mentionsMail = listOf("رسايل", "رسائل", "ايميل", "بريد").any { norm.contains(it) }
            val mentionsClean = listOf("نظف", "مسح", "cache").any { norm.contains(it) }
            if (mentionsMail && !mentionsClean) return BrainDecision.Route("افتح الجيميل")
        }
        return when (intent) {
            "open_gmail" -> BrainDecision.Route("افتح الجيميل")
            "read_email" -> BrainDecision.Route("اقرأ أول رسالة في الجيميل")
            "cleanup" -> BrainDecision.Route("نظّف الملفات المؤقتة")
            "camera_whatsapp" -> BrainDecision.NotReady("صوّر وابعت لصديقي")
            "morning_report" -> BrainDecision.NotReady("تقرير الصباح")
            "code_help" -> BrainDecision.Code(slots.optString("question").ifBlank { "" })
            "unknown" -> null
            else -> null
        }
    }
}
