package net.shadowspire.antidoze.wear

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.Vibrator
import android.os.VibratorManager
import android.os.Build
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
        /** Epoch ms of the exact first alarm time, in the authority's clock. */
        const val EXTRA_NEXT_VIBRATE_AT = "next_vibrate_at"
        /**
         * Estimated ms by which this device's clock is ahead of the authority's clock.
         * Computed once on PATH_START receipt as (receivedAt - sentAt). Carried in every
         * ACTION_VIBRATE PendingIntent so the follower continues to fire at the same
         * real-world instant as the authority even after a process death and restart.
         * Always 0 on the authority device.
         */
        const val EXTRA_CLOCK_OFFSET_MS = "clock_offset_ms"
        /**
         * The authority's epoch ms for the alarm that triggered ACTION_VIBRATE.
         * Used as a deterministic Random seed so both devices compute identical next
         * intervals. This is the authority's time, not the local (adjusted) alarm time.
         */
        private const val EXTRA_AUTHORITY_TIME = "authority_time"

        private const val VIBRATE_REQUEST_CODE = 100

        fun startIntent(
            context: Context,
            settings: Settings,
            nextVibrateAt: Long = -1L,
            clockOffsetMs: Long = 0L,
        ): Intent = Intent(context, WearAntidozeService::class.java).apply {
            action = ACTION_START
            putExtra(EXTRA_SETTINGS, settings.toBundle())
            putExtra(EXTRA_NEXT_VIBRATE_AT, nextVibrateAt)
            putExtra(EXTRA_CLOCK_OFFSET_MS, clockOffsetMs)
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
                val clockOffsetMs = intent.getLongExtra(EXTRA_CLOCK_OFFSET_MS, 0L)
                scheduleVibration(
                    authorityTime = if (nextVibrateAt > 0) nextVibrateAt else null,
                    clockOffsetMs = clockOffsetMs,
                )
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

                // authorityTime is the authority's scheduled epoch ms — used as a seed so
                // both devices compute the same next interval regardless of clock offset.
                // clockOffsetMs is carried forward so the follower's alarm continues to fire
                // at the same real-world instant as the authority.
                val authorityTime = intent.getLongExtra(EXTRA_AUTHORITY_TIME, System.currentTimeMillis())
                val clockOffsetMs = intent.getLongExtra(EXTRA_CLOCK_OFFSET_MS, 0L)
                val nextInterval = if (currentSettings.minIntervalMs < currentSettings.maxIntervalMs)
                    Random(authorityTime).nextLong(currentSettings.minIntervalMs, currentSettings.maxIntervalMs)
                else
                    currentSettings.minIntervalMs
                scheduleVibration(authorityTime = authorityTime + nextInterval, clockOffsetMs = clockOffsetMs)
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
     * @param authorityTime The authority's epoch ms for this alarm; used as the Random seed
     *   so both devices compute the same next interval. If null (standalone/no-sync), a random
     *   value is chosen and clockOffsetMs must be 0.
     * @param clockOffsetMs Estimated ms by which this device's clock is ahead of the authority's.
     *   The alarm fires at [authorityTime] + [clockOffsetMs] in local time, which equals the
     *   authority's [authorityTime] in real-world time.
     * @return The local epoch ms at which the alarm was scheduled.
     */
    private fun scheduleVibration(authorityTime: Long? = null, clockOffsetMs: Long = 0L): Long {
        val authTime = authorityTime ?: run {
            // Standalone session: no peer, no clock offset. Pick a random interval.
            val delayMs = if (currentSettings.minIntervalMs < currentSettings.maxIntervalMs)
                Random.nextLong(currentSettings.minIntervalMs, currentSettings.maxIntervalMs)
            else
                currentSettings.minIntervalMs
            System.currentTimeMillis() + delayMs
        }
        val localAlarmTime = authTime + clockOffsetMs

        val pendingIntent = PendingIntent.getForegroundService(
            this,
            VIBRATE_REQUEST_CODE,
            Intent(this, WearAntidozeService::class.java).apply {
                action = ACTION_VIBRATE
                putExtra(EXTRA_SETTINGS, currentSettings.toBundle())
                // Authority time is the seed for the next interval computation.
                putExtra(EXTRA_AUTHORITY_TIME, authTime)
                // Clock offset is carried forward so subsequent alarms stay adjusted.
                putExtra(EXTRA_CLOCK_OFFSET_MS, clockOffsetMs)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, localAlarmTime, pendingIntent)
        return localAlarmTime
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
