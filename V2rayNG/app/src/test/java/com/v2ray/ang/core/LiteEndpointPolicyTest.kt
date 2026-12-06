package com.v2ray.ang.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class LiteEndpointPolicyTest {
    @Test fun migratedScanDoesNotForceBrokenPeer() {
        val expected = listOf("--protocol", "masque", "--ip", "both", "--h2", "--quick-reconnect", "--upstream", "socks5://127.0.0.1:10822")
        assertEquals(expected, LiteEndpointPolicy.automaticArguments(expected.take(5) + listOf("--peer", "192.0.2.1:443") + expected.drop(5)))
        assertEquals(expected, LiteEndpointPolicy.automaticArguments(expected + "--peer=[2001:db8::1]:443"))
        assertEquals(expected, LiteEndpointPolicy.automaticArguments(expected))
    }

    @Test fun everyGeneratedStartAndRecoveryScansFreshWithoutAForcedPeer() {
        val retained = listOf("--protocol", "masque", "--scan", "balanced", "--ip", "both", "--h2",
            "--masque-sni", "www.cloudflare.com", "--tls-verify", "--psiphon",
            "--psiphon-bind", "127.0.0.1:10819", "--psiphon-mode", "direct", "--psiphon-region", "US",
            "--upstream", "socks5://127.0.0.1:10822")
        val old = retained + listOf("--peer", "192.0.2.1:443", "--quick-reconnect")
        val fresh = LiteEndpointPolicy.freshScanArguments(old)
        assertEquals(retained + "--no-quick-reconnect", fresh)
        assertEquals(fresh, LiteEndpointPolicy.freshScanArguments(fresh))
        assertEquals(fresh, LiteEndpointPolicy.freshScanArguments(retained + "--peer=192.0.2.1:443"))
    }

    @Test fun chainedWarmUpAllowsSecondaryStartupWithoutChangingOrdinaryTimeout() {
        assertEquals(90_000L, LiteEndpointPolicy.warmUpMs(false))
        assertEquals(300_000L, LiteEndpointPolicy.warmUpMs(true))
    }

    @Test fun malformedLegacyFlagDoesNotSwallowTheNextOption() {
        assertEquals(listOf("--h2", "--quick-reconnect"), LiteEndpointPolicy.automaticArguments(listOf("--h2", "--peer", "--quick-reconnect")))
    }
}
