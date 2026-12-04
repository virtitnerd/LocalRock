@file:OptIn(kotlin.experimental.ExperimentalNativeApi::class)

package com.kodraliu.localrock.shared.debug

import platform.Foundation.NSLock

internal actual class DebugLock actual constructor() {
    private val lock = NSLock()
    actual fun <T> withLock(block: () -> T): T {
        lock.lock()
        try { return block() } finally { lock.unlock() }
    }
}

// Only a debug-configured Kotlin/Native binary logs.
internal actual fun platformDebugBuild(): Boolean? = kotlin.native.Platform.isDebugBinary

internal actual fun platformEmit(level: DebugLevel, line: String) { println("[LocalRockDbg] $line") }

internal actual fun platformEnvironmentSummary(): String = "iOS (debug binary)"

internal actual fun startPlatformWatch(): () -> Unit = {}
