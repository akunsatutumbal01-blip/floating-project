package com.example.floatingproject

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.AlphaAnimation
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.app.NotificationCompat

class MainActivity : Activity() {
    private val overlayRequest = 1001

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)

        if (!Settings.canDrawOverlays(this)) {
            startActivityForResult(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")),
                overlayRequest
            )
        } else {
            startOverlay()
            moveTaskToBack(true)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == overlayRequest) {
            if (Settings.canDrawOverlays(this)) startOverlay()
            moveTaskToBack(true)
        }
    }

    private fun startOverlay() {
        val intent = Intent(this, OverlayService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent)
        else startService(intent)
    }
}

class OverlayService : android.app.Service() {
    private lateinit var windowManager: WindowManager
    private var floatingView: LinearLayout? = null
    private var expanded = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createChannel()
        startForeground(
            1,
            NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_search)
                .setContentTitle("Floating Assistant aktif")
                .setContentText("Ketuk titik samar untuk membuka menu")
                .setOngoing(true)
                .build()
        )
        showFloatingButton()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Floating Assistant", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun showFloatingButton() {
        val params = overlayParams(dp(56), dp(56)).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = dp(180)
        }

        val button = buildFloatingButton()
        floatingView = LinearLayout(this).apply { addView(button) }
        windowManager.addView(floatingView, params)
    }

    private fun buildFloatingButton(): Button = Button(this).apply {
        text = "•"
        textSize = 10f
        alpha = 0.16f
        setBackgroundColor(0x22000000)
        setOnClickListener { togglePanel() }
        setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var touchX = 0f
            private var touchY = 0f
            private var moved = false

            override fun onTouch(view: View, event: MotionEvent): Boolean {
                val panel = floatingView ?: return false
                val params = panel.layoutParams as WindowManager.LayoutParams
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        touchX = event.rawX
                        touchY = event.rawY
                        moved = false
                        alpha = 0.28f
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - touchX).toInt()
                        val dy = (event.rawY - touchY).toInt()
                        if (kotlin.math.abs(dx) > 4 || kotlin.math.abs(dy) > 4) moved = true
                        params.x = initialX + dx
                        params.y = initialY + dy
                        params.x = params.x.coerceIn(0, resources.displayMetrics.widthPixels - dp(56))
                        params.y = params.y.coerceIn(0, resources.displayMetrics.heightPixels - dp(56))
                        windowManager.updateViewLayout(panel, params)
                    }
                    MotionEvent.ACTION_UP -> {
                        val edgeX = if (params.x < resources.displayMetrics.widthPixels / 2) 0
                        else resources.displayMetrics.widthPixels - dp(56)
                        params.x = edgeX
                        windowManager.updateViewLayout(panel, params)
                        alpha = 0.16f
                        if (moved) view.performClick()
                    }
                }
                return false
            }
        })
    }

    private fun togglePanel() {
        val view = floatingView ?: return
        val oldParams = view.layoutParams as WindowManager.LayoutParams

        if (expanded) {
            oldParams.width = dp(56)
            oldParams.height = dp(56)
            oldParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            view.removeAllViews()
            view.addView(buildFloatingButton())
        } else {
            oldParams.width = dp(300)
            oldParams.height = dp(420)
            oldParams.flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
            view.removeAllViews()
            view.addView(buildPanel())
        }

        windowManager.updateViewLayout(view, oldParams)
        expanded = !expanded
    }

    private fun buildPanel(): ScrollView {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            setBackgroundColor(0xEE101010.toInt())
        }

        val title = TextView(this).apply {
            text = "Floating Assistant"
            textSize = 17f
            setTextColor(0xFFFFFFFF.toInt())
        }

        val prompt = EditText(this).apply {
            hint = "Tulis pertanyaan…"
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0x99FFFFFF.toInt())
        }

        root.addView(title)
        root.addView(addButton("Crop gambar → Google Lens") { openGoogleLens() })
        root.addView(addButton("Crop teks → Google") { openGoogleSearch(prompt.text.toString()) })
        root.addView(prompt)
        root.addView(addButton("Ask AI — Gemini Google") { askGemini(prompt.text.toString()) })
        root.addView(addButton("Tutup panel") { togglePanel() })
        root.addView(addButton("Keluar") { stopSelf() })

        return ScrollView(this).apply { addView(root) }
    }

    private fun addButton(label: String, action: () -> Unit): Button = Button(this).apply {
        text = label
        setOnClickListener { action() }
    }

    private fun openGoogleLens() {
        openSearch("https://lens.google.com/")
    }

    private fun openGoogleSearch(query: String) {
        val q = query.trim()
        if (q.isEmpty()) openSearch("https://www.google.com")
        else openSearch("https://www.google.com/search?q=" + Uri.encode(q))
    }

    private fun askGemini(prompt: String) {
        val text = prompt.trim()

        // Membuka aplikasi Gemini milik Google; tidak memakai Gemini API atau API key.
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            setPackage("com.google.android.apps.bard")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            if (sendIntent.resolveActivity(packageManager) != null) {
                startActivity(sendIntent)
                return
            }
        } catch (_: Exception) { }

        val webUrl = if (text.isEmpty()) {
            "https://gemini.google.com/app"
        } else {
            "https://gemini.google.com/app?q=" + Uri.encode(text)
        }
        openSearch(webUrl)
    }

    private fun openSearch(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
    }

    private fun overlayParams(width: Int, height: Int): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE
        return WindowManager.LayoutParams(
            width,
            height,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        floatingView?.let { windowManager.removeView(it) }
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "floating_assistant"
    }
}
