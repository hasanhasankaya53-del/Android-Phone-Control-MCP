package com.phonecontrol.mcp

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject

class PollService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelfSafe()
            return START_NOT_STICKY
        }
        startForeground(NOTIFICATION_ID, buildNotification())
        if (job?.isActive != true) {
            job = scope.launch { pollLoop() }
        }
        return START_STICKY
    }

    private suspend fun pollLoop() {
        val prefs = Prefs(this)
        val base = prefs.baseUrl
        val token = prefs.deviceToken
        if (base.isBlank() || token.isBlank()) {
            stopSelfSafe()
            return
        }
        val api = DeviceApi(base, token)
        while (currentCoroutineContext().isActive) {
            try {
                val status = ControlAccessibilityService.instance?.statusSnapshot()
                    ?: JSONObject().put("accessibility", false)
                status.put("control", true)
                val cmd = api.poll(status)
                if (cmd != null) {
                    handleCommand(api, cmd)
                }
            } catch (e: ApiException) {
                broadcastStatus("Hata: ${e.message}")
                if (e.message?.contains("yeniden") == true || e.message?.contains("eslestir") == true) {
                    prefs.clearSession()
                    stopSelfSafe()
                    return
                }
                kotlinx.coroutines.delay(3000)
            } catch (e: Exception) {
                broadcastStatus("Baglanti: ${e.message ?: "hata"}")
                kotlinx.coroutines.delay(3000)
            }
        }
    }

    private fun handleCommand(api: DeviceApi, cmd: ServerCommand) {
        val summary = CommandExecutor.summarize(cmd)
        broadcastStatus("Onay bekleniyor: ${cmd.type}")
        val approved = ApprovalActivity.requestApprovalBlocking(application, summary)
        val result = if (!approved) {
            JSONObject().put("ok", false).put("error", "Kullanici reddetti")
        } else {
            try {
                CommandExecutor.execute(cmd)
            } catch (e: Exception) {
                JSONObject().put("ok", false).put("error", e.message ?: "Calistirma hatasi")
            }
        }
        try {
            api.result(cmd.id, result)
        } catch (_: Exception) {
        }
        broadcastStatus(if (result.optBoolean("ok")) "Son komut: tamam" else "Son komut: reddedildi/hata")
    }

    private fun broadcastStatus(msg: String) {
        sendBroadcast(Intent(ACTION_STATUS).setPackage(packageName).putExtra(EXTRA_MSG, msg))
    }

    private fun stopSelfSafe() {
        job?.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        broadcastStatus("Durduruldu")
    }

    private fun buildNotification(): Notification {
        val channelId = "mcp_link"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(channelId, getString(R.string.notification_channel), NotificationManager.IMPORTANCE_LOW)
            )
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, PollService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, channelId)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentIntent(open)
            .addAction(0, "Durdur", stop)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val ACTION_STOP = "com.phonecontrol.mcp.STOP"
        const val ACTION_STATUS = "com.phonecontrol.mcp.STATUS"
        const val EXTRA_MSG = "msg"
        private const val NOTIFICATION_ID = 42
    }
}
