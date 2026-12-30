package com.unipilot.app.ui.summary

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.unipilot.app.data.preferences.PinHasher
import com.unipilot.app.data.preferences.UserPreferencesSnapshot
import com.unipilot.app.domain.model.AssessmentStatus
import com.unipilot.app.domain.model.AttendanceStatus
import com.unipilot.app.domain.rules.AttendanceHpEvaluator
import com.unipilot.app.domain.rules.XpAndRankCalculator
import com.unipilot.app.ui.UniPilotUiState
import com.unipilot.app.ui.theme.HudColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeeklySummaryTab(
    state: UniPilotUiState,
    onToggleMorningAlarm: (Boolean) -> Unit,
    onUpdateLeadMinutes: (Int) -> Unit,
    onToggleBlacklistedPackage: (String) -> Unit,
    onReimportDemoSchedule: () -> Unit,
    onOpenPermissions: () -> Unit,
    onChangeSupervisorPin: suspend (currentPin: String, newPin: String) -> Boolean
) {
    val profile = state.profile
    val progress = XpAndRankCalculator.progressToNextRank(profile.totalXp)
    val xpRemaining = XpAndRankCalculator.xpRemainingForNextRank(profile.totalXp)
    val nextRank = profile.currentRank.nextRank()

    val presentCount = state.attendanceLogs.count { it.status == AttendanceStatus.PRESENT }
    val attendancePct = AttendanceHpEvaluator.evaluateOverallAttendancePercent(
        presentCount = presentCount,
        totalCount = state.attendanceLogs.size
    ).roundToInt()
    val completedMissions = state.sortedMissions.count { it.status == AssessmentStatus.SUBMITTED }
    val intactRaids = state.focusSessions.count { it.remainingShields >= 1 }

    var showChangePinDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "RESUMEN SEMANAL Y VISTA FAMILIA",
            style = MaterialTheme.typography.labelLarge,
            color = HudColors.CyanPrimary
        )

        // Rank Emblem & XP Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = HudColors.Surface),
            border = BorderStroke(1.5.dp, HudColors.CyanPrimary),
            shape = RoundedCornerShape(18.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(HudColors.CyanMuted)
                        .border(2.dp, HudColors.CyanPrimary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = profile.currentRank.name,
                        style = MaterialTheme.typography.displaySmall,
                        color = HudColors.CyanPrimary
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Rango ${profile.currentRank.name} — ${profile.currentRank.title}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = HudColors.TextPrimary
                    )
                    Text(
                        text = "${profile.totalXp} XP acumulados",
                        style = MaterialTheme.typography.titleMedium,
                        color = HudColors.CyanPrimary
                    )
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = HudColors.CyanPrimary,
                        trackColor = HudColors.SurfaceVariant
                    )
                    Text(
                        text = if (nextRank != null) {
                            "Faltan $xpRemaining XP para Rango ${nextRank.name}"
                        } else {
                            "Rango máximo S alcanzado"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = HudColors.TextSecondary
                    )
                }
            }
        }

        // KPI Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiStatCard(
                label = "RACHA DIARIA",
                value = "${profile.dailyStreak} días",
                accent = HudColors.AmberWarning,
                modifier = Modifier.weight(1f)
            )
            KpiStatCard(
                label = "ASISTENCIA",
                value = "$attendancePct%",
                accent = HudColors.GreenHealthy,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiStatCard(
                label = "ENTREGABLES",
                value = "$completedMissions / ${state.sortedMissions.size}",
                accent = HudColors.VioletBoss,
                modifier = Modifier.weight(1f)
            )
            KpiStatCard(
                label = "RAIDS LIMPIOS",
                value = "$intactRaids / ${state.focusSessions.size}",
                accent = HudColors.CyanPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        // Morning Alarm & Lead Time Settings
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
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Alarma Matutina Automática",
                            style = MaterialTheme.typography.titleMedium,
                            color = HudColors.TextPrimary
                        )
                        Text(
                            text = "Anticipación actual: ${state.preferences.wakeUpLeadMinutes} min antes de clase",
                            style = MaterialTheme.typography.bodyMedium,
                            color = HudColors.TextSecondary
                        )
                    }
                    Switch(
                        checked = state.preferences.morningAlarmEnabled,
                        onCheckedChange = onToggleMorningAlarm
                    )
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(45, 60, 75, 90, 120).forEach { minutes ->
                        FilterChip(
                            selected = state.preferences.wakeUpLeadMinutes == minutes,
                            onClick = { onUpdateLeadMinutes(minutes) },
                            label = { Text("${minutes} min") }
                        )
                    }
                }
            }
        }

        // Distraction Blacklist Quick Controls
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
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "APPS FILTRADAS EN MODO CLASE",
                    style = MaterialTheme.typography.labelLarge,
                    color = HudColors.CyanPrimary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    UserPreferencesSnapshot.DEFAULT_DISTRACTION_CATALOG.forEach { app ->
                        val active = app.packageName in state.preferences.blacklistedPackages
                        FilterChip(
                            selected = active,
                            onClick = { onToggleBlacklistedPackage(app.packageName) },
                            label = { Text(app.displayName) }
                        )
                    }
                }
            }
        }

        // System Tools
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onOpenPermissions,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Guía de Permisos y Batería (Xiaomi / Samsung)")
            }
            OutlinedButton(
                onClick = { showChangePinDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Cambiar PIN de Supervisor (SHA-256)")
            }
            OutlinedButton(
                onClick = onReimportDemoSchedule,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Reimportar Horario Base (demo_schedule.json)")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    if (showChangePinDialog) {
        ChangeSupervisorPinDialog(
            onDismiss = { showChangePinDialog = false },
            onSubmit = onChangeSupervisorPin
        )
    }
}

@Composable
private fun KpiStatCard(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = HudColors.Surface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = HudColors.TextSecondary
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = accent
            )
        }
    }
}

@Composable
private fun ChangeSupervisorPinDialog(
    onDismiss: () -> Unit,
    onSubmit: suspend (currentPin: String, newPin: String) -> Boolean
) {
    val scope = rememberCoroutineScope()
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HudColors.Surface,
        title = { Text("Cambiar PIN de Supervisor", color = HudColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) currentPin = it },
                    label = { Text("PIN actual (4 dígitos)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newPin = it },
                    label = { Text("Nuevo PIN (4 dígitos)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error.orEmpty(), color = HudColors.RedCritical)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!PinHasher.isValidPinFormat(currentPin) || !PinHasher.isValidPinFormat(newPin)) {
                        error = "Ambos PIN deben tener exactamente 4 dígitos."
                        return@Button
                    }
                    scope.launch {
                        val updated = onSubmit(currentPin, newPin)
                        if (updated) {
                            onDismiss()
                        } else {
                            error = "El PIN actual es incorrecto."
                        }
                    }
                }
            ) {
                Text("Actualizar PIN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
