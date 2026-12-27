package com.groupchaos.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.groupchaos.app.GroupChaosApp
import com.groupchaos.app.learning.CommunityKeywords
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun CommunityKeywordSettings() {
    val context = LocalContext.current
    val app = context.applicationContext as? GroupChaosApp
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(CommunityKeywords.enabled(context)) }
    var working by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    fun refresh() {
        scope.launch {
            working = true
            try {
                CommunityKeywords.refresh(context)
                app?.repository?.reevaluateStoredMessages()
                status = "Community words updated."
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { status = "Could not update. Your saved words still work offline." }
            finally { working = false }
        }
    }
    Surface(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Community keywords", style = MaterialTheme.typography.titleMedium)
            Text("Optionally download a curated list to improve filtering and keyword alerts. It is saved on this phone and refreshed periodically. Downloading does not send your chats.")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (enabled) "On" else "Off")
                Switch(checked = enabled, onCheckedChange = { value ->
                    enabled = value
                    CommunityKeywords.setEnabled(context, value)
                    if (value) refresh() else scope.launch { app?.repository?.reevaluateStoredMessages(); status = "Community words turned off." }
                })
            }
            if (enabled) OutlinedButton(enabled = !working, onClick = { refresh() }) { Text("Update now") }
            status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}
