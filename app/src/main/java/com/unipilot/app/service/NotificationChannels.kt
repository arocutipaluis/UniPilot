package com.unipilot.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context

object NotificationChannels {
    const val MORNING_ALARM = "unipilot_morning_alarm"
    const val FOCUS_RAID = "unipilot_focus_raid"
    const val SHIELD_ALERTS = "unipilot_shield_alerts"
    const val MISSION_REMINDERS = "unipilot_mission_reminders"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val morningChannel = NotificationChannel(
            MORNING_ALARM,
            "Alarma Matutina Anti-Flojera",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alarma en pantalla completa que requiere PIN de supervisor para apagarse."
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
        }

        val focusChannel = NotificationChannel(
            FOCUS_RAID,
            "Modo Clase (Focus Raid)",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Estado persistente del temporizador de clase y balance de escudos."
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val shieldAlertsChannel = NotificationChannel(
            SHIELD_ALERTS,
            "Alertas de Escudo y Buzón Post-Clase",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notificaciones de pérdida de escudo, Shield Break y resumen de notificaciones bloqueadas."
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val missionChannel = NotificationChannel(
            MISSION_REMINDERS,
            "Recordatorios de Misiones (48h / 24h)",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alertas automáticas 48 y 24 horas antes de Side Quests y Boss Fights."
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        manager.createNotificationChannels(
            listOf(morningChannel, focusChannel, shieldAlertsChannel, missionChannel)
        )
    }
}
