package com.groupchaos.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.groupchaos.app.GroupChaosApp
import com.groupchaos.app.learning.CloudBackupCodec
import com.groupchaos.app.learning.CloudBackupService
import com.groupchaos.app.learning.CloudSession
import com.groupchaos.app.privacy.BackupSettingsSnapshot
import com.groupchaos.app.privacy.LocalBackupSnapshot
import com.groupchaos.app.ui.theme.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CloudAccountSettings(
    theme: ThemeMode,
    hideWidgetDetails: Boolean,
    onThemeChange: (ThemeMode) -> Unit,
    onToggleWidgetDetails: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as? GroupChaosApp ?: return
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var session by remember { mutableStateOf<CloudSession?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var backupPreview by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var selectedWords by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var confirmRestore by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    fun runAction(action: suspend () -> Unit) {
        scope.launch {
            busy = true
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { status = "The cloud request failed. Check your connection and account details, then try again." }
            finally { busy = false }
        }
    }

    Surface(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Optional account backup")
            Text("Back up selected watch words and appearance settings to Supabase. Select only words without names, phone numbers, chat text or private information. Chats, groups, senders, cards and vault items are not uploaded. Your email is used for sign-in. Sign-in lasts only while this screen is open.")
            if (session == null) {
                OutlinedTextField(email, { email = it }, label = { Text("Email") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(password, { password = it }, label = { Text("Password") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
                Button(enabled = !busy && email.isNotBlank() && password.isNotEmpty(), onClick = {
                    runAction {
                        session = CloudBackupService.signIn(email.trim(), password)
                        password = ""
                        status = "Signed in. Backup and restore are manual."
                    }
                }) { Text("Sign in") }
                OutlinedButton(enabled = !busy && email.isNotBlank() && password.isNotEmpty(), onClick = {
                    runAction {
                        CloudBackupService.signUp(email.trim(), password)
                        password = ""
                        status = "If confirmation is required, check your email before signing in."
                    }
                }) { Text("Create account") }
            } else {
                Button(enabled = !busy, onClick = {
                    runAction {
                        val snapshot = withContext(Dispatchers.IO) {
                            app.repository.exportBackup(BackupSettingsSnapshot(theme.storageKey, hideWidgetDetails, false))
                        }
                        selectedWords = emptySet()
                        backupPreview = CloudBackupCodec.encode(snapshot.settings, snapshot.watchWords)
                    }
                }) { Text("Review cloud backup") }
                OutlinedButton(enabled = !busy, onClick = { confirmRestore = true }) { Text("Restore cloud backup") }
                OutlinedButton(enabled = !busy, onClick = { confirmDelete = true }) { Text("Delete account and cloud data") }
                TextButton(enabled = !busy, onClick = {
                    val current = session ?: return@TextButton
                    runAction {
                        try { CloudBackupService.signOut(current); status = "Signed out." }
                        finally { session = null; password = "" }
                    }
                }) { Text("Sign out") }
            }
            status?.let { Text(it) }
        }
    }

    backupPreview?.let { preview ->
        val words = preview.getJSONArray("words")
        AlertDialog(onDismissRequest = { backupPreview = null }, title = { Text("Send this backup?") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Appearance: ${preview.getString("theme")}; hide widget details: ${preview.getBoolean("hideWidgetDetails")}")
                Text("This replaces the previous cloud backup. Select only words without names, phone numbers, chat text or private information. Unselected words stay on this device.")
                for (i in 0 until words.length()) {
                    val word = words.getJSONObject(i).getString("word")
                    val allowed = CloudBackupCodec.canUploadWord(word)
                    Row {
                        Checkbox(checked = i in selectedWords, enabled = allowed, onCheckedChange = { checked ->
                            selectedWords = if (checked) selectedWords + i else selectedWords - i
                        })
                        Text(if (allowed) word else "$word (cannot upload)")
                    }
                }
            } },
            confirmButton = { TextButton(enabled = !busy, onClick = {
                val current = session ?: return@TextButton
                val chosen = org.json.JSONArray().apply { for (i in 0 until words.length()) if (i in selectedWords) put(words.getJSONObject(i)) }
                val upload = org.json.JSONObject(preview.toString()).put("words", chosen)
                runAction { CloudBackupService.save(current, upload); backupPreview = null; status = "Cloud backup saved." }
            }) { Text("Send backup") } },
            dismissButton = { TextButton(onClick = { backupPreview = null }) { Text("Cancel") } })
    }
    if (confirmRestore) AlertDialog(onDismissRequest = { confirmRestore = false }, title = { Text("Restore cloud backup?") },
        text = { Text("Saved watch words will be added to this device; existing words are kept. Appearance and widget privacy settings will change to the saved values.") },
        confirmButton = { TextButton(enabled = !busy, onClick = {
            val current = session ?: return@TextButton
            runAction {
                val restored = CloudBackupService.load(current)
                if (restored == null) status = "No cloud backup found."
                else {
                    val local = LocalBackupSnapshot(exportedAt = System.currentTimeMillis(),
                        settings = BackupSettingsSnapshot(restored.theme, restored.hideWidgetDetails, false),
                        groups = emptyList(), watchWords = restored.words, vaultItems = emptyList(),
                        deletedVaultKeys = emptyList(), scheduleCards = emptyList(), contextLinks = emptyList(), contextFeedback = emptyList())
                    val summary = withContext(Dispatchers.IO) { app.repository.restoreBackup(local) }
                    onThemeChange(ThemeMode.fromStorageKey(restored.theme))
                    if (hideWidgetDetails != restored.hideWidgetDetails) onToggleWidgetDetails()
                    status = "Restored settings and ${summary.watchWordsRestored} new watch words."
                }
                confirmRestore = false
            }
        }) { Text("Restore") } }, dismissButton = { TextButton(onClick = { confirmRestore = false }) { Text("Cancel") } })
    if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false }, title = { Text("Delete account and cloud data?") },
        text = { Text("This permanently deletes your account and its account-owned cloud data. Local app data stays on this phone. Anonymous community word submissions cannot be recalled.") },
        confirmButton = { TextButton(enabled = !busy, onClick = {
            val current = session ?: return@TextButton
            runAction { CloudBackupService.deleteAccount(current); session = null; confirmDelete = false; status = "Account and account-owned cloud data deleted." }
        }) { Text("Delete account") } }, dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } })
}
