package com.v2ray.ang.security

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ProbeBudgetTest {
    @Test fun durationBoundsAndMalformedInputs() {
        assertEquals("180s", ProbeBudget.duration(null, "3m"))
        assertEquals("10s", ProbeBudget.duration("1ms", "3m"))
        assertEquals("1800s", ProbeBudget.duration("1h", "3m"))
        assertEquals("1800s", ProbeBudget.duration("9223372036854775807h", "3m"))
        assertEquals("180s", ProbeBudget.duration("99999999999999999999999999999h", "3m"))
        assertEquals("300s", ProbeBudget.duration("oops", "5m"))
        assertEquals("3s", ProbeBudget.duration("1s", "30s", true))
        assertEquals("30s", ProbeBudget.duration("60s", "30s", true))
        assertEquals("16s", ProbeBudget.duration("15001ms", "30s"))
    }
    @Test fun boundedSamplingAndPowerProfiles() {
        assertEquals(1, ProbeBudget.sampling("0"))
        assertEquals(8, ProbeBudget.sampling("100"))
        assertEquals(2, ProbeBudget.sampling("x"))
        assertEquals("60s", ProbeBudget.smartInterval(false))
        assertEquals("180s", ProbeBudget.smartInterval(true))
    }
}
