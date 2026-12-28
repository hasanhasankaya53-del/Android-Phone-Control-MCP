package com.phonecontrol.mcp

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicReference

class ApprovalActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_approval)
        val summary = intent.getStringExtra(EXTRA_SUMMARY) ?: "Komut"
        findViewById<TextView>(R.id.commandSummary).text = summary
        findViewById<Button>(R.id.btnApprove).setOnClickListener {
            pendingResult?.set(true)
            pendingLatch?.countDown()
            finish()
        }
        findViewById<Button>(R.id.btnDeny).setOnClickListener {
            pendingResult?.set(false)
            pendingLatch?.countDown()
            finish()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        pendingResult?.set(false)
        pendingLatch?.countDown()
        super.onBackPressed()
    }

    companion object {
        const val EXTRA_SUMMARY = "summary"
        @Volatile private var pendingLatch: CountDownLatch? = null
        @Volatile private var pendingResult: AtomicReference<Boolean>? = null

        fun requestApprovalBlocking(app: android.app.Application, summary: String, timeoutSec: Long = 60): Boolean {
            val latch = CountDownLatch(1)
            val ref = AtomicReference(false)
            pendingLatch = latch
            pendingResult = ref
            val intent = android.content.Intent(app, ApprovalActivity::class.java).apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(EXTRA_SUMMARY, summary)
            }
            app.startActivity(intent)
            latch.await(timeoutSec, java.util.concurrent.TimeUnit.SECONDS)
            pendingLatch = null
            pendingResult = null
            return ref.get()
        }
    }
}
