package com.v2ray.ang.ui.mobile.main

import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.AetherEndpoint
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.dto.entities.RulesetItem
import com.v2ray.ang.enums.*
import java.util.Locale

internal object AetherLiteProfile {
    const val GUID = AppConfig.LITE_PROFILE_GUID
    const val GATEWAY = "consumer-masque.cloudflareclient.com"
    const val ALTERNATE_GATEWAY = "cloudflareaccess.com"
    const val WEB_GATEWAY = "www.cloudflare.com"
    val GATEWAYS = listOf(ALTERNATE_GATEWAY, GATEWAY, WEB_GATEWAY)
    val countries = Locale.getISOCountries().toSet()

    enum class Preset(val gateway: String, val psiphon: Boolean, val country: String) {
        MAXIMUM_SPEED(AetherLiteProfile.WEB_GATEWAY, false, ""),
        ANTI_SANCTION(AetherLiteProfile.WEB_GATEWAY, true, "US");

        val transport = AetherTransport.HTTP2
        val family = AetherIpVersion.DUAL
        val scanMode = AetherScanMode.BALANCED

        fun profile(verifyGateway: Boolean = true): ProfileItem = AetherLiteProfile.build(
            transport = transport, family = family, gateway = gateway,
            scanMode = scanMode, psiphon = psiphon, country = country, verifyGateway = verifyGateway,
        )
    }

    /** Match the reference chain's QUIC policy without copying its direct Internet bypasses. */
    fun routingRules(psiphon: Boolean): MutableList<RulesetItem> = mutableListOf<RulesetItem>().apply {
        if (psiphon) add(RulesetItem(id = "lite-chain-quic-block", remarks = "Block UDP/443 in Psiphon chain",
            port = "443", network = "udp", outboundTag = AppConfig.TAG_BLOCKED))
        add(RulesetItem(id = "lite-global", remarks = "All traffic through MASQUE",
            port = "0-65535", outboundTag = AppConfig.TAG_PROXY))
    }

    fun supports(family: AetherIpVersion, endpoint: AetherEndpoint): Boolean =
        when (family) {
            AetherIpVersion.V4 -> ':' !in endpoint.host
            AetherIpVersion.V6 -> ':' in endpoint.host
            AetherIpVersion.DUAL -> true
        }

    fun build(
        transport: AetherTransport = AetherTransport.HTTP2,
        family: AetherIpVersion = AetherIpVersion.DUAL,
        gateway: String = ALTERNATE_GATEWAY,
        endpoint: AetherEndpoint? = null,
        scanMode: AetherScanMode = AetherScanMode.BALANCED,
        psiphon: Boolean = false,
        country: String = "",
        verifyGateway: Boolean = false,
        smartConnect: Boolean = false,
    ): ProfileItem {
        require(gateway in GATEWAYS)
        require(country.isEmpty() || country in countries)
        require(endpoint == null || supports(family, endpoint))
        require(!smartConnect || (verifyGateway && transport == AetherTransport.HTTP2 &&
            family == AetherIpVersion.V4 && gateway == ALTERNATE_GATEWAY &&
            scanMode == AetherScanMode.BALANCED && !psiphon && country.isEmpty()))
        return ProfileItem.create(EConfigType.AETHER).apply {
            remarks = "Aether Lite"
            aetherProtocol = AetherProtocol.MASQUE.type
            aetherTransport = transport.type
            aetherIpVersion = family.type
            aetherScanMode = scanMode.type
            aetherFingerprint = AetherFingerprint.CHROME.type
            aetherMasqueSni = gateway
            aetherLiteVerifyGateway = verifyGateway
            aetherLiteSmartConnect = smartConnect
            aetherPsiphon = if (psiphon) AetherPsiphon.CHAIN.type else AetherPsiphon.OFF.type
            aetherPsiphonMode = AetherPsiphonMode.DIRECT.type
            aetherPsiphonBundledList = true
            aetherPsiphonRegion = country.takeIf { psiphon && it.isNotEmpty() }
            // WARP country is a filter, not an instruction to Cloudflare to assign a country.
            // A chained Psiphon country applies to the final exit, not the inner WARP tunnel.
            aetherExitLoc = country.takeIf { !psiphon && it.isNotEmpty() }
            aetherTor = AetherTor.OFF.type
            aetherEch = false
            aetherFragment = false
            aetherCommand = null
            insecure = false
            // An auto-scanned candidate is not a user-pinned peer. Leaving these empty lets
            // the native verified cache and gateway-strike/rescan logic actually run.
            server = null
            serverPort = null
        }
    }
}
