package com.sherif.localagent.channel

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager

/**
 * حارس الحرارة — بيرفض /brain/ask بـ 503 لما الجهاز سخن، عشان النموذج
 * ميتشغلش على جهاز حرارته شديدة.
 * - API 29+: حالة الحرارة من النظام (PowerManager.addThermalStatusListener).
 * - API 28 (أندرويد 9): مفيش thermal listener — البديل حرارة البطارية
 *   من ACTION_BATTERY_CHANGED (بث sticky: أول قراءة بتيجي فورًا).
 * الثوابت THERMAL_STATUS_* أرقام ثابتة وقت الترجمة، فمقارنتها آمنة
 * على API 28؛ أما نوع المستمع نفسه فبيتخزن كـ Any عشان ميظهرش في
 * توقيع على API 28، وبيتنشأ بس جوه حارس الإصدار.
 */
object ThermalGuard {
    /** حرارة البطارية اللي بتعتبر شديدة على أندرويد 9. */
    private const val BATTERY_SEVERE_C = 45f

    @Volatile
    private var thermalStatus: Int = 0 // THERMAL_STATUS_NONE

    @Volatile
    private var batteryTempC: Float = 0f

    private var thermalListener: Any? = null

    fun init(context: Context) {
        val app = context.applicationContext
        // حرارة البطارية — متاحة من API 28.
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        updateBattery(app.registerReceiver(null, filter))
        app.registerReceiver(
            object : BroadcastReceiver() {
                override fun onReceive(c: Context?, intent: Intent?) = updateBattery(intent)
            },
            filter
        )
        // حالة الحرارة من النظام — API 29+ بس.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val pm = app.getSystemService(PowerManager::class.java) ?: return
            val listener = PowerManager.OnThermalStatusChangedListener { status ->
                thermalStatus = status
            }
            thermalListener = listener
            pm.addThermalStatusListener(listener)
            thermalStatus = pm.currentThermalStatus
        }
    }

    private fun updateBattery(intent: Intent?) {
        val tenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        batteryTempC = tenths / 10f
    }

    /** حرارة شديدة؟ — على API 29+ من النظام، وعلى API 28 من حرارة البطارية. */
    fun isSevere(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE
        } else {
            batteryTempC >= BATTERY_SEVERE_C
        }
    }
}
