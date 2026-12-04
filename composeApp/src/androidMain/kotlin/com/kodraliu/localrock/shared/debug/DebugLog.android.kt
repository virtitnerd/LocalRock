package com.kodraliu.localrock.shared.debug

import android.content.pm.ApplicationInfo
import android.util.Log
import com.kodraliu.localrock.shared.protocol.appContextOrNull

/** Logcat filter: `adb logcat -s LocalRockDbg`. */
internal const val LOGCAT_TAG = "LocalRockDbg"

internal actual class DebugLock actual constructor() {
    actual fun <T> withLock(block: () -> T): T = synchronized(this) { block() }
}

internal actual fun platformDebugBuild(): Boolean? =
    appContextOrNull()?.let { (it.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0 }

internal actual fun platformEmit(level: DebugLevel, line: String) {
    // Plain JVM unit tests have no logcat; the ring buffer still holds the line.
    runCatching {
        when (level) {
            DebugLevel.D -> Log.d(LOGCAT_TAG, line)
            DebugLevel.I -> Log.i(LOGCAT_TAG, line)
            DebugLevel.W -> Log.w(LOGCAT_TAG, line)
            DebugLevel.E -> Log.e(LOGCAT_TAG, line)
        }
    }
}

internal actual fun platformEnvironmentSummary(): String =
    "Android ${android.os.Build.VERSION.RELEASE} (SDK ${android.os.Build.VERSION.SDK_INT}), " +
        "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}"
