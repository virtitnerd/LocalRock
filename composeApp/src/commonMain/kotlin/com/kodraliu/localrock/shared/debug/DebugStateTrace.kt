package com.kodraliu.localrock.shared.debug

/** Logs each change of a named state with the previous value and how long it was held. */
class DebugStateTrace(private val tag: String, private val name: String, initial: String) {
    private var current = initial
    private var sinceMs = DebugLog.elapsedMs()

    /** How long the current value has been held. */
    fun heldMs(): Long = DebugLog.elapsedMs() - sinceMs

    fun change(next: String) {
        if (!DebugLog.enabled) return
        val now = DebugLog.elapsedMs()
        DebugLog.i(tag) { "$name $current -> $next (previous held ${now - sinceMs}ms)" }
        current = next
        sinceMs = now
    }
}
