package com.sherif.localagent.hands

import android.content.Context
import android.content.Intent

/**
 * فتح التطبيقات مباشرة (Intents) — من غير ما يدوّر على الأيقونة ويدوس عليها.
 * أسرع وأثبت من قيادة الواجهة لما يكون الهدف معروف.
 */
object AppLauncher {

    /**
     * افتح تطبيق بالباكدج بتاعه (مثال: Gmail = com.google.android.gm).
     * بيرجع true لو اتفتح، و false لو التطبيق مش مثبّت.
     */
    fun launchPackage(context: Context, packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    /** افتح رابط/نشاط عام. */
    fun launchAction(context: Context, intent: Intent): Boolean {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
