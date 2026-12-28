package com.phonecontrol.mcp

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {
    private lateinit var prefs: Prefs
    private lateinit var statusText: TextView
    private lateinit var controlIndicator: TextView
    private lateinit var serverUrl: TextInputEditText
    private lateinit var pairCode: TextInputEditText
    private val scope = CoroutineScope(Job() + Dispatchers.Main)

    private val statusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val msg = intent?.getStringExtra(PollService.EXTRA_MSG) ?: return
            statusText.text = "Durum: $msg"
            refreshControlIndicator()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = Prefs(this)
        statusText = findViewById(R.id.statusText)
        controlIndicator = findViewById(R.id.controlIndicator)
        serverUrl = findViewById(R.id.serverUrl)
        pairCode = findViewById(R.id.pairCode)

        serverUrl.setText(prefs.baseUrl)
        if (prefs.deviceToken.isNotBlank()) {
            statusText.text = "Durum: kayitli jeton var"
        }

        findViewById<Button>(R.id.btnPair).setOnClickListener { pairAndStart() }
        findViewById<Button>(R.id.btnReconnect).setOnClickListener { reconnect() }
        findViewById<Button>(R.id.btnAccessibility).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            Toast.makeText(this, "Telefon Kontrol MCP hizmetini acin", Toast.LENGTH_LONG).show()
        }
        findViewById<Button>(R.id.btnStop).setOnClickListener { emergencyStop() }

        if (Build.VERSION.SDK_INT >= 33) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        refreshControlIndicator()
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(PollService.ACTION_STATUS)
        ContextCompat.registerReceiver(this, statusReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        refreshControlIndicator()
    }

    override fun onStop() {
        super.onStop()
        runCatching { unregisterReceiver(statusReceiver) }
    }

    private fun refreshControlIndicator() {
        val a11y = ControlAccessibilityService.isEnabled()
        val linked = prefs.deviceToken.isNotBlank()
        controlIndicator.text = buildString {
            append("Kontrol: ")
            append(if (linked) "jeton var" else "jeton yok")
            append(" · Erisebilirlik: ")
            append(if (a11y) "acik" else "kapali")
        }
    }

    private fun normalizeUrl(raw: String): String {
        var u = raw.trim().trimEnd('/')
        if (u.endsWith("/mcp")) u = u.removeSuffix("/mcp")
        return u
    }

    private fun pairAndStart() {
        val url = normalizeUrl(serverUrl.text?.toString().orEmpty())
        val code = pairCode.text?.toString().orEmpty().trim()
        if (!url.startsWith("https://") && !url.startsWith("http://127.0.0.1") && !url.startsWith("http://localhost")) {
            toast("Sunucu adresi https:// ile baslamali")
            return
        }
        if (code.length < 12) {
            toast("Eslestirme kodu cok kisa")
            return
        }
        if (!ControlAccessibilityService.isEnabled()) {
            toast("Once erisebilirlik hizmetini acin")
            return
        }
        statusText.text = "Durum: eslestiriliyor..."
        scope.launch {
            try {
                val token = withContext(Dispatchers.IO) {
                    DeviceApi(url).pair(code)
                }
                prefs.baseUrl = url
                prefs.deviceToken = token
                pairCode.setText("")
                statusText.text = "Durum: eslesti, baglanti baslatiliyor"
                startPollService()
                refreshControlIndicator()
            } catch (e: Exception) {
                statusText.text = "Durum: ${e.message}"
                toast(e.message ?: "Hata")
            }
        }
    }

    private fun reconnect() {
        val url = normalizeUrl(serverUrl.text?.toString().orEmpty().ifBlank { prefs.baseUrl })
        if (prefs.deviceToken.isBlank()) {
            toast("Kayitli jeton yok; once eslestirin")
            return
        }
        if (url.isBlank()) {
            toast("Sunucu adresi gerekli")
            return
        }
        prefs.baseUrl = url
        if (!ControlAccessibilityService.isEnabled()) {
            toast("Erisebilirlik kapali")
            return
        }
        statusText.text = "Durum: yeniden baglaniyor..."
        startPollService()
    }

    private fun startPollService() {
        val i = Intent(this, PollService::class.java)
        ContextCompat.startForegroundService(this, i)
    }

    private fun emergencyStop() {
        scope.launch {
            try {
                val base = prefs.baseUrl
                val token = prefs.deviceToken
                if (base.isNotBlank() && token.isNotBlank()) {
                    withContext(Dispatchers.IO) {
                        runCatching { DeviceApi(base, token).stop() }
                    }
                }
            } finally {
                stopService(Intent(this@MainActivity, PollService::class.java))
                statusText.text = "Durum: acil durduruldu (sunucu kuyrugu temizlendi)"
                refreshControlIndicator()
            }
        }
    }

    private fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_LONG).show()
}
