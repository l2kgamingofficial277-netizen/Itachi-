package com.example.platform

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

/**
 * Real SYSTEM_ALERT_WINDOW floating AVIE companion bubble & expandable quick-action panel.
 * Respects explicit overlay permission, clear close button, and emergency stop control.
 */
class AvieOverlayService : Service() {
    private var windowManager: WindowManager? = null
    private var containerView: View? = null
    private var expandedPanel: LinearLayout? = null
    private var isExpanded = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundSafe()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        val sizeDp = intent?.getIntExtra(EXTRA_SIZE_DP, 56) ?: 56
        val opacity = intent?.getFloatExtra(EXTRA_OPACITY, 0.94f) ?: 0.94f
        val dockRight = intent?.getBooleanExtra(EXTRA_DOCK_RIGHT, true) ?: true

        if (Settings.canDrawOverlays(this)) {
            showOverlay(sizeDp, opacity, dockRight)
            _running.value = true
        } else {
            _running.value = false
            stopSelf()
        }
        return START_NOT_STICKY
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showOverlay(sizeDp: Int, opacity: Float, dockRight: Boolean) {
        removeOverlay()
        val wm = windowManager ?: return
        val pxSize = dpToPx(sizeDp)
        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or if (dockRight) Gravity.END else Gravity.START
            x = dpToPx(14)
            y = dpToPx(180)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = if (dockRight) Gravity.END else Gravity.START
            alpha = opacity.coerceIn(0.45f, 1.0f)
        }

        val orb = TextView(this).apply {
            text = "IT"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#12141A"))
                setStroke(dpToPx(2), Color.parseColor("#E6392E"))
            }
            layoutParams = LinearLayout.LayoutParams(pxSize, pxSize)
            contentDescription = "AVIE floating assistant"
        }

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dpToPx(12), dpToPx(10), dpToPx(12), dpToPx(10))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(14).toFloat()
                setColor(Color.parseColor("#F012141A"))
                setStroke(dpToPx(1), Color.parseColor("#252A36"))
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.topMargin = dpToPx(8)
            layoutParams = lp
        }

        fun addQuickButton(label: String, colorHex: String, onClick: () -> Unit) {
            val tv = TextView(this).apply {
                text = label
                setTextColor(Color.parseColor(colorHex))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setPadding(dpToPx(10), dpToPx(10), dpToPx(10), dpToPx(10))
                setOnClickListener { onClick() }
            }
            panel.addView(tv)
        }

        addQuickButton("Open Chat", "#F2F4F8") { launchRoute("chat") }
        addQuickButton("Live Voice", "#48A9E6") { launchRoute("voice") }
        addQuickButton("Screen Vision", "#E59A2E") { launchRoute("vision") }
        addQuickButton("Emergency Stop", "#FF5547") {
            ItachiAccessibilityService.stopAllActions()
            ScreenCaptureService.stopSession(this)
            panel.visibility = View.GONE
            isExpanded = false
        }
        addQuickButton("Close AVIE", "#939BAE") { stopSelf() }

        expandedPanel = panel
        root.addView(orb)
        root.addView(panel)

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var dragged = false

        orb.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    dragged = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) dragged = true
                    params.x = startX + if (dockRight) -dx else dx
                    params.y = startY + dy
                    try {
                        wm.updateViewLayout(root, params)
                    } catch (_: Exception) {
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragged) {
                        isExpanded = !isExpanded
                        panel.visibility = if (isExpanded) View.VISIBLE else View.GONE
                    }
                    true
                }
                else -> false
            }
        }

        try {
            wm.addView(root, params)
            containerView = root
        } catch (_: Exception) {
            _running.value = false
            stopSelf()
        }
    }

    private fun launchRoute(route: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_LAUNCH_ROUTE, route)
        }
        startActivity(intent)
        expandedPanel?.visibility = View.GONE
        isExpanded = false
    }

    private fun removeOverlay() {
        containerView?.let { view ->
            try {
                windowManager?.removeView(view)
            } catch (_: Exception) {
            }
        }
        containerView = null
    }

    private fun startForegroundSafe() {
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.avie_notification_channel),
                NotificationManager.IMPORTANCE_LOW
            )
            mgr.createNotificationChannel(channel)
        }
        val stopIntent = Intent(this, AvieOverlayService::class.java).apply { action = ACTION_STOP }
        val stopPending = PendingIntent.getService(
            this, 10, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openIntent = Intent(this, MainActivity::class.java)
        val openPending = PendingIntent.getActivity(
            this, 11, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.avie_notification_title))
            .setContentText(getString(R.string.avie_notification_text))
            .setContentIntent(openPending)
            .addAction(0, "Close", stopPending)
            .setOngoing(true)
            .build()
        startForeground(NOTIF_ID, notification)
    }

    override fun onDestroy() {
        removeOverlay()
        _running.value = false
        super.onDestroy()
    }

    private fun dpToPx(dp: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp.toFloat(), resources.displayMetrics).toInt()

    companion object {
        const val CHANNEL_ID = "itachi_avie_overlay"
        const val NOTIF_ID = 4010
        const val ACTION_STOP = "com.example.AVIE_STOP"
        const val EXTRA_SIZE_DP = "avie_size_dp"
        const val EXTRA_OPACITY = "avie_opacity"
        const val EXTRA_DOCK_RIGHT = "avie_dock_right"
        const val EXTRA_LAUNCH_ROUTE = "launch_route"

        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running.asStateFlow()

        fun start(context: Context, sizeDp: Int, opacity: Float, dockRight: Boolean) {
            val intent = Intent(context, AvieOverlayService::class.java).apply {
                putExtra(EXTRA_SIZE_DP, sizeDp)
                putExtra(EXTRA_OPACITY, opacity)
                putExtra(EXTRA_DOCK_RIGHT, dockRight)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, AvieOverlayService::class.java).apply { action = ACTION_STOP }
            context.stopService(intent)
            _running.value = false
        }
    }
}
