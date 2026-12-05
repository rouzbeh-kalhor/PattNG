package com.v2ray.ang.security

import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.V2rayConfig
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class SmartFailoverPolicyTest {
    private fun config() = V2rayConfig(
        log = V2rayConfig.LogBean(),
        inbounds = arrayListOf(),
        outbounds = arrayListOf(
            V2rayConfig.OutboundBean(tag = "member-1", protocol = "wireguard"),
            V2rayConfig.OutboundBean(tag = "member-2", protocol = "vless",
                streamSettings = V2rayConfig.OutboundBean.StreamSettingsBean(security = "tls")),
            V2rayConfig.OutboundBean(tag = AppConfig.TAG_BLOCKED, protocol = "blackhole"),
        ),
        routing = V2rayConfig.RoutingBean(domainStrategy = "AsIs", rules = arrayListOf(),
            balancers = listOf(V2rayConfig.RoutingBean.BalancerBean(
                tag = AppConfig.TAG_BALANCER, selector = listOf("member-"), fallbackTag = "member-1",
            ))),
    )

    @Test fun boundedPolicyAndClosedFallback() {
        val config = config()
        SmartFailoverPolicy.apply(config, 2)
        val balancer = config.routing.balancers!!.single()
        assertEquals(AppConfig.TAG_BLOCKED, balancer.fallbackTag)
        assertEquals("leastLoad", balancer.strategy?.type)
        assertEquals(1, balancer.strategy?.settings?.expected)
        assertEquals(0.25, balancer.strategy?.settings?.tolerance)
        assertNull(config.observatory)
        val probe = (config.burstObservatory as V2rayConfig.BurstObservatoryObject).pingConfig
        assertEquals(4, probe.sampling)
        assertEquals("60s", probe.interval)
        assertNull(probe.connectivity)
    }

    @Test fun rejectsUnsafeAndUnexpectedCandidates() {
        assertFalse(SmartFailoverPolicy.acceptsCount(1))
        assertFalse(SmartFailoverPolicy.acceptsCount(9))
        val unsafe = config()
        unsafe.outbounds[0].protocol = "freedom"
        assertThrows(IllegalArgumentException::class.java) { SmartFailoverPolicy.apply(unsafe, 2) }
        assertThrows(IllegalArgumentException::class.java) { SmartFailoverPolicy.apply(config(), 3) }
    }
}
