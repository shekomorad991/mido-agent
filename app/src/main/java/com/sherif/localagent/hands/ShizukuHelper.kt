package com.sherif.localagent.hands

import android.app.Activity
import android.content.pm.PackageManager
import android.util.Log
import rikka.shizuku.Shizuku

/**
 * مساعد Shizuku — عمليات النظام المتقدمة بدون روت.
 * Shizuku مثبّت وشغال على جهاز شريف (اتأكد 24 نوفمبر 2026).
 * كل الدوال هنا آمنة: لو Shizuku مش شغال بترجع false/null من غير ما تكسر حاجة.
 *
 * ملاحظة: Shizuku نفسه لازم يتفتح مرة واحدة بعد كل إعادة تشغيل للهاتف
 * (من تطبيق Shizuku ← Start via ADB) — ده إجراء شريف عارفه.
 */
object ShizukuHelper {

    private const val TAG = "Mido"
    private const val REQUEST_CODE = 1001

    /** هل Shizuku متاح وشغال دلوقتي؟ */
    fun isAvailable(): Boolean = try {
        Shizuku.pingBinder()
    } catch (_: Exception) {
        false
    }

    /**
     * اطلب إذن Shizuku من شريف (بيظهر له طلب موافقة مرة واحدة).
     * بتتنده من الشاشة الرئيسية عند أول تشغيل.
     */
    fun requestPermission(activity: Activity) {
        if (!isAvailable()) return
        try {
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.addRequestPermissionResultListener { _, grantResult ->
                    // النتيجة بتتسجل بس — مفيش حاجة بتتعمل من ورا شريف.
                    Log.i(TAG, "Shizuku permission result: $grantResult")
                }
                Shizuku.requestPermission(REQUEST_CODE)
            }
        } catch (_: Exception) {
            // Shizuku مش موجود — ميدو بيكمل بالوسائل العادية.
        }
    }

    /**
     * نفّذ أمر شل بصلاحية Shizuku (مثال: am force-stop com.example.app).
     * بيرجع مخرجات الأمر، أو null لو مش متاح.
     * المرحلة 1: بيستخدم في إغلاق تطبيقات الخلفية في الروتينات.
     */
    fun runShellCommand(command: String): String? {
        if (!isAvailable()) return null
        return try {
            val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
            val output = process.inputStream.bufferedReader().readText()
            process.waitFor()
            output.ifEmpty { null }
        } catch (_: Exception) {
            null
        }
    }

    /** اقفل تطبيق في الخلفية بالباكدج بتاعه. */
    fun forceStopPackage(packageName: String): Boolean {
        return runShellCommand("am force-stop $packageName") != null
    }
}
