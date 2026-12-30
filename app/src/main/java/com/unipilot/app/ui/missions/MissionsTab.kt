package com.unipilot.app.ui.missions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.unipilot.app.data.local.entity.CourseEntity
import com.unipilot.app.domain.model.AssessmentStatus
import com.unipilot.app.domain.model.AssessmentType
import com.unipilot.app.domain.usecase.MissionItem
import com.unipilot.app.domain.usecase.MissionUrgency
import com.unipilot.app.domain.usecase.SortMissionsUseCase
import com.unipilot.app.ui.UniPilotUiState
import com.unipilot.app.ui.theme.HudColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun MissionsTab(
    state: UniPilotUiState,
    onCreateMission: (
        courseId: String,
        title: String,
        type: AssessmentType,
        weightPct: Int,
        dueDateEpoch: Long,
        evidenceNote: String
    ) -> Unit,
    onUpdateMissionStatus: (
        assessmentId: String,
        status: AssessmentStatus,
        evidenceNote: String,
        score: Double?
    ) -> Unit,
    onDeleteMission: (String) -> Unit
) {
    val sortUseCase = remember { SortMissionsUseCase() }
    val courses = state.coursesWithSessions.map { it.course }
    val courseMap = remember(courses) { courses.associateBy { it.id } }

    var showCreateDialog by remember { mutableStateOf(false) }
    var missionToSubmit by remember { mutableStateOf<MissionItem?>(null) }

    val pendingCount = state.sortedMissions.count { it.status != AssessmentStatus.SUBMITTED }
    val completedCount = state.sortedMissions.count { it.status == AssessmentStatus.SUBMITTED }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TABLERO DE MISIONES",
                        style = MaterialTheme.typography.labelLarge,
                        color = HudColors.CyanPrimary
                    )
                    Text(
                        text = "Activas: $pendingCount • Entregadas: $completedCount",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HudColors.TextSecondary
                    )
                }
                Button(
                    onClick = { showCreateDialog = true },
                    enabled = courses.isNotEmpty()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.padding(horizontal = 2.dp))
                    Text("Nueva")
                }
            }
        }

        if (state.sortedMissions.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = HudColors.Surface),
                    border = BorderStroke(1.dp, HudColors.Border)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Sin evaluaciones cargadas todavía",
                            style = MaterialTheme.typography.titleMedium,
                            color = HudColors.TextPrimary
                        )
                        Text(
                            text = "Agrega tus tareas (Side Quests, +80 XP) o exámenes parciales/finales (Boss Fights, +150 XP). UniPilot programa alertas automáticas 48h y 24h antes.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = HudColors.TextSecondary
                        )
                    }
                }
            }
        } else {
            items(state.sortedMissions, key = { it.id }) { mission ->
                MissionCard(
                    mission = mission,
                    courseName = courseMap[mission.courseId]?.name ?: mission.courseId,
                    urgency = sortUseCase.evaluateUrgency(mission, System.currentTimeMillis()),
                    onMarkInProgress = {
                        onUpdateMissionStatus(
                            mission.id,
                            AssessmentStatus.IN_PROGRESS,
                            mission.evidenceNote,
                            mission.score
                        )
                    },
                    onOpenSubmit = { missionToSubmit = mission },
                    onDelete = { onDeleteMission(mission.id) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showCreateDialog && courses.isNotEmpty()) {
        CreateMissionDialog(
            courses = courses,
            onDismiss = { showCreateDialog = false },
            onConfirm = { courseId, title, type, weight, dueEpoch, note ->
                onCreateMission(courseId, title, type, weight, dueEpoch, note)
                showCreateDialog = false
            }
        )
    }

    missionToSubmit?.let { mission ->
        SubmitMissionDialog(
            mission = mission,
            onDismiss = { missionToSubmit = null },
            onConfirm = { note, score ->
                onUpdateMissionStatus(mission.id, AssessmentStatus.SUBMITTED, note, score)
                missionToSubmit = null
            }
        )
    }
}

@Composable
private fun MissionCard(
    mission: MissionItem,
    courseName: String,
    urgency: MissionUrgency,
    onMarkInProgress: () -> Unit,
    onOpenSubmit: () -> Unit,
    onDelete: () -> Unit
) {
    val dateFormatter = remember { DateTimeFormatter.ofPattern("dd/MM/yyyy • HH:mm") }
    val dueText = Instant.ofEpochMilli(mission.dueDateEpoch)
        .atZone(ZoneId.systemDefault())
        .format(dateFormatter)

    val typeAccent = if (mission.type == AssessmentType.EXAM) {
        HudColors.VioletBoss
    } else {
        HudColors.CyanPrimary
    }
    val urgencyColor = when (urgency) {
        MissionUrgency.OVERDUE -> HudColors.RedCritical
        MissionUrgency.CRITICAL_24H -> HudColors.RedCritical
        MissionUrgency.WARNING_48H -> HudColors.AmberWarning
        MissionUrgency.UPCOMING -> HudColors.CyanPrimary
        MissionUrgency.COMPLETED -> HudColors.GreenHealthy
    }
    val urgencyLabel = when (urgency) {
        MissionUrgency.OVERDUE -> "VENCIDA"
        MissionUrgency.CRITICAL_24H -> "< 24 HORAS"
        MissionUrgency.WARNING_48H -> "< 48 HORAS"
        MissionUrgency.UPCOMING -> "PRÓXIMA"
        MissionUrgency.COMPLETED -> "ENTREGADA"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = HudColors.Surface),
        border = BorderStroke(1.dp, urgencyColor.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${mission.type.label} (+${mission.type.xpReward} XP)",
                        style = MaterialTheme.typography.labelSmall,
                        color = typeAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(typeAccent.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    Text(
                        text = urgencyLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = urgencyColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(urgencyColor.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Eliminar",
                        tint = HudColors.TextMuted
                    )
                }
            }

            Text(
                text = mission.title,
                style = MaterialTheme.typography.titleMedium,
                color = HudColors.TextPrimary
            )
            Text(
                text = "$courseName • Peso: ${mission.weightPct}% • Entrega: $dueText",
                style = MaterialTheme.typography.bodyMedium,
                color = HudColors.TextSecondary
            )

            if (mission.evidenceNote.isNotBlank()) {
                Text(
                    text = "Evidencia: ${mission.evidenceNote}",
                    style = MaterialTheme.typography.labelSmall,
                    color = HudColors.TextSecondary
                )
            }
            if (mission.score != null) {
                Text(
                    text = "Calificación registrada: ${mission.score}",
                    style = MaterialTheme.typography.labelLarge,
                    color = HudColors.GreenHealthy
                )
            }

            if (mission.status != AssessmentStatus.SUBMITTED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (mission.status == AssessmentStatus.PENDING) {
                        OutlinedButton(
                            onClick = onMarkInProgress,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("En progreso")
                        }
                    }
                    FilledTonalButton(
                        onClick = onOpenSubmit,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Marcar Entregada")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateMissionDialog(
    courses: List<CourseEntity>,
    onDismiss: () -> Unit,
    onConfirm: (
        courseId: String,
        title: String,
        type: AssessmentType,
        weightPct: Int,
        dueDateEpoch: Long,
        evidenceNote: String
    ) -> Unit
) {
    var selectedCourseId by remember { mutableStateOf(courses.first().id) }
    var title by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(AssessmentType.DELIVERABLE) }
    var weightText by remember { mutableStateOf("15") }
    var daysUntilDue by remember { mutableIntStateOf(3) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HudColors.Surface,
        title = { Text("Nueva Misión Académica", color = HudColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Curso:", style = MaterialTheme.typography.labelSmall, color = HudColors.TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    courses.forEach { course ->
                        FilterChip(
                            selected = selectedCourseId == course.id,
                            onClick = { selectedCourseId = course.id },
                            label = { Text(course.id.uppercase()) }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título (ej. Práctica Calificada 1)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == AssessmentType.DELIVERABLE,
                        onClick = { type = AssessmentType.DELIVERABLE },
                        label = { Text("Side Quest (+80 XP)") }
                    )
                    FilterChip(
                        selected = type == AssessmentType.EXAM,
                        onClick = { type = AssessmentType.EXAM },
                        label = { Text("Boss Fight (+150 XP)") }
                    )
                }

                OutlinedTextField(
                    value = weightText,
                    onValueChange = { if (it.all(Char::isDigit) && it.length <= 3) weightText = it },
                    label = { Text("Peso (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Vencimiento (alertas 48h y 24h):",
                    style = MaterialTheme.typography.labelSmall,
                    color = HudColors.TextSecondary
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 2, 3, 7, 14).forEach { days ->
                        FilterChip(
                            selected = daysUntilDue == days,
                            onClick = { daysUntilDue = days },
                            label = { Text("+${days}d") }
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Nota / enlace de evidencia (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val weight = weightText.toIntOrNull()?.coerceIn(0, 100) ?: 10
                    val dueEpoch = System.currentTimeMillis() + (daysUntilDue * 24L * 60L * 60L * 1000L)
                    onConfirm(selectedCourseId, title, type, weight, dueEpoch, note)
                },
                enabled = title.isNotBlank()
            ) {
                Text("Crear Misión")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun SubmitMissionDialog(
    mission: MissionItem,
    onDismiss: () -> Unit,
    onConfirm: (evidenceNote: String, score: Double?) -> Unit
) {
    var note by remember { mutableStateOf(mission.evidenceNote) }
    var scoreText by remember { mutableStateOf(mission.score?.toString().orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HudColors.Surface,
        title = { Text("Entregar ${mission.type.label}", color = HudColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Al marcar como entregada recibirás +${mission.type.xpReward} XP.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudColors.GreenHealthy
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Nota de evidencia") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = scoreText,
                    onValueChange = { scoreText = it },
                    label = { Text("Nota obtenida (opcional, ej. 18.5)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(note, scoreText.toDoubleOrNull()) }) {
                Text("Confirmar (+${mission.type.xpReward} XP)")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
