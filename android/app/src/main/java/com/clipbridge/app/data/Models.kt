package com.clipbridge.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class DeviceInfo(
    @SerialName("deviceId") val deviceId: String,
    val name: String,
    val version: Int,
    val fingerprint: String,
)

@Serializable
data class ClipboardPayload(
    val type: String,
    val text: String,
    @SerialName("deviceId") val deviceId: String = "",
    val timestamp: String = "",
)

@Serializable
data class ClipboardResponse(
    val type: String,
    val text: String,
    @SerialName("deviceId") val deviceId: String,
    val timestamp: String = "",
)

@Serializable
data class ErrorResponse(
    val error: String? = null,
)

@Serializable
data class PairedDevice(
    val id: String,
    @SerialName("deviceId") val remoteDeviceId: String,
    val name: String,
    val host: String,
    val port: Int,
    val fingerprint: String,
)

data class DiscoveredDevice(
    val key: String,
    val name: String,
    val host: String,
    val port: Int,
    val fingerprint: String,
    @SerialName("deviceId") val deviceId: String,
)

open class BridgeException(message: String) : Exception(message)

class NotPairedException : BridgeException("No PC is paired")
