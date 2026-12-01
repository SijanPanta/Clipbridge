package com.clipbridge.app.network

import android.content.Context
import com.clipbridge.app.data.BridgeException
import com.clipbridge.app.data.DeviceStore
import com.clipbridge.app.data.NotPairedException
import com.clipbridge.app.data.PairedDevice

class SyncRepository(context: Context) {
    private val deviceStore = DeviceStore(context)
    private val api = BridgeApi()

    fun pairedDevice(): PairedDevice? = deviceStore.load()

    fun isPaired(): Boolean = pairedDevice() != null

    fun forget() = deviceStore.clear()

    fun save(device: PairedDevice) = deviceStore.save(device)

    suspend fun send(text: String) {
        val device = pairedDevice() ?: throw NotPairedException()
        if (text.isEmpty()) throw BridgeException("Clipboard is empty")
        api.sendClipboard(device, text)
    }

    suspend fun receive(): String {
        val device = pairedDevice() ?: throw NotPairedException()
        val payload = api.getClipboard(device)
        if (payload.type != "text") throw BridgeException("Unsupported clipboard type")
        return payload.text
    }
}
