package com.ecosort.app

import android.Manifest
import androidx.compose.ui.semantics.*
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

class RemindersActivity : EcoActivity() {
    private var resumeTick by mutableIntStateOf(0)

    override fun onResume() {
        super.onResume()
        resumeTick++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (isFinishing) return
        val settingsRepository = ReminderSettingsRepository(this)
        val recordRepository = RecyclingRecordRepository(this)
        val favourite = UserProfileRepository(this).read().favourite
        ReminderNotifier.ensureChannel(this)

        screen("Reminders") {
            val stored = remember { settingsRepository.read() }
            var saved by remember { mutableStateOf(stored) }
            var enabled by rememberSaveable { mutableStateOf(stored.enabled) }
            var frequency by rememberSaveable { mutableStateOf(stored.frequency) }
            var day by rememberSaveable { mutableStateOf(stored.day) }
            var time by rememberSaveable { mutableStateOf(stored.time) }
            var testFeedback by remember { mutableStateOf("") }
            var message by rememberSaveable { mutableStateOf("") }
            var pendingSave by rememberSaveable { mutableStateOf(false) }
            var permissionGranted by rememberSaveable { mutableStateOf(false) }
            val allowed = remember(resumeTick) { ReminderNotifier.canNotify(this@RemindersActivity) }
            val records by recordRepository.records.collectAsState(initial = null)

            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted && pendingSave) {
                    permissionGranted = true
                } else if (!granted) {
                    pendingSave = false
                    message = "Notifications are blocked, so reminders cannot be shown. Allow them in Settings."
                }
            }

            fun commit() {
                try {
                    val updated = settingsRepository.save(ReminderSettings(enabled, frequency, time, day))
                    saved = updated
                    if (updated.enabled) {
                        ReminderScheduler.schedule(applicationContext, updated)
                        message = "Reminder saved. Next reminder: ${ReminderScheduler.describeNext(updated)}"
                    } else {
                        ReminderScheduler.cancel(applicationContext)
                        message = "Reminders are turned off."
                    }
                } catch (error: IllegalArgumentException) {
                    message = error.message.orEmpty()
                }
            }

            fun save() {
                message = ""
                when {
                    !enabled || allowed -> commit()
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                        pendingSave = true
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    else -> message = "Notifications are turned off for EcoSort. Allow them in Settings."
                }
            }

            LaunchedEffect(permissionGranted) {
                if (permissionGranted) {
                    permissionGranted = false
                    pendingSave = false
                    commit()
                }
            }

            fun openNotificationSettings() {
                startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
            }

            fun pickTime() {
                val current = runCatching { LocalTime.parse(time) }.getOrDefault(LocalTime.of(9, 0))
                TimePickerDialog(this@RemindersActivity, { _, hour, minute ->
                    time = String.format(Locale.US, "%02d:%02d", hour, minute)
                }, current.hour, current.minute, true).show()
            }

            val preview = records?.let { ReminderMessages.compose(it, LocalDate.now(), favourite) }

            SimplePage {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Image(
                        painter = painterResource(R.drawable.reminder_clock),
                        contentDescription = null,
                        modifier = Modifier.size(70.dp)
                    )
                    Column {
                        Text("Your schedule", style = Eco.fonts.titleLarge)
                        Caption("Choose when to log your recycling.")
                    }
                }
                if (allowed) Text("Notifications allowed", color = Eco.forest, style = Eco.fonts.labelLarge)
                if (!allowed) {
                    EcoSection(Eco.tint("Plastic").second) {
                        Text("Notifications are off", style = MaterialTheme.typography.titleMedium)
                        Text("EcoSort needs permission to show reminders.")
                        EcoOptionButton(onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                openNotificationSettings()
                            }
                        }) { Text("Allow notifications") }
                        TextButton(onClick = { openNotificationSettings() }) { Text("Open notification settings") }
                    }
                }

                EcoSection() {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Remind me to log my recycling", Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium)
                        Switch(modifier = Modifier.semantics { contentDescription = "Recycling reminders" }, checked = enabled, onCheckedChange = { enabled = it })
                    }
                    HorizontalDivider()
                    if (enabled) {
                        RecordChoice("Repeat", frequency, reminderFrequencies, Modifier.fillMaxWidth()) { frequency = it }
                        if (frequency == "Weekly") {
                            RecordChoice("Day", day, reminderDays, Modifier.fillMaxWidth()) { day = it }
                        }
                        EcoActionButton(R.drawable.ic_calendar, "Time · $time", { pickTime() },
                            modifier = Modifier.fillMaxWidth())
                    } else Caption(if (saved.enabled) "Save changes to turn reminders off." else "Turn on reminders to choose a time.")
                    EcoActionButton(R.drawable.action_save, "Save changes", { save() },
                        modifier = Modifier.fillMaxWidth(), tone = ActionTone.Primary,
                        enabled = enabled != saved.enabled || (enabled && (frequency != saved.frequency || day != saved.day || time != saved.time)))
                    if (message.isNotBlank()) Text(message)
                    if (saved.enabled && allowed) {
                        val when_ = if (saved.frequency == "Weekly") "every ${saved.day}" else "every day"
                        Text("Active · $when_ at ${saved.time}", style = MaterialTheme.typography.labelLarge)
                    }
                }

                EcoSection(Eco.tint("Paper").second) {
                    Text("Notification preview", style = MaterialTheme.typography.titleMedium)
                    if (preview == null) {
                        Text("Loading your records…")
                    } else {
                        Text(preview.title, style = MaterialTheme.typography.titleSmall)
                        Text(preview.body)
                    }
                    EcoOptionButton(enabled = allowed, onClick = {
                        if (allowed) {
                            ReminderScheduler.sendTest(applicationContext)
                            testFeedback = "Test notification requested. Pull down the status bar to see it."
                        } else {
                            testFeedback = "Allow notifications first."
                        }
                    }) { Text("Send test notification") }
                    if (testFeedback.isNotEmpty()) Text(testFeedback, Modifier.semantics {
                        liveRegion = LiveRegionMode.Polite
                    }, style = Eco.fonts.bodyMedium)
                }
            }
        }
    }
}
