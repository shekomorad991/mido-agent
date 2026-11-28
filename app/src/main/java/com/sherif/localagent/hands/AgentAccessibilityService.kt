package com.sherif.localagent.hands

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.sherif.localagent.eyes.ScreenReader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * خدمة الوصول — «إيدين وعينين» ميدو على الشاشة.
 * بتشوف الشاشة كشجرة عناصر، وبتدوس وتكتب وتمرّر زي الإنسان بالظبط.
 * بتشتغل بس لما شريف يفعّلها من إعدادات الوصول، وبتعمل بس اللي يطلبه منها.
 */
class AgentAccessibilityService : AccessibilityService() {

    companion object {
        /** آخر باكدج ظهر في المقدمة — الروتينات بتستخدمه للتحقق (مثال: الجيميل اتفتح فعلًا؟). */
        private val _foregroundPackage = MutableStateFlow("")
        val foregroundPackage: StateFlow<String> = _foregroundPackage

        /** نسخة الخدمة الحالية (null لو مش شغالة). */
        @Volatile
        var instance: AgentAccessibilityService? = null
            private set
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        // الحالة القديمة ممكن تضلّل الروتينات (باكدج من تشغيل سابق) — صفّرها عند كل اتصال.
        _foregroundPackage.value = ""
        instance = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        _foregroundPackage.value = ""
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        // تتبّع التطبيق اللي في المقدمة — من غير تسجيل محتوى الشاشة.
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            event.packageName?.toString()?.let { pkg ->
                _foregroundPackage.value = pkg
            }
        }
    }

    override fun onInterrupt() {
        // النظام طلب الإيقاف — ميدو بيقف فورًا.
    }

    override fun onDestroy() {
        instance = null
        _foregroundPackage.value = ""
        super.onDestroy()
    }

    // ——— الأيدي: ضغط وكتابة وتمرير ———

    /** دوّس على عنصر بالاسم الظاهر على الشاشة. */
    fun tapByText(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val node = ScreenReader.findByText(root, text) ?: return false
        return tapNode(node)
    }

    /** دوّس على عنصر في مكان معين على الشاشة. */
    fun tapAt(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 80))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    /** اكتب نص في حقل قابل للكتابة. */
    fun typeText(node: AccessibilityNodeInfo, text: String): Boolean {
        val args = Bundle().apply {
            putCharSequence(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                text
            )
        }
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    /** مرّر الشاشة لتحت. */
    fun scrollDown(): Boolean {
        val root = rootInActiveWindow ?: return false
        val scrollable = ScreenReader.findScrollable(root) ?: return false
        return scrollable.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
    }

    private fun tapNode(node: AccessibilityNodeInfo): Boolean {
        val rect = Rect()
        node.getBoundsInScreen(rect)
        return tapAt(rect.centerX().toFloat(), rect.centerY().toFloat())
    }
}
