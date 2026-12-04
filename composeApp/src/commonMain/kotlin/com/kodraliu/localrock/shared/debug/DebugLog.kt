package com.kodraliu.localrock.shared.debug

import kotlin.time.TimeSource

enum class DebugLevel(val letter: Char) { D('D'), I('I'), W('W'), E('E') }

/** Debug-build-only diagnostics. In release builds every call is a cheap no-op and message lambdas never run. */
object DebugLog {
    const val CAPACITY = 2000
    private const val MAX_LINE = 1500

    private val start = TimeSource.Monotonic.markNow()
    private val lock = DebugLock()
    private val lines = ArrayDeque<String>()

    @kotlin.concurrent.Volatile
    private var detected: Boolean? = null

    /** Tests set this; null means use the platform's debug-build detection. */
    @kotlin.concurrent.Volatile
    internal var enabledOverride: Boolean? = null

    val enabled: Boolean
        get() = enabledOverride ?: detected ?: platformDebugBuild()?.also { detected = it } ?: false

    inline fun d(tag: String, message: () -> String) { if (enabled) write(DebugLevel.D, tag, message()) }
    inline fun i(tag: String, message: () -> String) { if (enabled) write(DebugLevel.I, tag, message()) }
    inline fun w(tag: String, message: () -> String) { if (enabled) write(DebugLevel.W, tag, message()) }
    inline fun e(tag: String, message: () -> String) { if (enabled) write(DebugLevel.E, tag, message()) }

    /** Milliseconds since the log started, from a monotonic clock. */
    fun elapsedMs(): Long = start.elapsedNow().inWholeMilliseconds

    @PublishedApi
    internal fun write(level: DebugLevel, tag: String, message: String) {
        val clean = DebugRedactor.redact(message).replace("\r", "").replace('\n', '|').take(MAX_LINE)
        val line = "+${elapsedMs().toString().padStart(7)}ms ${level.letter} $tag $clean"
        lock.withLock {
            if (lines.size >= CAPACITY) lines.removeFirst()
            lines.addLast(line)
        }
        platformEmit(level, line)
    }

    fun size(): Int = lock.withLock { lines.size }

    fun snapshot(): String = lock.withLock { lines.joinToString("\n") }

    /** Text for the "Copy debug log" action: an environment header followed by the buffered lines. */
    fun exportText(): String = "LocalRock debug log\n${platformEnvironmentSummary()}\n" +
        "lines=${size()} (max $CAPACITY, oldest dropped first)\n\n${snapshot()}"

    fun clear() { lock.withLock { lines.clear() } }
}

/** Short description of a failure that keeps the class and a trimmed message. */
fun Throwable.debugBrief(): String = "${this::class.simpleName}: ${message.orEmpty().take(200)}"

internal expect class DebugLock() {
    fun <T> withLock(block: () -> T): T
}

/** True or false once known, null while the platform cannot tell yet (no Android context). */
internal expect fun platformDebugBuild(): Boolean?

internal expect fun platformEmit(level: DebugLevel, line: String)

internal expect fun platformEnvironmentSummary(): String

/** Starts debug-only watchers for network and audio changes; the result stops them. */
internal expect fun startPlatformWatch(): () -> Unit
