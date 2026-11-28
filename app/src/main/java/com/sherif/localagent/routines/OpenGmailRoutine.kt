package com.sherif.localagent.routines

import android.content.Context
import com.sherif.localagent.hands.AgentAccessibilityService
import com.sherif.localagent.hands.AppLauncher
import com.sherif.localagent.memory.AppDatabase
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * أول روتين ثابت عند ميدو: «افتح الجيميل».
 * الخطوات: افتح Gmail بالـ Intent ← استنى صندوق الوارد يظهر ←
 * اتأكد إن Gmail فعلًا في المقدمة ← بلّغ «خلصت» ← عودة للخمول.
 * (مفيش قراءة إيميلات ولا إرسال في المرحلة 1 — الفتح والتأكيد بس.)
 */
object OpenGmailRoutine : Routine {

    override val name: String = "افتح الجيميل"

    private const val GMAIL_PACKAGE = "com.google.android.gm"

    override suspend fun execute(context: Context, db: AppDatabase): String {
        // 1) افتح Gmail مباشرة.
        val opened = AppLauncher.launchPackage(context, GMAIL_PACKAGE)
        if (!opened) {
            throw IllegalStateException("تطبيق Gmail مش مثبّت على الجهاز")
        }

        // 2) استنى صندوق الوارد — بحد أقصى 10 ثواني.
        val appeared = withTimeoutOrNull(10_000) {
            // استنى لحد ما خدمة الوصول تشوف Gmail في المقدمة.
            AgentAccessibilityService.foregroundPackage.first { it == GMAIL_PACKAGE }
            true
        } ?: run {
            // خدمة الوصول مش مفعّلة؟ استنى شوية وكمّل — الفتح نفسه نجح.
            delay(2500)
            false
        }

        // 3) التقرير المختصر (ميدو بيبلغ بسطر واحد).
        return if (appeared) {
            "الجيميل مفتوح على صندوق الوارد"
        } else {
            "الجيميل اتفتح — خدمة الوصول مش مفعّلة فما اتأكدتش من الشاشة"
        }
    }
}
