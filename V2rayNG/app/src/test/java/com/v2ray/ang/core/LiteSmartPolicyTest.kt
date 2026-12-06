package com.v2ray.ang.core

import com.v2ray.ang.enums.AetherIpVersion
import com.v2ray.ang.ui.mobile.main.AetherLiteProfile
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class LiteSmartPolicyTest {
    private val baseline = AetherCoreManager.buildArguments(
        AetherLiteProfile.build(family = AetherIpVersion.V4, verifyGateway = true, smartConnect = true), 10819)

    @Test fun allCandidatesPreserveBindingAndPinning() {
        assertTrue(LiteSmartPolicy.supports(baseline))
        for (profile in LiteSmartProfile.entries) {
            val args = LiteSmartPolicy.arguments(baseline, profile)
            assertTrue("--h2" in args)
            assertTrue("--tls-verify" in args)
            assertFalse("--lite-unverified-gateway" in args)
            assertFalse("--no-data-check" in args)
            assertFalse("--route-direct" in args)
            assertFalse("--tls-ciphers" in args)
            assertEquals(1, args.count { it == "--protocol" })
            assertEquals(1, args.count { it == "--ip" })
            assertEquals(1, args.count { it == "--scan" })
            assertEquals(baseline[baseline.indexOf("--bind") + 1], args[args.indexOf("--bind") + 1])
            assertEquals(profile.protocol, args[args.indexOf("--protocol") + 1])
            assertEquals(profile.family, args[args.indexOf("--ip") + 1])
            assertEquals(profile.scan, args[args.indexOf("--scan") + 1])
        }
        assertTrue("--perf" in LiteSmartPolicy.arguments(baseline, LiteSmartProfile.A11))
        assertTrue("--quick-reconnect" in LiteSmartPolicy.arguments(baseline, LiteSmartProfile.A11))
        assertTrue("--no-quick-reconnect" in LiteSmartPolicy.arguments(baseline, LiteSmartProfile.C04))
        assertTrue("--mim-scan" in LiteSmartPolicy.arguments(baseline, LiteSmartProfile.C03))
    }

    @Test fun watchdogRotationIsBoundedToFourPinnedCandidates() {
        assertEquals(LiteSmartProfile.C04, LiteSmartProfile.A11.next())
        assertEquals(LiteSmartProfile.T06, LiteSmartProfile.C04.next())
        assertEquals(LiteSmartProfile.C03, LiteSmartProfile.T06.next())
        assertEquals(LiteSmartProfile.A11, LiteSmartProfile.C03.next())
    }

    @Test fun incompatibleModesAreRefused() {
        for (flag in listOf("--lite-unverified-gateway", "--route-direct", "--psiphon", "--no-data-check",
            "--exit-loc", "--ech", "--peer", "--h3")) {
            assertFalse(LiteSmartPolicy.supports(baseline + flag))
            assertThrows(IllegalArgumentException::class.java) {
                LiteSmartPolicy.arguments(baseline + flag, LiteSmartProfile.A11)
            }
        }
    }
}
