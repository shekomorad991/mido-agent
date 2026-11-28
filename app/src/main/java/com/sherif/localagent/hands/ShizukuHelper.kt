package com.sherif.localagent.hands

import android.app.Activity
import android.content.pm.PackageManager
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

/**
 * مساعد Shizuku — عمليات النظام المتقدمة بدون روت.
 * Shizuku مثبّت وشغال على جهاز شريف (اتأكد 24 نوفمبر 2026).
 *
 * حكم كلود (28 نوفمبر 2026) بعد استشارة Gemini وQwen:
 * - المرحلة 1: التخفيض لـ Shizuku 12.1.0 — newProcess عام فيه، خاص في 13.1.5.
 * - bindUserService هو الوجهة الصح للمرحلة 2 (AIDL + بروسيس تانية + async).
 * - الاستدعاء مخفي ورا واجهة PrivilegedShell عشان الترحيل في المرحلة 2 يمسّ كلاس واحد بس.
 * - مفيش `sh -c` — بنستدعي `am` مباشرة (مفيش سطح حقن أوامر).
 *
 * ملاحظة: Shizuku نفسه لازم يتفتح مرة واحدة بعد كل إعادة تشغيل للهاتف
 * (من تطبيق Shizuku ← Start via ADB) — ده إجراء شريف عارفه.
 */
data class ShellResult(val exitCode: Int, val stdout: String, val stderr: String)

interface PrivilegedShell {
    suspend fun run(vararg argv: String): ShellResult
}

class ShizukuShell : PrivilegedShell {

    @Suppress("DEPRECATION")
    override suspend fun run(vararg argv: String): ShellResult = withContext(Dispatchers.IO) {
        check(Shizuku.pingBinder()) { "Shizuku is not running" }
        check(Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            "Shizuku permission not granted"
        }

        val process = Shizuku.newProcess(arrayOf(*argv), null, null)
        try {
            // تفريغ stderr بالتوازي عشان الأنبوب الممتلئ ميوقفش القراءة.
            val err = async { process.errorStream.bufferedReader().readText() }
            val out = process.inputStream.bufferedReader().readText()
            val code = process.waitFor()
            ShellResult(code, out, err.await())
        } finally {
            process.destroy()
        }
    }
}

private val PKG = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")

/** اقفل تطبيق بالباكدج بتاعه — من غير `sh -c`، فمفيش حقن أوامر. */
suspend fun PrivilegedShell.forceStop(pkg: String): ShellResult {
    require(pkg != "com.sherif.localagent") { "ميدو مش بيقفل نفسه" }
    require(PKG.matches(pkg)) { "Invalid package name: $pkg" }
    return run("am", "force-stop", pkg)
}

object ShizukuHelper {

    private const val TAG = "Mido"
    private const val REQUEST_CODE = 1001

    /** شل ميدو الافتراضي — بيتغير في المرحلة 2 لنسخة bindUserService. */
    val shell: PrivilegedShell = ShizukuShell()

    // (تصحيح مراجعة كلود 28 نوفمبر 2026: طلب الإذن كان بيتسابق مع وصول الـ binder
    //  وبيضيف مستمع جديد في كل مرة — دلوقتي بيتسجل مرة واحدة وبيستنى الـ binder.)
    private var permissionRegistered = false

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { _, grantResult ->
            // النتيجة بتتسجل بس — مفيش حاجة بتتعمل من ورا شريف.
            Log.i(TAG, "Shizuku permission result: $grantResult")
        }

    private val binderListener = Shizuku.OnBinderReceivedListener { askForPermissionIfNeeded() }

    /** هل Shizuku متاح وشغال دلوقتي؟ */
    fun isAvailable(): Boolean = try {
        Shizuku.pingBinder()
    } catch (_: Exception) {
        false
    }

    /**
     * اطلب إذن Shizuku من شريف (بيظهر له طلب موافقة مرة واحدة).
     * بتتنده من الشاشة الرئيسية عند أول تشغيل — وبتستنى الـ binder يوصل
     * لو لسه مجاش (عشان كده مفيش طلب بيضيع في السباق).
     */
    @Synchronized
    fun requestPermission(activity: Activity) {
        if (permissionRegistered) return
        permissionRegistered = true
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
        // بيتنادى فورًا لو الـ binder موجود أصلًا.
        Shizuku.addBinderReceivedListenerSticky(binderListener)
    }

    private fun askForPermissionIfNeeded() {
        try {
            if (!Shizuku.isPreV11() &&
                Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED &&
                !Shizuku.shouldShowRequestPermissionRationale()
            ) {
                Shizuku.requestPermission(REQUEST_CODE)
            }
        } catch (_: Exception) {
            // Shizuku مش موجود — ميدو بيكمل بالوسائل العادية.
        }
    }

    /**
     * اقفل تطبيق في الخلفية بالباكدج بتاعه.
     * بيرجع true لو الأمر نجح (exit code 0)، وfalse لو Shizuku مش متاح أو الأمر فشل.
     * المرحلة 1: بيستخدم في إغلاق تطبيقات الخلفية في الروتينات.
     */
    suspend fun forceStopPackage(packageName: String): Boolean {
        if (!isAvailable()) return false
        return try {
            shell.forceStop(packageName).exitCode == 0
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }
}
