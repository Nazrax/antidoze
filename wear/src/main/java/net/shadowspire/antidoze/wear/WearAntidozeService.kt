package net.shadowspire.antidoze.wear

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.wear.ongoing.OngoingActivity
import androidx.wear.ongoing.Status
import net.shadowspire.antidoze.shared.BuzzPattern
import net.shadowspire.antidoze.shared.Settings
import net.shadowspire.antidoze.shared.toBundle
import net.shadowspire.antidoze.shared.toSettings
import net.shadowspire.antidoze.shared.toVibrationEffect
import kotlin.random.Random

class WearAntidozeService : Service() {

    companion object {
        const val CHANNEL_ID = "antidoze_session"
        private const val NOTIFICATION_ID = 1

        const val ACTION_START = "net.shadowspire.antidoze.wear.ACTION_START"
        const val ACTION_STOP = "net.shadowspire.antidoze.wear.ACTION_STOP"
        const val ACTION_VIBRATE = "net.shadowspire.antidoze.wear.ACTION_VIBRATE"

        const val EXTRA_SETTINGS = "settings"
        /** Epoch ms of the exact first alarm time; -1 means pick a random interval. */
        const val EXTRA_NEXT_VIBRATE_AT = "next_vibrate_at"
        /**
         * Epoch ms of the alarm that triggered ACTION_VIBRATE.
         * Carried in every ACTION_VIBRATE PendingIntent so the service can compute
         * the next alarm deterministically via Random(scheduledAt).nextLong(…).
         * Both authority and follower perform the same computation, so their alarms
         * stay in lock-step without any inter-device messages after PATH_START.
         */
        private const val EXTRA_SCHEDULED_AT = "scheduled_at"

        private const val VIBRATE_REQUEST_CODE = 100

        fun startIntent(
            context: Context,
            settings: Settings,
            nextVibrateAt: Long = -1L,
        ): Intent = Intent(context, WearAntidozeService::class.java).apply {
            action = ACTION_START
            putExtra(EXTRA_SETTINGS, settings.toBundle())
            putExtra(EXTRA_NEXT_VIBRATE_AT, nextVibrateAt)
        }

        fun stopIntent(context: Context): Intent =
            Intent(context, WearAntidozeService::class.java).apply {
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

                startForeground(
                    NOTIFICATION_ID,
                    buildNotification(),
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )

                val nextVibrateAt = intent.getLongExtra(EXTRA_NEXT_VIBRATE_AT, -1L)
                scheduleVibration(if (nextVibrateAt > 0) nextVibrateAt else null)
            }

            ACTION_VIBRATE -> {
                // Settings travel in every alarm PendingIntent so the service can restore
                // context after a process death without losing configuration.
                val incomingSettings = intent.getBundleExtra(EXTRA_SETTINGS)?.toSettings()
                if (incomingSettings != null) currentSettings = incomingSettings

                // Must call startForeground() immediately — the alarm fires this via a
                // getForegroundService PendingIntent, and Android requires startForeground()
                // within 5 seconds any time the service is (re)started that way.
                startForeground(
                    NOTIFICATION_ID,
                    buildNotification(),
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )

                vibrate(currentSettings.buzzPattern)

                // Use the scheduled alarm time as a deterministic seed for the next interval.
                // Both authority and follower perform this same computation, so their alarms
                // stay in lock-step without any inter-device messages after PATH_START.
                val scheduledAt = intent.getLongExtra(EXTRA_SCHEDULED_AT, System.currentTimeMillis())
                val nextInterval = if (currentSettings.minIntervalMs < currentSettings.maxIntervalMs)
                    Random(scheduledAt).nextLong(currentSettings.minIntervalMs, currentSettings.maxIntervalMs)
                else
                    currentSettings.minIntervalMs
                scheduleVibration(scheduledAt + nextInterval)
            }

            ACTION_STOP -> {
                // startForegroundService() is used to reach this action from a background
                // context, so startForeground() must be called before stopForeground().
                startForeground(
                    NOTIFICATION_ID,
                    buildNotification(),
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
                cancelPendingVibration()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(): android.app.Notification {
        val launchIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notificationBuilder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Antidoze")
            .setContentText("Session running")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setOngoing(true)
            .setContentIntent(launchIntent)

        val ongoingActivity = OngoingActivity.Builder(applicationContext, NOTIFICATION_ID, notificationBuilder)
            .setStaticIcon(android.R.drawable.ic_lock_idle_alarm)
            .setStatus(Status.forPart(Status.TextPart("Running")))
            .build()
        ongoingActivity.apply(applicationContext)

        return notificationBuilder.build()
    }

    /**
     * Schedules the next vibration alarm.
     *
     * @param triggerAt Exact epoch ms to fire; if null, a random first interval is used
     *                  (standalone/non-synced sessions, or fallback when EXTRA_NEXT_VIBRATE_AT
     *                  is absent from ACTION_START).
     * @return The epoch ms at which the alarm was scheduled.
     */
    private fun scheduleVibration(triggerAt: Long? = null): Long {
        val time = triggerAt ?: run {
            val delayMs = if (currentSettings.minIntervalMs < currentSettings.maxIntervalMs)
                Random.nextLong(currentSettings.minIntervalMs, currentSettings.maxIntervalMs)
            else
                currentSettings.minIntervalMs
            System.currentTimeMillis() + delayMs
        }

        val pendingIntent = PendingIntent.getForegroundService(
            this,
            VIBRATE_REQUEST_CODE,
            Intent(this, WearAntidozeService::class.java).apply {
                action = ACTION_VIBRATE
                putExtra(EXTRA_SETTINGS, currentSettings.toBundle())
                // Carry the scheduled time so ACTION_VIBRATE can seed the next interval.
                putExtra(EXTRA_SCHEDULED_AT, time)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pendingIntent)
        return time
    }

    private fun cancelPendingVibration() {
        val pendingIntent = PendingIntent.getForegroundService(
            this,
            VIBRATE_REQUEST_CODE,
            Intent(this, WearAntidozeService::class.java).apply { action = ACTION_VIBRATE },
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
