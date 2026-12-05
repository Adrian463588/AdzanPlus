package com.adzannotif.platform.audio

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.adzannotif.R
import com.adzannotif.core.prayer.Prayer
import com.adzannotif.domain.model.AdhanVoice
import com.adzannotif.platform.notification.NotificationHelper
import com.adzannotif.platform.receiver.StopAdhanReceiver
import com.adzannotif.presentation.localization.prayerLabel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Keeps alarm playback and alert session alive after the alarm receiver finishes its callback.
 * Listens for hardware power button double-click (via screen toggles) to stop adzan sound and vibration.
 */
@AndroidEntryPoint
class AdhanPlaybackService : Service() {

    @Inject
    lateinit var audioGateway: AudioGateway

    private val powerButtonDetector = PowerButtonDoublePressDetector()
    private var isReceiverRegistered = false
    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.Main + serviceJob)

    private val screenToggleReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action
            if (action == Intent.ACTION_SCREEN_OFF || action == Intent.ACTION_SCREEN_ON) {
                val now = SystemClock.elapsedRealtime()
                if (powerButtonDetector.registerScreenToggle(now)) {
                    Log.d(TAG, "Double-press power button detected! Dismissing adzan alert.")
                    dismissAllAlerts()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        if (!isReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            ContextCompat.registerReceiver(
                this,
                screenToggleReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            isReceiverRegistered = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val voice = intent?.getStringExtra(EXTRA_VOICE)
            ?.let { name -> runCatching { AdhanVoice.valueOf(name) }.getOrNull() }
        val prayer = intent?.getStringExtra(EXTRA_PRAYER)
            ?.let { name -> runCatching { Prayer.valueOf(name) }.getOrNull() }
        val prayerTitle = intent?.getStringExtra(EXTRA_PRAYER_TITLE)
            ?.takeIf(String::isNotBlank)
            ?: getString(R.string.alarm_default_title)
        val locationName = intent?.getStringExtra(EXTRA_LOCATION_NAME)
            ?.takeIf(String::isNotBlank)
            ?: getString(R.string.location_unavailable)
        val customUriString = intent?.getStringExtra(EXTRA_CUSTOM_URI)

        startForeground(
            SERVICE_NOTIFICATION_ID,
            buildPlaybackNotification(prayer, prayerTitle, locationName),
        )

        if (voice != null) {
            audioGateway.playAdhan(
                voice = voice,
                customUriString = customUriString,
                onCompletion = {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelfResult(startId)
                },
            )
        } else {
            // Alert session for beep or vibration: auto-timeout after 60 seconds if not dismissed
            serviceScope.launch {
                delay(60_000L)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelfResult(startId)
            }
        }

        return START_REDELIVER_INTENT
    }

    private fun dismissAllAlerts() {
        // 1. Stop audio playback
        audioGateway.stop()

        // 2. Cancel device vibration
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator ?: getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator?.cancel()

        // 3. Cancel adzan notifications
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        for (p in Prayer.values()) {
            notificationManager.cancel(NotificationHelper.NOTIFICATION_ID_ADHAN + p.ordinal)
            notificationManager.cancel(NotificationHelper.NOTIFICATION_ID_ADHAN + p.ordinal + 5000)
        }

        // 4. Broadcast dismissal event to close full-screen alarm activity
        sendBroadcast(Intent(StopAdhanReceiver.ACTION_ADHAN_DISMISSED).setPackage(packageName))

        // 5. Stop foreground notification and service
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildPlaybackNotification(
        prayer: Prayer?,
        prayerTitle: String,
        locationName: String,
    ): Notification {
        val localizedPrayer = prayer?.let { prayerLabel(this, it) } ?: prayerTitle
        val stopIntent = Intent(this, StopAdhanReceiver::class.java).apply {
            action = StopAdhanReceiver.ACTION_STOP_ADHAN
            prayer?.let {
                putExtra(
                    StopAdhanReceiver.EXTRA_NOTIFICATION_ID,
                    NotificationHelper.NOTIFICATION_ID_ADHAN + it.ordinal,
                )
            }
        }
        val stopPendingIntent = PendingIntent.getBroadcast(
            this,
            STOP_REQUEST_CODE,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, NotificationHelper.CHANNEL_ADHAN_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(getString(R.string.notification_adhan_title, localizedPrayer))
            .setContentText(getString(R.string.notification_adhan_content, localizedPrayer, locationName))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.notification_stop_audio),
                stopPendingIntent,
            )
            .build()
    }

    override fun onDestroy() {
        if (isReceiverRegistered) {
            runCatching { unregisterReceiver(screenToggleReceiver) }
            isReceiverRegistered = false
        }
        serviceJob.cancel()
        audioGateway.stop()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "AdhanPlaybackService"
        private const val ACTION_PLAY = "com.adzannotif.action.PLAY_ADHAN"
        private const val EXTRA_VOICE = "extra_voice"
        private const val EXTRA_CUSTOM_URI = "extra_custom_uri"
        private const val EXTRA_PRAYER = "extra_prayer"
        private const val EXTRA_PRAYER_TITLE = "extra_prayer_title"
        private const val EXTRA_LOCATION_NAME = "extra_location_name"
        private const val SERVICE_NOTIFICATION_ID = 9001
        private const val STOP_REQUEST_CODE = 9002

        fun start(
            context: Context,
            voice: AdhanVoice? = null,
            customUriString: String? = null,
            prayer: Prayer,
            prayerTitle: String,
            locationName: String,
        ) {
            val intent = Intent(context, AdhanPlaybackService::class.java).apply {
                action = ACTION_PLAY
                if (voice != null) putExtra(EXTRA_VOICE, voice.name)
                putExtra(EXTRA_CUSTOM_URI, customUriString)
                putExtra(EXTRA_PRAYER, prayer.name)
                putExtra(EXTRA_PRAYER_TITLE, prayerTitle)
                putExtra(EXTRA_LOCATION_NAME, locationName)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, AdhanPlaybackService::class.java))
        }
    }
}
