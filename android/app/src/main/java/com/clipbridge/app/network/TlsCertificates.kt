package com.clipbridge.app.network

import java.security.MessageDigest
import java.security.cert.Certificate
import java.security.cert.X509Certificate
import java.util.Locale
import javax.net.ssl.X509TrustManager

internal fun certificateFingerprint(certificate: Certificate): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(certificate.encoded)
    return digest.joinToString("") { String.format(Locale.US, "%02X", it.toInt() and 0xFF) }.take(16)
}

class CapturingTrustManager : X509TrustManager {
    @Volatile
    var certificate: X509Certificate? = null
        private set

    override fun checkClientTrusted(
        chain: Array<out X509Certificate>?,
        authType: String?,
    ) = Unit

    override fun checkServerTrusted(
        chain: Array<out X509Certificate>?,
        authType: String?,
    ) {
        certificate = chain?.firstOrNull()
    }

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}

class PinnedTrustManager(private val fingerprint: String) : X509TrustManager {
    override fun checkClientTrusted(
        chain: Array<out X509Certificate>?,
        authType: String?,
    ) = Unit

    override fun checkServerTrusted(
        chain: Array<out X509Certificate>?,
        authType: String?,
    ) {
        val certificate = chain?.firstOrNull() ?: throw IllegalArgumentException("Missing certificate")
        val actual = certificateFingerprint(certificate)
        if (!actual.equals(fingerprint, ignoreCase = true)) {
            throw IllegalArgumentException(
                "Certificate fingerprint mismatch: expected $fingerprint, got $actual",
            )
        }
    }

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}
