package com.v2ray.ang.ui.main

import com.v2ray.ang.dto.AetherEndpoint
import com.v2ray.ang.enums.AetherTransport
import com.v2ray.ang.enums.AetherIpVersion
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.ui.mobile.main.AetherLiteProfile
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class AetherLiteProfileTest {
    @Test fun fixedMasqueOnly() {
        val profile = AetherLiteProfile.build(AetherTransport.HTTP3, AetherIpVersion.DUAL, AetherLiteProfile.GATEWAY)
        assertEquals(EConfigType.AETHER, profile.configType)
        assertEquals("masque", profile.aetherProtocol)
        assertEquals("both", profile.aetherIpVersion)
        assertEquals("h3", profile.aetherTransport)
        assertEquals("off", profile.aetherPsiphon)
        assertEquals("off", profile.aetherTor)
        assertEquals(false, profile.insecure)
        assertNull(profile.aetherCommand)
    }

    @Test fun manualBuilderDefaultsRemainCompatible() {
        val p = AetherLiteProfile.build()
        assertEquals("h2", p.aetherTransport)
        assertEquals("both", p.aetherIpVersion)
        assertEquals("cloudflareaccess.com", p.aetherMasqueSni)
        assertEquals(false, p.aetherLiteVerifyGateway)
        assertEquals("balanced", p.aetherScanMode)
        assertEquals("chrome", p.aetherFingerprint)
        assertEquals("off", p.aetherPsiphon)
    }

    @Test fun countryAppliesToCorrectHop() {
        val warp = AetherLiteProfile.build(country = "DE")
        assertEquals("DE", warp.aetherExitLoc)
        assertNull(warp.aetherPsiphonRegion)
        val chain = AetherLiteProfile.build(psiphon = true, country = "US")
        assertEquals("chain", chain.aetherPsiphon)
        assertEquals("direct", chain.aetherPsiphonMode)
        assertEquals("US", chain.aetherPsiphonRegion)
        assertEquals(true, chain.aetherPsiphonBundledList)
        assertNull(chain.aetherExitLoc)
        assertThrows(IllegalArgumentException::class.java) {
            AetherLiteProfile.build(country = "invalid")
        }
    }

    @Test fun endpointMustMatchSelectedAddressFamily() {
        val ipv4 = AetherEndpoint.of("192.0.2.1", "443")!!
        val ipv6 = AetherEndpoint.of("2001:db8::1", "443")!!
        assertTrue(AetherLiteProfile.supports(AetherIpVersion.DUAL, ipv6))
        assertFalse(AetherLiteProfile.supports(AetherIpVersion.V4, ipv6))
        assertFalse(AetherLiteProfile.supports(AetherIpVersion.V6, ipv4))
        assertThrows(IllegalArgumentException::class.java) {
            AetherLiteProfile.build(AetherTransport.HTTP2, AetherIpVersion.V4, AetherLiteProfile.GATEWAY, ipv6)
        }
        val scanned = AetherLiteProfile.build(endpoint = ipv4)
        assertNull(scanned.server)
        assertNull(scanned.serverPort)
    }

    @Test fun readyProfilesPreserveTypedSettingsAndTrustChoice() {
        val speed = AetherLiteProfile.Preset.MAXIMUM_SPEED.profile()
        val access = AetherLiteProfile.Preset.ANTI_SANCTION.profile(verifyGateway = true)
        for (profile in listOf(speed, access)) {
            assertEquals("masque", profile.aetherProtocol)
            assertEquals("h2", profile.aetherTransport)
            assertEquals("both", profile.aetherIpVersion)
            assertEquals("www.cloudflare.com", profile.aetherMasqueSni)
            assertEquals("balanced", profile.aetherScanMode)
            assertEquals("chrome", profile.aetherFingerprint)
            assertEquals(false, profile.insecure)
            assertNull(profile.server)
            assertNull(profile.serverPort)
            assertNull(profile.aetherCommand)
        }
        assertEquals(true, speed.aetherLiteVerifyGateway)
        assertEquals(true, access.aetherLiteVerifyGateway)
        assertEquals("off", speed.aetherPsiphon)
        assertNull(speed.aetherExitLoc)
        assertEquals("chain", access.aetherPsiphon)
        assertEquals("direct", access.aetherPsiphonMode)
        assertEquals("US", access.aetherPsiphonRegion)
        assertEquals(true, access.aetherPsiphonBundledList)
        assertNull(access.aetherExitLoc)
    }

    @Test fun referenceChainBlocksQuicButDoesNotBypassTheTunnel() {
        val rules = AetherLiteProfile.routingRules(true)
        assertEquals(2, rules.size)
        assertEquals("udp", rules[0].network)
        assertEquals("443", rules[0].port)
        assertEquals(com.v2ray.ang.AppConfig.TAG_BLOCKED, rules[0].outboundTag)
        assertEquals(com.v2ray.ang.AppConfig.TAG_PROXY, rules[1].outboundTag)
        assertEquals("0-65535", rules[1].port)
        assertEquals(listOf(rules[1]), AetherLiteProfile.routingRules(false))
    }

    @Test fun gatewayVerificationPropagatesToBothScanAndSession() {
        val flag = com.v2ray.ang.core.AetherCoreManager.LITE_UNVERIFIED_GATEWAY
        for (scan in listOf(false, true)) {
            val compatible = AetherLiteProfile.build()
            val pinned = AetherLiteProfile.build(verifyGateway = true)
            val legacy = AetherLiteProfile.build().apply { aetherLiteVerifyGateway = null }
            assertTrue(flag in com.v2ray.ang.core.AetherCoreManager.buildArguments(compatible, 10819, scan))
            assertFalse(flag in com.v2ray.ang.core.AetherCoreManager.buildArguments(pinned, 10819, scan))
            assertFalse(flag in com.v2ray.ang.core.AetherCoreManager.buildArguments(legacy, 10819, scan))
        }
    }

    @Test fun smartPresetRequiresPinnedGeneratedBaseline() {
        val smart = AetherLiteProfile.build(family = AetherIpVersion.V4, verifyGateway = true, smartConnect = true)
        assertEquals(true, smart.aetherLiteSmartConnect)
        assertEquals(true, smart.aetherLiteVerifyGateway)
        assertEquals("v4", smart.aetherIpVersion)
        assertThrows(IllegalArgumentException::class.java) {
            AetherLiteProfile.build(family = AetherIpVersion.V4, smartConnect = true)
        }
        assertThrows(IllegalArgumentException::class.java) {
            AetherLiteProfile.build(verifyGateway = true, smartConnect = true)
        }
    }

    @Test fun arbitraryIdentityNotAccepted() {
        assertThrows(IllegalArgumentException::class.java) {
            AetherLiteProfile.build(AetherTransport.HTTP2, AetherIpVersion.DUAL, "example.invalid")
        }
    }
}
