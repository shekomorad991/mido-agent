package com.sherif.localagent.brain.code_helper

import android.content.Context
import com.sherif.localagent.memory.AppDatabase
import com.sherif.localagent.memory.TaskLog
import com.sherif.localagent.routines.Routine

/**
 * مساعد البرمجة — هيكل المرحلة 1 (TODO حقيقي في المرحلة 2).
 *
 * الحد الصادق: ميدو مش هيبني مشاريع ضخمة — الحوسبة المحلية على M30s ضعيفة
 * (نموذج 1–2 مليار معامل). اللي يقدر عليه:
 * - ترجمة أوامر برمجية (كلام عادي ← كود، وشرح كود).
 * - المساعدة في الحلول والأعطال المفاجئة (تتبّع أخطاء وتصحيح).
 * - التعلم لما مايعرفش: يصعّد لدان ويحفظ الدرس، أو يبحث عبر الواي فاي.
 *
 * في المرحلة 1: الكشف عن سؤال برمجي + تسجيل السؤال في السجل
 * عشان يتصعّد لدان بعدين. الفهم الحقيقي للكود بييجي مع النموذج المحلي (المرحلة 2)
 * والتصعيد لدان (المرحلة 3).
 */
object CodeHelper {

    /** كلمات بتدل إن الأمر سؤال برمجي. */
    private val codeWords = listOf(
        "كود", "برمجة", "برمج", "خطأ", "ايرور", "error", "bug",
        "دالة", "function", "كلاس", "class", "متغير", "مكتبة",
        "بايثون", "python", "كوتلن", "kotlin", "جافا", "java",
        "استثناء", "exception", "تصحيح"
    )

    /** هل الأمر ده سؤال برمجي؟ */
    fun looksLikeCodeQuestion(command: String): Boolean {
        val lower = command.lowercase()
        return codeWords.any { lower.contains(it) }
    }

    /** روتين المساعدة البرمجية — بيسجّل السؤال وبيرد بصراحة إنه لسه بيتعلم. */
    fun asRoutine(command: String): Routine = CodeRoutine(command)

    private class CodeRoutine(private val command: String) : Routine {
        override val name: String = "مساعدة برمجية"

        override suspend fun execute(context: Context, db: AppDatabase): String {
            // سجّل السؤال عشان يتصعّد لدان ويتحفظ كدرس بعدين (المرحلة 3).
            val now = System.currentTimeMillis()
            db.taskLogDao().insert(
                TaskLog(
                    taskName = name,
                    command = command,
                    result = "سؤال برمجي مسجّل — بانتظار التصعيد لدان",
                    success = true,
                    startedAt = now,
                    finishedAt = now
                )
            )
            return "سجّلت سؤالك البرمجي — الشرح والتصحيح الكامل بييجي مع النموذج المحلي في المرحلة 2"
        }
    }

    /**
     * اشرح مقطع كود بلغة بسيطة.
     * TODO (المرحلة 2): بيتنفذ بالنموذج المحلي الصغير.
     */
    fun explainSnippet(code: String): String {
        return "شرح الكود لسه بيتعلم — هيبقى جاهز مع النموذج المحلي في المرحلة 2"
    }

    /**
     * ترجم أمر بالكلام العادي لإجراء برمجي (مثال: «اعمل دالة بتجمع رقمين» ← كود كوتلن).
     * TODO (المرحلة 2): بيتنفذ بالنموذج المحلي الصغير.
     */
    fun commandToCode(command: String): String {
        return "ترجمة الأوامر لكود لسه بتتعلم — هتبقى جاهزة مع النموذج المحلي في المرحلة 2"
    }
}
