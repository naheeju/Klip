package com.klip.app.core.transport

import org.json.JSONException
import org.json.JSONObject

internal sealed interface ServerMessage {
    /** The laptop accepted us. [secret] is set only on first pairing. */
    data class Hello(val secret: String?) : ServerMessage

    /** Text copied on the laptop. */
    data class Text(val text: String) : ServerMessage

    /** An image follows as one binary frame. */
    data object Image : ServerMessage
    data class Ack(val hash: String, val status: String) : ServerMessage
    data class Error(val code: String, val message: String) : ServerMessage
    data object Unknown : ServerMessage
}

/** The message format from ROADMAP section 1.4. */
internal object Protocol {
    const val VERSION = 1

    const val CLOSE_REPLACED = 4001
    const val CLOSE_UNAUTHORIZED = 4401
    const val CLOSE_UNSUPPORTED_VERSION = 4426

    fun encodeHello(hello: Hello): String = JSONObject().apply {
        put("v", VERSION)
        put("type", "hello")
        put("device_id", hello.deviceId)
        put("name", hello.deviceName)
        when (val proof = hello.proof) {
            is Proof.Token -> put("token", proof.value)
            is Proof.Secret -> put("secret", proof.value)
        }
    }.toString()

    fun encodeImageHeader(length: Int): String = JSONObject().apply {
        put("v", VERSION)
        put("type", "image")
        put("len", length)
    }.toString()

    fun encodeText(text: String): String = JSONObject().apply {
        put("v", VERSION)
        put("type", "text")
        put("text", text)
    }.toString()

    fun decode(text: String): ServerMessage = try {
        val json = JSONObject(text)
        when (json.optString("type")) {
            "hello" -> ServerMessage.Hello(json.optString("secret").ifEmpty { null })
            "text" -> ServerMessage.Text(json.optString("text"))
            "image" -> ServerMessage.Image
            "ack" -> ServerMessage.Ack(json.optString("hash"), json.optString("status"))
            "error" -> ServerMessage.Error(json.optString("code"), json.optString("message"))
            else -> ServerMessage.Unknown
        }
    } catch (_: JSONException) {
        ServerMessage.Unknown
    }
}