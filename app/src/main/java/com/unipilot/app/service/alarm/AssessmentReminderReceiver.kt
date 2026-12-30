package com.unipilot.app.service.alarm

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.unipilot.app.R
import com.unipilot.app.service.NotificationChannels

class AssessmentReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_MISSION_REMINDER) return
        NotificationChannels.ensureChannels(context)

        val assessmentId = intent.getStringExtra(EXTRA_ASSESSMENT_ID).orEmpty()
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Evaluación próxima" }
        val typeLabel = intent.getStringExtra(EXTRA_TYPE_LABEL).orEmpty().ifBlank { "Misión" }
        val weightPct = intent.getIntExtra(EXTRA_WEIGHT_PCT, 0)
        val hoursBefore = intent.getIntExtra(EXTRA_HOURS_BEFORE, 24)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val contentPendingIntent = launchIntent?.let {
            PendingIntent.getActivity(
                context,
                assessmentId.hashCode(),
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val notification = NotificationCompat.Builder(context, NotificationChannels.MISSION_REMINDERS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("[$typeLabel] Faltan ${hoursBefore}h: $title")
            .setContentText("Peso académico: $weightPct%. Prepara tu entrega en UniPilot.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .apply { if (contentPendingIntent != null) setContentIntent(contentPendingIntent) }
            .build()

        NotificationManagerCompat.from(context)
            .notify((assessmentId.hashCode() and 0x0FFF_FFFF) + hoursBefore, notification)
    }

    companion object {
        const val ACTION_MISSION_REMINDER = "com.unipilot.app.action.MISSION_REMINDER"
        const val EXTRA_ASSESSMENT_ID = "extra_assessment_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_TYPE_LABEL = "extra_type_label"
        const val EXTRA_WEIGHT_PCT = "extra_weight_pct"
        const val EXTRA_HOURS_BEFORE = "extra_hours_before"
    }
}
