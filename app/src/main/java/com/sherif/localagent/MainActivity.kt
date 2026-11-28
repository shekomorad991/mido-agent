package com.sherif.localagent

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.sherif.localagent.hands.ShizukuHelper
import com.sherif.localagent.service.AgentService
import com.sherif.localagent.ui.MainScreen
import com.sherif.localagent.ui.theme.MidoTheme

/**
 * الشاشة الرئيسية — بتفتح خدمة الخمول أول ما التطبيق يشتغل،
 * وبتطلب الصلاحيات الأساسية (الإشعارات على أندرويد 13+، وShizuku لو متاح).
 */
class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // النتيجة بتتسجل بس — ميدو مش بيزنّ على شريف.
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 1) شغّل خدمة الخمول (الإشعار الثابت: «ميدو في انتظار مهمة»).
        startAgentService()

        // 2) إذن الإشعارات (أندرويد 13+ — على M30s أندرويد 9 مش مطلوب).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // 3) اطلب إذن Shizuku لو متاح (مرة واحدة — شريف بيوافق بنفسه).
        ShizukuHelper.requestPermission(this)

        setContent {
            MidoTheme {
                MainScreen()
            }
        }
    }

    private fun startAgentService() {
        val intent = Intent(this, AgentService::class.java)
            .apply { action = AgentService.ACTION_START }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }
}
