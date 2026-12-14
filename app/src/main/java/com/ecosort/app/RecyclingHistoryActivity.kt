package com.ecosort.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.*
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class RecyclingHistoryActivity : EcoActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (isFinishing) return
        val repository = RecyclingRecordRepository(this)
        val analytics = RecyclingAnalytics()
        val dayFormat = java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM yyyy", java.util.Locale.ENGLISH)
        screen("Recycling History") {
            val scope = rememberCoroutineScope()
            val records by repository.records.collectAsState(initial = null)
            val local = records.orEmpty()
            var query by rememberSaveable { mutableStateOf(intent.getStringExtra(EXTRA_ITEM_NAME).orEmpty()) }
            var category by rememberSaveable { mutableStateOf("") }
            var period by rememberSaveable { mutableStateOf("All dates") }
            val today = java.time.LocalDate.now()
            val filtered = query.isNotBlank() || category.isNotEmpty() || period != "All dates"
            val hits = remember(query) { matchingNames(query) }
            val visible = local.filter { record ->
                val term = query.trim()
                withinPeriod(record.date, period, today) && (category.isBlank() || record.category == category) &&
                    (record.itemName in hits || record.itemName.contains(term, ignoreCase = true) ||
                        record.centre.contains(term, ignoreCase = true) ||
                        record.category.contains(term, ignoreCase = true))
            }
            var busy by remember { mutableStateOf(false) }
            val notices = remember { SnackbarHostState() }
            LaunchedEffect(Unit) {
                if (intent.getBooleanExtra("record_saved", false)) {
                    intent.removeExtra("record_saved")
                    notices.showSnackbar("Recycling record saved.")
                }
            }
            val editor = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                if (it.resultCode == RESULT_OK) scope.launch { notices.showSnackbar("Recycling record saved.") }
            }
            SideEffect { onLog = { editor.launch(Intent(this@RecyclingHistoryActivity, AddRecordActivity::class.java)) } }
            var toDelete by remember { mutableStateOf<RecyclingRecord?>(null) }

            fun runOperation(operation: suspend () -> String) {
                busy = true
                notices.currentSnackbarData?.dismiss()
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
                    notices.showSnackbar(result)
                }
            }

            LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    if (records == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                    else if (local.isEmpty()) {
                        EmptyState("No recycling yet", "Add your first record to start tracking your activity.")
                        EcoActionButton(R.drawable.action_add, "Log recycling", { editor.launch(Intent(this@RecyclingHistoryActivity, AddRecordActivity::class.java)) },
                            Modifier.fillMaxWidth(), tone = ActionTone.Primary)
                    } else EcoSection {
                        SectionTitle("All time", "Add record") { editor.launch(Intent(this@RecyclingHistoryActivity, AddRecordActivity::class.java)) }
                        ActivitySummary(local)
                        if (filtered) return@EcoSection
                        HorizontalDivider()
                        Text("Records by category", style = Eco.fonts.titleMedium)
                        val counts = analytics.categories(local)
                        Row(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            counts.forEach { (name, count) ->
                                Box(Modifier.weight(count.toFloat()).fillMaxHeight().background(Eco.tint(name).first))
                            }
                        }
                        counts.entries.chunked(2).forEach { entries ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                entries.forEach { (name, count) ->
                                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(Modifier.size(10.dp).background(Eco.tint(name).first, RoundedCornerShape(3.dp)))
                                        Text("$name ($count)", style = Eco.fonts.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTitle("Find a record", if (filtered) "Clear filters" else null, reserveAction = true) {
                            period = "All dates"
                            query = ""
                            category = ""
                        }
                        EcoField(query, { query = it }, label = { Text("Category, item or centre") },
                            leadingIcon = { Icon(painterResource(R.drawable.action_search), contentDescription = null) },
                            singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RecordChoice("Category", category.ifBlank { "All" }, listOf("All") + categories, Modifier.weight(1f)) {
                                category = if (it == "All") "" else it
                            }
                            RecordChoice("Period", period, listOf("All dates", "Today", "This week", "This month"),
                                Modifier.weight(1f)) { period = it }
                        }
                        if (filtered && visible.isNotEmpty()) {
                            val subtotal = analytics.totals(visible).entries.joinToString(" · ") { totalLabel(it.value, it.key) }
                            Text("${recordCount(visible.size)} · $subtotal", color = Eco.forest, style = Eco.fonts.titleMedium)
                        }
                        if (local.isNotEmpty() && visible.isEmpty()) {
                            Text("No records match your filters.")

                        }
                    }
                }
                visible.groupBy { it.date }.forEach { (day, rows) ->
                    item(key = "date:$day") {
                        Text(runCatching { java.time.LocalDate.parse(day).format(dayFormat) }.getOrDefault(day),
                            style = Eco.fonts.titleMedium, color = Eco.grey)
                    }
                    items(rows, key = { it.id }) { record ->
                        EcoSection {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f)) { RecordLine(record) }
                                Box {
                                    var expanded by remember { mutableStateOf(false) }
                                    IconButton(onClick = { expanded = true }, enabled = !busy,
                                        modifier = Modifier.semantics { contentDescription = "Actions for ${record.itemName}" }) {
                                        Text("⋮", style = Eco.fonts.headlineMedium)
                                    }
                                    DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                                        DropdownMenuItem(text = { Text("Edit") }, onClick = {
                                            expanded = false
                                            editor.launch(Intent(this@RecyclingHistoryActivity, AddRecordActivity::class.java)
                                                .putExtra(EXTRA_RECORD_ID, record.id))
                                        })
                                        DropdownMenuItem(text = { Text("Delete", color = Eco.error) },
                                            onClick = { expanded = false; toDelete = record })
                                    }
                                }
                            }
                            record.photo?.let {
                                Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                                    RecordPhoto(File(AccountSession.photos(this@RecyclingHistoryActivity, accountKey), it))
                                }
                            }
                        }
                    }
                }
            }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                SnackbarHost(notices)
            }
            toDelete?.let { record ->
                AlertDialog(
                    onDismissRequest = { toDelete = null },
                    title = { Text("Delete ${record.itemName}?") },
                    text = { Text("This removes the local record. An older cloud backup may still contain it.") },
                    confirmButton = { TextButton(onClick = {
                        toDelete = null
                        runOperation { repository.delete(record); "Record deleted." }
                    }) { Text("Delete") } },
                    dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } }
                )
            }
        }
    }
}
