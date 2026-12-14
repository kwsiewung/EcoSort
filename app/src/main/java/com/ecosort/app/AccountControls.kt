package com.ecosort.app

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Composable
internal fun GuestImport(repository: RecyclingRecordRepository, firstLogin: Boolean) {
    val context = LocalContext.current
    val key = AccountSession.key(context)
    if (key.isEmpty()) return
    val prefs = remember(key) { context.getSharedPreferences("imports" + key, Context.MODE_PRIVATE) }
    var dismissed by remember { mutableStateOf(firstLogin && prefs.getBoolean("asked", false)) }
    if (dismissed) return
    val count by produceState<Int?>(null, key) {
        value = EcoDatabase.open(context, "").records().observe().first().size
    }
    if (count == null || count == 0) return
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf(firstLogin) }
    var busy by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf("") }
    fun close() {
        prefs.edit().putBoolean("asked", true).apply()
        confirm = false
        dismissed = firstLogin
    }
    if (!firstLogin) SettingsRow("Import guest records", R.drawable.action_add, !busy) { confirm = true }
    if (confirm) AlertDialog(
        onDismissRequest = { if (!busy) close() },
        title = { Text("Copy guest records?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("This device has ${recordCount(count ?: 0, "guest ")}. Only copy records that belong to you.")
                Caption("Missing records and available photos are copied to your account on this device. Guest originals stay available in guest mode. You can also do this later in My profile.")
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (feedback.isNotEmpty()) Text(feedback)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                busy = true
                scope.launch {
                    try {
                        val n = repository.copyGuestRecords()
                        feedback = "Copied ${recordCount(n)}. Existing records were unchanged."
                        prefs.edit().putBoolean("asked", true).apply()
                    } catch (cancel: CancellationException) { throw cancel }
                    catch (_: Exception) { feedback = "Copy interrupted. Retry from My profile to add any missing records." }
                    finally { busy = false }
                }
            }, enabled = !busy && feedback.isEmpty()) { Text("Copy records") }
        },
        dismissButton = { TextButton(onClick = { close() }, enabled = !busy) {
            Text(if (feedback.isEmpty()) "Not now" else "Done")
        } }
    )
}

private enum class SecurityAction(val title: String) {
    Password("Change password"), Logout("Log out"), Delete("Delete account")
}

@Composable
internal fun ProfileActivity.AccountControls(member: FirebaseUser) {
    val scope = rememberCoroutineScope()
    var action by remember { mutableStateOf<SecurityAction?>(null) }
    var notice by remember { mutableStateOf("") }
    SectionTitle("Account settings")
    EcoSection {
        SettingsRow("Change password", R.drawable.action_edit) { action = SecurityAction.Password }
        HorizontalDivider()
        SettingsRow("Log out", R.drawable.ic_back) { action = SecurityAction.Logout }
        if (notice.isNotEmpty()) Text(notice, color = Eco.forest)
        TextButton(onClick = { action = SecurityAction.Delete }) { Text("Delete account", color = Eco.error) }
    }
    val current = action ?: return
    val deleting = current == SecurityAction.Delete
    val logout = current == SecurityAction.Logout
    var old by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var agreed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    androidx.activity.compose.BackHandler(enabled = busy) { }
    AlertDialog(
        onDismissRequest = { if (!busy) action = null },
        title = { Text(current.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(member.email.orEmpty(), style = Eco.fonts.titleMedium)
                if (logout) Caption("Your local records stay on this device. Reminders pause until you log in again.")
                if (deleting) {
                    Text("This permanently deletes your cloud backup, profile and sign-in, plus this account's records and photos on this device. Guest originals are kept.", color = Eco.error)
                    Caption("Cloud data is removed first. If account removal fails afterwards, sign in again and retry.")
                }
                if (!logout) SecretField("Current password", old, !busy) { old = it }
                if (deleting) Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = agreed, onCheckedChange = { agreed = it }, enabled = !busy)
                    Text("I understand this cannot be undone.")
                }
                if (current == SecurityAction.Password) {
                    SecretField("New password", next, !busy) { next = it }
                    Strength(next)
                    SecretField("Confirm new password", repeat, !busy) { repeat = it }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (error.isNotEmpty()) FieldError(error)
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && (!deleting || agreed), onClick = confirm@{
                if (logout) {
                    AccountSession.leave(this@AccountControls)
                    return@confirm
                }
                error = when {
                    old.isEmpty() -> "Enter your current password."
                    !deleting && (next.length < 8 || next.isBlank()) -> "Use at least 8 characters."
                    !deleting && next != repeat -> "Passwords do not match."
                    !deleting && next == old -> "Choose a different password."
                    else -> ""
                }
                if (error.isNotEmpty()) return@confirm
                busy = true
                scope.launch {
                    try {
                        member.reauthenticate(EmailAuthProvider.getCredential(requireNotNull(member.email), old)).await()
                        if (deleting) {
                            AccountSession.remove(applicationContext, member)
                            AccountSession.leave(this@AccountControls)
                        } else {
                            member.updatePassword(next).await()
                            notice = "Password updated."
                            action = null
                        }
                    } catch (cancel: CancellationException) { throw cancel }
                    catch (e: Exception) { error = accountError(e) }
                    finally { busy = false }
                }
            }) { Text(if (deleting) "Delete permanently" else current.title,
                color = if (deleting) Eco.error else Eco.forest) }
        },
        dismissButton = { TextButton(onClick = { action = null }, enabled = !busy) { Text("Cancel") } }
    )
}
