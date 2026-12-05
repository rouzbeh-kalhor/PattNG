package com.v2ray.ang.security

import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.V2rayConfig

/** A bounded, opt-in policy for a single generated group of authenticated tunnels. */
internal object SmartFailoverPolicy {
    const val PREF_ENABLED = "pattng_smart_failover_v1"
    const val MIN_MEMBERS = 2
    const val MAX_MEMBERS = 8

    fun acceptsCount(count: Int): Boolean = count in MIN_MEMBERS..MAX_MEMBERS

    /**
     * Xray leastLoad ranks healthy nodes by RTT variation and average RTT.
     * Each new flow is assigned one qualified member; existing flows are not migrated.
     */
    fun apply(config: V2rayConfig, expectedMembers: Int, lowPower: Boolean = false) {
        require(acceptsCount(expectedMembers)) { "Smart failover requires 2 to 8 supported members" }
        val balancer = requireNotNull(config.routing.balancers?.singleOrNull()) {
            "Smart failover requires exactly one policy group"
        }
        require(balancer.tag == AppConfig.TAG_BALANCER && balancer.selector.isNotEmpty())
        val matched = config.outbounds.filter { outbound ->
            balancer.selector.any { prefix -> outbound.tag.startsWith(prefix) }
        }
        require(matched.size == expectedMembers && matched.map { it.tag }.distinct().size == expectedMembers)
        require(matched.all { outbound ->
            outbound.protocol == "wireguard" ||
                (outbound.protocol in setOf("vmess", "vless", "trojan") &&
                    outbound.streamSettings?.security in setOf("tls", "reality") &&
                    outbound.streamSettings?.tlsSettings?.allowInsecure != true)
        }) { "Smart failover cannot select an unencrypted or unknown outbound" }
        require(config.outbounds.any { it.tag == AppConfig.TAG_BLOCKED && it.protocol == "blackhole" })
        config.routing.balancers = listOf(balancer.copy(
            fallbackTag = AppConfig.TAG_BLOCKED,
            strategy = V2rayConfig.RoutingBean.StrategyObject(
                type = "leastLoad",
                settings = V2rayConfig.RoutingBean.StrategySettingsObject(
                    expected = 1, maxRTT = "3s", tolerance = 0.25,
                ),
            ),
        ))
        config.observatory = null
        config.burstObservatory = V2rayConfig.BurstObservatoryObject(
            subjectSelector = balancer.selector,
            pingConfig = V2rayConfig.BurstObservatoryObject.PingConfigObject(
                destination = AppConfig.DELAY_TEST_URL,
                httpMethod = "HEAD",
                interval = ProbeBudget.smartInterval(lowPower),
                sampling = 4,
                timeout = "5s",
                // No optional direct connectivity probe.
                connectivity = null,
            ),
        )
    }
}
