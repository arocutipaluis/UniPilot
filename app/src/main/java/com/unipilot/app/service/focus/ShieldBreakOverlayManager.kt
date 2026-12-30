package com.unipilot.app.service.focus

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.unipilot.app.domain.rules.FocusShieldStateMachine

/**
 * Non-kiosk Shield Break overlay powered exclusively by SYSTEM_ALERT_WINDOW.
 * Unconditionally preserves emergency phone calls, 3-minute Photo Mode camera access,
 * and the 10-second continuous hold-to-abandon escape hatch.
 */
class ShieldBreakOverlayManager(
    private val context: Context,
    private val onEmergencyCall: () -> Unit,
    private val onPhotoModeRequested: () -> Unit,
    private val onAbandonConfirmed: (Long) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var overlayRoot: View? = null
    private var courseTextView: TextView? = null
    private var timerTextView: TextView? = null
    private var abandonProgressBar: ProgressBar? = null
    private var abandonStatusText: TextView? = null

    private var holdStartMs: Long = 0L
    private var holdRunnable: Runnable? = null

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    fun isShowing(): Boolean = overlayRoot != null

    fun show(courseName: String, remainingMillis: Long): Boolean {
        if (!canDrawOverlays()) return false
        mainHandler.post {
            if (overlayRoot != null) {
                updateCountdown(courseName, remainingMillis)
                return@post
            }
            val view = buildOverlayView(courseName, remainingMillis)
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
            }
            runCatching {
                windowManager.addView(view, params)
                overlayRoot = view
            }
        }
        return true
    }

    fun updateCountdown(courseName: String, remainingMillis: Long) {
        mainHandler.post {
            courseTextView?.text = courseName
            timerTextView?.text = formatCountdown(remainingMillis)
        }
    }

    fun dismiss() {
        mainHandler.post {
            cancelHoldTracking()
            overlayRoot?.let { view ->
                runCatching { windowManager.removeView(view) }
            }
            overlayRoot = null
            courseTextView = null
            timerTextView = null
            abandonProgressBar = null
            abandonStatusText = null
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildOverlayView(courseName: String, remainingMillis: Long): View {
        val density = context.resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#F50B0F17"))
            setPadding(dp(24), dp(40), dp(24), dp(32))
        }

        val badge = TextView(context).apply {
            text = "SHIELD BREAK • 0 ESCUDOS"
            setTextColor(Color.parseColor("#EF4444"))
            textSize = 14f
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(8), dp(16), dp(8))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#421419"))
                setStroke(dp(1), Color.parseColor("#EF4444"))
                cornerRadius = dp(10).toFloat()
            }
        }

        val courseTv = TextView(context).apply {
            text = courseName
            setTextColor(Color.parseColor("#F1F5F9"))
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, dp(20), 0, dp(6))
        }
        courseTextView = courseTv

        val subtitle = TextView(context).apply {
            text = "Bloqueo temporal hasta finalizar la clase (00:00). Mantén el enfoque."
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(16))
        }

        val timerTv = TextView(context).apply {
            text = formatCountdown(remainingMillis)
            setTextColor(Color.parseColor("#EF4444"))
            textSize = 48f
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(28))
        }
        timerTextView = timerTv

        val emergencyBtn = Button(context).apply {
            text = "LLAMADA DE EMERGENCIA / TELÉFONO"
            setTextColor(Color.BLACK)
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#22C55E"))
                cornerRadius = dp(12).toFloat()
            }
            setOnClickListener { onEmergencyCall() }
        }

        val photoBtn = Button(context).apply {
            text = "MODO FOTO (CÁMARA 3 MIN)"
            setTextColor(Color.BLACK)
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#00E5FF"))
                cornerRadius = dp(12).toFloat()
            }
            setOnClickListener { onPhotoModeRequested() }
        }

        val progressBar = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = FocusShieldStateMachine.ABANDON_HOLD_DURATION_MS.toInt()
            progress = 0
        }
        abandonProgressBar = progressBar

        val statusTv = TextView(context).apply {
            text = "Mantén presionado 10s continuos para abandonar (-150 XP y racha a 0)"
            setTextColor(Color.parseColor("#FCA5A5"))
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(8))
        }
        abandonStatusText = statusTv

        val abandonBtn = Button(context).apply {
            text = "ABANDONAR RAID (MANTENER 10s)"
            setTextColor(Color.parseColor("#FCA5A5"))
            textSize = 13f
            typeface = Typeface.MONOSPACE
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#421419"))
                setStroke(dp(1), Color.parseColor("#EF4444"))
                cornerRadius = dp(12).toFloat()
            }
            setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startHoldTracking()
                        true
                    }

                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        cancelHoldTracking()
                        true
                    }

                    else -> false
                }
            }
        }

        val fullWidthMargin = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(10)
        }

        root.addView(badge)
        root.addView(courseTv)
        root.addView(subtitle)
        root.addView(timerTv)
        root.addView(emergencyBtn, fullWidthMargin)
        root.addView(photoBtn, fullWidthMargin)
        root.addView(progressBar, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(10)
        ).apply { topMargin = dp(24) })
        root.addView(statusTv)
        root.addView(abandonBtn, fullWidthMargin)

        return root
    }

    private fun startHoldTracking() {
        cancelHoldTracking()
        holdStartMs = System.currentTimeMillis()
        val runnable = object : Runnable {
            override fun run() {
                val elapsed = System.currentTimeMillis() - holdStartMs
                val target = FocusShieldStateMachine.ABANDON_HOLD_DURATION_MS
                abandonProgressBar?.progress = elapsed.coerceAtMost(target).toInt()
                val remainingSec = ((target - elapsed).coerceAtLeast(0L) + 999L) / 1000L
                abandonStatusText?.text = if (elapsed >= target) {
                    "Abandonando Raid..."
                } else {
                    "Sigue manteniendo: ${remainingSec}s restantes..."
                }
                if (elapsed >= target) {
                    cancelHoldTracking()
                    onAbandonConfirmed(elapsed)
                } else {
                    mainHandler.postDelayed(this, 80L)
                }
            }
        }
        holdRunnable = runnable
        mainHandler.post(runnable)
    }

    private fun cancelHoldTracking() {
        holdRunnable?.let { mainHandler.removeCallbacks(it) }
        holdRunnable = null
        holdStartMs = 0L
        abandonProgressBar?.progress = 0
        abandonStatusText?.text =
            "Mantén presionado 10s continuos para abandonar (-150 XP y racha a 0)"
    }

    companion object {
        fun formatCountdown(millis: Long): String {
            val totalSeconds = (millis.coerceAtLeast(0L) / 1000L)
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return if (hours > 0L) {
                "%02d:%02d:%02d".format(hours, minutes, seconds)
            } else {
                "%02d:%02d".format(minutes, seconds)
            }
        }
    }
}
