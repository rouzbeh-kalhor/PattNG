package com.v2ray.ang.security

/** Bounds background probe work without weakening transport authentication. */
internal object ProbeBudget {
    const val PREF_LOW_POWER = "pattng_probe_low_power_v1"
    private val pattern = Regex("([1-9][0-9]*)(ms|s|m|h)")

    private fun millis(value: String?): Long? {
        val match = pattern.matchEntire(value?.trim().orEmpty()) ?: return null
        val amount = match.groupValues[1].toLongOrNull() ?: return null
        val scale = when (match.groupValues[2]) {
            "ms" -> 1L
            "s" -> 1_000L
            "m" -> 60_000L
            "h" -> 3_600_000L
            else -> return null
        }
        return if (amount > Long.MAX_VALUE / scale) Long.MAX_VALUE else amount * scale
    }

    fun duration(value: String?, fallback: String, timeout: Boolean = false): String {
        val min = if (timeout) 3_000L else 10_000L
        val max = if (timeout) 30_000L else 1_800_000L
        val ms = (millis(value) ?: requireNotNull(millis(fallback))).coerceIn(min, max)
        return "${(ms + 999L) / 1_000L}s"
    }

    fun sampling(value: String?, fallback: Int = 2): Int =
        (value?.trim()?.toIntOrNull() ?: fallback).coerceIn(1, 8)

    fun smartInterval(lowPower: Boolean): String = if (lowPower) "180s" else "60s"
}
