package com.v2ray.ang.service

/** Pure state machine. The monitor serializes every operation with its existing lock. */
internal class UpstreamTracker<T : Any> {
    enum class Availability { INITIAL, UNCHANGED, HANDOVER }
    var current: T? = null
        private set
    private var seenNetwork = false

    fun available(network: T): Availability {
        if (current == network) return Availability.UNCHANGED
        val change = if (seenNetwork) Availability.HANDOVER else Availability.INITIAL
        current = network
        seenNetwork = true
        return change
    }

    /** Ignore the loss of a superseded network. Retain history across a real outage. */
    fun lost(network: T): Boolean {
        if (current != network) return false
        current = null
        return true
    }

    fun reset() {
        current = null
        seenNetwork = false
    }
}
