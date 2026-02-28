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
import net.shadowspire.antidoze.shared.BuzzPatterns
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
        /** Instructs the service to cancel the pending alarm and reschedule for a specific time. */
        const val ACTION_RESCHEDULE = "net.shadowspire.antidoze.wear.ACTION_RESCHEDULE"

        const val EXTRA_SETTINGS = "settings"
        /** Epoch ms of the exact alarm time; -1 means pick a random interval. */
        const val EXTRA_NEXT_VIBRATE_AT = "next_vibrate_at"
        /**
         * True when this device initiated the session. The authority is responsible for
         * broadcasting each next alarm time to the peer via PATH_NEXT messages.
         */
        const val EXTRA_IS_AUTHORITY = "is_authority"

        private const val VIBRATE_REQUEST_CODE = 100

        private const val PREFS_NAME = "antidoze_prefs"
        private const val PREF_SYNC_ENABLED = "sync_enabled"

        fun startIntent(
            context: Context,
            settings: Settings,
            nextVibrateAt: Long = -1L,
            isAuthority: Boolean = false,
        ): Intent = Intent(context, WearAntidozeService::class.java).apply {
            action = ACTION_START
            putExtra(EXTRA_SETTINGS, settings.toBundle())
            putExtra(EXTRA_NEXT_VIBRATE_AT, nextVibrateAt)
            putExtra(EXTRA_IS_AUTHORITY, isAuthority)
        }

        fun stopIntent(context: Context): Intent =
            Intent(context, WearAntidozeService::class.java).apply {
                action = ACTION_STOP
            }

        fun rescheduleIntent(context: Context, nextVibrateAt: Long): Intent =
            Intent(context, WearAntidozeService::class.java).apply {
                action = ACTION_RESCHEDULE
                putExtra(EXTRA_NEXT_VIBRATE_AT, nextVibrateAt)
            }
    }

    private lateinit var alarmManager: AlarmManager
    private var currentSettings: Settings = Settings()

    /** True when this device started the session (vs receiving a remote START). */
    private var isAuthority: Boolean = false

    /** True while the service is actively running a session. */
    private var isSessionActive: Boolean = false

    override fun onCreate() {
        super.onCreate()
        alarmManager = getSystemService(AlarmManager::class.java)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                currentSettings = intent.getBundleExtra(EXTRA_SETTINGS)?.toSettings() ?: Settings()
                isAuthority = intent.getBooleanExtra(EXTRA_IS_AUTHORITY, false)
                isSessionActive = true

                startForeground(
                    NOTIFICATION_ID,
                    buildNotification(),
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )

                val nextVibrateAt = intent.getLongExtra(EXTRA_NEXT_VIBRATE_AT, -1L)
                // Use the authority-provided time when available; otherwise pick randomly.
                scheduleVibration(if (nextVibrateAt > 0) nextVibrateAt else null)
                // Note: we do NOT call onNextAlarmScheduled here — the ViewModel already
                // sent the first alarm time to the peer via onSessionStarted().
            }

            ACTION_VIBRATE -> {
                // Settings and authority flag travel with every alarm intent so the service
                // can be recreated after a process death without losing context.
                val incomingSettings = intent.getBundleExtra(EXTRA_SETTINGS)?.toSettings()
                if (incomingSettings != null) currentSettings = incomingSettings
                isAuthority = intent.getBooleanExtra(EXTRA_IS_AUTHORITY, isAuthority)

                // Must call startForeground() immediately — the alarm fires this via a
                // getForegroundService PendingIntent, and Android requires startForeground()
                // within 5 seconds any time the service is (re)started that way.
                startForeground(
                    NOTIFICATION_ID,
                    buildNotification(),
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
                isSessionActive = true

                vibrate(currentSettings.buzzPattern)

                if (isAuthority) {
                    // Authority picks the next time randomly and broadcasts it to the follower.
                    val nextVibrateAt = scheduleVibration()
                    val syncEnabled = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                        .getBoolean(PREF_SYNC_ENABLED, false)
                    (application as WearApplication).syncManager
                        .onNextAlarmScheduled(syncEnabled, nextVibrateAt)
                } else {
                    // Follower: schedule a safety-net alarm at maxInterval from now instead of a
                    // random interval. The authority will send PATH_NEXT (within maxInterval) and
                    // ACTION_RESCHEDULE will override this alarm before it fires. This prevents the
                    // independent-random-fallback from desynchronising the two devices.
                    scheduleVibration(System.currentTimeMillis() + currentSettings.maxIntervalMs)
                }
            }

            ACTION_STOP -> {
                // startForegroundService() is used to reach this action from a background
                // context, so startForeground() must be called before stopForeground().
                startForeground(
                    NOTIFICATION_ID,
                    buildNotification(),
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
                isSessionActive = false
                cancelPendingVibration()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }

            ACTION_RESCHEDULE -> {
                // Reached via startForegroundService() from the listener, so startForeground()
                // must always be called — not only when the service is freshly started.
                val nextVibrateAt = intent.getLongExtra(EXTRA_NEXT_VIBRATE_AT, -1L)
                if (nextVibrateAt > System.currentTimeMillis()) {
                    if (!isSessionActive) {
                        // Service was freshly started (killed by Wear OS); recover state.
                        currentSettings = loadSettingsFromPrefs()
                        isAuthority = false
                        isSessionActive = true
                    }
                    startForeground(
                        NOTIFICATION_ID,
                        buildNotification(),
                        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                    )
                    scheduleVibration(nextVibrateAt)
                }
                // If the provided time is already past (slow message delivery), ignore it;
                // the fallback alarm already scheduled will fire shortly.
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
     * @param triggerAt Exact epoch ms to fire; if null, a random interval within the
     *                  current settings range is chosen.
     * @return The epoch ms at which the alarm was scheduled.
     */
    private fun scheduleVibration(triggerAt: Long? = null): Long {
        val time = triggerAt ?: run {
            val delayMs = if (currentSettings.minIntervalMs < currentSettings.maxIntervalMs) {
                Random.nextLong(currentSettings.minIntervalMs, currentSettings.maxIntervalMs)
            } else {
                currentSettings.minIntervalMs
            }
            System.currentTimeMillis() + delayMs
        }

        val pendingIntent = PendingIntent.getForegroundService(
            this,
            VIBRATE_REQUEST_CODE,
            Intent(this, WearAntidozeService::class.java).apply {
                action = ACTION_VIBRATE
                putExtra(EXTRA_SETTINGS, currentSettings.toBundle())
                putExtra(EXTRA_IS_AUTHORITY, isAuthority)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pendingIntent)
        return time
    }

    /** Loads settings from SharedPreferences as a fallback when the service is freshly created. */
    private fun loadSettingsFromPrefs(): Settings {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val patternName = prefs.getString("buzz_pattern", null)
        val pattern = BuzzPatterns.all.find { it.name == patternName } ?: BuzzPatterns.all.first()
        return Settings(
            minIntervalMs = prefs.getLong("min_interval_ms", 60_000L),
            maxIntervalMs = prefs.getLong("max_interval_ms", 300_000L),
            buzzPattern = pattern,
        )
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
