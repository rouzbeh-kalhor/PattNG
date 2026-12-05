package com.v2ray.ang.core

/** v0.1/v0.2 saved a scan result as a forced peer. Only the dedicated generated Lite profile
 * uses this migration; explicit peers in normal PattNG or custom commands retain their meaning. */
internal object LiteEndpointPolicy {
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
