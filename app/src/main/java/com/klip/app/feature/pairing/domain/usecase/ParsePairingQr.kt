package com.klip.app.feature.pairing.domain.usecase

import com.klip.app.feature.pairing.domain.model.PairingPayload
import java.net.URI
import java.net.URISyntaxException
import java.net.URLDecoder

/** Turns the text of a scanned QR code (or a pasted link) into a [PairingPayload]. */
class ParsePairingQr {

    sealed interface Result {
        data class Success(val payload: PairingPayload) : Result
        data class Failure(val reason: Reason) : Result
    }

    enum class Reason { NotKlipLink, UnsupportedVersion, InvalidHost, InvalidPort, InvalidFingerprint, MissingToken }

    operator fun invoke(raw: String): Result {
        val uri = try {
            URI(raw.trim())
        } catch (_: URISyntaxException) {
            return fail(Reason.NotKlipLink)
        }
        if (!uri.scheme.equals("klip", ignoreCase = true) || uri.host != "pair") {
            return fail(Reason.NotKlipLink)
        }

        val q = query(uri.rawQuery.orEmpty())
        if (q["v"] != "1") return fail(Reason.UnsupportedVersion)

        val host = q["h"].orEmpty()
        if (!HOST.matches(host)) return fail(Reason.InvalidHost)

        val port = q["p"]?.toIntOrNull()
        if (port == null || port !in 1..65535) return fail(Reason.InvalidPort)

        val fingerprint = q["fp"].orEmpty().lowercase()
        if (!FINGERPRINT.matches(fingerprint)) return fail(Reason.InvalidFingerprint)

        val token = q["t"].orEmpty()
        if (token.isBlank()) return fail(Reason.MissingToken)

        val name = q["n"]?.takeIf { it.isNotBlank() } ?: "laptop"
        return Result.Success(PairingPayload(host, port, fingerprint, token, name))
    }

    private fun fail(reason: Reason) = Result.Failure(reason)

    private fun query(raw: String): Map<String, String> = raw.split('&')
        .filter { it.isNotEmpty() }
        .associate { pair ->
            val i = pair.indexOf('=')
            val key = if (i < 0) pair else pair.substring(0, i)
            val value = if (i < 0) "" else pair.substring(i + 1)
            URLDecoder.decode(key, "UTF-8") to URLDecoder.decode(value, "UTF-8")
        }

    private companion object {
        val HOST = Regex("^[A-Za-z0-9.:%\\-\\[\\]]{1,253}$")
        val FINGERPRINT = Regex("^[0-9a-f]{64}$")
    }
}