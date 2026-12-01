package com.clipbridge.app

import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.clipbridge.app.data.BridgeException
import com.clipbridge.app.data.ClipboardReadResult
import com.clipbridge.app.data.readClipboard
import com.clipbridge.app.network.SyncRepository
import com.clipbridge.app.tiles.ACTION_SEND
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class BridgeActionActivity : ComponentActivity() {
    private val repository: SyncRepository by lazy { SyncRepository(this) }
    private var started = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        overridePendingTransition(0, 0)
        val view =
            View(this).apply {
                layoutParams = ViewGroup.LayoutParams(1, 1)
                alpha = 0f
            }
        setContentView(view)
        window.decorView.alpha = 0f
    }

    override fun onResume() {
        super.onResume()
        if (hasWindowFocus() && !started) {
            startAction()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !started) {
            startAction()
        }
    }

    private fun startAction() {
        started = true
        lifecycleScope.launch { performAction() }
    }

    private suspend fun performAction() {
        awaitNextFrame()
        val result =
            runCatching {
                if (intent?.action != ACTION_SEND) {
                    throw BridgeException("Unknown ClipBridge action")
                }
                val text = readClipboardWithRetry()
                repository.send(text)
            }
        result.onFailure { error ->
            Toast.makeText(this@BridgeActionActivity, error.message ?: "Clipboard sync failed", Toast.LENGTH_LONG).show()
        }
        finish()
        overridePendingTransition(0, 0)
    }

    private suspend fun awaitNextFrame() {
        suspendCancellableCoroutine { continuation ->
            val view = window.decorView
            val runnable =
                Runnable {
                    if (continuation.isActive) {
                        continuation.resume(Unit)
                    }
                }
            continuation.invokeOnCancellation { view.removeCallbacks(runnable) }
            view.post(runnable)
        }
    }

    private suspend fun readClipboardWithRetry(): String {
        val manager = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        repeat(CLIPBOARD_RETRY_ATTEMPTS) { attempt ->
            if (hasWindowFocus()) {
                when (val result = readClipboard(this, manager)) {
                    is ClipboardReadResult.Text -> return result.value
                    ClipboardReadResult.NonText -> throw BridgeException("Clipboard has no text to send")
                    ClipboardReadResult.Unavailable -> Unit
                }
            }
            if (attempt < CLIPBOARD_RETRY_ATTEMPTS - 1) {
                delay(CLIPBOARD_RETRY_DELAY_MS)
            }
        }
        throw BridgeException("Clipboard is empty or unavailable")
    }

    private companion object {
        const val CLIPBOARD_RETRY_ATTEMPTS = 20
        const val CLIPBOARD_RETRY_DELAY_MS = 50L
    }
}
