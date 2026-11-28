package com.sherif.localagent.brain

import com.sherif.localagent.brain.code_helper.CodeHelper
import com.sherif.localagent.routines.CleanupRoutine
import com.sherif.localagent.routines.OpenGmailRoutine
import com.sherif.localagent.routines.ReadFirstEmailRoutine
import com.sherif.localagent.routines.Routine
import com.sherif.localagent.routines.UnknownRoutine

/**
 * موجّه الأوامر — «مخ» المرحلة 1 (من غير نموذج ذكاء).
 * مطابقة بسيطة بالكلمات المفتاحية للروتينات الثابتة المعتمدة.
 * لو مفيش مطابقة واثقة: ميدو ما بيرتجلش — بيقول إنه لسه ما اتعلمش الأمر ده.
 * (المرحلة 2: النموذج المحلي الصغير يفهم الأوامر الحرة.)
 */
object CommandRouter {

    /** نتيجة التوجيه: الروتين المناسب + الاسم اللي يظهر في الإشعار والتقرير. */
    data class Route(val displayName: String, val routine: Routine)

    private val gmailWords = listOf("جيميل", "gmail", "البريد", "الايميل", "الإيميل", "الميل", "رسايل", "رسائل")
    private val cleanupWords = listOf("نظّف", "نظف", "تنظيف", "امسح المؤقت", "فضّي", "فضي")

    /**
     * «اقرأ أول رسالة» + كلمة بريد = اقرأ أول رسالة في الجيميل
     * (حكم كلود 28 نوفمبر 2026: حتمي في الموجّه، من غير ما المخ يشتغل).
     * الفعل هو اللي بيفصل القراية عن الفتح: «افتح الجيميل» لوحدها
     * مفيهاش فعل قراية، فبتروح لفتح الجيميل عادي.
     */
    private fun isReadEmail(text: String): Boolean {
        val tokens = text.lowercase()
            .split(Regex("[\\s.,!؟?،؛:()\\[\\]\"']+"))
            .filter { it.isNotEmpty() }
            .map { normalizeToken(it) }
        val hasVerb = tokens.contains("اقرا") ||
            tokens.windowed(2).any { it == listOf("اول", "رساله") }
        val hasMail = tokens.any { it in listOf("ميل", "جيميل", "بريد", "رساله") }
        return hasVerb && hasMail
    }

    /** مطابقة بالكلمة الكاملة مش بالجزء — «الميل» مبيطابقش «الميلاد»، و«فضي» مبيطابقش «فضيحة». */
    private fun matches(text: String, keywords: List<String>): Boolean {
        val tokens = text.lowercase()
            .split(Regex("[\\s.,!؟?،؛:()\\[\\]\"']+"))
            .filter { it.isNotEmpty() }
            .map { normalizeToken(it) }
        return keywords.any { keyword ->
            val keywordTokens = keyword.lowercase().split(" ").filter { it.isNotEmpty() }
                .map { normalizeToken(it) }
            tokens.windowed(keywordTokens.size).any { it == keywordTokens }
        }
    }

    /**
     * تطبيع الكلمة العربية قبل المقارنة — من غيره المطابقة بالكلمة الكاملة
     * بتفشل على أبسط الأوامر:
     * - «الجيميل» ≠ «جيميل» (أداة التعريف «ال» في الأول) ← شيل «ال».
     * - «نظّف» ≠ «نظف» (الشدة) ← شيل التشكيل كله.
     * - «الإيميل» ≠ «الايميل» (أشكال الألف) ← وحّد الألف والـة/ى.
     * التطبيع على الطرفين (الأمر والكلمات المفتاحية)، فالمطابقة بتفضل
     * بالكلمة الكاملة: «ميلاد» بعد التطبيع «ميلاد» ≠ «ميل»، و«فضيحة» ≠ «فضي».
     */
    private fun normalizeToken(token: String): String {
        var t = token.lowercase()
        // شيل التشكيل والتطويل (الشدة ّ من ضمنهم).
        t = t.replace(Regex("[\\u064B-\\u0652\\u0640]"), "")
        // وحّد أشكال الألف والتاء المربوطة والألف المقصورة.
        t = t.replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
            .replace('ة', 'ه').replace('ى', 'ي')
        // شيل أداة التعريف «ال» من أول الكلمة.
        if (t.startsWith("ال") && t.length > 2) t = t.substring(2)
        return t
    }

    /** وجّه أمر نصي لأقرب روتين معروف. */
    fun route(command: String): Route {
        val text = command.trim()
        val lower = text.lowercase()

        // أسئلة البرمجة والكود ليها مساعدها الخاص (حتى في المرحلة 1 كهيكل).
        if (CodeHelper.looksLikeCodeQuestion(text)) {
            return Route("مساعدة برمجية", CodeHelper.asRoutine(text))
        }
        // القراية قبل الفتح — «اقرأ أول رسالة في الجيميل» فيها كلمة «جيميل».
        if (isReadEmail(lower)) {
            return Route("اقرأ أول رسالة في الجيميل", ReadFirstEmailRoutine)
        }
        if (matches(lower, gmailWords)) {
            return Route("افتح الجيميل", OpenGmailRoutine)
        }
        if (matches(lower, cleanupWords)) {
            return Route("تنظيف الملفات المؤقتة", CleanupRoutine)
        }

        // مفيش مطابقة واثقة — ميدو بيعترف إنه لسه ما اتعلمش، مش بيألف.
        return Route("أمر غير معروف", UnknownRoutine(text))
    }
}
