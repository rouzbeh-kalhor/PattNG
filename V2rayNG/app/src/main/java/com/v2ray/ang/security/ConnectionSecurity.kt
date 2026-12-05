package com.v2ray.ang.security

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.util.ArrayDeque

/** Source-level checks, not a substitute for testing the native core's wire behavior. */
internal object ConnectionSecurity {
    const val PREF_STRICT = "pattng_security_strict_v1"
    const val MAX_CONFIG_CHARS = 4 * 1024 * 1024
    private const val MAX_DEPTH = 64
    private const val MAX_NODES = 100_000

    enum class Problem { MALFORMED, TOO_COMPLEX, INSECURE_CERTIFICATE, UNSUPPORTED_STRICT_CONFIG }

    private fun JsonObject.string(name: String): String? =
        get(name)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString

    fun inspect(content: String, strict: Boolean = false): Problem? {
        if (content.isBlank() || content.length > MAX_CONFIG_CHARS) return Problem.TOO_COMPLEX
        val root = try {
            JsonParser.parseString(content).takeIf { it.isJsonObject }?.asJsonObject
                ?: return Problem.MALFORMED
        } catch (_: RuntimeException) {
            return Problem.MALFORMED
        } catch (_: StackOverflowError) {
            return Problem.TOO_COMPLEX
        }
        val stack = ArrayDeque<Pair<JsonElement, Int>>()
        stack.add(root to 0)
        var nodes = 0
        while (stack.isNotEmpty()) {
            val (node, depth) = stack.removeLast()
            if (++nodes > MAX_NODES || depth > MAX_DEPTH) return Problem.TOO_COMPLEX
            when {
                node.isJsonObject -> {
                    for ((key, value) in node.asJsonObject.entrySet()) {
                        if (key.equals("allowInsecure", ignoreCase = true) && !value.isJsonNull) {
                            if (!value.isJsonPrimitive || !value.asJsonPrimitive.isBoolean || value.asBoolean) {
                                return Problem.INSECURE_CERTIFICATE
                            }
                        }
                        if (stack.size >= MAX_NODES) return Problem.TOO_COMPLEX
                        stack.add(value to depth + 1)
                    }
                }
                node.isJsonArray -> node.asJsonArray.forEach {
                    if (stack.size >= MAX_NODES) return Problem.TOO_COMPLEX
                    stack.add(it to depth + 1)
                }
            }
        }
        if (strict && !strictShape(root)) return Problem.UNSUPPORTED_STRICT_CONFIG
        return null
    }

    private fun strictShape(root: JsonObject): Boolean {
        if (root.has("aetherCommand") && !root.get("aetherCommand").isJsonNull) return false
        val inbounds = root.get("inbounds")?.takeIf { it.isJsonArray }?.asJsonArray ?: return false
        if (inbounds.size() != 1) return false
        val tun = inbounds[0].takeIf { it.isJsonObject }?.asJsonObject ?: return false
        if (tun.string("protocol") != "tun" || tun.string("tag") != "tun") return false
        val outbounds = root.get("outbounds")?.takeIf { it.isJsonArray }?.asJsonArray ?: return false
        if (outbounds.size() == 0) return false
        var encrypted = false
        for (element in outbounds) {
            val outbound = element.takeIf { it.isJsonObject }?.asJsonObject ?: return false
            when (outbound.string("protocol")) {
                "blackhole", "dns" -> Unit
                "wireguard" -> encrypted = true
                "vmess", "vless", "trojan", "shadowsocks", "socks", "http", "hysteria", "hysteria2", "masque" -> {
                    val stream = outbound.get("streamSettings")?.takeIf { it.isJsonObject }?.asJsonObject ?: return false
                    if (stream.string("security") !in setOf("tls", "reality")) return false
                    encrypted = true
                }
                else -> return false
            }
        }
        return encrypted
    }
}
