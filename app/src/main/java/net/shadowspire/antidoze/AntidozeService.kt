package net.shadowspire.antidoze

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import net.shadowspire.antidoze.shared.BuzzPattern
import net.shadowspire.antidoze.shared.Settings
import net.shadowspire.antidoze.shared.toBundle
import net.shadowspire.antidoze.shared.toSettings
import net.shadowspire.antidoze.shared.toVibrationEffect
import kotlin.random.Random

class AntidozeService : Service() {

    companion object {
        const val CHANNEL_ID = "antidoze_session"
        private const val NOTIFICATION_ID = 1

        const val ACTION_START = "net.shadowspire.antidoze.ACTION_START"
        const val ACTION_STOP = "net.shadowspire.antidoze.ACTION_STOP"
        const val ACTION_VIBRATE = "net.shadowspire.antidoze.ACTION_VIBRATE"

        const val EXTRA_SETTINGS = "settings"

        private const val VIBRATE_REQUEST_CODE = 100

        fun startIntent(context: Context, settings: Settings): Intent =
            Intent(context, AntidozeService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_SETTINGS, settings.toBundle())
            }

        fun stopIntent(context: Context): Intent =
            Intent(context, AntidozeService::class.java).apply {
                action = ACTION_STOP
            }
    }

    private lateinit var alarmManager: AlarmManager
    private var currentSettings: Settings = Settings()

    override fun onCreate() {
        super.onCreate()
        alarmManager = getSystemService(AlarmManager::class.java)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                currentSettings = intent.getBundleExtra(EXTRA_SETTINGS)?.toSettings() ?: Settings()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    startForeground(NOTIFICATION_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
                } else {
                    startForeground(NOTIFICATION_ID, buildNotification())
                }
                scheduleNextVibration()
            }
            ACTION_VIBRATE -> {
                // Settings travel with every vibrate intent so we survive a service restart.
                currentSettings = intent.getBundleExtra(EXTRA_SETTINGS)?.toSettings() ?: currentSettings
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    startForeground(NOTIFICATION_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
                } else {
                    startForeground(NOTIFICATION_ID, buildNotification())
                }
                vibrate(currentSettings.buzzPattern)
                scheduleNextVibration()
            }
            ACTION_STOP -> {
                cancelPendingVibration()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setContentTitle("Antidoze")
        .setContentText("Session running")
        .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
        .setOngoing(true)
        // TODO: add a stop action once we handle ViewModel<->Service state sync
        .build()

    private fun scheduleNextVibration() {
        val delayMs = if (currentSettings.minIntervalMs < currentSettings.maxIntervalMs) {
            Random.nextLong(currentSettings.minIntervalMs, currentSettings.maxIntervalMs)
        } else {
            currentSettings.minIntervalMs
        }
        val triggerAt = System.currentTimeMillis() + delayMs

        val pendingIntent = PendingIntent.getForegroundService(
            this,
            VIBRATE_REQUEST_CODE,
            Intent(this, AntidozeService::class.java).apply {
                action = ACTION_VIBRATE
                putExtra(EXTRA_SETTINGS, currentSettings.toBundle())
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
    }

    private fun cancelPendingVibration() {
        val pendingIntent = PendingIntent.getForegroundService(
            this,
            VIBRATE_REQUEST_CODE,
            Intent(this, AntidozeService::class.java).apply { action = ACTION_VIBRATE },
            PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.cancel(pendingIntent)
    }

    private fun vibrate(pattern: BuzzPattern) {
        val effect = pattern.toVibrationEffect()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java).defaultVibrator.vibrate(effect)
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Vibrator::class.java)!!.vibrate(effect)
        }
    }
}
