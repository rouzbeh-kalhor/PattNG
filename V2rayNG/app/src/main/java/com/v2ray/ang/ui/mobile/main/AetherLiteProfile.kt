package com.v2ray.ang.ui.mobile.main

import com.v2ray.ang.dto.AetherEndpoint
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.enums.AetherProtocol
import com.v2ray.ang.enums.AetherTransport
import com.v2ray.ang.enums.AetherIpVersion
import com.v2ray.ang.enums.AetherScanMode
import com.v2ray.ang.enums.EConfigType

internal object AetherLiteProfile {
    const val GUID = "ae7e0000000000000000000000000001"
    const val GATEWAY = "consumer-masque.cloudflareclient.com"
    // Aether's pinned gateway certificate set also names this identity.
    const val ALTERNATE_GATEWAY = "cloudflareaccess.com"

    fun supports(family: AetherIpVersion, endpoint: AetherEndpoint): Boolean =
        when (family) {
            AetherIpVersion.V4 -> ':' !in endpoint.host
            AetherIpVersion.V6 -> ':' in endpoint.host
            AetherIpVersion.DUAL -> true
        }

    fun build(
        transport: AetherTransport,
        family: AetherIpVersion,
        gateway: String,
        endpoint: AetherEndpoint? = null,
    ): ProfileItem {
        require(gateway == GATEWAY || gateway == ALTERNATE_GATEWAY)
        require(endpoint == null || supports(family, endpoint))
        return ProfileItem.create(EConfigType.AETHER).apply {
            remarks = "Aether Lite"
            aetherProtocol = AetherProtocol.MASQUE.type
            aetherTransport = transport.type
            aetherIpVersion = family.type
            aetherScanMode = AetherScanMode.VERIFIED.type
            aetherMasqueSni = gateway
            aetherPsiphon = "off"
            aetherTor = "off"
            aetherEch = false
            aetherFragment = false
            aetherCommand = null
            insecure = false
            server = endpoint?.host
            serverPort = endpoint?.port?.toString()
        }
    }
}
