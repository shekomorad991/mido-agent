package com.sherif.localagent.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.sherif.localagent.MainActivity
import com.sherif.localagent.R
import com.sherif.localagent.channel.ChannelServer
import com.sherif.localagent.channel.ChannelState
import com.sherif.localagent.identity.MidoIdentity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/**
 * خدمة الخمول — قلب المرحلة 1.
 * خدمة في المقدمة (Foreground) عشان أندرويد 9 ما يقتلش ميدو في الخلفية،
 * وإشعار ثابت ظاهر دايمًا: ميدو موجود ومستني مهمة (مفيش شغل في الضلمة).
 */
class AgentService : Service() {

    companion object {
        const val CHANNEL_ID = "mido_agent_status"
        const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.sherif.localagent.ACTION_STOP"
        const val ACTION_START = "com.sherif.localagent.ACTION_START"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()
        createChannel()
        // قناة الوكلاء (المرحلة 3): السيرفر بيشتغل من هنا، وبيتطفي مع الخدمة.
        ChannelServer.init(this)
        if (ChannelState.enabled.value) ChannelServer.start()
        // حدّث الإشعار كل ما حالة ميدو تتغير (خمول ↔ تنفيذ).
        AgentState.status
            .onEach { updateNotification(it) }
            .launchIn(scope)
        // حدّث الإشعار كل ما حالة القناة تتغير (شغالة ↔ مش متصلة).
        ChannelState.online
            .onEach { updateNotification(AgentState.status.value) }
            .launchIn(scope)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                // إيقاف فوري فعلًا: ألغي المراقبة اللي بتعيد نشر الإشعار،
                // وألغي المهمة الجارية نفسها، ورجّع ميدو للخمول، واقفل الخدمة.
                ChannelServer.stop()
                scope.cancel()
                AgentState.cancelRunning()
                AgentState.setIdle()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
        }
        startForeground(NOTIFICATION_ID, buildNotification(AgentState.status.value))
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        ChannelServer.stop()
        scope.cancel()
        super.onDestroy()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = getString(R.string.notification_channel_desc) }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(status: AgentStatus) {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(status))
    }

    private fun buildNotification(status: AgentStatus): Notification {
        var text = when (status) {
            is AgentStatus.Idle -> getString(R.string.agent_idle) // «ميدو في انتظار مهمة»
            is AgentStatus.Busy -> getString(R.string.agent_busy, status.taskName)
        }
        // القناة مفعلة بس مش متصلة (مفيش عنوان خاص) — الإشعار يقول كده صراحة.
        if (ChannelState.enabled.value && !ChannelState.online.value) {
            text += " — " + getString(R.string.channel_offline)
        }

        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, AgentService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_mido)
            .setContentTitle(MidoIdentity.NAME)
            .setContentText(text)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(0, getString(R.string.stop_now), stopIntent)
            .build()
    }
}
