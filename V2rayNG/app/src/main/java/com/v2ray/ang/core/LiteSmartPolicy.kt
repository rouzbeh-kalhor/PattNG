package com.v2ray.ang.core

/** Provisional candidates derived from the Windows full-suite measurements. */
internal enum class LiteSmartProfile(val protocol: String, val family: String, val scan: String, val perf: String?) {
    A11("masque", "v4", "balanced", "low"),
    C04("gool", "both", "verified", null),
    T06("gool", "both", "balanced", null),
    C03("mim", "both", "verified", null);

    fun next(): LiteSmartProfile = entries[(ordinal + 1) % entries.size]
}

/** Only rewrites the explicitly selected, pinned, generated H2 profile. Never adds direct routing. */
internal object LiteSmartPolicy {
    private val values = setOf("--protocol", "--ip", "--scan", "--perf", "--masque-sni", "--tls-ciphers",
        "--tls13-ciphers", "--tls-groups", "--tls-key-shares", "--tls-sigalgs", "--tls-cert-compression",
        "--tls-alps", "--tls-trust-anchors", "--tls-server-padding", "--stats-secs")
    private val flags = setOf("--tls-verify", "--h2", "--http2", "--quick-reconnect", "--no-quick-reconnect",
        "--enable-grease-sigalgs", "--disable-grease", "--enable-ech-grease", "--disable-ocsp-stapling",
        "--disable-sct", "--disable-session-ticket", "--disable-extension-permutation", "--stats")
    private val forbidden = setOf("--lite-unverified-gateway", "--no-data-check", "--insecure", "--peer",
        "--h2-peer", "--gool-peer", "--mim-scan", "--wiw-scan", "--gool-classic", "--h3", "--quic",
        "--tor", "--tor-only", "--tor-reverse", "--psiphon", "--psiphon-only", "--psiphon-reverse",
        "--exit-loc", "--fragment", "--ech", "--route-direct", "--routes", "--mim-inner", "--mim-outer",
        "--wiw-inner", "--wiw-outer")

    private fun value(args: List<String>, option: String): String? {
        val index = args.lastIndexOf(option)
        return if (index >= 0) args.getOrNull(index + 1) else null
    }

    fun supports(args: List<String>): Boolean =
        value(args, "--protocol") == "masque" && value(args, "--ip") == "v4" &&
            value(args, "--scan") == "balanced" && value(args, "--masque-sni") == "cloudflareaccess.com" &&
            "--h2" in args && args.none { it.substringBefore('=') in forbidden }

    fun arguments(args: List<String>, profile: LiteSmartProfile): List<String> {
        require(supports(args)) { "Smart profile requires generated H2/IPv4 settings" }
        return buildList {
            var i = 0
            while (i < args.size) {
                val arg = args[i++]
                when {
                    arg in values -> {
                        require(i < args.size && !args[i].startsWith("--")) { "Missing option value" }
                        i++
                    }
                    arg in flags -> Unit
                    else -> add(arg)
                }
            }
            addAll(listOf("--protocol", profile.protocol, "--ip", profile.family, "--scan", profile.scan,
                "--h2", "--masque-sni", "cloudflareaccess.com", "--tls-verify", "--stats", "--stats-secs", "30"))
            profile.perf?.let { addAll(listOf("--perf", it)) }
            if (profile == LiteSmartProfile.A11) add("--quick-reconnect") else add("--no-quick-reconnect")
            if (profile == LiteSmartProfile.C03) add("--mim-scan")
        }
    }
}
