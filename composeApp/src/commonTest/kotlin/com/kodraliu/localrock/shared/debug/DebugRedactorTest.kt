package com.kodraliu.localrock.shared.debug

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DebugRedactorTest {
    @AfterTest fun reset() { DebugLog.enabledOverride = null; DebugLog.clear() }

    private fun assertGone(secret: String, input: String) {
        val out = DebugRedactor.redact(input)
        assertFalse(secret in out, "leaked '$secret' in: $out")
    }

    @Test fun keyedValuesAreMasked() {
        assertGone("hunter2", "turn pwd=hunter2 next")
        assertGone("hunter2", """{"password":"hunter2","x":1}""")
        assertGone("alice", "username: alice")
        assertGone("tok123", "access_token=tok123&b=2")
        assertGone("s3cr3t", "mqtt password=s3cr3t host=10.0.0.5")
        assertGone("Xy9", "a=ice-pwd:Xy9abcdefg")
    }

    @Test fun nonSecretsSurvive() {
        assertEquals("state=CONNECTED rtt=45ms host=192.168.1.20:8883", DebugRedactor.redact("state=CONNECTED rtt=45ms host=192.168.1.20:8883"))
    }

    @Test fun hawkBearerAndJwt() {
        assertGone("abc123", """Authorization: Hawk id="abc123", ts="1", mac="zz"""")
        assertGone("tokenvalue", "Bearer tokenvalue")
        assertGone("payloadpayload", "x eyJhbGciOiJIUzI1NiJ9.payloadpayload.sig y")
    }

    @Test fun urlUserInfoHexAndBlobs() {
        assertGone("bob:pw", "mqtts://bob:pw@broker:8883")
        assertTrue("broker:8883" in DebugRedactor.redact("mqtts://bob:pw@broker:8883"))
        assertGone("0123456789abcdef0123456789abcdef", "hash 0123456789abcdef0123456789abcdef")
        assertGone("A".repeat(80), "blob " + "A".repeat(80))
    }

    @Test fun candidateSummaryDropsUfrag() {
        val line = "candidate:1 1 udp 2113937151 192.168.1.5 5000 typ host generation 0 ufrag SECRETUF network-id 1"
        val text = describeCandidate(line)
        assertEquals("proto=udp typ=host addr=192.168.1.5:5000", text)
        assertEquals("proto=tcp typ=relay addr=1.2.3.4:443 tcptype=passive",
            describeCandidate("candidate:2 1 tcp 1 1.2.3.4 443 typ relay tcptype passive raddr 0.0.0.0 rport 0"))
    }

    @Test fun disabledLogIsNoOpAndSkipsMessage() {
        DebugLog.enabledOverride = false
        var built = false
        DebugLog.i("t") { built = true; "x" }
        assertFalse(built)
        assertEquals(0, DebugLog.size())
    }

    @Test fun enabledLogRedactsAndKeepsRing() {
        DebugLog.enabledOverride = true
        DebugLog.i("t") { "pwd=hunter2" }
        assertFalse("hunter2" in DebugLog.snapshot())
        repeat(DebugLog.CAPACITY + 50) { n -> DebugLog.d("t") { "line $n" } }
        assertEquals(DebugLog.CAPACITY, DebugLog.size())
        assertTrue("line ${DebugLog.CAPACITY + 49}" in DebugLog.snapshot())
        assertFalse("line 0\n" in DebugLog.snapshot() + "\n")
    }
}
