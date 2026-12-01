package com.clipbridge.app

import com.clipbridge.app.data.ClipboardPayload
import com.clipbridge.app.data.PairedDevice
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class ModelTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun pairedDeviceRoundTrip() {
        val device =
            PairedDevice(
                id = "phone-1",
                remoteDeviceId = "pc-1",
                name = "Desk PC",
                host = "192.168.1.20",
                port = 8787,
                fingerprint = "ABCDEF0123456789",
            )

        val encoded = json.encodeToString(device)
        val decoded = json.decodeFromString<PairedDevice>(encoded)

        assertEquals(device, decoded)
    }

    @Test
    fun clipboardPayloadAlwaysEncodesType() {
        val encoded = json.encodeToString(ClipboardPayload(type = "text", text = "hello pc"))
        val obj = json.parseToJsonElement(encoded).jsonObject

        assertEquals("text", obj["type"]?.jsonPrimitive?.content)
        assertEquals("hello pc", obj["text"]?.jsonPrimitive?.content)
    }
}
