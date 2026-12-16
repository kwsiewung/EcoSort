package com.ecosort.app

import android.app.DatePickerDialog
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Calendar
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AddRecordActivity : EcoActivity() {
    private var photo by mutableStateOf<String?>(null)
    private val drafts = mutableSetOf<String>()
    private val photoStore by lazy { RecyclingRecordRepository(this) }

    override fun onDestroy() {
        if (isFinishing) {
            val candidates = drafts.toList() + listOfNotNull(pendingPhoto)
            if (candidates.isNotEmpty()) {
                val store = photoStore
                kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                    candidates.forEach { store.discardUnused(it) }
                }
            }
        }
        super.onDestroy()
    }

    private var pendingPhoto: String? = null
    private var cameraMessage by mutableStateOf("")
    private var importing by mutableStateOf(false)
    private val capturePhoto = object : ActivityResultContracts.TakePicture() {
        override fun createIntent(context: Context, input: Uri): Intent =
            super.createIntent(context, input).apply {
                clipData = ClipData.newRawUri("Recycling photo", input)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            }
    }
    private val camera = registerForActivityResult(capturePhoto) { success ->
        val name = pendingPhoto
        pendingPhoto = null
        if (success && name != null && photoFile(name).length() > 0) {
            drafts.add(name)
            photo = name
        } else if (name != null) {
            photoFile(name).delete()
            if (success) cameraMessage = "The camera returned an empty photo. Try again or choose a photo."
        }
    }
    private val gallery = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@registerForActivityResult
        importing = true
        cameraMessage = ""
        lifecycleScope.launch {
            val name = "${UUID.randomUUID()}.image"
            val target = photoFile(name)
            try {
                withContext(Dispatchers.IO) {
                    target.parentFile?.mkdirs()
                    val input = checkNotNull(contentResolver.openInputStream(uri))
                    input.use { source ->
                        target.outputStream().use { output ->
                            val buffer = ByteArray(8192)
                            var total = 0L
                            while (true) {
                                val read = source.read(buffer)
                                if (read < 0) break
                                total += read
                                require(total <= 20L * 1024 * 1024)
                                output.write(buffer, 0, read)
                            }
                        }
                    }
                    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(target.path, options)
                    require(options.outWidth > 0 && options.outHeight > 0)
                }
                drafts.add(name)
                photo = name
            } catch (error: CancellationException) {
                target.delete()
                throw error
            } catch (_: Exception) {
                target.delete()
                cameraMessage = "Could not open this image. Try an image under 20 MB."
            } finally {
                importing = false
            }
        }
    }

    private fun pickDate(current: String, onDate: (String) -> Unit) {
        val today = LocalDate.now()
        val date = runCatching { LocalDate.parse(current) }.getOrNull()
            ?.takeIf { it.year >= 1900 && it <= today } ?: today
        val dialog = DatePickerDialog(this, { _, year, month, day ->
            onDate(LocalDate.of(year, month + 1, day).toString())
        }, date.year, date.monthValue - 1, date.dayOfMonth)
        dialog.datePicker.minDate = Calendar.getInstance().apply { clear(); set(1900, 0, 1) }.timeInMillis
        dialog.datePicker.maxDate = System.currentTimeMillis()
        dialog.show()
    }

    private fun photoFile(name: String) = File(AccountSession.photos(this@AddRecordActivity, accountKey), name)

    private fun takePhoto() {
        val name = "${UUID.randomUUID()}.jpg"
        val file = photoFile(name)
        cameraMessage = ""
        try {
            file.parentFile?.mkdirs()
            file.createNewFile()
            pendingPhoto = name
            camera.launch(FileProvider.getUriForFile(this, "$packageName.photos", file))
        } catch (_: Exception) {
            pendingPhoto = null
            file.delete()
            cameraMessage = "Could not open the camera. Check the emulator camera settings or choose a photo."
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList("drafts", ArrayList(drafts))
        outState.putString("photo", photo)
        outState.putString("pendingPhoto", pendingPhoto)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (isFinishing) return
        drafts.addAll(savedInstanceState?.getStringArrayList("drafts").orEmpty())
        photo = savedInstanceState?.getString("photo")
        pendingPhoto = savedInstanceState?.getString("pendingPhoto")
        val id = intent.getStringExtra(EXTRA_RECORD_ID)
        val repository = RecyclingRecordRepository(this)
        screen(if (id == null) "Log recycling" else "Edit record") {
            val scope = rememberCoroutineScope()
            var loaded by rememberSaveable { mutableStateOf(id == null) }
            var itemName by rememberSaveable { mutableStateOf(intent.getStringExtra(EXTRA_ITEM_NAME).orEmpty()) }
            var category by rememberSaveable { mutableStateOf(intent.getStringExtra(EXTRA_CATEGORY).orEmpty()) }
            var centre by rememberSaveable { mutableStateOf(intent.getStringExtra(EXTRA_CENTRE).orEmpty()) }
            var quantity by rememberSaveable { mutableStateOf("1") }
            var unit by rememberSaveable { mutableStateOf(recommendedUnit(category)) }
            var manual by rememberSaveable { mutableStateOf(false) }
            val amounts = rememberSaveable { android.os.Bundle() }
            fun switchUnit(next: String) {
                if (next == unit) return
                amounts.putString(unit, quantity)
                if (isWeight(unit)) amounts.putString("weightUnit", unit)
                val previous = if (isWeight(next)) amounts.getString("weightUnit") else next
                quantity = previous?.let { changeWeight(amounts.getString(it, "1"), it, next) } ?: "1"
                unit = next
            }
            var date by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
            var message by rememberSaveable { mutableStateOf("") }
            var saving by remember { mutableStateOf(false) }
            androidx.activity.compose.BackHandler(enabled = saving) { }

            LaunchedEffect(id) {
                if (id != null && !loaded) {
                    try {
                        val record = repository.find(id)
                        if (record == null) message = "This record could not be found."
                        else {
                            category = record.category
                            itemName = record.itemName.takeUnless { it == record.category }.orEmpty()
                            quantity = if (record.unit == "pieces") record.quantity.toLong().toString() else BigDecimal.valueOf(record.quantity).stripTrailingZeros().toPlainString()
                            unit = record.unit
                            manual = true
                            date = record.date
                            centre = record.centre
                            photo = record.photo
                            loaded = true
                        }
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        message = "Could not open this record."
                    }
                }
            }

            val scroll = rememberScrollState()
            var submitted by rememberSaveable { mutableStateOf(false) }
            val quantityIssue = if (submitted) quantityError(quantity, unit) else null
            val dateIssue = if (submitted) dateError(date) else null
            Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                if (!loaded) {
                    Text(message.ifBlank { "Loading record…" })
                } else {
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        EcoSection {
                            Text("What are you recycling?", style = Eco.fonts.titleLarge)
                            EcoField(
                                value = centre,
                                onValueChange = { newLocation ->
                                    centre = newLocation
                                    if (category.isNotBlank() && category !in categoriesForCentre(newLocation.trim())) {
                                        category = ""
                                        itemName = ""
                                    }
                                },
                                label = { Text("Location (optional)") },
                                placeholder = { Text("e.g. Home or a recycling centre") },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !saving,
                                singleLine = true
                            )
                            RecordChoice("Category", category, categoriesForCentre(centre.trim()), Modifier.fillMaxWidth(), R.drawable.action_category) {
                                if (category != it) itemName = ""
                                category = it
                                if (!manual || unit !in unitsFor(it)) {
                                    manual = false
                                    switchUnit(recommendedUnit(it))
                                }
                                message = ""
                            }
                            if (submitted && category !in categories) FieldError("Choose a category.")
                            if (category.isNotBlank()) {
                                val names = remember(category, centre) {
                                    recordItems(category, centre)
                                }
                                val general = "General $category"
                                RecordChoice("Item", itemName.ifBlank { general }, listOf(general) + names,
                                    Modifier.fillMaxWidth(), R.drawable.action_search, category) {
                                    message = ""
                                    itemName = if (it == general) "" else it
                                }
                                if (itemName.isBlank()) Caption("General saves only the category.")
                                else if (itemName !in names) FieldError("Select an available $category item or choose General.")
                            }
                        }
                        EcoSection {
                            Text("Amount & date", style = Eco.fonts.titleMedium)
                            UnitPicker(category, unit) { manual = true; switchUnit(it) }
                            QuantityInput(quantity, unit, enabled = !saving, onChange = { quantity = it; manual = true })
                            quantityIssue?.let { FieldError(it) }
                            OutlinedButton(
                                onClick = { pickDate(date) { date = it } },
                                enabled = !saving,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                                shape = Eco.control,
                                border = BorderStroke(1.dp, Eco.sage),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = Eco.mint,
                                    contentColor = Eco.pine
                                )
                            ) {
                                Text("Date", color = Eco.pine)
                                Spacer(Modifier.weight(1f))
                                ActionLabel(R.drawable.ic_calendar, displayDate(date))
                            }
                            dateIssue?.let { FieldError(it) }
                            if (centre.isNotEmpty()) Text("Centre · $centre")
                        }
                        EcoSection {
                            Text(if (photo == null) "Photo (optional)" else "Attached photo", style = Eco.fonts.titleMedium)
                            photo?.let { name ->
                                RecordPhoto(photoFile(name))
                                EcoActionButton(R.drawable.action_delete, "Remove photo", { photo = null },
                                    modifier = Modifier.fillMaxWidth(), enabled = !saving && !importing, tone = ActionTone.Rose)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                EcoActionButton(R.drawable.action_camera, "Camera", ::takePhoto, tone = ActionTone.Sky,
                                    modifier = Modifier.weight(1f), enabled = !saving && !importing)
                                EcoActionButton(R.drawable.action_gallery, "Gallery", onClick = {
                                    try {
                                        gallery.launch("image/*")
                                    } catch (_: android.content.ActivityNotFoundException) {
                                        cameraMessage = "No photo picker is available on this device."
                                    }
                                }, modifier = Modifier.weight(1f), enabled = !saving && !importing, tone = ActionTone.Lilac)
                            }
                            if (importing) LinearProgressIndicator(Modifier.fillMaxWidth())
                            if (cameraMessage.isNotBlank()) Text(cameraMessage)
                        }
                    }
                    if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error)
                    Button(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).heightIn(min = 48.dp),
                        enabled = !saving && !importing,
                        shape = Eco.control,
                        onClick = save@{
                            if (saving || importing) return@save
                            submitted = true
                            message = ""
                            if (category !in categories || (itemName.isNotBlank() && itemName !in recordItems(category, centre)) || quantityError(quantity, unit) != null || dateError(date) != null) {
                                scope.launch { scroll.animateScrollTo(0) }
                                return@save
                            }
                            saving = true
                            val selectedPhoto = photo
                            val saveRecord = suspend { repository.save(id, category, quantity, unit, date, centre.trim(), selectedPhoto, itemName) }
                            scope.launch {
                                try {
                                    saveRecord()
                                    if (id == null && callingActivity == null) {
                                        startActivity(Intent(this@AddRecordActivity, RecyclingHistoryActivity::class.java)
                                            .putExtra("record_saved", true))
                                    } else setResult(RESULT_OK)
                                    finish()
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (error: IllegalArgumentException) {
                                    message = error.message ?: "Check your input."
                                } catch (_: Exception) {
                                    message = "Could not save the record. Try again."
                                } finally {
                                    saving = false
                                }
                            }
                        }
                    ) { ActionLabel(R.drawable.action_save, if (saving) "Saving…" else if (id == null) "Save record" else "Save changes") }
                }
            }
        }
    }
}

@Composable
private fun QuantityInput(quantity: String, unit: String, enabled: Boolean, onChange: (String) -> Unit) {
    val step = if (unit == "kg") BigDecimal("0.1") else BigDecimal.ONE
    val amount = quantity.trim().toBigDecimalOrNull()
        ?.takeIf { it.scale() in -6..12 && it.precision() <= 20 } ?: BigDecimal.ZERO
    val limit = BigDecimal(if (unit == "g") "1000000000" else "1000000")
    fun adjust(delta: BigDecimal) {
        onChange((amount + delta).coerceIn(step, limit).stripTrailingZeros().toPlainString())
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(onClick = { adjust(step.negate()) }, enabled = enabled && amount > step,
            modifier = Modifier.size(48.dp).semantics { contentDescription = "Decrease quantity" },
            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Eco.mint, contentColor = Eco.pine)) {
            Text("−")
        }
        EcoField(quantity, onChange, label = { Text("Quantity ($unit)") }, singleLine = true,
            enabled = enabled, modifier = Modifier.weight(1f),
            keyboardOptions = KeyboardOptions(keyboardType = if (isWeight(unit)) KeyboardType.Decimal else KeyboardType.Number))
        FilledTonalIconButton(onClick = { adjust(step) }, enabled = enabled && amount < limit,
            modifier = Modifier.size(48.dp).semantics { contentDescription = "Increase quantity" },
            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Eco.mint, contentColor = Eco.pine)) {
            Text("+")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RecordChoice(
    label: String, selected: String, options: List<String>,
    modifier: Modifier = Modifier.fillMaxWidth(), icon: Int? = null, itemCategory: String = "",
    choose: (String) -> Unit
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val hero = label == "Category" && icon == R.drawable.action_category
    val artwork = label in listOf("Avatar", "Favourite category", "Category", "Item")
    val material = itemCategory.ifBlank { selected }
    val (ink, tint) = Eco.tint(material)
    Surface(onClick = { open = true }, modifier = modifier.heightIn(min = 60.dp),
        shape = Eco.control, border = BorderStroke(1.dp, ink.copy(alpha = 0.35f)),
        color = tint) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (hero && selected.isBlank()) Image(painterResource(R.drawable.welcome_earth_hug), null, Modifier.size(64.dp).clip(Eco.control))
            else if (label == "Item" && selected.startsWith("General ")) Icon(painterResource(R.drawable.action_search), null, tint = ink)
            else if (label == "Avatar") ProfileAvatar(selected, Modifier.size(40.dp))
            else if (artwork && (material in categories || material == "Leaf"))
                MaterialImage(material, Modifier.size(if (hero) 64.dp else 40.dp), if (label == "Item") selected else "")
            else if (icon != null) Icon(painterResource(icon), null, tint = Eco.forest, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f)) {
                Text(label, style = Eco.fonts.bodySmall, color = Eco.grey)
                Text(if (label == "Avatar") avatarLabel(selected) else selected.ifBlank { "Choose a category" },
                    style = if (hero) Eco.fonts.titleLarge else Eco.fonts.titleMedium,
                    color = if (hero || artwork) ink else Eco.pine)
            }
            Arrow(down = true)
        }
    }
    if (open) {
        var query by rememberSaveable { mutableStateOf("") }
        val matches = remember(options, query) {
            val hits = matchingNames(query)
            options.filter { it in hits || it.contains(query.trim(), ignoreCase = true) }
        }
        ModalBottomSheet(onDismissRequest = { open = false }, containerColor = Eco.white,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            val searchable = label == "Item"
            val sheetSize = if (searchable) Modifier.fillMaxHeight(.82f) else Modifier
            Column(sheetSize.fillMaxWidth().imePadding().padding(horizontal = Eco.gutter)) {
                SectionTitle("Select ${label.lowercase()}", "Close") { open = false }
                if (searchable) EcoField(query, { query = it }, { Text("Search items") },
                    Modifier.fillMaxWidth(), singleLine = true)
                if (matches.isEmpty()) Caption("No matching items. Try a shorter search.")
                if (hero || label == "Avatar" || label == "Favourite category") {
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                        val columns = if (this@BoxWithConstraints.maxWidth >= 316.dp && androidx.compose.ui.platform.LocalDensity.current.fontScale < 1.2f) 3 else 2
                        Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            options.chunked(columns).forEach { group ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    group.forEach { option ->
                                        val chosen = option == selected
                                        val (textColor, fill) = Eco.tint(option)
                                        Surface(Modifier.weight(1f).selectable(chosen, role = Role.RadioButton,
                                            onClick = { choose(option); open = false }),
                                            shape = Eco.control, color = if (chosen) fill else Eco.white,
                                            border = BorderStroke(if (chosen) 2.dp else 1.dp, if (chosen) textColor else Eco.line)) {
                                            Column(Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                if (label == "Avatar") ProfileAvatar(option, Modifier.size(52.dp))
                                                else if (option != "None") MaterialImage(option, Modifier.size(52.dp))
                                                else Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) { Text("—") }
                                                Spacer(Modifier.height(6.dp))
                                                Text(if (label == "Avatar") avatarLabel(option) else option, color = textColor, style = Eco.fonts.labelLarge)
                                            }
                                            if (chosen) Box(Modifier.padding(6.dp), contentAlignment = Alignment.TopEnd) {
                                                Text("✓", color = Eco.white, modifier = Modifier.background(Eco.forest,
                                                    androidx.compose.foundation.shape.CircleShape).padding(horizontal = 5.dp), style = Eco.fonts.labelMedium)
                                            }
                                        }
                                    }
                                    repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                } else LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false), contentPadding = PaddingValues(vertical = 12.dp)) {
                    items(matches, key = { it }) { option ->
                        val active = option == selected
                        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp)
                            .background(if (active) Eco.mint else Eco.white, Eco.control)
                            .selectable(active, role = Role.RadioButton, onClick = { choose(option); open = false })
                            .padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (searchable || (label == "Category" && option in categories)) {
                                MaterialImage(itemCategory.ifBlank { option }, Modifier.size(44.dp), option)
                                Spacer(Modifier.width(12.dp))
                            }
                            Text(option, Modifier.weight(1f), style = Eco.fonts.bodyLarge)
                            RadioButton(selected = active, onClick = null)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RecordPhoto(file: File) {
    val bitmap by produceState<android.graphics.Bitmap?>(null, file.path) {
        value = withContext(Dispatchers.IO) {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, options)
            var sample = 1
            while (maxOf(options.outWidth, options.outHeight) / sample > 1024) sample *= 2
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    }
    bitmap?.let {
        var zoom by remember { mutableStateOf(false) }
        Image(it.asImageBitmap(), "Enlarge recycling photo", Modifier.fillMaxWidth().height(150.dp).clickable { zoom = true })
        if (zoom) androidx.compose.ui.window.Dialog(onDismissRequest = { zoom = false }) {
            Surface(shape = Eco.panel, color = Eco.white) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(it.asImageBitmap(), "Recycling photo", Modifier.fillMaxWidth().weight(1f, false))
                    TextButton(onClick = { zoom = false }) { Text("Close") }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnitPicker(category: String, unit: String, select: (String) -> Unit) {
    var more by remember(category) { mutableStateOf(false) }
    val extra = unitsFor(category).drop(basicUnits.size)
    val (ink, fill) = Eco.tint(category)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        basicUnits.forEach { option ->
            val active = option == unit
            FilterChip(active, { select(option) }, label = { Text(if (option == "pieces") "Pieces" else option) },
                leadingIcon = if (active) ({ Text("✓") }) else null,
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = fill, selectedLabelColor = ink))
        }
        if (extra.isNotEmpty()) Box {
            FilterChip(unit in extra, { more = true }, label = {
                Text(if (unit in extra) unit.replaceFirstChar { it.uppercase() } else "More")
            }, trailingIcon = { Arrow(down = true) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = fill, selectedLabelColor = ink))
            DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                extra.forEach { option ->
                    DropdownMenuItem(text = { Text(option.replaceFirstChar { it.uppercase() }) },
                        onClick = { more = false; select(option) })
                }
            }
        }
    }
}
