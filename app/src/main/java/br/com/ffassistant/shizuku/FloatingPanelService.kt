package br.com.ffassistant.shizuku

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.PixelFormat
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class FloatingPanelService : Service() {
    private lateinit var windowManager: WindowManager
    private var panel: LinearLayout? = null
    private var info: TextView? = null
    private val handler = Handler(Looper.getMainLooper())
    private val refreshTask = object : Runnable {
        override fun run() {
            updateInfo()
            handler.postDelayed(this, 3000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        startAsForeground()
        showPanel()
        handler.post(refreshTask)
    }

    private fun startAsForeground() {
        val channelId = "ff_assistant_panel"
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(channelId, "Painel flutuante", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            android.app.Notification.Builder(this, channelId)
        } else {
            @Suppress("DEPRECATION")
            android.app.Notification.Builder(this)
        }
        val notification = builder
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentTitle("FF Assistant ativo")
            .setContentText("O painel flutuante está disponível.")
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(42, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(42, notification)
        }
    }

    private fun showPanel() {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val theme = getSharedPreferences("ff_assistant", MODE_PRIVATE).getString("panel_theme", "carbono")
        val shades = when (theme) {
            "neon" -> intArrayOf(Color.rgb(35, 10, 70), Color.rgb(120, 20, 180))
            "gelo" -> intArrayOf(Color.rgb(8, 55, 95), Color.rgb(40, 160, 210))
            "fogo" -> intArrayOf(Color.rgb(95, 20, 5), Color.rgb(220, 85, 15))
            else -> intArrayOf(Color.rgb(25, 30, 40), Color.rgb(65, 70, 80))
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(14, 10, 14, 10)
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, shades).apply {
                cornerRadius = 18f
                setStroke(1, Color.argb(180, 255, 255, 255))
            }
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val heading = TextView(this).apply {
            text = "FF Assistant • Painel"
            textSize = 14f
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, WindowManager.LayoutParams.WRAP_CONTENT, 1f)
        }
        val close = Button(this).apply {
            text = "✕"
            textSize = 16f
            setTextColor(Color.WHITE)
            setPadding(4, 0, 4, 0)
            minWidth = 40
            minHeight = 40
            setOnClickListener { stopSelf() }
        }
        header.addView(heading)
        header.addView(close)
        info = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.WHITE)
            setPadding(0, 8, 0, 8)
        }
        container.addView(header)
        container.addView(info)
        val type = if (Build.VERSION.SDK_INT >= 26) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 12
            y = 140
        }
        panel = container
        windowManager.addView(container, params)
        updateInfo()
    }

    @Suppress("DEPRECATION")
    private fun updateInfo() {
        val battery = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tempTenths = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        val temp = if (tempTenths >= 0) "${tempTenths / 10.0} °C" else "indisponível"
        val hz = windowManager.defaultDisplay.refreshRate.toInt()
        info?.text = "Tela: ~${hz} Hz\nTemperatura da bateria: $temp\nFPS do jogo: não medido"
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY

    override fun onDestroy() {
        handler.removeCallbacks(refreshTask)
        panel?.let { try { windowManager.removeView(it) } catch (_: Exception) { } }
        panel = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
