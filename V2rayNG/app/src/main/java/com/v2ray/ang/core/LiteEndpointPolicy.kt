package com.v2ray.ang.core

/** v0.1/v0.2 saved a scan result as a forced peer. Only the dedicated generated Lite profile
 * uses this migration; explicit peers in normal PattNG or custom commands retain their meaning. */
internal object LiteEndpointPolicy {
    /**
     * Native lastconn may be saved before the data plane has validated. Never let a generated
     * Lite start or watchdog reload be pinned to that unproven candidate. Inside the same native
     * session Aether still retries a live peer and temporarily excludes repeatedly failed peers.
     */
    fun freshScanArguments(arguments: List<String>): List<String> =
        automaticArguments(arguments).filterNot {
            it == "--quick-reconnect" || it == "--no-quick-reconnect"
        } + "--no-quick-reconnect"

    /** A nested client needs time after its carrier becomes available. Dead children recover immediately. */
    fun warmUpMs(psiphon: Boolean): Long = if (psiphon) 300_000L else 90_000L

    fun automaticArguments(arguments: List<String>): List<String> = buildList {
        var index = 0
        while (index < arguments.size) {
            val arg = arguments[index++]
            if (arg == "--peer") {
                if (index < arguments.size && !arguments[index].startsWith("--")) index++
            } else if (!arg.startsWith("--peer=")) {
                add(arg)
            }
        }
    }
}
