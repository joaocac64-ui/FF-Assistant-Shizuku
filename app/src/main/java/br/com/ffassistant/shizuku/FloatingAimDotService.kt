package br.com.ffassistant.shizuku

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast

class FloatingAimDotService : Service() {

    companion object {
        const val ACTION_REFRESH = "br.com.ffassistant.shizuku.AIM_DOT_REFRESH"
        const val ACTION_RESET_POSITION = "br.com.ffassistant.shizuku.AIM_DOT_RESET"
        const val ACTION_STOP = "br.com.ffassistant.shizuku.AIM_DOT_STOP"
        private const val CHANNEL_ID = "ff_assistant_aim_dot"
        private const val NOTIFICATION_ID = 43
    }

    private lateinit var windowManager: WindowManager
    private var dotView: AimDotView? = null
    private var dotParams: WindowManager.LayoutParams? = null
    private var lockView: TextView? = null
    private var lockParams: WindowManager.LayoutParams? = null

    override fun onCreate() {
        super.onCreate()
        startAsForeground()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        showDot()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_RESET_POSITION -> resetPosition()
            ACTION_REFRESH -> updateAppearance()
        }
        return START_NOT_STICKY
    }

    private fun startAsForeground() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Bolinha visual", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            android.app.Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            android.app.Notification.Builder(this)
        }
        val notification = builder
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("FF Assistant • Bolinha visual")
            .setContentText("Referência visual flutuante ativa. Arraste para reposicionar.")
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun showDot() {
        val prefs = getSharedPreferences("ff_assistant", MODE_PRIVATE)
        val sizeDp = prefs.getInt("aim_dot_size", 16).coerceIn(8, 40)
        val color = prefs.getInt("aim_dot_color", android.graphics.Color.WHITE)
        val opacity = prefs.getInt("aim_dot_opacity", 85).coerceIn(20, 100)
        val hitSize = dp(48)

        val view = AimDotView(this).apply {
            updateDot(sizeDp, color, opacity)
            setOnTouchListener(object : View.OnTouchListener {
                private var downRawX = 0f
                private var downRawY = 0f
                private var startX = 0
                private var startY = 0

                override fun onTouch(v: View, event: MotionEvent): Boolean {
                    val params = dotParams ?: return false
                    val prefs = getSharedPreferences("ff_assistant", MODE_PRIVATE)
                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            if (prefs.getBoolean("aim_dot_locked", false)) return true
                            downRawX = event.rawX
                            downRawY = event.rawY
                            startX = params.x
                            startY = params.y
                            return true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            if (prefs.getBoolean("aim_dot_locked", false)) return true
                            params.x = startX + (event.rawX - downRawX).toInt()
                            params.y = startY + (event.rawY - downRawY).toInt()
                            try {
                                windowManager.updateViewLayout(v, params)
                                positionLockButton()
                            } catch (_: Exception) { }
                            return true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            if (!prefs.getBoolean("aim_dot_locked", false)) {
                                prefs.edit()
                                    .putInt("aim_dot_x", params.x)
                                    .putInt("aim_dot_y", params.y)
                                    .apply()
                            }
                            return true
                        }
                    }
                    return true
                }
            })
        }

        val type = if (Build.VERSION.SDK_INT >= 26) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val initiallyLocked = prefs.getBoolean("aim_dot_locked", false)
        val params = WindowManager.LayoutParams(
            hitSize,
            hitSize,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                (if (initiallyLocked) WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else 0),
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            val screenWidth = resources.displayMetrics.widthPixels
            val screenHeight = resources.displayMetrics.heightPixels
            x = prefs.getInt("aim_dot_x", -1).takeIf { it >= 0 } ?: ((screenWidth - hitSize) / 2)
            y = prefs.getInt("aim_dot_y", -1).takeIf { it >= 0 } ?: (screenHeight / 2)
        }

        val lock = TextView(this).apply {
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = lockBackground(false)
            contentDescription = "Travar posição da bolinha"
            setOnClickListener {
                val prefs = getSharedPreferences("ff_assistant", MODE_PRIVATE)
                val locked = !prefs.getBoolean("aim_dot_locked", false)
                prefs.edit().putBoolean("aim_dot_locked", locked).apply()
                updateLockAppearance()
                Toast.makeText(
                    this@FloatingAimDotService,
                    if (locked) "Bolinha travada. Toque no cadeado para liberar." else "Bolinha liberada. Agora você pode arrastar.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        dotView = view
        dotParams = params
        lockView = lock
        val lockSize = dp(36)
        val lockLayout = WindowManager.LayoutParams(
            lockSize,
            lockSize,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        lockParams = lockLayout
        try {
            windowManager.addView(view, params)
            windowManager.addView(lock, lockLayout)
            positionLockButton()
            updateLockAppearance()
        } catch (_: Exception) {
            try { windowManager.removeView(view) } catch (_: Exception) { }
            try { windowManager.removeView(lock) } catch (_: Exception) { }
            dotView = null
            dotParams = null
            lockView = null
            lockParams = null
            stopSelf()
        }
    }

    private fun updateAppearance() {
        val prefs = getSharedPreferences("ff_assistant", MODE_PRIVATE)
        dotView?.updateDot(
            prefs.getInt("aim_dot_size", 16).coerceIn(8, 40),
            prefs.getInt("aim_dot_color", android.graphics.Color.WHITE),
            prefs.getInt("aim_dot_opacity", 85).coerceIn(20, 100)
        )
        updateLockAppearance()
        positionLockButton()
    }

    private fun lockBackground(locked: Boolean): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (locked) Color.rgb(150, 45, 45) else Color.rgb(35, 105, 85))
            setStroke(dp(1), Color.WHITE)
        }

    private fun updateLockAppearance() {
        val locked = getSharedPreferences("ff_assistant", MODE_PRIVATE)
            .getBoolean("aim_dot_locked", false)
        lockView?.apply {
            text = if (locked) "🔒" else "🔓"
            contentDescription = if (locked) {
                "Bolinha travada. Toque para liberar."
            } else {
                "Bolinha liberada. Toque para travar."
            }
            background = lockBackground(locked)
        }
        // Quando travada, a bolinha fica transparente aos toques:
        // o jogador pode tocar e atirar normalmente através dela.
        dotParams?.let { params ->
            val touchFlag = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            params.flags = if (locked) params.flags or touchFlag else params.flags and touchFlag.inv()
            try {
                dotView?.let { windowManager.updateViewLayout(it, params) }
            } catch (_: Exception) { }
        }
    }

    private fun positionLockButton() {
        val dot = dotParams ?: return
        val lock = lockParams ?: return
        val view = lockView ?: return
        val gap = dp(6)
        val lockSize = dp(36)
        val screenWidth = resources.displayMetrics.widthPixels
        var x = dot.x + dot.width + gap
        if (x + lockSize > screenWidth) {
            x = (dot.x - lockSize - gap).coerceAtLeast(0)
        }
        lock.x = x
        lock.y = (dot.y + (dot.height - lockSize) / 2).coerceAtLeast(0)
        try {
            windowManager.updateViewLayout(view, lock)
        } catch (_: Exception) { }
    }

    private fun resetPosition() {
        val params = dotParams ?: return
        val hitSize = dp(48)
        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels
        params.x = (screenWidth - hitSize) / 2
        params.y = screenHeight / 2
        try {
            dotView?.let { windowManager.updateViewLayout(it, params) }
            positionLockButton()
            getSharedPreferences("ff_assistant", MODE_PRIVATE).edit()
                .putInt("aim_dot_x", params.x)
                .putInt("aim_dot_y", params.y)
                .apply()
        } catch (_: Exception) { }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        dotView?.let {
            try { windowManager.removeView(it) } catch (_: Exception) { }
        }
        lockView?.let {
            try { windowManager.removeView(it) } catch (_: Exception) { }
        }
        dotView = null
        dotParams = null
        lockView = null
        lockParams = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private class AimDotView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var radiusPx = 0f

        fun updateDot(sizeDp: Int, color: Int, opacity: Int) {
            radiusPx = sizeDp * resources.displayMetrics.density / 2f
            paint.color = color
            paint.alpha = (opacity * 255 / 100).coerceIn(0, 255)
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawCircle(width / 2f, height / 2f, radiusPx, paint)
        }
    }
}
