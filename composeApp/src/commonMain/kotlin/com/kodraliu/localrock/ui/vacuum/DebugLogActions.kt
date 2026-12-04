package com.kodraliu.localrock.ui.vacuum

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.kodraliu.localrock.resources.Res
import com.kodraliu.localrock.resources.debug_log_clear
import com.kodraliu.localrock.resources.debug_log_copied
import com.kodraliu.localrock.resources.debug_log_copy
import com.kodraliu.localrock.resources.debug_log_title
import com.kodraliu.localrock.shared.debug.DebugLog
import org.jetbrains.compose.resources.stringResource

/** Debug builds only: copy the in-memory log to the clipboard so it can be pasted away from a computer. */
@Composable
fun DebugLogActions() {
    if (!DebugLog.enabled) return
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf<Int?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(Res.string.debug_log_title), style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                clipboard.setText(AnnotatedString(DebugLog.exportText()))
                copied = DebugLog.size()
            }) { Text(stringResource(Res.string.debug_log_copy)) }
            TextButton(onClick = { DebugLog.clear(); copied = null }) { Text(stringResource(Res.string.debug_log_clear)) }
        }
        copied?.let { Text(stringResource(Res.string.debug_log_copied, it), style = MaterialTheme.typography.bodySmall) }
    }
}
