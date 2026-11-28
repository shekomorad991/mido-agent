package com.sherif.localagent.routines

import android.content.Context
import com.sherif.localagent.eyes.ScreenReader
import com.sherif.localagent.hands.AgentAccessibilityService
import com.sherif.localagent.hands.AppLauncher
import com.sherif.localagent.memory.AppDatabase
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * أول روتين ثابت عند ميدو: «افتح الجيميل».
 * الخطوات: افتح Gmail بالـ Intent ← استنى صندوق الوارد يظهر ←
 * اتأكد إن Gmail فعلًا في المقدمة وإن صندوق الوارد ظاهر على الشاشة ←
 * بلّغ «خلصت» ← عودة للخمول.
 * (مفيش قراءة إيميلات ولا إرسال في المرحلة 1 — الفتح والتأكيد بس.)
 *
 * (تصحيح مراجعة كلود 28 نوفمبر 2026: الحالة القديمة لـ foregroundPackage
 *  كانت ممكن تبلّغ نجاح من غير تحقق، والروتين مكنش بيتأكد من صندوق الوارد نفسه.)
 */
object OpenGmailRoutine : Routine {

    override val name: String = "افتح الجيميل"

    private const val GMAIL_PACKAGE = "com.google.android.gm"

    override suspend fun execute(context: Context, db: AppDatabase): String {
        val service = AgentAccessibilityService.instance

        // 1) افتح Gmail مباشرة.
        if (!AppLauncher.launchPackage(context, GMAIL_PACKAGE)) {
            throw IllegalStateException("تطبيق Gmail مش مثبّت على الجهاز")
        }

        // من غير خدمة الوصول: الفتح نجح بس مفيش طريقة نتأكد من الشاشة.
        if (service == null) {
            delay(2500)
            return "الجيميل اتفتح — خدمة الوصول مش مفعّلة فما اتأكدتش من الشاشة"
        }

        // 2) استنى Gmail يظهر في المقدمة — بحد أقصى 10 ثواني.
        val inForeground = withTimeoutOrNull(10_000) {
            AgentAccessibilityService.foregroundPackage.first { it == GMAIL_PACKAGE }
            true
        } ?: false
        if (!inForeground) {
            throw IllegalStateException("الجيميل ما ظهرش في المقدمة خلال 10 ثواني")
        }

        // 3) اتأكد إن صندوق الوارد ظاهر فعلًا على الشاشة — بحد أقصى 5 ثواني.
        val inbox = withTimeoutOrNull(5_000) {
            var found = false
            while (!found) {
                val root = service.rootInActiveWindow
                found = root != null && (ScreenReader.findByText(root, "Inbox") != null ||
                    ScreenReader.findByText(root, "الوارد") != null)
                if (!found) delay(300)
            }
            true
        } ?: false

        // 4) التقرير المختصر (ميدو بيبلغ بسطر واحد).
        return if (inbox) {
            "الجيميل مفتوح على صندوق الوارد"
        } else {
            "الجيميل مفتوح — ما قدرتش أتأكد من صندوق الوارد"
        }
    }
}
