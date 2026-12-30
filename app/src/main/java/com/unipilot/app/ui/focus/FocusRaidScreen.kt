package com.unipilot.app.ui.focus

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.unipilot.app.domain.rules.FocusRaidPhase
import com.unipilot.app.domain.rules.FocusRaidState
import com.unipilot.app.domain.usecase.ScheduleNextAlarmUseCase
import com.unipilot.app.service.focus.FocusSessionService
import com.unipilot.app.service.focus.ShieldBreakOverlayManager
import com.unipilot.app.ui.UniPilotUiState
import com.unipilot.app.ui.morning.MorningRoutineActivity
import com.unipilot.app.ui.theme.HudColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusRaidScreen(
    state: UniPilotUiState,
    onOpenPermissions: () -> Unit,
    onTestMorningAlarm: () -> Unit,
    onMarkInboxViewed: () -> Unit
) {
    val context = LocalContext.current
    val activeRaid = state.activeRaid

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // HUD Top Identity Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(HudColors.Surface)
                .border(1.dp, HudColors.Border, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "RANGO ${state.profile.currentRank.name} • ${state.profile.totalXp} XP",
                    style = MaterialTheme.typography.labelLarge,
                    color = HudColors.CyanPrimary
                )
                Text(
                    text = "Racha: ${state.profile.dailyStreak} días • Filtro: ${
                        if (state.notificationListenerConnected) "ACTIVO" else "INACTIVO"
                    }",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.notificationListenerConnected) HudColors.GreenHealthy else HudColors.AmberWarning
                )
            }
            OutlinedButton(onClick = onOpenPermissions) {
                Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                Text("Permisos", style = MaterialTheme.typography.labelSmall)
            }
        }

        if (activeRaid != null && !activeRaid.isFinished) {
            ActiveRaidHudCard(
                raid = activeRaid,
                onTacticalPause = { FocusSessionService.requestTacticalPause(context) },
                onPhotoMode = { FocusSessionService.requestPhotoMode(context, launchCamera = true) },
                onEndSuspension = { FocusSessionService.endSuspensionEarly(context) },
                onEmergencyCall = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                },
                onAbandonConfirmed = { heldMs ->
                    FocusSessionService.abandonRaid(context, heldMs)
                }
            )
        } else {
            IdleClassRaidLauncherCard(
                state = state,
                onStartRaid = { courseId, courseName, durationMin ->
                    FocusSessionService.startRaid(
                        context = context,
                        courseId = courseId,
                        courseName = courseName,
                        durationMinutes = durationMin
                    )
                }
            )

            // Morning Alarm Card
            MorningAlarmSummaryCard(
                state = state,
                onTestAlarm5s = onTestMorningAlarm,
                onOpenHudPreview = {
                    val firstCourse = state.coursesWithSessions.firstOrNull()?.course?.name ?: "Matemática I"
                    context.startActivity(
                        MorningRoutineActivity.createIntent(
                            context = context,
                            courseName = firstCourse,
                            classStartTime = "08:30",
                            alarmActive = false
                        )
                    )
                }
            )

            // Post-Class Notification Inbox
            PostClassInboxCard(
                state = state,
                onMarkViewed = onMarkInboxViewed
            )
        }
    }
}

@Composable
private fun ActiveRaidHudCard(
    raid: FocusRaidState,
    onTacticalPause: () -> Unit,
    onPhotoMode: () -> Unit,
    onEndSuspension: () -> Unit,
    onEmergencyCall: () -> Unit,
    onAbandonConfirmed: (Long) -> Unit
) {
    val phaseAccent = when (raid.phase) {
        FocusRaidPhase.ACTIVE -> HudColors.CyanPrimary
        FocusRaidPhase.TACTICAL_PAUSE -> HudColors.AmberWarning
        FocusRaidPhase.PHOTO_MODE -> HudColors.GreenHealthy
        FocusRaidPhase.SHIELD_BREAK -> HudColors.RedCritical
        else -> HudColors.TextSecondary
    }
    val phaseLabel = when (raid.phase) {
        FocusRaidPhase.ACTIVE -> "ESCUDO ACTIVO • BLOQUEA TU PANTALLA"
        FocusRaidPhase.TACTICAL_PAUSE -> "PAUSA TÁCTICA (${ShieldBreakOverlayManager.formatCountdown(raid.remainingSuspensionMillis())})"
        FocusRaidPhase.PHOTO_MODE -> "MODO FOTO CÁMARA (${ShieldBreakOverlayManager.formatCountdown(raid.remainingSuspensionMillis())})"
        FocusRaidPhase.SHIELD_BREAK -> "SHIELD BREAK • 0 ESCUDOS"
        else -> raid.phase.name
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = HudColors.Surface),
        border = BorderStroke(1.5.dp, phaseAccent),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = phaseLabel,
                style = MaterialTheme.typography.labelLarge,
                color = phaseAccent
            )
            Text(
                text = raid.courseName,
                style = MaterialTheme.typography.headlineSmall,
                color = HudColors.TextPrimary
            )
            Text(
                text = ShieldBreakOverlayManager.formatCountdown(raid.remainingRaidMillis()),
                style = MaterialTheme.typography.displayLarge,
                color = phaseAccent
            )

            // 3 Shields Indicator
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(raid.initialShields) { idx ->
                    val intact = idx < raid.remainingShields
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (intact) HudColors.CyanMuted else HudColors.RedContainer)
                            .border(
                                width = 1.dp,
                                color = if (intact) HudColors.CyanPrimary else HudColors.RedCritical,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = if (intact) HudColors.CyanPrimary else HudColors.RedCritical.copy(alpha = 0.45f)
                        )
                    }
                }
            }

            Text(
                text = "Notificaciones retenidas en Buzón Post-Clase: ${raid.blockedNotificationsCount}",
                style = MaterialTheme.typography.bodyMedium,
                color = HudColors.TextSecondary
            )

            if (raid.phase == FocusRaidPhase.TACTICAL_PAUSE || raid.phase == FocusRaidPhase.PHOTO_MODE) {
                Button(
                    onClick = onEndSuspension,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Finalizar suspensión y volver a Escudo Activo")
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = onTacticalPause,
                        enabled = raid.canUseTacticalPause,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PauseCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                        Text("Pausa 5m (${raid.tacticalPausesRemaining}/2)")
                    }

                    FilledTonalButton(
                        onClick = onPhotoMode,
                        enabled = raid.canUsePhotoMode,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                        Text("Modo Foto 3m")
                    }
                }
            }

            OutlinedButton(
                onClick = onEmergencyCall,
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, HudColors.GreenHealthy)
            ) {
                Icon(Icons.Default.Phone, contentDescription = null, tint = HudColors.GreenHealthy)
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                Text("Llamada de Emergencia / Teléfono", color = HudColors.GreenHealthy)
            }

            HorizontalDivider(color = HudColors.Border)

            HoldToAbandonButton(onConfirmed = onAbandonConfirmed)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IdleClassRaidLauncherCard(
    state: UniPilotUiState,
    onStartRaid: (courseId: String, courseName: String, durationMinutes: Int) -> Unit
) {
    val courses = state.coursesWithSessions.map { it.course }
    val defaultCourseId = state.currentOrNextClass?.courseId ?: courses.firstOrNull()?.id.orEmpty()
    var selectedCourseId by remember(defaultCourseId) { mutableStateOf(defaultCourseId) }
    var selectedDurationMin by remember { mutableIntStateOf(90) }
    val durations = listOf(15, 45, 90, 180)

    val selectedCourse = courses.firstOrNull { it.id == selectedCourseId } ?: courses.firstOrNull()

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = HudColors.Surface),
        border = BorderStroke(1.dp, HudColors.CyanPrimary.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "MODO CLASE • FOCUS RAID (3 ESCUDOS)",
                style = MaterialTheme.typography.labelLarge,
                color = HudColors.CyanPrimary
            )

            state.currentOrNextClass?.let { nextBlock ->
                val blockCourseName = courses.firstOrNull { it.id == nextBlock.courseId }?.name
                    ?: nextBlock.courseId
                val dayLabel = ScheduleNextAlarmUseCase.dayOfWeekShortLabel(nextBlock.dayOfWeek)
                Text(
                    text = if (nextBlock.isInProgress) {
                        "EN CURSO AHORA: $blockCourseName ($dayLabel ${nextBlock.startTime}–${nextBlock.endTime})"
                    } else {
                        "Próximo bloque: $blockCourseName ($dayLabel ${nextBlock.startTime}–${nextBlock.endTime})"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (nextBlock.isInProgress) HudColors.GreenHealthy else HudColors.TextSecondary
                )
            }

            if (courses.isEmpty()) {
                Text(
                    text = "No hay cursos cargados todavía. Importa demo_schedule.json desde Resumen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudColors.AmberWarning
                )
            } else {
                Text(
                    text = "Selecciona asignatura:",
                    style = MaterialTheme.typography.labelSmall,
                    color = HudColors.TextSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    courses.forEach { course ->
                        FilterChip(
                            selected = course.id == selectedCourse?.id,
                            onClick = { selectedCourseId = course.id },
                            label = { Text(course.name) }
                        )
                    }
                }

                Text(
                    text = "Duración del Raid:",
                    style = MaterialTheme.typography.labelSmall,
                    color = HudColors.TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    durations.forEach { minutes ->
                        FilterChip(
                            selected = selectedDurationMin == minutes,
                            onClick = { selectedDurationMin = minutes },
                            label = { Text("${minutes}m") }
                        )
                    }
                }

                Button(
                    onClick = {
                        selectedCourse?.let { c ->
                            onStartRaid(c.id, c.name, selectedDurationMin)
                        }
                    },
                    enabled = selectedCourse != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = HudColors.CyanPrimary)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black)
                    Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                    Text(
                        text = "INICIAR FOCUS RAID (+100 XP)",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun MorningAlarmSummaryCard(
    state: UniPilotUiState,
    onTestAlarm5s: () -> Unit,
    onOpenHudPreview: () -> Unit
) {
    val alarm = state.nextMorningAlarm
    val formatter = remember { DateTimeFormatter.ofPattern("EEE dd/MM • HH:mm") }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = HudColors.Surface),
        border = BorderStroke(1.dp, HudColors.Border),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.WbSunny, contentDescription = null, tint = HudColors.AmberWarning)
                Text(
                    text = "ALARMA MATUTINA ANTI-FLOJERA",
                    style = MaterialTheme.typography.labelLarge,
                    color = HudColors.AmberWarning
                )
            }
            Text(
                text = if (alarm != null) {
                    val courseName = state.coursesWithSessions
                        .firstOrNull { it.course.id == alarm.courseId }?.course?.name ?: alarm.courseId
                    "Próxima alarma: ${alarm.triggerDateTime.format(formatter)} (${state.preferences.wakeUpLeadMinutes} min antes de $courseName)"
                } else {
                    "Alarma matutina pausada o sin clases programadas."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = HudColors.TextSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = onOpenHudPreview,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Abrir HUD Mañana")
                }
                OutlinedButton(
                    onClick = onTestAlarm5s,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Alarm, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                    Text("Probar en 5s")
                }
            }
        }
    }
}

@Composable
private fun PostClassInboxCard(
    state: UniPilotUiState,
    onMarkViewed: () -> Unit
) {
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val notifications = state.recentBlockedNotifications

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = HudColors.Surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (state.postClassInboxReleased) HudColors.CyanPrimary else HudColors.Border
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Inbox, contentDescription = null, tint = HudColors.CyanPrimary)
                    Text(
                        text = "BUZÓN POST-CLASE (${notifications.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = HudColors.CyanPrimary
                    )
                }
                if (state.postClassInboxReleased) {
                    OutlinedButton(onClick = onMarkViewed) {
                        Text("Leído", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (notifications.isEmpty()) {
                Text(
                    text = "Las notificaciones silenciadas de Discord, YouTube, Instagram, TikTok y Twitch durante tus Raids aparecerán aquí al concluir la clase.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudColors.TextSecondary
                )
            } else {
                notifications.take(10).forEach { item ->
                    val timeLabel = Instant.ofEpochMilli(item.receivedAt)
                        .atZone(ZoneId.systemDefault())
                        .format(timeFormatter)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(HudColors.SurfaceVariant)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = item.appName,
                                style = MaterialTheme.typography.labelLarge,
                                color = HudColors.CyanPrimary
                            )
                            Text(
                                text = timeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = HudColors.TextMuted
                            )
                        }
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = HudColors.TextPrimary
                        )
                        Text(
                            text = item.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = HudColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}
