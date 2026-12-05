package com.v2ray.ang.ui.mobile.main

import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.AetherEndpoint
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.enums.*
import java.util.Locale

internal object AetherLiteProfile {
    const val GUID = AppConfig.LITE_PROFILE_GUID
    const val GATEWAY = "consumer-masque.cloudflareclient.com"
    const val ALTERNATE_GATEWAY = "cloudflareaccess.com"
    const val WEB_GATEWAY = "www.cloudflare.com"
    val GATEWAYS = listOf(ALTERNATE_GATEWAY, GATEWAY, WEB_GATEWAY)
    val countries = Locale.getISOCountries().toSet()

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
    ): ProfileItem {
        require(gateway in GATEWAYS)
        require(country.isEmpty() || country in countries)
        require(endpoint == null || supports(family, endpoint))
        return ProfileItem.create(EConfigType.AETHER).apply {
            remarks = "Aether Lite"
            aetherProtocol = AetherProtocol.MASQUE.type
            aetherTransport = transport.type
            aetherIpVersion = family.type
            aetherScanMode = scanMode.type
            aetherFingerprint = AetherFingerprint.CHROME.type
            aetherMasqueSni = gateway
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
