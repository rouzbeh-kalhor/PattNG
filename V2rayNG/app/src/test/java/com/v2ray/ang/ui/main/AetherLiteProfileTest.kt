package com.v2ray.ang.ui.main

import com.v2ray.ang.dto.AetherEndpoint
import com.v2ray.ang.enums.AetherTransport
import com.v2ray.ang.enums.AetherIpVersion
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.ui.mobile.main.AetherLiteProfile
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class AetherLiteProfileTest {
    @Test fun fixedAuthenticatedMasqueOnly() {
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

    @Test fun defaultMatchesDeviceSelection() {
        val p = AetherLiteProfile.build()
        assertEquals("h2", p.aetherTransport)
        assertEquals("both", p.aetherIpVersion)
        assertEquals("cloudflareaccess.com", p.aetherMasqueSni)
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

    @Test fun arbitraryIdentityNotAccepted() {
        assertThrows(IllegalArgumentException::class.java) {
            AetherLiteProfile.build(AetherTransport.HTTP2, AetherIpVersion.DUAL, "example.invalid")
        }
    }
}
