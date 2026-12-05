package com.v2ray.ang.service

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class UpstreamTrackerTest {
    @Test fun oldNetworkLossDoesNotClearNewNetwork() {
        val state = UpstreamTracker<String>()
        assertEquals(UpstreamTracker.Availability.INITIAL, state.available("cellular"))
        assertEquals(UpstreamTracker.Availability.HANDOVER, state.available("wifi"))
        assertFalse(state.lost("cellular"))
        assertEquals("wifi", state.current)
        assertEquals(UpstreamTracker.Availability.UNCHANGED, state.available("wifi"))
    }

    @Test fun reconnectAfterCompleteOutageRequestsHandover() {
        val state = UpstreamTracker<Int>()
        state.available(1)
        assertTrue(state.lost(1))
        assertNull(state.current)
        assertEquals(UpstreamTracker.Availability.HANDOVER, state.available(1))
        assertTrue(state.lost(1))
        assertEquals(UpstreamTracker.Availability.HANDOVER, state.available(2))
    }

    @Test fun resetStartsNewSessionWithoutSpuriousReload() {
        val state = UpstreamTracker<Int>()
        assertFalse(state.lost(1))
        state.available(1)
        state.reset()
        assertNull(state.current)
        assertEquals(UpstreamTracker.Availability.INITIAL, state.available(2))
    }
}
