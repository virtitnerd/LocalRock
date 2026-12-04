package com.kodraliu.localrock.shared.debug

/** Backstop for debug log lines: call sites should not log secrets, and this strips the ones that slip through. */
object DebugRedactor {
    private const val MASK = "<redacted>"

    private val keyed = Regex(
        """(\b(?:password|passwd|pwd|pass|token|access_token|refresh_token|secret|credential|hawk[_-]?key|api[_-]?key|""" +
            """authorization|auth|username|user|ice-pwd|ice-ufrag|mac|nonce)["']?\s*[:=]\s*)("[^"]*"|'[^']*'|[^\s,;&}\])"']+)""",
        RegexOption.IGNORE_CASE,
    )
    private val hawkHeader = Regex("""\b(?:hawk\s+id=|bearer\s+|basic\s+[A-Za-z0-9+/=]{8,})[^\r\n]*""", RegexOption.IGNORE_CASE)
    private val jwt = Regex("""\beyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]+(?:\.[A-Za-z0-9_-]*)?""")
    private val urlUserInfo = Regex("""(://)[^/\s:@]+:[^/\s@]+@""")
    private val longHex = Regex("""\b[0-9a-fA-F]{32,}\b""")
    private val longBlob = Regex("""[A-Za-z0-9+/_-]{80,}={0,2}""")

    fun redact(text: String): String {
        var out = text
        out = hawkHeader.replace(out) { MASK }
        out = urlUserInfo.replace(out) { it.groupValues[1] + MASK + "@" }
        out = keyed.replace(out) { it.groupValues[1] + MASK }
        out = jwt.replace(out) { MASK }
        out = longHex.replace(out) { "<hex>" }
        out = longBlob.replace(out) { "<blob>" }
        return out
    }
}

/** One-line summary of an ICE candidate attribute: protocol, type and address, never the ufrag. */
fun describeCandidate(candidate: String): String {
    val parts = candidate.removePrefix("a=").trim().split(' ').filter { it.isNotEmpty() }
    val typ = parts.indexOf("typ").takeIf { it >= 0 }?.let { parts.getOrNull(it + 1) } ?: "?"
    val proto = parts.getOrNull(2)?.lowercase() ?: "?"
    val addr = if (parts.size > 5) "${parts[4]}:${parts[5]}" else "?"
    val tcp = parts.indexOf("tcptype").takeIf { it >= 0 }?.let { " tcptype=${parts.getOrNull(it + 1)}" }.orEmpty()
    return "proto=$proto typ=$typ addr=$addr$tcp"
}
