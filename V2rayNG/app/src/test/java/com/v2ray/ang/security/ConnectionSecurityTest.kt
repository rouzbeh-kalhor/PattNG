package com.v2ray.ang.security

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ConnectionSecurityTest {
    private val secure = """
        {"inbounds":[{"tag":"tun","protocol":"tun"}],
        "outbounds":[{"tag":"proxy","protocol":"vless","streamSettings":{"security":"tls","tlsSettings":{"allowInsecure":false}}},
        {"tag":"direct","protocol":"blackhole"},{"tag":"dns-out","protocol":"dns"}]}
    """.trimIndent()

    @Test fun verifiesShapeAndRejectsExplicitInsecureFlags() {
        assertNull(ConnectionSecurity.inspect(secure, true))
        assertEquals(ConnectionSecurity.Problem.INSECURE_CERTIFICATE,
            ConnectionSecurity.inspect(secure.replace("false", "true")))
        assertEquals(ConnectionSecurity.Problem.INSECURE_CERTIFICATE,
            ConnectionSecurity.inspect("""{"tlsSettings":{"allowInsecure":"true"}}"""))
    }

    @Test fun rejectsDirectAndUntunneledStrictProfiles() {
        assertEquals(ConnectionSecurity.Problem.UNSUPPORTED_STRICT_CONFIG,
            ConnectionSecurity.inspect(secure.replace("blackhole", "freedom"), true))
        assertEquals(ConnectionSecurity.Problem.UNSUPPORTED_STRICT_CONFIG,
            ConnectionSecurity.inspect(secure.replace("\"tls\"", "\"none\""), true))
        assertEquals(ConnectionSecurity.Problem.UNSUPPORTED_STRICT_CONFIG,
            ConnectionSecurity.inspect(secure.replace("\"tun\"", "\"socks\""), true))
    }

    @Test fun rejectsMalformedAndTooDeepInput() {
        assertEquals(ConnectionSecurity.Problem.MALFORMED, ConnectionSecurity.inspect("not-json"))
        val deep = "{\"nested\":" + "[".repeat(80) + "0" + "]".repeat(80) + "}"
        assertEquals(ConnectionSecurity.Problem.TOO_COMPLEX, ConnectionSecurity.inspect(deep))
    }
}
