package com.ecosort.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class ProfileActivity : EcoActivity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        if (isFinishing) return
        val repository = UserProfileRepository(this)
        val recycling = RecyclingRecordRepository(this)
        val member = if (accountKey.isEmpty()) null else AccountSession.user(this)
        screen("My profile") {
            val scope = rememberCoroutineScope()
            var syncing by remember { mutableStateOf(false) }
            var saved by remember { mutableStateOf(repository.read()) }
            var editing by rememberSaveable { mutableStateOf(false) }
            var name by rememberSaveable { mutableStateOf(saved.nickname) }
            var avatar by rememberSaveable { mutableStateOf(saved.avatar) }
            var favourite by rememberSaveable { mutableStateOf(saved.favourite) }
            var message by rememberSaveable { mutableStateOf("") }
            val records by recycling.records.collectAsState(initial = null)
            SimplePage {
                val previewAvatar = if (editing) avatar else saved.avatar
                Surface(color = Eco.tint(previewAvatar).second, shape = MaterialTheme.shapes.large) {
                    Row(Modifier.fillMaxWidth().padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        MaterialImage(previewAvatar, Modifier.size(76.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(saved.nickname.ifBlank { "Your EcoSort profile" },
                                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            if (member == null) Caption("Guest · This device")
                            else {
                                Text(member.email.orEmpty(), style = Eco.fonts.bodyMedium)
                                Text("✓ Email verified", color = Eco.forest, style = Eco.fonts.labelLarge)
                            }
                            if (saved.favourite.isNotBlank()) Text("Favourite category · ${saved.favourite}")
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (editing) {
                        androidx.activity.compose.BackHandler { editing = false; message = "" }
                        EcoField(name, { name = it }, label = { Text("Nickname") },
                            modifier = Modifier.fillMaxWidth(), singleLine = true)
                        RecordChoice("Avatar", avatar, listOf("Leaf") + categories) { avatar = it }
                        RecordChoice("Favourite category", favourite.ifBlank { "None" },
                            listOf("None") + categories) {
                            favourite = if (it == "None") "" else it
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(modifier = Modifier.heightIn(min = 48.dp), shape = Eco.control, onClick = {
                                try {
                                    saved = repository.save(EcoProfile(name, avatar, favourite))
                                    editing = false
                                    message = "Profile saved."
                                    if (member != null) {
                                        val snapshot = saved
                                        getSharedPreferences("profile" + accountKey, MODE_PRIVATE)
                                            .edit().putBoolean("pending", true).apply()
                                        syncing = true
                                        scope.launch {
                                            try {
                                                val sent = AccountSession.publish(applicationContext, member, snapshot)
                                                message = if (sent) "Profile synced." else "Saved on device. Sync pending."
                                            } catch (cancel: CancellationException) { throw cancel }
                                            catch (_: Exception) { message = "Saved on device. Sync pending." }
                                            finally { syncing = false }
                                        }
                                    }
                                } catch (error: IllegalArgumentException) {
                                    message = error.message.orEmpty()
                                }
                            }) { Text("Save profile") }
                            TextButton(onClick = { editing = false; message = "" }) { Text("Cancel") }
                        }
                    } else {
                        EcoOptionButton(enabled = !syncing, tone = ActionTone.Primary, onClick = {
                            name = saved.nickname
                            avatar = saved.avatar
                            favourite = saved.favourite
                            message = ""
                            editing = true
                        }) { Text("Edit profile") }
                    }
                    if (message.isNotBlank()) Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = if (editing) Eco.error else Eco.forest, style = Eco.fonts.titleMedium)
                }
                if (member == null) {
                    Button(onClick = {
                        startActivity(android.content.Intent(this@ProfileActivity, AccountActivity::class.java)
                            .putExtra("guestLogin", true))
                    }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = Eco.control) {
                        Text("Log in or create account")
                    }
                    Caption("Anyone using guest mode on this device can see guest records.")
                }
                SectionTitle("My recycling")
                records?.let { ActivitySummary(it) }
                SectionTitle("My activity")
                EcoSection {
                    if (records == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                    SettingsRow("Recycling history", R.drawable.action_category) { go(RecyclingHistoryActivity::class.java) }
                    HorizontalDivider()
                    SettingsRow("Recycling reminders", R.drawable.ic_calendar) { go(RemindersActivity::class.java) }
                }
                SectionTitle("Data & backup")
                if (member != null) GuestImport(recycling, firstLogin = false)
                BackupSettings(recycling, records, member != null)
                if (member != null && !syncing) AccountControls(member)
                SectionTitle("About EcoSort")
                ProjectPurpose()
            }
        }
    }
}

@Composable
private fun BackupSettings(repository: RecyclingRecordRepository, records: List<RecyclingRecord>?, signedIn: Boolean) {
    val local = records.orEmpty()
    val scope = rememberCoroutineScope()
    var resultText by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    var confirmUpload by remember { mutableStateOf(false) }

    fun runOperation(operation: suspend () -> String) {
        busy = true
        resultText = ""
        scope.launch {
            val result = try {
                operation()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                error.message ?: "Operation failed. Please try again."
            } finally {
                busy = false
            }
            resultText = result
        }
    }

    EcoSection {
        val configured = com.google.firebase.FirebaseApp.getApps(androidx.compose.ui.platform.LocalContext.current).isNotEmpty()
        if (!configured) {
            Caption("Cloud backup is unavailable in this build. Your records are stored on this device.")
            return@EcoSection
        }
        if (!signedIn && com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.isAnonymous != true) {
            Caption("Log in to back up or restore your account records.")
            return@EcoSection
        }
        if (!signedIn) Caption("Legacy guest backup · This installation only")
        Caption("Restore adds missing records. Photos stay on this device.")
        SettingsRow("Cloud backup", R.drawable.action_save, configured && !busy && records != null) { confirmUpload = true }
        HorizontalDivider()
        SettingsRow("Restore records", R.drawable.action_add, configured && !busy) {
            runOperation { "Restored ${recordCount(repository.restore(), "missing ")}." }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (resultText.isNotBlank()) Text(resultText, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
    if (confirmUpload) AlertDialog(
        onDismissRequest = { confirmUpload = false },
        title = { Text("Replace cloud backup?") },
        text = { Text("Save your current local records as the new backup. Photos stay on this device.") },
        confirmButton = { TextButton(onClick = {
            confirmUpload = false
            runOperation { repository.upload(local); "Cloud backup saved." }
        }) { Text("Back up") } },
        dismissButton = { TextButton(onClick = { confirmUpload = false }) { Text("Cancel") } }
    )
}
