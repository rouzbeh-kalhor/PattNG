package com.v2ray.ang.core

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class LiteHealthPolicyTest {
    @Test fun transientFailuresDoNotReload() {
        val p = LiteHealthPolicy()
        assertFalse(p.failed(0, false))
        assertFalse(p.failed(30_000, false))
        assertTrue(p.failed(60_000, false))
        p.healthy()
        assertFalse(p.failed(90_000, false))
    }

    @Test fun deadCoreRecoveryIsRateLimited() {
        val p = LiteHealthPolicy()
        assertTrue(p.failed(0, true))
        p.claimed(0)
        assertFalse(p.failed(29_999, true))
        assertTrue(p.failed(30_000, true))
        p.claimed(30_000)
        assertFalse(p.failed(89_999, true))
        assertTrue(p.failed(90_000, true))
        p.healthy()
        assertTrue(p.failed(90_001, true))
    }
}
