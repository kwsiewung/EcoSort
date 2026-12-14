package com.ecosort.app

import android.os.Bundle
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal data class GuideGroup(val name: String, val image: Int)

internal val guideGroups = listOf(
    GuideGroup("Paper", R.drawable.guide_item_newspaper),
    GuideGroup("Plastic", R.drawable.guide_item_plastic_bottle),
    GuideGroup("Metal", R.drawable.guide_item_aluminium_can),
    GuideGroup("Glass", R.drawable.guide_item_glass_bottle),
    GuideGroup("E-waste", R.drawable.guide_item_phone),
    GuideGroup("Textiles", R.drawable.guide_item_shirt)
)

class WasteGuideActivity : EcoActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (isFinishing) return
        val repository = WasteGuideRepository()
        screen("Waste Guide") {
            var query by rememberSaveable { mutableStateOf("") }
            var selected by rememberSaveable { mutableStateOf("") }
            var group by rememberSaveable { mutableStateOf("") }
            var regionLabel by rememberSaveable { mutableStateOf(GuideRegion.Malaysia.label) }
            val region = GuideRegion.entries.firstOrNull { it.label == regionLabel } ?: GuideRegion.Malaysia
            val results = remember(query, group) { repository.search(query, group) }

            val config = LocalConfiguration.current
            val columns = if (config.screenWidthDp < 355 || config.fontScale > 1.15f) 2 else 3
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Caption("Find the right bin or collection point for your item.")
                        EcoField(
                            value = query,
                            onValueChange = { query = it; selected = "" },
                            label = { Text("Search for an item") },
                            leadingIcon = { Icon(painterResource(R.drawable.action_search), contentDescription = null) },
                            placeholder = { Text("e.g. Plastic bottle") },
                            trailingIcon = if (query.isNotEmpty()) ({
                                TextButton(onClick = { query = ""; selected = "" }) { Text("Clear") }
                            }) else null,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        RecordChoice("Region", region.label, GuideRegion.entries.map { it.label }) { regionLabel = it }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        guideGroups.chunked(columns).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { entry ->
                                    GuideGroupCard(entry, group == entry.name, Modifier.weight(1f)) {
                                        group = if (group == entry.name) "" else entry.name
                                        selected = ""
                                    }
                                }
                            }
                        }
                    }
                }
                if (group.isNotEmpty() && region == GuideRegion.Malaysia) {
                    item {
                        when (group) {
                            "Paper" -> BinPreview(R.drawable.bin_paper, "Blue bin · Paper")
                            "Plastic", "Metal" -> BinPreview(R.drawable.bin_plastic_aluminium, "Orange bin · Plastic & cans")
                            "Glass" -> BinPreview(R.drawable.bin_glass, "Brown bin · Glass")
                        }
                    }
                }
                item {
                    Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (query.isBlank()) "${group.ifBlank { "All items" }} (${results.size})"
                            else if (results.size == 1) "1 result" else "${results.size} results",
                            modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        if (group.isNotBlank()) {
                            TextButton(onClick = { group = ""; query = ""; selected = "" }) { Text("Clear filters") }
                        }
                    }
                    if (results.isEmpty()) Text("No matches. Try another search or category.")
                }
                items(results, key = { it.name }) { item ->
                    GuideItemCard(
                        item = item,
                        expanded = selected == item.name,
                        route = repository.route(item, region),
                        region = region,
                        onToggle = { selected = if (selected == item.name) "" else item.name },
                        onCentres = { go(NearbyCentresActivity::class.java, EXTRA_CATEGORY to item.category, EXTRA_ITEM_NAME to item.name) },
                        onLog = { go(AddRecordActivity::class.java, EXTRA_CATEGORY to item.category, EXTRA_ITEM_NAME to item.name) }
                    )
                }
            }
        }
    }
}

@Composable
private fun GuideGroupCard(group: GuideGroup, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val fill by androidx.compose.animation.animateColorAsState(
        if (selected) Eco.tint(group.name).second else Eco.white,
        androidx.compose.animation.core.tween(180), label = "Category selection"
    )
    OutlinedCard(
        onClick = onClick,
        modifier = modifier.semantics { this.selected = selected },
        colors = CardDefaults.outlinedCardColors(containerColor = fill),
        border = androidx.compose.foundation.BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            ItemThumbnail(group.image, 36)
            Text(group.name, color = Eco.tint(group.name).first,
                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ItemThumbnail(image: Int, size: Int) {
    Image(painterResource(image), contentDescription = null,
        modifier = Modifier.size(size.dp).clip(RoundedCornerShape(12.dp)))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GuideItemCard(
    item: GuideItem, expanded: Boolean, route: BinRoute, region: GuideRegion,
    onToggle: () -> Unit, onCentres: () -> Unit, onLog: () -> Unit
) {
    Column {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onToggle).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ItemThumbnail(item.image, 56)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(item.name, style = Eco.fonts.titleMedium)
                CategoryBadge(item.category)
            }
            Arrow()
        }
        HorizontalDivider()
        if (expanded) {
            ModalBottomSheet(onDismissRequest = onToggle, containerColor = Eco.white,
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionTitle(item.name, "Close", click = onToggle)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        MaterialImage(item.category, Modifier.size(88.dp), item.name)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            CategoryBadge(item.category)
                            Caption(region.label)
                        }
                    }
                    Text("Preparation", style = Eco.fonts.titleMedium)
                    Text(item.instructions)
                    Text("Disposal", style = Eco.fonts.titleMedium)
                    val (colour, label) = when (route) {
                        BinRoute.Blue -> Eco.tint("Paper").second to if (region == GuideRegion.Singapore)
                            "Blue bin · Mixed recyclables" else "Blue bin · Paper"
                        BinRoute.Orange -> Eco.tint("Plastic").second to "Orange bin · Plastic & cans"
                        BinRoute.ConditionalOrange -> Eco.tint("Plastic").second to route.label
                        BinRoute.Brown -> Eco.mist to "Brown bin · Glass"
                        else -> Eco.mist to route.label
                    }
                    val binImage = if (region == GuideRegion.Malaysia) when (route) {
                        BinRoute.Blue -> R.drawable.bin_paper
                        BinRoute.Orange, BinRoute.ConditionalOrange -> R.drawable.bin_plastic_aluminium
                        BinRoute.Brown -> R.drawable.bin_glass
                        else -> null
                    } else null
                    val collection = collectionVisual(route)
                    if (binImage != null) {
                        BinPreview(binImage, label)
                    } else if (collection != null) {
                        RoutePreview(collection.image, label, collection.tint)
                    } else {
                        Surface(color = colour, shape = MaterialTheme.shapes.small) {
                            Text(label, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                color = Eco.pine, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (route in listOf(BinRoute.ConditionalOrange, BinRoute.Local) ||
                        (route == BinRoute.Textiles && item.malaysia == BinRoute.Reuse))
                        Text("Important notes", style = Eco.fonts.titleMedium)
                    if (route == BinRoute.ConditionalOrange) {
                        Text("If the bin does not list this item, ask a metal recycler whether it accepts it.",
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    if (route == BinRoute.Textiles && item.malaysia == BinRoute.Reuse) {
                        val reuseIdea = when (item.name) {
                            "Towel", "Tablecloth" -> "Reuse it as a cleaning cloth, or donate it if clean and usable."
                            "Canvas tote bag", "School backpack", "Fabric pencil pouch" ->
                                "Repair loose stitching, reuse it for storage or pass it on in good condition."
                            else -> "Repair minor damage, pass it on or donate it if clean and wearable."
                        }
                        RoutePreview(R.drawable.clay_route_reuse, "Reuse or donate", Eco.mist)
                        Text(reuseIdea, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (route == BinRoute.Local) {
                        Text("Use a bin or collection point whose label lists this item.",
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    GuideSource(region, item.category)
                    val localRecordCategory = item.category in categories &&
                        route != BinRoute.Special && route != BinRoute.GlassService
                    if (region == GuideRegion.Kuching && item.malaysia == BinRoute.ConditionalOrange)
                        Caption("Check with the centre before taking this item. You can still log it directly.")
                    if (localRecordCategory && canFindCentres(item, region, route)) {
                        OutlinedButton(onClick = onCentres, shape = Eco.control, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Find nearby centres") }
                    }
                    if (localRecordCategory) {
                        EcoActionButton(R.drawable.action_add, "Log ${item.name}", onLog, Modifier.fillMaxWidth(), tone = ActionTone.Primary)
                    }
                }
            }
        }
    }
}

private data class CollectionVisual(val image: Int, val tint: Color)

private fun collectionVisual(route: BinRoute): CollectionVisual? = when (route) {
    BinRoute.Film -> CollectionVisual(R.drawable.clay_route_film, Eco.mist)
    BinRoute.RigidPlastic -> CollectionVisual(R.drawable.clay_route_rigid, Eco.mist)
    BinRoute.Cartons -> CollectionVisual(R.drawable.clay_route_cartons, Eco.mist)
    BinRoute.ScrapMetal -> CollectionVisual(R.drawable.clay_route_metal, Eco.mist)
    BinRoute.GlassService -> CollectionVisual(R.drawable.clay_route_glass, Eco.mist)
    BinRoute.Ewaste -> CollectionVisual(R.drawable.clay_route_ewaste, Eco.mist)
    BinRoute.Textiles -> CollectionVisual(R.drawable.clay_route_textiles, Eco.mist)
    BinRoute.Reuse -> CollectionVisual(R.drawable.clay_route_reuse, Eco.mist)
    else -> null
}

@Composable
private fun BinPreview(image: Int, label: String) {
    val tint = when (image) {
        R.drawable.bin_paper -> Eco.tint("Paper").second
        R.drawable.bin_plastic_aluminium -> Eco.tint("Plastic").second
        R.drawable.bin_glass -> Eco.mist
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    RoutePreview(image, label, tint)
}

@Composable
private fun RoutePreview(image: Int, label: String, tint: Color) {
    Surface(color = tint, contentColor = Eco.pine, shape = MaterialTheme.shapes.medium) {
        Row(Modifier.fillMaxWidth().padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            ItemThumbnail(image, 64)
            Text(label, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun GuideSource(region: GuideRegion, category: String) {
    val url = when {
        region == GuideRegion.Singapore ->
            "https://www.nea.gov.sg/docs/default-source/our-services/waste-management/recycling-faqs.pdf"
        category == "E-waste" ->
            "https://ewaste.doe.gov.my/about/where-can-i-discharge-recycle-e-waste/"
        region == GuideRegion.Malaysia && category == "Metal" ->
            "https://mpp.gov.my/en/soalan-lazim/"
        region == GuideRegion.Malaysia && category != "Textiles" ->
            "https://www.kkr.gov.my/sites/default/files/2023-09/BUKU-PANDUAN-LATEST-2023.pdf#page=49"
        else -> null
    }
    if (url != null) {
        val uriHandler = LocalUriHandler.current
        var failed by remember(url) { mutableStateOf(false) }
        TextButton(onClick = {
            try {
                uriHandler.openUri(url)
            } catch (_: IllegalArgumentException) {
                failed = true
            }
        }) { Text("View guidance source") }
        if (failed) Text("Could not open the source on this device.", style = MaterialTheme.typography.bodyMedium)
    }
}
