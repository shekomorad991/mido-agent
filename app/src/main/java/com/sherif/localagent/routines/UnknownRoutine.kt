package com.sherif.localagent.routines

import android.content.Context
import com.sherif.localagent.memory.AppDatabase

/** روتين «مش معروف» — رد مختصر واحد، من غير أي تنفيذ. */
class UnknownRoutine(private val command: String) : Routine {
    override val name: String = "أمر غير معروف"

    override suspend fun execute(context: Context, db: AppDatabase): String {
        return "لسه ما اتعلمتش الأمر ده — هيتعلم في المرحلة الجاية"
    }
}
