package com.unipilot.app.ui.morning

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.unipilot.app.domain.model.MorningRoutineStep
import com.unipilot.app.ui.theme.HudColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun MorningRoutineHudScreen(
    courseName: String,
    classStartTime: String,
    isAlarmRinging: Boolean,
    hasConfiguredPin: Boolean,
    onVerifyPin: suspend (String) -> Boolean,
    onRoutineCompleted: () -> Unit,
    onClosePreview: (() -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    var currentStep by remember { mutableStateOf(MorningRoutineStep.DESPIERTA) }
    var remainingSeconds by remember(currentStep) {
        mutableIntStateOf(currentStep.durationMinutes * 60)
    }
    var enteredPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var verifiedSuccess by remember { mutableStateOf(false) }

    LaunchedEffect(currentStep, verifiedSuccess) {
        while (!verifiedSuccess && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds -= 1
            if (remainingSeconds == 0) {
                val nextStep = currentStep.next()
                if (nextStep != null) {
                    currentStep = nextStep
                }
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = HudColors.Background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Status Banner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isAlarmRinging) HudColors.RedContainer else HudColors.CyanMuted)
                    .border(
                        width = 1.dp,
                        color = if (isAlarmRinging) HudColors.RedCritical else HudColors.CyanPrimary,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isAlarmRinging) {
                            Icons.Default.NotificationsActive
                        } else {
                            Icons.Default.AlarmOn
                        },
                        contentDescription = null,
                        tint = if (isAlarmRinging) HudColors.RedCritical else HudColors.CyanPrimary
                    )
                    Text(
                        text = if (isAlarmRinging) "ALARMA ACTIVA • REQUIERE PIN" else "RUTINA MATUTINA HUD",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isAlarmRinging) HudColors.RedCritical else HudColors.CyanPrimary
                    )
                }
                if (onClosePreview != null && !isAlarmRinging) {
                    OutlinedButton(onClick = onClosePreview) {
                        Text("Salir")
                    }
                }
            }

            Text(
                text = "PRIMERA CLASE: $courseName ($classStartTime)",
                style = MaterialTheme.typography.labelLarge,
                color = HudColors.TextSecondary,
                textAlign = TextAlign.Center
            )

            // Cascade Stepper: DESPIERTA -> BÁÑATE -> ALÍSTATE -> VE A LA SALA
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MorningRoutineStep.entries.forEach { step ->
                    val isCurrent = step == currentStep
                    val isDone = step.order < currentStep.order || verifiedSuccess
                    val pillBg = when {
                        isDone -> HudColors.GreenContainer
                        isCurrent -> HudColors.CyanMuted
                        else -> HudColors.Surface
                    }
                    val pillBorder = when {
                        isDone -> HudColors.GreenHealthy
                        isCurrent -> HudColors.CyanPrimary
                        else -> HudColors.Border
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(pillBg)
                            .border(1.dp, pillBorder, RoundedCornerShape(10.dp))
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = step.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isCurrent || isDone) HudColors.TextPrimary else HudColors.TextMuted,
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                    }
                }
            }

            // Current Step Countdown Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = HudColors.Surface),
                border = BorderStroke(1.dp, HudColors.CyanPrimary.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "FASE ${currentStep.order + 1}/4",
                        style = MaterialTheme.typography.labelLarge,
                        color = HudColors.CyanPrimary
                    )
                    Text(
                        text = currentStep.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = HudColors.TextPrimary
                    )
                    Text(
                        text = currentStep.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = HudColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = formatMinutesSeconds(remainingSeconds),
                        style = MaterialTheme.typography.displayLarge,
                        color = HudColors.CyanPrimary
                    )
                    val totalStepSeconds = (currentStep.durationMinutes * 60).coerceAtLeast(1)
                    LinearProgressIndicator(
                        progress = { remainingSeconds.toFloat() / totalStepSeconds.toFloat() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = HudColors.CyanPrimary,
                        trackColor = HudColors.SurfaceVariant
                    )
                    val nextStep = currentStep.next()
                    if (nextStep != null && !verifiedSuccess) {
                        FilledTonalButton(
                            onClick = { currentStep = nextStep },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Completar fase → ${nextStep.title}")
                        }
                    }
                }
            }

            if (verifiedSuccess) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = HudColors.GreenContainer),
                    border = BorderStroke(1.dp, HudColors.GreenHealthy)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = HudColors.GreenHealthy,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "PIN VERIFICADO • +50 XP",
                            style = MaterialTheme.typography.headlineSmall,
                            color = HudColors.GreenHealthy
                        )
                        Text(
                            text = "Alarma desactivada y racha diaria actualizada.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = HudColors.TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onRoutineCompleted,
                            colors = ButtonDefaults.buttonColors(containerColor = HudColors.GreenHealthy)
                        ) {
                            Text("Continuar a UniPilot", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                // Supervisor PIN Verification Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = HudColors.Surface),
                    border = BorderStroke(1.dp, HudColors.Border),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = HudColors.AmberWarning
                            )
                            Text(
                                text = "PIN DE SUPERVISOR (EN LA SALA)",
                                style = MaterialTheme.typography.labelLarge,
                                color = HudColors.AmberWarning
                            )
                        }

                        if (!hasConfiguredPin) {
                            Text(
                                text = "Aún no hay PIN configurado en Onboarding. Configúralo para activar la verificación física.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = HudColors.RedCritical,
                                textAlign = TextAlign.Center
                            )
                            Button(onClick = onRoutineCompleted) {
                                Text("Cerrar y configurar PIN")
                            }
                        } else {
                            // 4 PIN Dots
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                repeat(4) { index ->
                                    val filled = index < enteredPin.length
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (filled) HudColors.CyanPrimary else HudColors.SurfaceVariant
                                            )
                                            .border(
                                                width = 1.5.dp,
                                                color = if (filled) HudColors.CyanPrimary else HudColors.Border,
                                                shape = CircleShape
                                            )
                                    )
                                }
                            }

                            if (pinError != null) {
                                Text(
                                    text = pinError.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = HudColors.RedCritical
                                )
                            }

                            NumericPinPad(
                                onDigit = { digit ->
                                    if (enteredPin.length < 4) {
                                        pinError = null
                                        val nextPin = enteredPin + digit
                                        enteredPin = nextPin
                                        if (nextPin.length == 4) {
                                            scope.launch {
                                                val ok = onVerifyPin(nextPin)
                                                if (ok) {
                                                    verifiedSuccess = true
                                                } else {
                                                    pinError = "PIN incorrecto. Solicita el PIN al supervisor."
                                                    enteredPin = ""
                                                }
                                            }
                                        }
                                    }
                                },
                                onBackspace = {
                                    if (enteredPin.isNotEmpty()) {
                                        enteredPin = enteredPin.dropLast(1)
                                        pinError = null
                                    }
                                },
                                onClear = {
                                    enteredPin = ""
                                    pinError = null
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
fun NumericPinPad(
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9")
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        rows.forEach { rowDigits ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowDigits.forEach { digit ->
                    FilledTonalButton(
                        onClick = { onDigit(digit) },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = digit,
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onClear,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("BORRAR", style = MaterialTheme.typography.labelSmall)
            }
            FilledTonalButton(
                onClick = { onDigit("0") },
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("0", style = MaterialTheme.typography.headlineSmall)
            }
            OutlinedButton(
                onClick = onBackspace,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                    contentDescription = "Retroceso"
                )
            }
        }
    }
}

private fun formatMinutesSeconds(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%02d:%02d".format(mins, secs)
}
