package com.kimwash.smartclock.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.kimwash.smartclock.MainActivity
import com.kimwash.smartclock.SmartClockApp
import com.kimwash.smartclock.domain.PresenceState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 본딩된 아이폰의 도달성을 상시 감시하는 포그라운드 서비스.
 * 설정에서 재실 감지가 꺼지면 [SmartClockApp]이 이 서비스를 중지한다.
 */
class PresenceMonitorService : Service() {

    private val job = SupervisorJob()
    private val scope = CoroutineScope(job)
    private val container by lazy { (application as SmartClockApp).container }

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        startForeground(NOTIFICATION_ID, buildNotification(PresenceState.UNKNOWN))

        scope.launch {
            container.settingsRepository.settings.collect { settings ->
                container.presenceRepository.start(scope, settings)
            }
        }
        scope.launch {
            container.presenceRepository.status.collect { status ->
                notificationManager.notify(NOTIFICATION_ID, buildNotification(status.state))
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        container.presenceRepository.stop()
        job.cancel()
        super.onDestroy()
    }

    private val notificationManager: NotificationManager
        get() = getSystemService(NotificationManager::class.java)

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "재실 감지",
                NotificationManager.IMPORTANCE_MIN,
            )
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(state: PresenceState): Notification {
        val text = when (state) {
            PresenceState.HOME -> "재실 중"
            PresenceState.AWAY -> "외출 중"
            PresenceState.UNKNOWN -> "감지 대기 중"
        }
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Smart Clock 재실 감지")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(contentIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "presence_monitor"
        private const val NOTIFICATION_ID = 42

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, PresenceMonitorService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, PresenceMonitorService::class.java))
        }
    }
}
