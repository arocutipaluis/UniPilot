package com.unipilot.app.ui.courses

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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.unipilot.app.data.local.entity.CourseWithSessions
import com.unipilot.app.domain.model.AttendanceStatus
import com.unipilot.app.domain.model.HpStatus
import com.unipilot.app.domain.rules.AttendanceHpEvaluator
import com.unipilot.app.domain.usecase.ScheduleNextAlarmUseCase
import com.unipilot.app.ui.UniPilotUiState
import com.unipilot.app.ui.theme.HudColors

@Composable
fun CoursesHpTab(
    state: UniPilotUiState,
    onRecordAttendance: (courseId: String, status: AttendanceStatus) -> Unit,
    onAdjustAbsences: (courseId: String, delta: Int) -> Unit
) {
    val totalCredits = state.coursesWithSessions.sumOf { it.course.credits }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "RADAR DE CURSOS • BARRAS DE HP",
                    style = MaterialTheme.typography.labelLarge,
                    color = HudColors.CyanPrimary
                )
                Text(
                    text = "Periodo ${state.preferences.currentTerm} • ${state.coursesWithSessions.size} asignaturas • $totalCredits créditos",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudColors.TextSecondary
                )
            }
        }

        items(state.coursesWithSessions, key = { it.course.id }) { item ->
            CourseHpCard(
                courseWithSessions = item,
                onRecordAttendance = onRecordAttendance,
                onAdjustAbsences = onAdjustAbsences
            )
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CourseHpCard(
    courseWithSessions: CourseWithSessions,
    onRecordAttendance: (courseId: String, status: AttendanceStatus) -> Unit,
    onAdjustAbsences: (courseId: String, delta: Int) -> Unit
) {
    val course = courseWithSessions.course
    val hp = AttendanceHpEvaluator.evaluateCourseHp(
        courseId = course.id,
        maxAbsencesAllowed = course.maxAbsencesAllowed,
        currentAbsences = course.currentAbsences
    )

    val hpColor = when (hp.status) {
        HpStatus.HEALTHY -> HudColors.GreenHealthy
        HpStatus.WARNING -> HudColors.AmberWarning
        HpStatus.CRITICAL -> HudColors.RedCritical
        HpStatus.UNLIMITED -> HudColors.CyanPrimary
    }
    val hpBadge = when (hp.status) {
        HpStatus.HEALTHY -> "HP ${hp.hpPercent}% • ÓPTIMO"
        HpStatus.WARNING -> "HP ${hp.hpPercent}% • PRECAUCIÓN"
        HpStatus.CRITICAL -> "HP ${hp.hpPercent}% • CRÍTICO"
        HpStatus.UNLIMITED -> "ASYNC 24/7 • SIN LÍMITE"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = HudColors.Surface),
        border = BorderStroke(1.dp, hpColor.copy(alpha = 0.55f)),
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
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = course.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = HudColors.TextPrimary
                    )
                    Text(
                        text = "${course.code} • ${course.credits} créditos • ${course.modality}",
                        style = MaterialTheme.typography.labelSmall,
                        color = HudColors.TextSecondary
                    )
                }
                Text(
                    text = hpBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = hpColor
                )
            }

            LinearProgressIndicator(
                progress = { hp.hpFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp)),
                color = hpColor,
                trackColor = HudColors.SurfaceVariant
            )

            Text(
                text = if (course.maxAbsencesAllowed > 0) {
                    "Faltas: ${course.currentAbsences} / ${course.maxAbsencesAllowed} • Restantes: ${hp.remainingAbsences} • Sesiones: ${course.totalSessions}"
                } else {
                    "Curso asíncrono 24/7 (${course.totalSessions} sesiones recomendadas)."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = HudColors.TextSecondary
            )

            if (courseWithSessions.sessions.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    courseWithSessions.sessions.forEach { slot ->
                        val day = ScheduleNextAlarmUseCase.dayOfWeekShortLabel(slot.dayOfWeek)
                        Text(
                            text = "$day ${slot.startTime}–${slot.endTime}",
                            style = MaterialTheme.typography.labelSmall,
                            color = HudColors.CyanPrimary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(HudColors.CyanMuted)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = { onRecordAttendance(course.id, AttendanceStatus.PRESENT) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("+ Presente", style = MaterialTheme.typography.labelSmall)
                }
                if (course.maxAbsencesAllowed > 0) {
                    OutlinedButton(
                        onClick = { onRecordAttendance(course.id, AttendanceStatus.ABSENT) },
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, HudColors.RedCritical.copy(alpha = 0.7f))
                    ) {
                        Text(
                            "+ Falta",
                            style = MaterialTheme.typography.labelSmall,
                            color = HudColors.RedCritical
                        )
                    }
                    if (course.currentAbsences > 0) {
                        OutlinedButton(
                            onClick = { onAdjustAbsences(course.id, -1) }
                        ) {
                            Text("-1", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}
