package com.unipilot.app.ui.permissions

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.unipilot.app.ui.theme.HudColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionsGuideScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var audit by remember { mutableStateOf(PermissionStatusChecker.inspect(context)) }
    var showXiaomiGuide by remember { mutableStateOf(true) }
    var showSamsungGuide by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        audit = PermissionStatusChecker.inspect(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                audit = PermissionStatusChecker.inspect(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = HudColors.Background,
        topBar = {
            TopAppBar(
                title = { Text("Guía de Permisos y OEM") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = HudColors.Surface,
                    titleContentColor = HudColors.TextPrimary,
                    navigationIconContentColor = HudColors.CyanPrimary
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "UniPilot funciona 100% offline y SIN Kiosk Mode. Estos permisos permiten alarmas confiables, filtrado de distracciones en clase y el escudo visual Shield Break.",
                style = MaterialTheme.typography.bodyMedium,
                color = HudColors.TextSecondary
            )

            PermissionItemCard(
                icon = Icons.Default.Schedule,
                title = "Alarmas Exactas (SCHEDULE_EXACT_ALARM)",
                description = "Dispara la Alarma Matutina Anti-Flojera exactamente 75 min antes de tu primera clase.",
                granted = audit.exactAlarmsGranted,
                actionLabel = "Configurar Alarmas",
                onAction = { PermissionStatusChecker.openExactAlarmSettings(context) }
            )

            PermissionItemCard(
                icon = Icons.Default.NotificationsOff,
                title = "Acceso a Notificaciones (NotificationListener)",
                description = "Silencia Discord, YouTube, Instagram, TikTok y Twitch durante clases y las guarda en tu Buzón Post-Clase.",
                granted = audit.notificationListenerGranted,
                actionLabel = "Habilitar Escucha",
                onAction = { PermissionStatusChecker.openNotificationListenerSettings(context) }
            )

            PermissionItemCard(
                icon = Icons.Default.Layers,
                title = "Superposición en Pantalla (SYSTEM_ALERT_WINDOW)",
                description = "Muestra la pantalla Shield Break si agotas los 3 escudos (mantiene libre acceso a llamadas y cámara).",
                granted = audit.overlayGranted,
                actionLabel = "Permitir Overlay",
                onAction = { PermissionStatusChecker.openOverlayPermissionSettings(context) }
            )

            PermissionItemCard(
                icon = Icons.Default.NotificationsActive,
                title = "Notificaciones del Sistema (POST_NOTIFICATIONS)",
                description = "Muestra el temporizador persistente del Modo Clase y las alertas 48h/24h de tus entregas.",
                granted = audit.postNotificationsGranted,
                actionLabel = "Conceder Permiso",
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        PermissionStatusChecker.openAppDetailsSettings(context)
                    }
                }
            )

            PermissionItemCard(
                icon = Icons.Default.BatteryChargingFull,
                title = "Sin Restricciones de Batería",
                description = "Evita que Android cierre FocusSessionService o retrase la alarma matutina en reposo.",
                granted = audit.batteryOptimizationIgnored,
                actionLabel = "Desactivar Ahorro",
                onAction = { PermissionStatusChecker.openBatteryOptimizationSettings(context) }
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "GUÍAS ESPECÍFICAS POR FABRICANTE (OEM)",
                style = MaterialTheme.typography.labelLarge,
                color = HudColors.CyanPrimary
            )

            OemGuideCard(
                title = "Xiaomi / Redmi / POCO (MIUI & HyperOS)",
                expanded = showXiaomiGuide,
                onToggle = { showXiaomiGuide = !showXiaomiGuide },
                steps = listOf(
                    "1. Abre Ajustes → Apps → Administrar apps → UniPilot.",
                    "2. Activa 'Inicio automático en segundo plano' (Autostart).",
                    "3. Entra a 'Ahorro de batería' y selecciona 'Sin restricciones'.",
                    "4. En 'Otros permisos', habilita 'Mostrar en pantalla de bloqueo' y 'Mostrar ventanas emergentes en segundo plano'.",
                    "5. En la vista de apps recientes, mantén presionado UniPilot y toca el ícono del candado."
                ),
                onOpenAppInfo = { PermissionStatusChecker.openAppDetailsSettings(context) }
            )

            OemGuideCard(
                title = "Samsung Galaxy (One UI)",
                expanded = showSamsungGuide,
                onToggle = { showSamsungGuide = !showSamsungGuide },
                steps = listOf(
                    "1. Abre Ajustes → Aplicaciones → UniPilot → Batería → selecciona 'No restringido'.",
                    "2. Ve a Ajustes → Cuidado del dispositivo → Batería → Límites de uso en segundo plano.",
                    "3. Entra a 'Aplicaciones nunca suspendidas' y agrega UniPilot.",
                    "4. Confirma que 'Alarmas y recordatorios' esté permitido en la ficha de la app."
                ),
                onOpenAppInfo = { PermissionStatusChecker.openAppDetailsSettings(context) }
            )

            Button(
                onClick = onBack,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(if (audit.allCriticalGranted) "Todo listo — Continuar" else "Continuar al Panel HUD")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PermissionItemCard(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    val borderColor = if (granted) HudColors.GreenHealthy else HudColors.AmberWarning
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = HudColors.Surface),
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.6f)),
        shape = RoundedCornerShape(14.dp)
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
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(icon, contentDescription = null, tint = borderColor)
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = HudColors.TextPrimary
                    )
                }
                Icon(
                    imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = borderColor
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = HudColors.TextSecondary
            )
            if (!granted) {
                FilledTonalButton(onClick = onAction, modifier = Modifier.fillMaxWidth()) {
                    Text(actionLabel)
                }
            } else {
                Text(
                    text = "PERMITIDO",
                    style = MaterialTheme.typography.labelSmall,
                    color = HudColors.GreenHealthy
                )
            }
        }
    }
}

@Composable
private fun OemGuideCard(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    steps: List<String>,
    onOpenAppInfo: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = HudColors.SurfaceVariant),
        border = BorderStroke(1.dp, HudColors.Border),
        shape = RoundedCornerShape(14.dp)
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
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = HudColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(onClick = onToggle) {
                    Text(if (expanded) "Ocultar" else "Ver pasos")
                }
            }
            if (expanded) {
                steps.forEach { step ->
                    Text(
                        text = step,
                        style = MaterialTheme.typography.bodyMedium,
                        color = HudColors.TextSecondary
                    )
                }
                FilledTonalButton(
                    onClick = onOpenAppInfo,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Abrir ficha de UniPilot en Ajustes")
                }
            }
        }
    }
}
