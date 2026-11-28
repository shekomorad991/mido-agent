package com.sherif.localagent.eyes

import android.view.accessibility.AccessibilityNodeInfo

/**
 * قارئ الشاشة — «عيون» ميدو.
 * بيحوّل شجرة الوصول لملخص نصي خفيف (من غير سكرين شوت)،
 * وده الأساس في كل الروتينات. الصورة بتيجي بس في الحالات الخمس المتفق عليها.
 */
object ScreenReader {

    /** لخّص الشاشة الحالية في سطور: نوع العنصر + النص الظاهر. */
    fun summarize(root: AccessibilityNodeInfo?, maxLines: Int = 40): String {
        if (root == null) return "(لا توجد شاشة)"
        val lines = ArrayList<String>()
        walk(root, 0, lines, maxLines)
        return lines.joinToString("\n")
    }

    private fun walk(node: AccessibilityNodeInfo, depth: Int, out: MutableList<String>, max: Int) {
        if (out.size >= max) return
        // حقول كلمات السر مبتتقراش أبدًا — خصوصًا قبل التصعيد في المرحلة 3.
        if (node.isPassword) return
        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val shown = text.ifEmpty { desc }
        if (shown.isNotEmpty()) {
            val kind = when {
                node.isClickable -> "زر"
                node.isEditable -> "حقل"
                else -> "نص"
            }
            out += "  ".repeat(depth.coerceAtMost(4)) + "[$kind] $shown"
        }
        for (i in 0 until node.childCount) {
            node.getChild(i)?.let { walk(it, depth + 1, out, max) }
        }
    }

    /** دوّر على أول عنصر نصه بيطابق النص المطلوب (مطابقة جزئية). */
    fun findByText(root: AccessibilityNodeInfo, text: String): AccessibilityNodeInfo? {
        val matches = root.findAccessibilityNodeInfosByText(text)
        return matches.firstOrNull()
    }

    /**
     * اجمع كل النصوص الظاهرة في الشجرة بالترتيب (نص + وصف محتوى)،
     * من غير تكرار متتالي — لقراية رسالة من شاشة Gmail.
     * (حكم كلود: جسم الرسالة في WebView ممكن ييجي فاضي أو متقطع،
     * فجمع كل حاجة أحسن من الاعتماد على عنصر واحد.)
     */
    fun collectText(root: AccessibilityNodeInfo?): List<String> {
        if (root == null) return emptyList()
        val out = ArrayList<String>()
        collect(root, out)
        return out
    }

    private fun collect(node: AccessibilityNodeInfo, out: MutableList<String>) {
        if (node.isPassword) return
        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val shown = text.ifEmpty { desc }
        if (shown.isNotEmpty() && (out.isEmpty() || out.last() != shown)) out += shown
        for (i in 0 until node.childCount) {
            node.getChild(i)?.let { collect(it, out) }
        }
    }

    /** دوّر على أول عنصر قابل للتمرير. */
    fun findScrollable(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (root.isScrollable) return root
        for (i in 0 until root.childCount) {
            root.getChild(i)?.let { findScrollable(it) }?.let { return it }
        }
        return null
    }
}
