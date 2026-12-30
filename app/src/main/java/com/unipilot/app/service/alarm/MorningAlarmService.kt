package com.unipilot.app.service.alarm

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.unipilot.app.R
import com.unipilot.app.service.NotificationChannels
import com.unipilot.app.ui.morning.MorningRoutineActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MorningAlarmLiveState(
    val isRinging: Boolean = false,
    val courseId: String = "",
    val courseName: String = "",
    val classStartTime: String = "",
    val isDemo: Boolean = false,
    val startedAtEpochMs: Long = 0L
)

class MorningAlarmService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISMISS_ALARM -> {
                stopAlarmAndSelf()
                return START_NOT_STICKY
            }

            ACTION_START_ALARM, null -> {
                NotificationChannels.ensureChannels(this)
                val courseId = intent?.getStringExtra(MorningAlarmReceiver.EXTRA_COURSE_ID).orEmpty()
                val courseName = intent?.getStringExtra(MorningAlarmReceiver.EXTRA_COURSE_NAME)
                    .orEmpty().ifBlank { "Primera clase del día" }
                val classStartTime = intent?.getStringExtra(MorningAlarmReceiver.EXTRA_CLASS_START_TIME)
                    .orEmpty().ifBlank { "08:30" }
                val isDemo = intent?.getBooleanExtra(MorningAlarmReceiver.EXTRA_IS_DEMO, false) ?: false

                _liveState.value = MorningAlarmLiveState(
                    isRinging = true,
                    courseId = courseId,
                    courseName = courseName,
                    classStartTime = classStartTime,
                    isDemo = isDemo,
                    startedAtEpochMs = System.currentTimeMillis()
                )

                val fullScreenIntent = MorningRoutineActivity.createIntent(
                    context = this,
                    courseName = courseName,
                    classStartTime = classStartTime,
                    alarmActive = true
                )
                val fullScreenPendingIntent = PendingIntent.getActivity(
                    this,
                    FULLSCREEN_REQUEST_CODE,
                    fullScreenIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val notification = NotificationCompat.Builder(this, NotificationChannels.MORNING_ALARM)
                    .setSmallIcon(R.drawable.ic_launcher_foreground)
                    .setContentTitle("DESPIERTA — Rutina Matutina UniPilot")
                    .setContentText("Clase: $courseName ($classStartTime). Ve a la sala para ingresar el PIN.")
                    .setCategory(NotificationCompat.CATEGORY_ALARM)
                    .setPriority(NotificationCompat.PRIORITY_MAX)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setOngoing(true)
                    .setAutoCancel(false)
                    .setContentIntent(fullScreenPendingIntent)
                    .setFullScreenIntent(fullScreenPendingIntent, true)
                    .build()

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceCompat.startForeground(
                        this,
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }

                startAlarmAudio()
                startAlarmVibration()
                runCatching { startActivity(fullScreenIntent) }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        stopAlarmOutputs()
        _liveState.value = MorningAlarmLiveState(isRinging = false)
        super.onDestroy()
    }

    private fun startAlarmAudio() {
        if (mediaPlayer?.isPlaying == true) return
        stopAudioPlayer()
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return

        runCatching {
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(this@MorningAlarmService, alarmUri)
                isLooping = true
                prepare()
                start()
            }
        }
    }

    private fun startAlarmVibration() {
        val deviceVibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            manager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        vibrator = deviceVibrator
        if (!deviceVibrator.hasVibrator()) return

        val pattern = longArrayOf(0L, 650L, 350L, 650L, 700L)
        val effect = VibrationEffect.createWaveform(pattern, 0)
        deviceVibrator.vibrate(effect)
    }

    private fun stopAlarmOutputs() {
        stopAudioPlayer()
        runCatching { vibrator?.cancel() }
        vibrator = null
    }

    private fun stopAudioPlayer() {
        mediaPlayer?.let { player ->
            runCatching {
                if (player.isPlaying) player.stop()
                player.release()
            }
        }
        mediaPlayer = null
    }

    private fun stopAlarmAndSelf() {
        stopAlarmOutputs()
        _liveState.value = MorningAlarmLiveState(isRinging = false)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        private const val NOTIFICATION_ID = 2001
        private const val FULLSCREEN_REQUEST_CODE = 2002

        const val ACTION_START_ALARM = "com.unipilot.app.action.START_MORNING_ALARM"
        const val ACTION_DISMISS_ALARM = "com.unipilot.app.action.DISMISS_MORNING_ALARM"

        private val _liveState = MutableStateFlow(MorningAlarmLiveState())
        val liveState: StateFlow<MorningAlarmLiveState> = _liveState.asStateFlow()

        fun createStartIntent(
            context: Context,
            courseId: String,
            courseName: String,
            classStartTime: String,
            isDemo: Boolean
        ): Intent = Intent(context, MorningAlarmService::class.java).apply {
            action = ACTION_START_ALARM
            putExtra(MorningAlarmReceiver.EXTRA_COURSE_ID, courseId)
            putExtra(MorningAlarmReceiver.EXTRA_COURSE_NAME, courseName)
            putExtra(MorningAlarmReceiver.EXTRA_CLASS_START_TIME, classStartTime)
            putExtra(MorningAlarmReceiver.EXTRA_IS_DEMO, isDemo)
        }

        fun createDismissIntent(context: Context): Intent =
            Intent(context, MorningAlarmService::class.java).apply {
                action = ACTION_DISMISS_ALARM
            }
    }
}
