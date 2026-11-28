package com.sherif.localagent.routines

import android.content.Context
import com.sherif.localagent.memory.AppDatabase

/**
 * عقدة أي روتين عند ميدو:
 * - بينفذ خطوات ثابتة مع تحقق بعد كل خطوة.
 * - بيرجع ملخص من سطر واحد للتقرير («خلصت — ...»).
 * - عند الفشل بيرمي استثناء — والـ TaskRunner هو اللي يوقف ويبلّغ.
 */
interface Routine {
    val name: String

    /**
     * الفعل ده لا رجعة فيه (حذف/إرسال/دفع/نشر)؟ — لو آه، لازم موافقة
     * صريحة على التليفون قبل التنفيذ (الموافقة بتتفرض جوه TaskRunner،
     * مش في طبقة HTTP — فمفيش endpoint يقدر يعدّيها).
     */
    val isIrreversible: Boolean get() = false

    /** نفّذ الروتين، ورجّع ملخص النتيجة في سطر واحد. */
    suspend fun execute(context: Context, db: AppDatabase): String
}
