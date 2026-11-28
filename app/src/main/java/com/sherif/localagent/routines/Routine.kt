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

    /** نفّذ الروتين، ورجّع ملخص النتيجة في سطر واحد. */
    suspend fun execute(context: Context, db: AppDatabase): String
}
