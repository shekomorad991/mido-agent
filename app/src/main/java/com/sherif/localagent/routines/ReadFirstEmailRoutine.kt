package com.sherif.localagent.routines

import android.content.Context
import android.view.accessibility.AccessibilityNodeInfo
import com.sherif.localagent.brain.LocalBrain
import com.sherif.localagent.eyes.ScreenReader
import com.sherif.localagent.hands.AgentAccessibilityService
import com.sherif.localagent.hands.AppLauncher
import com.sherif.localagent.memory.AppDatabase
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * «اقرأ أول رسالة في الجيميل وقولي بتتكلم عن إيه» — اختبار إثبات المخ
 * (28 نوفمبر 2026، حكم كلود النهائي بعد استشارة Gemini وQwen).
 * الخطوات: افتح Gmail ← استنى قايمة الرسايل ← دوس على أول صف قابل
 * للضغط ← اقرأ المرسل والموضوع والنص من شجرة الوصول ← ارجع لواجهة
 * ميدو ← لخّص بالنموذج المحلي في جملتين بالمصري.
 *
 * قيود صريحة (مش عيوب مخفية):
 * - جسم الرسالة غالبًا في WebView وممكن ييجي فاضي أو متقطع على
 *   أندرويد 9؛ لو النص أقل من ~40 حرف، بنعرض المرسل والموضوع بس
 *   وبنقول إن النص مش مقروء — من غير ما نخترع تلخيص.
 * - المرسل والموضوع بيتاخدوا من وصف الصف في القايمة (غالبًا بيكون
 *   «حالة، المرسل، الموضوع، الوقت»)، ولو مش موجود بنرجع لأول سطور
 *   الشاشة بعد الفتح.
 * - التلخيص نفسه بياخد وقت على الجهاز (~20-60 ثانية معالجة برومبت
 *   + ~13 ثانية توليد) — المرحلة دي تجريبية، والسرعة هتتحسن مع
 *   تخزين KV للبرومبت الثابت (مؤجل).
 */
object ReadFirstEmailRoutine : Routine {

    override val name: String = "اقرأ أول رسالة في الجيميل"

    private const val GMAIL_PACKAGE = "com.google.android.gm"
    private const val BODY_MIN_CHARS = 40

    override suspend fun execute(context: Context, db: AppDatabase): String {
        val service = AgentAccessibilityService.instance
            ?: throw IllegalStateException("خدمة الوصول مش مفعّلة — فعّلها من إعدادات ميدو")

        // 1) افتح Gmail مباشرة.
        if (!AppLauncher.launchPackage(context, GMAIL_PACKAGE)) {
            throw IllegalStateException("تطبيق Gmail مش مثبّت على الجهاز")
        }

        // 2) استنى Gmail يظهر في المقدمة — بحد أقصى 10 ثواني.
        val inForeground = withTimeoutOrNull(10_000) {
            AgentAccessibilityService.foregroundPackage.first { it == GMAIL_PACKAGE }
            true
        } ?: false
        if (!inForeground) {
            throw IllegalStateException("الجيميل ما ظهرش في المقدمة خلال 10 ثواني")
        }

        // 3) استنى قايمة الرسايل (RecyclerView) يبقى فيها صف واحد على الأقل — 10 ثواني.
        // (من غير تأخير ثابت — التأخير الثابت هش، والاستطلاع هو الصح.)
        val list = withTimeoutOrNull(10_000) {
            var found: AccessibilityNodeInfo? = null
            while (found == null) {
                val root = service.rootInActiveWindow
                found = root?.let { findMessageList(it) }?.takeIf { it.childCount > 0 }
                if (found == null) delay(300)
            }
            found
        } ?: throw IllegalStateException("قايمة الرسايل ما ظهرتش خلال 10 ثواني")

        // 4) دوس على أول صف قابل للضغط — مع حفظ وصفه (المرسل والموضوع) قبل الضغطة.
        val row = list.firstClickableRow()
            ?: throw IllegalStateException("ما لقتش رسالة أدوس عليها في القايمة")
        val rowDesc = (row.contentDescription ?: row.text)?.toString().orEmpty()
        if (!row.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            throw IllegalStateException("الضغطة على أول رسالة فشلت")
        }

        // 5) استنى عرض الرسالة — بحد أقصى 5 ثواني. التأكيد الحقيقي إننا
        // خرجنا من قايمة الرسايل (أو ظهر WebView): لو الضغطة فشلت بصمت
        // والقايمة لسه ظاهرة، ده مش فتح — نبلّغ فشل بدل ما نلخّص القايمة.
        val opened = withTimeoutOrNull(5_000) {
            var ok = false
            while (!ok) {
                val root = service.rootInActiveWindow
                ok = root != null &&
                    (findWebView(root) != null ||
                        (findMessageList(root) == null && ScreenReader.collectText(root).size > 3))
                if (!ok) delay(300)
            }
            true
        } ?: false
        if (!opened) {
            throw IllegalStateException("الرسالة ما اتفتحتش خلال 5 ثواني")
        }

        // 6) اقرأ النصوص من الشاشة.
        val root = service.rootInActiveWindow
            ?: throw IllegalStateException("الشاشة مش متاحة بعد فتح الرسالة")
        val lines = ScreenReader.collectText(root).filter { it.isNotBlank() }
        if (lines.isEmpty()) {
            throw IllegalStateException("ما قدرتش أقرأ أي نص من الرسالة")
        }

        // 7) المرسل والموضوع: من وصف الصف أولًا، ومن سطور الشاشة لو مش موجود.
        val (sender, subject) = parseRowDescription(rowDesc)
            ?: (lines.getOrElse(0) { "" } to lines.getOrElse(1) { "" })
        val body = lines.joinToString("\n")

        // 8) ارجع لواجهة ميدو عشان التلخيص يظهر فيها.
        AppLauncher.launchPackage(context, context.packageName)

        // 9) لو النص قصير أو مش مقروء: اعرض المرسل والموضوع بس، بصراحة.
        if (body.length < BODY_MIN_CHARS) {
            return "أول رسالة من $sender — الموضوع: $subject. " +
                "نص الرسالة مش مقروء من الشاشة (غالبًا في WebView)، فمقدرتش ألخّصها."
        }

        // 10) لخّص بالنموذج المحلي (جملتين بالمصري، بحد أقصى 80 رمز).
        val summary = LocalBrain.summarizeEmail(sender, subject, body)
        return if (summary.isNullOrBlank()) {
            "أول رسالة من $sender — الموضوع: $subject. " +
                "التلخيص فشل (المخ مش متاح دلوقتي)."
        } else {
            "أول رسالة من $sender — الموضوع: $subject.\n$summary"
        }
    }

    /**
     * وصـف صف Gmail غالبًا بيكون «حالة، المرسل، الموضوع، الوقت»
     * (مثال: "Unread, Sara, Invoice #42, 14:30"). فكّكه — ولو الشكل
     * مختلف، رجّع null والمتصل يرجع لسطور الشاشة.
     */
    private fun parseRowDescription(desc: String): Pair<String, String>? {
        val parts = desc.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size < 3) return null
        // أول جزء غالبًا الحالة (Unread/Read) — المرسل بعده، والموضوع بعده.
        val sender = parts[1]
        val subject = parts[2]
        if (sender.isBlank() || subject.isBlank()) return null
        return sender to subject
    }

    /** دوّر على قايمة رسايل Gmail — باسمي الفئتين، مش باسم واحد ثابت. */
    private fun findMessageList(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (root.className == "androidx.recyclerview.widget.RecyclerView" ||
            root.className == "android.support.v7.widget.RecyclerView"
        ) return root
        for (i in 0 until root.childCount) {
            root.getChild(i)?.let { findMessageList(it) }?.let { return it }
        }
        return null
    }

    /** أول صف قابل للضغط — أو أول سليل قابل للضغط (صفوف Gmail غالبًا عقدة واحدة). */
    private fun AccessibilityNodeInfo.firstClickableRow(): AccessibilityNodeInfo? {
        for (i in 0 until childCount) {
            val c = getChild(i) ?: continue
            if (c.isClickable) return c
            c.firstClickableRow()?.let { return it }
        }
        return null
    }

    private fun findWebView(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (root.className == "android.webkit.WebView") return root
        for (i in 0 until root.childCount) {
            root.getChild(i)?.let { findWebView(it) }?.let { return it }
        }
        return null
    }
}
