package com.chery.eq7cockpit

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat

data class HudSnapshot(
    val title: String = "Chery eQ7",
    val speed: Int? = null,
    val limit: Int? = 80,
    val gear: String? = null,
    val soc: Int? = null,
    val overspeed: Boolean = false,
    val isArabic: Boolean = true,
    val rangeKm: Int? = null,
    /** Next-turn distance in metres (only when a route engine / simulation provides guidance). */
    val turnMeters: Int? = null
)

class HudOverlayService : Service() {
    companion object {
        @Volatile var running: Boolean = false
        @Volatile var snapshot: HudSnapshot = HudSnapshot()

        fun start(ctx: Context) {
            if (!Settings.canDrawOverlays(ctx)) return
            ContextCompat.startForegroundService(ctx, Intent(ctx, HudOverlayService::class.java))
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, HudOverlayService::class.java))
        }
    }

    private var windowManager: WindowManager? = null
    private var rootView: LinearLayout? = null
    private var titleView: TextView? = null
    private var speedView: TextView? = null
    private var limitBadge: TextView? = null
    private var metaView: TextView? = null
    private var gearChip: TextView? = null
    private var detailsRow: LinearLayout? = null
    private var turnCol: LinearLayout? = null
    private var turnDist: TextView? = null
    private var turnText: TextView? = null
    private var collapsed = false
    private var params: WindowManager.LayoutParams? = null
    private val handler = Handler(Looper.getMainLooper())

    private val updater = object : Runnable {
        override fun run() {
            renderSnapshot()
            handler.postDelayed(this, 500L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("hud_overlay", "HUD Overlay", NotificationManager.IMPORTANCE_LOW)
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = Notification.Builder(this, "hud_overlay")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle(snapshot.title)
            .setContentText(if (snapshot.isArabic) "الواجهة العائمة نشطة" else "Floating HUD active")
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(2, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(2, notification)
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (rootView == null) {
            attachOverlay()
            handler.post(updater)
        }
        running = true
        return START_NOT_STICKY
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    /** Turn arrow glyph drawn with a Canvas so it does not depend on font coverage. */
    private inner class TurnArrowView(ctx: Context) : View(ctx) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = dp(4).toFloat()
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        override fun onDraw(c: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val path = Path().apply {
                moveTo(w * 0.22f, h * 0.92f)
                lineTo(w * 0.22f, h * 0.45f)
                quadTo(w * 0.22f, h * 0.22f, w * 0.48f, h * 0.22f)
                lineTo(w * 0.86f, h * 0.22f)
            }
            c.drawPath(path, paint)
            val head = Path().apply {
                moveTo(w * 0.68f, h * 0.04f)
                lineTo(w * 0.90f, h * 0.22f)
                lineTo(w * 0.68f, h * 0.40f)
            }
            c.drawPath(head, paint)
        }
    }

    private fun attachOverlay() {
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(24)
            y = dp(48)
        }
        params = lp

        val cyan = Color.parseColor("#5CD6FF")
        val bg = GradientDrawable().apply {
            setColor(Color.parseColor("#E6101B2B"))
            cornerRadius = dp(18).toFloat()
            setStroke(dp(1), Color.parseColor("#663CCBF4"))
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = bg
            setPadding(dp(14), dp(10), dp(14), dp(12))
        }

        // ── header: mode chip + minimise + close ──
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        titleView = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.parseColor("#C9D6E4"))
            setPadding(dp(10), dp(3), dp(10), dp(3))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#26354A"))
                cornerRadius = dp(8).toFloat()
            }
        }
        val spacer = View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) }
        fun roundBtn(label: String, onClick: () -> Unit) = TextView(this).apply {
            text = label
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#CBD5E1"))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#26354A"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply { setMargins(dp(8), 0, 0, 0) }
            setOnClickListener { onClick() }
        }
        header.addView(titleView)
        header.addView(spacer)
        header.addView(roundBtn("–") {
            collapsed = !collapsed
            renderSnapshot()
        })
        header.addView(roundBtn("✕") { stopSelf() })

        // ── main row ──
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val speedRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        speedView = TextView(this).apply {
            textSize = 30f
            setTextColor(cyan)
            typeface = Typeface.DEFAULT_BOLD
        }
        val badgeBg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.WHITE)
            setStroke(dp(3), Color.parseColor("#D92626"))
        }
        limitBadge = TextView(this).apply {
            textSize = 13f
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#111827"))
            background = badgeBg
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { setMargins(dp(10), 0, 0, 0) }
            setOnClickListener {
                val open = Intent(this@HudOverlayService, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                runCatching { startActivity(open) }
            }
        }
        speedRow.addView(speedView)
        speedRow.addView(limitBadge)

        val meta = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, 0)
        }
        gearChip = TextView(this).apply {
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(dp(9), dp(2), dp(9), dp(2))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#26354A"))
                cornerRadius = dp(10).toFloat()
            }
        }
        metaView = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor("#9FB0C4"))
            setPadding(dp(8), 0, 0, 0)
        }
        meta.addView(gearChip)
        meta.addView(metaView)
        detailsRow = meta
        left.addView(speedRow)
        left.addView(meta)

        val turn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(26), 0, 0, 0)
        }
        val turnTexts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
            setPadding(0, 0, dp(10), 0)
        }
        turnDist = TextView(this).apply {
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.END
        }
        turnText = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#B8C4D2"))
            gravity = Gravity.END
        }
        turnTexts.addView(turnDist)
        turnTexts.addView(turnText)
        turn.addView(turnTexts)
        turn.addView(TurnArrowView(this).apply { layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)) })
        turnCol = turn

        body.addView(left)
        body.addView(turn)
        container.addView(header)
        container.addView(body)

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        container.setOnTouchListener { _: View, event: MotionEvent ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = lp.x
                    startY = lp.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = startX + (event.rawX - touchX).toInt()
                    lp.y = startY + (event.rawY - touchY).toInt()
                    runCatching { windowManager?.updateViewLayout(container, lp) }
                    true
                }
                else -> false
            }
        }

        rootView = container
        renderSnapshot()
        runCatching { windowManager?.addView(container, lp) }
    }

    private fun renderSnapshot() {
        val s = snapshot
        val ar = s.isArabic
        titleView?.text = if (ar) "وضع HUD العائم" else "Floating HUD mode"
        val unit = if (ar) "كم/س" else "km/h"
        speedView?.text = "${s.speed ?: "--"} $unit"
        speedView?.setTextColor(if (s.overspeed) Color.parseColor("#FF4D4F") else Color.parseColor("#5CD6FF"))
        gearChip?.text = s.gear ?: "--"
        val socText = s.soc?.let { "$it%" } ?: "--%"
        metaView?.text = "$socText  •  ${s.rangeKm?.toString() ?: "--"}"
        limitBadge?.text = s.limit?.toString() ?: "--"
        val turnM = s.turnMeters
        turnCol?.visibility = if (!collapsed && turnM != null) View.VISIBLE else View.GONE
        detailsRow?.visibility = if (collapsed) View.GONE else View.VISIBLE
        if (turnM != null) {
            turnDist?.text = if (ar) "بعد $turnM م" else "In $turnM m"
            turnText?.text = if (ar) "انعطف يميناً" else "Turn right"
        }
        (rootView?.background as? GradientDrawable)?.setStroke(
            dp(if (s.overspeed) 2 else 1),
            if (s.overspeed) Color.parseColor("#FFFF3B30") else Color.parseColor("#663CCBF4")
        )
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacks(updater)
        rootView?.let { runCatching { windowManager?.removeView(it) } }
        rootView = null
        super.onDestroy()
    }
}
