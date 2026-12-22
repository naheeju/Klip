package com.klip.app.core.transport

import android.annotation.SuppressLint
import okhttp3.OkHttpClient
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

/** The laptop presented a certificate other than the one we paired with. */
class PinMismatchException(message: String) : CertificateException(message)

/**
 * Trusts exactly one certificate: the one whose SHA-256 matches [fingerprint].
 *
 * The laptop's certificate is self-signed and has no hostname, so the usual
 * chain and hostname checks cannot apply. The pin replaces them: whoever holds
 * the matching certificate (and its key) is the laptop we paired with.
 */
internal fun OkHttpClient.pinnedTo(fingerprint: String): OkHttpClient {
    val trust = FingerprintTrustManager(fingerprint.lowercase())
    val context = SSLContext.getInstance("TLS").apply {
        init(null, arrayOf(trust), SecureRandom())
    }
    return newBuilder()
        .sslSocketFactory(context.socketFactory, trust)
        .hostnameVerifier { _, _ -> true } // the pin binds identity, not the hostname
        .build()
}

internal fun Throwable.isPinMismatch(): Boolean =
    generateSequence(this) { it.cause }.any { it is PinMismatchException }

@SuppressLint("CustomX509TrustManager")
private class FingerprintTrustManager(private val expected: String) : X509TrustManager {
    override fun checkClientTrusted(chain: Array<X509Certificate>?, authType: String?) {
        throw CertificateException("client certificates are not used")
    }

    override fun checkServerTrusted(chain: Array<X509Certificate>?, authType: String?) {
        val leaf = chain?.firstOrNull() ?: throw CertificateException("empty certificate chain")
        val actual = MessageDigest.getInstance("SHA-256").digest(leaf.encoded)
            .joinToString("") { "%02x".format(it) }
        if (!MessageDigest.isEqual(actual.toByteArray(), expected.toByteArray())) {
            throw PinMismatchException("certificate does not match the paired laptop")
        }
    }

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}