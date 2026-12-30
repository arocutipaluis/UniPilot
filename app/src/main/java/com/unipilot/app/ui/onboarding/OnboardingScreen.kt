package com.unipilot.app.ui.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.unipilot.app.data.preferences.PinHasher
import com.unipilot.app.data.preferences.UserPreferencesSnapshot
import com.unipilot.app.ui.theme.HudColors
import kotlin.math.roundToInt

@Composable
fun OnboardingScreen(
    onCompleteOnboarding: (
        supervisorPin: String,
        blacklistedPackages: Set<String>,
        wakeUpLeadMinutes: Int,
        openPermissionsNext: Boolean
    ) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    var selectedBlacklist by remember {
        mutableStateOf(UserPreferencesSnapshot.DEFAULT_BLACKLISTED_PACKAGES)
    }
    var customPkg by remember { mutableStateOf("") }
    var wakeUpLeadMinutes by remember {
        mutableIntStateOf(UserPreferencesSnapshot.DEFAULT_WAKE_UP_LEAD_MINUTES)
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = HudColors.CyanPrimary
                )
                Column {
                    Text(
                        text = "UNIPILOT • CONFIGURACIÓN INICIAL",
                        style = MaterialTheme.typography.labelLarge,
                        color = HudColors.CyanPrimary
                    )
                    Text(
                        text = "Paso ${step + 1} de 3 • 100% Offline • 0 AI Tokens",
                        style = MaterialTheme.typography.labelSmall,
                        color = HudColors.TextSecondary
                    )
                }
            }

            when (step) {
                0 -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = HudColors.Surface),
                        border = BorderStroke(1.dp, HudColors.Border),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = HudColors.AmberWarning)
                                Text(
                                    text = "PIN de Supervisor (4 dígitos)",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = HudColors.TextPrimary
                                )
                            }
                            Text(
                                text = "Un familiar o supervisor físico elegirá este PIN para apagar la Alarma Matutina Anti-Flojera cuando llegues a la sala. Se guarda únicamente como hash criptográfico SHA-256 con salt local.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = HudColors.TextSecondary
                            )

                            OutlinedTextField(
                                value = pin,
                                onValueChange = { input ->
                                    if (input.length <= 4 && input.all { it.isDigit() }) {
                                        pin = input
                                        pinError = null
                                    }
                                },
                                label = { Text("PIN de 4 dígitos") },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = confirmPin,
                                onValueChange = { input ->
                                    if (input.length <= 4 && input.all { it.isDigit() }) {
                                        confirmPin = input
                                        pinError = null
                                    }
                                },
                                label = { Text("Confirmar PIN") },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (pinError != null) {
                                Text(
                                    text = pinError.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = HudColors.RedCritical
                                )
                            }

                            Button(
                                onClick = {
                                    when {
                                        !PinHasher.isValidPinFormat(pin) ->
                                            pinError = "El PIN debe tener exactamente 4 dígitos numéricos."

                                        pin != confirmPin ->
                                            pinError = "Los PIN ingresados no coinciden."

                                        else -> step = 1
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                            ) {
                                Text("Siguiente: Filtro de Distracciones")
                            }
                        }
                    }
                }

                1 -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = HudColors.Surface),
                        border = BorderStroke(1.dp, HudColors.Border),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Lista Negra de Notificaciones",
                                style = MaterialTheme.typography.headlineSmall,
                                color = HudColors.TextPrimary
                            )
                            Text(
                                text = "Durante el Modo Clase, las notificaciones de estas apps se silenciarán y se guardarán en tu Buzón Post-Clase. Las llamadas telefónicas nunca se bloquean.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = HudColors.TextSecondary
                            )

                            UserPreferencesSnapshot.DEFAULT_DISTRACTION_CATALOG.forEach { app ->
                                val enabled = app.packageName in selectedBlacklist
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = app.displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = HudColors.TextPrimary
                                        )
                                        Text(
                                            text = app.packageName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = HudColors.TextMuted
                                        )
                                    }
                                    Switch(
                                        checked = enabled,
                                        onCheckedChange = { checked ->
                                            selectedBlacklist = if (checked) {
                                                selectedBlacklist + app.packageName
                                            } else {
                                                selectedBlacklist - app.packageName
                                            }
                                        }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = customPkg,
                                    onValueChange = { customPkg = it },
                                    label = { Text("Agregar paquete (opcional)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = {
                                        val clean = customPkg.trim()
                                        if (clean.contains(".")) {
                                            selectedBlacklist = selectedBlacklist + clean
                                            customPkg = ""
                                        }
                                    }
                                ) {
                                    Text("Agregar")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { step = 0 },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Atrás")
                                }
                                Button(
                                    onClick = { step = 2 },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Siguiente: Horario")
                                }
                            }
                        }
                    }
                }

                2 -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = HudColors.Surface),
                        border = BorderStroke(1.dp, HudColors.CyanPrimary.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Importar Horario Base (2027-Verano)",
                                style = MaterialTheme.typography.headlineSmall,
                                color = HudColors.TextPrimary
                            )
                            Text(
                                text = "Se importará assets/demo_schedule.json en la base local Room con tus 4 cursos (11 créditos):",
                                style = MaterialTheme.typography.bodyMedium,
                                color = HudColors.TextSecondary
                            )

                            val summaryCourses = listOf(
                                "• Matemática I (LIVE • Lun/Jue 08:30–11:30 • Máx 4 faltas)",
                                "• Principios de Algoritmos (LIVE • Vie 08:30–11:30 • Máx 2 faltas)",
                                "• Introducción a la Vida Universitaria (LIVE • Mié 11:45–14:45 • Máx 2 faltas)",
                                "• Comprensión y Redacción de Textos I (ASYNC 24/7 • Mar 08:30–11:30)"
                            )
                            summaryCourses.forEach { line ->
                                Text(
                                    text = line,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = HudColors.TextPrimary
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = "Anticipación de Alarma Matutina: $wakeUpLeadMinutes minutos antes",
                                style = MaterialTheme.typography.titleMedium,
                                color = HudColors.CyanPrimary
                            )
                            Slider(
                                value = wakeUpLeadMinutes.toFloat(),
                                onValueChange = { wakeUpLeadMinutes = (it / 5f).roundToInt() * 5 },
                                valueRange = 30f..120f
                            )

                            Button(
                                onClick = {
                                    onCompleteOnboarding(pin, selectedBlacklist, wakeUpLeadMinutes, true)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                            ) {
                                Text("Importar y Configurar Permisos")
                            }

                            OutlinedButton(
                                onClick = {
                                    onCompleteOnboarding(pin, selectedBlacklist, wakeUpLeadMinutes, false)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Importar e ir directo al HUD")
                            }

                            OutlinedButton(
                                onClick = { step = 1 },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Atrás")
                            }
                        }
                    }
                }
            }
        }
    }
}
