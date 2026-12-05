package com.v2ray.ang.core

/** Time is monotonic. A positive probe resets the failure streak and retry backoff. */
internal class LiteHealthPolicy {
    var failures = 0
        private set
    private var retries = 0
    private var retryAfter = 0L

    fun healthy() {
        failures = 0
        retries = 0
        retryAfter = 0L
    }

    fun failed(now: Long, dead: Boolean): Boolean {
        failures = (failures + 1).coerceAtMost(3)
        return (dead || failures >= 3) && now >= retryAfter
    }

    fun claimed(now: Long) {
        retryAfter = now + (30_000L shl retries.coerceAtMost(3))
        retries = (retries + 1).coerceAtMost(3)
        failures = 0
    }
}
