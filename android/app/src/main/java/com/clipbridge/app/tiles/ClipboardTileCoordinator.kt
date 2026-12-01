package com.clipbridge.app.tiles

import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import com.clipbridge.app.data.writeClipboard
import com.clipbridge.app.network.SyncRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.jvm.Volatile

object ClipboardTileCoordinator {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val generation = AtomicInteger()

    @Volatile
    private var receiveStatus: String? = null

    fun receive(context: Context) {
        val app = context.applicationContext
        val token = generation.incrementAndGet()
        receiveStatus = "Getting…"
        refreshReceiveTile(app)
        scope.launch {
            val result =
                runCatching {
                    val manager = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    writeClipboard(manager, SyncRepository(app).receive())
                }
            if (token != generation.get()) {
                return@launch
            }
            receiveStatus = if (result.isSuccess) "Received" else "Get failed"
            refreshReceiveTile(app)
            delay(FEEDBACK_MS)
            if (token == generation.get()) {
                receiveStatus = null
                refreshReceiveTile(app)
            }
        }
    }

    fun receiveLabel(default: String): String = receiveStatus ?: default

    private fun refreshReceiveTile(context: Context) {
        TileService.requestListeningState(
            context,
            ComponentName(context, ReceiveTileService::class.java),
        )
    }

    private const val FEEDBACK_MS = 1800L
}
