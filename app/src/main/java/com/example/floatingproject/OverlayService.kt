package com.example.floatingproject

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private val overlayRequest = 1001

    override fun onCreate(savedState: android.os.Bundle?) {
        super.onCreate(savedState)
        if (!Settings.canDrawOverlays(this)) {
            startActivityForResult(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")),
                overlayRequest
            )
            finish()
        } else {
            startOverlay()
            moveTaskToBack(true)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == overlayRequest) {
            if (Settings.canDrawOverlays(this)) startOverlay()
            finish()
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
        startForeground(1, NotificationCompat.Builder(this, "floating_assistant")
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .setContentTitle("Floating Assistant aktif")
            .setContentText("Ketuk ikon untuk membuka menu")
            .setOngoing(true).build())
        showFloatingButton()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(
                "floating_assistant", "Floating Assistant", NotificationManager.IMPORTANCE_LOW
            ))
        }
    }

    private fun showFloatingButton() {
        val params = WindowManager.LayoutParams(
            dp(56), dp(56),
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 12; y = 180 }

        val button = Button(this).apply {
            text = "•"
            textSize = 12f
            alpha = 0.18f
            setBackgroundColor(0x22000000)
            setOnClickListener { togglePanel() }
        }
        floatingView = LinearLayout(this).apply { addView(button) }
        windowManager.addView(floatingView, params)
    }

    private fun togglePanel() {
        val view = floatingView ?: return
        if (expanded) {
            val oldParams = view.layoutParams as WindowManager.LayoutParams
            oldParams.width = dp(56); oldParams.height = dp(56)
            view.removeAllViews()
            view.addView(Button(this).apply {
                text = "•"; textSize = 12f; alpha = 0.18f
                setBackgroundColor(0x22000000)
                setOnClickListener { togglePanel() }
            })
            windowManager.updateViewLayout(view, oldParams)
        } else {
            val oldParams = view.layoutParams as WindowManager.LayoutParams
            oldParams.width = dp(300); oldParams.height = dp(420)
            view.removeAllViews()
            view.addView(buildPanel())
            windowManager.updateViewLayout(view, oldParams)
        }
        expanded = !expanded
    }

    private fun buildPanel(): ScrollView {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            setBackgroundColor(0xE6101010.toInt())
        }
        val title = TextView(this).apply {
            text = "Floating Assistant"; textSize = 18f; setTextColor(0xFFFFFFFF.toInt())
        }
        val prompt = EditText(this).apply {
            hint = "Tanya Gemini…"; setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0x99FFFFFF.toInt())
        }
        val result = TextView(this).apply {
            text = "Pilih aksi di bawah"; setTextColor(0xFFFFFFFF.toInt())
        }
        listOf(
            "Crop gambar → Google" to { cropImageAndSearch() },
            "Crop teks → Google" to { cropTextAndSearch() },
            "Ask Gemini" to { askGemini(prompt.text.toString(), result) },
            "Tutup panel" to { togglePanel() },
            "Keluar aplikasi" to { stopSelf() }
        ).forEach { (label, action) ->
            root.addView(Button(this).apply { text = label; setOnClickListener { action() } })
        }
        root.addView(prompt); root.addView(result); root.addView(title)
        return ScrollView(this).apply { addView(root) }
    }

    private fun cropImageAndSearch() {
        openSearch("https://lens.google.com/")
    }

    private fun cropTextAndSearch() {
        openSearch("https://www.google.com/search?q=crop+text")
    }

    private fun openSearch(url: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun askGemini(prompt: String, result: TextView) {
        val prefs = getSharedPreferences("settings", Context.MODE_PRIVATE)
        val key = prefs.getString("gemini_key", "") ?: ""
        if (key.isBlank()) {
            result.text = "Tambahkan GEMINI_API_KEY di SettingsActivity atau SharedPreferences."
            return
        }
        result.text = "Memproses…"
        val body = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
        }
        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=$key")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        CoroutineScope(SupervisorJob()).launch(Dispatchers.IO) {
            try {
                val response = OkHttpClient().newCall(request).execute()
                val json = JSONObject(response.body?.string().orEmpty())
                val answer = json.optJSONArray("candidates")
                    ?.optJSONObject(0)?.optJSONObject("content")
                    ?.optJSONArray("parts")?.optJSONObject(0)?.optString("text")
                    ?: json.optString("error")
                CoroutineScope(Dispatchers.Main).launch { result.text = answer } 
            } catch (e: Exception) {
                CoroutineScope(Dispatchers.Main).launch { result.text = "Gagal: ${e.message}" }
            }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        floatingView?.let { windowManager.removeView(it) }
        super.onDestroy()
    }
}
