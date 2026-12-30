package com.unipilot.app.ui.focus

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.unipilot.app.domain.rules.FocusRaidPhase
import com.unipilot.app.domain.rules.FocusShieldStateMachine
import com.unipilot.app.service.focus.FocusSessionService
import com.unipilot.app.service.focus.FocusSessionStateHolder
import com.unipilot.app.service.focus.ShieldBreakOverlayManager
import com.unipilot.app.ui.theme.HudColors
import kotlinx.coroutines.delay

class ShieldBreakActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    val state = FocusSessionStateHolder.activeRaidState.value
                    if (state == null || state.phase != FocusRaidPhase.SHIELD_BREAK) {
                        finish()
                    }
                }
            }
        )

        setContent {
            val raidState by FocusSessionStateHolder.activeRaidState.collectAsState()

            LaunchedEffect(raidState?.phase) {
                val phase = raidState?.phase
                if (phase == null || phase != FocusRaidPhase.SHIELD_BREAK) {
                    finish()
                }
            }

            com.unipilot.app.ui.theme.UniPilotTheme {
                val current = raidState
                ShieldBreakScreen(
                    courseName = current?.courseName ?: "Clase en curso",
                    remainingMillis = current?.remainingRaidMillis() ?: 0L,
                    onEmergencyCall = {
                        runCatching {
                            startActivity(
                                Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    onPhotoMode = {
                        FocusSessionService.requestPhotoMode(this@ShieldBreakActivity, launchCamera = true)
                        finish()
                    },
                    onAbandonConfirmed = { heldMs ->
                        FocusSessionService.abandonRaid(this@ShieldBreakActivity, heldMs)
                        finish()
                    }
                )
            }
        }
    }

    companion object {
        fun createIntent(context: Context): Intent =
            Intent(context, ShieldBreakActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                )
            }
    }
}

@Composable
fun ShieldBreakScreen(
    courseName: String,
    remainingMillis: Long,
    onEmergencyCall: () -> Unit,
    onPhotoMode: () -> Unit,
    onAbandonConfirmed: (Long) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = HudColors.Background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = HudColors.RedContainer),
                border = BorderStroke(1.dp, HudColors.RedCritical),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = HudColors.RedCritical
                    )
                    Text(
                        text = "SHIELD BREAK • 0/3 ESCUDOS",
                        style = MaterialTheme.typography.labelLarge,
                        color = HudColors.RedCritical
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = courseName,
                style = MaterialTheme.typography.headlineMedium,
                color = HudColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Contención activa hasta el cierre de clase (00:00). Acceso libre a llamadas y cámara.",
                style = MaterialTheme.typography.bodyMedium,
                color = HudColors.TextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = ShieldBreakOverlayManager.formatCountdown(remainingMillis),
                style = MaterialTheme.typography.displayLarge,
                color = HudColors.RedCritical
            )

            Spacer(modifier = Modifier.height(28.dp))

            Button(
                onClick = onEmergencyCall,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HudColors.GreenHealthy),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Phone, contentDescription = null, tint = Color.Black)
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                Text(
                    text = "Llamada de Emergencia / Teléfono",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onPhotoMode,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HudColors.CyanPrimary),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.Black)
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                Text(
                    text = "Modo Foto (Cámara 3 min)",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            HoldToAbandonButton(
                onConfirmed = onAbandonConfirmed
            )
        }
    }
}

@Composable
fun HoldToAbandonButton(
    onConfirmed: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val targetMs = FocusShieldStateMachine.ABANDON_HOLD_DURATION_MS
    var isHolding by remember { mutableStateOf(false) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var triggered by remember { mutableStateOf(false) }

    LaunchedEffect(isHolding) {
        if (!isHolding) {
            elapsedMs = 0L
            triggered = false
            return@LaunchedEffect
        }
        val started = System.currentTimeMillis()
        while (isHolding && !triggered) {
            elapsedMs = (System.currentTimeMillis() - started).coerceAtMost(targetMs)
            if (elapsedMs >= targetMs) {
                triggered = true
                onConfirmed(elapsedMs)
                break
            }
            delay(50L)
        }
    }

    val progress = (elapsedMs.toFloat() / targetMs.toFloat()).coerceIn(0f, 1f)
    val remainingSec = ((targetMs - elapsedMs).coerceAtLeast(0L) + 999L) / 1000L

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = HudColors.RedCritical,
            trackColor = HudColors.SurfaceVariant
        )

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .pointerInput(Unit) {
                    while (true) {
                        awaitPointerEventScope {
                            awaitFirstDown(requireUnconsumed = false)
                            isHolding = true
                            waitForUpOrCancellation()
                            isHolding = false
                        }
                    }
                },
            colors = CardDefaults.cardColors(containerColor = HudColors.RedContainer),
            border = BorderStroke(1.dp, HudColors.RedCritical),
            shape = RoundedCornerShape(12.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = HudColors.RedCritical
                    )
                    Text(
                        text = if (isHolding) {
                            "MANTÉN PRESIONADO: ${remainingSec}s..."
                        } else {
                            "ABANDONAR RAID (MANTENER 10s)"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFFCA5A5)
                    )
                }
            }
        }

        Text(
            text = "Penalización: pérdida de racha diaria y -150 XP.",
            style = MaterialTheme.typography.labelSmall,
            color = HudColors.TextMuted,
            textAlign = TextAlign.Center
        )
    }
}
