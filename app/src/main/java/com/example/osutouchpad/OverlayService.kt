package com.example.osutouchpad

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import rikka.shizuku.Shizuku

class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private var zoneView: View? = null
    private var cursorView: View? = null
    private var cursorParams: WindowManager.LayoutParams? = null

    private var injector: ITouchInjector? = null
    private var screenW = 1920f
    private var screenH = 1080f

    private var isHolding = false
    private var downTime = 0L

    private val userServiceArgs = Shizuku.UserServiceArgs(
        ComponentName("com.example.osutouchpad", TouchInjectorService::class.java.name)
    )
        .daemon(false)
        .processNameSuffix("touch_injector")
        .debuggable(false)
        .version(1)

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            injector = ITouchInjector.Stub.asInterface(service)
            toast("Shizuku сервис подключен")
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            injector = null
            toast("Shizuku сервис отключился")
        }
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        startForegroundCompat()
        updateScreenSize()
        bindShizuku()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val zoneW = intent?.getIntExtra("zone_w", 320) ?: 320
        val zoneH = intent?.getIntExtra("zone_h", 220) ?: 220
        updateScreenSize()
        showViews(zoneW, zoneH)
        if (injector == null) {
            bindShizuku()
        }
        return START_STICKY
    }

    private fun toast(msg: String) {
        Handler(mainLooper).post {
            Toast.makeText(applicationContext, msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun startForegroundCompat() {
        val channelId = "touchpad_overlay"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(channelId, "OsuTouchpad", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
        val n = Notification.Builder(this, channelId)
            .setContentTitle("OsuTouchpad активен")
            .setContentText("Зона трекпада включена")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .build()
        startForeground(1, n)
    }

    private fun updateScreenSize() {
        val size = Point()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealSize(size)
        screenW = size.x.toFloat()
        screenH = size.y.toFloat()
    }

    private fun bindShizuku() {
        try {
            if (!Shizuku.pingBinder()) {
                toast("Shizuku не запущен")
                return
            }
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                toast("Нет разрешения Shizuku — нажми шаг 2")
                return
            }
            Shizuku.bindUserService(userServiceArgs, connection)
        } catch (e: Throwable) {
            toast("Ошибка Shizuku: ${e.message}")
        }
    }

    private fun showViews(zoneW: Int, zoneH: Int) {
        removeViews()

        val cSize = 36
        cursorView = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(180, 255, 80, 140))
                setStroke(4, Color.WHITE)
            }
            visibility = View.GONE
        }
        cursorParams = WindowManager.LayoutParams(
            cSize, cSize,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        wm.addView(cursorView, cursorParams)

        zoneView = View(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.argb(70, 0, 200, 255))
                setStroke(4, Color.argb(190, 0, 220, 255))
                cornerRadius = 16f
            }
            setOnTouchListener { v, event ->
                val nx = (event.x / v.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                val ny = (event.y / v.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                val sx = nx * screenW
                val sy = ny * screenH
                val now = SystemClock.uptimeMillis()

                moveCursor(
                    sx, sy,
                    visible = event.actionMasked != MotionEvent.ACTION_UP &&
                        event.actionMasked != MotionEvent.ACTION_CANCEL
                )

                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downTime = now
                        isHolding = true
                        injector?.injectTouch(MotionEvent.ACTION_DOWN, sx, sy, downTime, now)
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (isHolding) {
                            injector?.injectTouch(MotionEvent.ACTION_MOVE, sx, sy, downTime, now)
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        if (isHolding) {
                            injector?.injectTouch(MotionEvent.ACTION_UP, sx, sy, downTime, now)
                            isHolding = false
                        }
                    }
                }
                true
            }
        }

        val zParams = WindowManager.LayoutParams(
            zoneW, zoneH,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.START
            x = 24
            y = 24
        }
        wm.addView(zoneView, zParams)
    }

    private fun moveCursor(sx: Float, sy: Float, visible: Boolean) {
        val cv = cursorView ?: return
        val cp = cursorParams ?: return
        cv.visibility = if (visible) View.VISIBLE else View.GONE
        cp.x = (sx - cp.width / 2f).toInt()
        cp.y = (sy - cp.height / 2f).toInt()
        try {
            wm.updateViewLayout(cv, cp)
        } catch (_: Throwable) {}
    }

    private fun removeViews() {
        zoneView?.let { try { wm.removeView(it) } catch (_: Throwable) {} }
        cursorView?.let { try { wm.removeView(it) } catch (_: Throwable) {} }
        zoneView = null
        cursorView = null
    }

    override fun onDestroy() {
        removeViews()
        try {
            Shizuku.unbindUserService(userServiceArgs, connection, true)
        } catch (_: Throwable) {}
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
