package com.clipbridge.app.network

import com.clipbridge.app.data.BridgeException
import com.clipbridge.app.data.ClipboardPayload
import com.clipbridge.app.data.ClipboardResponse
import com.clipbridge.app.data.DeviceInfo
import com.clipbridge.app.data.ErrorResponse
import com.clipbridge.app.data.PairedDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

class BridgeApi {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun probe(
        host: String,
        port: Int,
        discoveredFingerprint: String? = null,
    ): DeviceInfo =
        withContext(Dispatchers.IO) {
            val trustManager = CapturingTrustManager()
            val request = Request.Builder().url("${baseUrl(host, port)}/info").build()
            buildClient(trustManager).newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw failure(response.code, body)
                }
                val info = json.decodeFromString<DeviceInfo>(body)
                val actual = trustManager.certificate?.let(::certificateFingerprint)
                if (actual == null) {
                    throw BridgeException("Could not read the PC certificate")
                }
                if (!actual.equals(info.fingerprint, ignoreCase = true)) {
                    val details =
                        buildString {
                            append("PC reports ${info.fingerprint}, TLS certificate is $actual")
                            if (discoveredFingerprint != null) {
                                append(", discovery shows $discoveredFingerprint")
                            }
                        }
                    throw BridgeException("Certificate fingerprint mismatch: $details")
                }
                info
            }
        }

    suspend fun getClipboard(device: PairedDevice): ClipboardResponse =
        withContext(Dispatchers.IO) {
            val request = Request.Builder().url("${baseUrl(device.host, device.port)}/clipboard").get().build()
            pinnedClient(device).newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw failure(response.code, body)
                }
                json.decodeFromString<ClipboardResponse>(body)
            }
        }

    suspend fun sendClipboard(
        device: PairedDevice,
        text: String,
    ) = withContext(Dispatchers.IO) {
        val payload = json.encodeToString(ClipboardPayload(type = "text", text = text))
        val request =
            Request.Builder()
                .url("${baseUrl(device.host, device.port)}/clipboard")
                .put(payload.toRequestBody(jsonMediaType))
                .build()
        pinnedClient(device).newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw failure(response.code, response.body?.string().orEmpty())
            }
        }
    }

    private fun pinnedClient(device: PairedDevice): OkHttpClient = buildClient(PinnedTrustManager(device.fingerprint))

    private fun baseUrl(
        host: String,
        port: Int,
    ): String {
        require(host.isNotBlank()) { "Host is required" }
        require(host.none { it == '/' || it.isWhitespace() }) { "Invalid host" }
        require(port in 1..65535) { "Invalid port" }
        val formattedHost = if (host.contains(":")) "[$host]" else host
        return "https://$formattedHost:$port/api/v1"
    }

    private fun failure(
        code: Int,
        body: String,
    ): BridgeException {
        val message = runCatching { json.decodeFromString<ErrorResponse>(body).error }.getOrNull()
        return BridgeException(message ?: "Request failed with HTTP $code")
    }

    private fun buildClient(trustManager: X509TrustManager): OkHttpClient {
        val sslContext = SSLContext.getInstance("TLS")
        sslContext.init(null, arrayOf(trustManager), null)
        return OkHttpClient.Builder()
            .sslSocketFactory(sslContext.socketFactory, trustManager)
            .hostnameVerifier { _, _ -> true }
            .connectTimeout(5, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }
}
