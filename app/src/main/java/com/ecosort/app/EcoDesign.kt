package com.ecosort.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal object Eco {
    val forest = Color(0xFF185C43)
    val pine = Color(0xFF103D30)
    val sage = Color(0xFFA8C5A2)
    val mint = Color(0xFFE3EEDF)
    val paper = Color(0xFFF8F8F2)
    val white = Color.White
    val mist = Color(0xFFF0F1E9)
    val sun = Color(0xFFF2C66D)
    val ink = Color(0xFF202B25)
    val grey = Color(0xFF5E6B62)
    val line = Color(0xFFDCE4DA)
    val error = Color(0xFFB94A48)
    val gutter = 20.dp
    val panel = RoundedCornerShape(20.dp)
    val control = RoundedCornerShape(14.dp)
    val hero = RoundedCornerShape(28.dp)
    val palette = lightColorScheme(
        primary = forest, onPrimary = white, primaryContainer = mint, onPrimaryContainer = pine,
        secondary = pine, secondaryContainer = sage, onSecondaryContainer = pine,
        tertiary = pine, tertiaryContainer = sun, onTertiaryContainer = pine,
        background = paper, onBackground = ink, surface = white, onSurface = ink,
        surfaceVariant = mist, onSurfaceVariant = grey, outline = grey, outlineVariant = line,
        surfaceContainer = white, surfaceContainerHigh = white, surfaceContainerHighest = mist,
        error = error, onError = white, inverseSurface = pine, inverseOnSurface = white
    )
    private fun type(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
        TextStyle(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)
    val fonts = Typography(
        displaySmall = type(34,40,FontWeight.Bold), headlineLarge = type(30,36,FontWeight.Bold),
        headlineMedium = type(26,32,FontWeight.SemiBold), headlineSmall = type(24,30,FontWeight.SemiBold),
        titleLarge = type(20,26,FontWeight.SemiBold), titleMedium = type(16,22,FontWeight.SemiBold),
        titleSmall = type(14,20,FontWeight.SemiBold), bodyLarge = type(16,24), bodyMedium = type(14,20),
        bodySmall = type(13,18), labelLarge = type(14,20,FontWeight.SemiBold),
        labelMedium = type(13,18,FontWeight.Medium), labelSmall = type(11,16,FontWeight.Medium)
    )
    private val tints = mapOf(
        "Paper" to (Color(0xFF3268A0) to Color(0xFFE5EFF9)),
        "Plastic" to (Color(0xFFA95322) to Color(0xFFFCEADB)),
        "Metal" to (Color(0xFF53636E) to Color(0xFFE8EDF0)),
        "Glass" to (Color(0xFF326F56) to Color(0xFFE0F1E7)),
        "E-waste" to (Color(0xFF7455A3) to Color(0xFFEEE7F7)),
        "Textiles" to (Color(0xFF994568) to Color(0xFFF7E5EC))
    )
    fun tint(name: String) = tints[name] ?: (pine to mint)
}

@Composable
internal fun CategoryBadge(name: String) {
    val (ink, background) = Eco.tint(name)
    Text(name, Modifier.background(background, RoundedCornerShape(7.dp)).padding(8.dp, 3.dp),
        color = ink, style = Eco.fonts.labelMedium)
}

@Composable
internal fun Caption(text: String) {
    Text(text, color = Eco.grey, style = Eco.fonts.bodyMedium)
}

@Composable
internal fun SectionTitle(title: String, action: String? = null, reserveAction: Boolean = false, click: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = if (reserveAction) 48.dp else 0.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).semantics { heading() }, style = Eco.fonts.titleLarge, color = Eco.pine)
        if (action != null) TextButton(onClick = click) { Text(action) }
    }
}

@Composable
internal fun SettingsRow(title: String, icon: Int, enabled: Boolean = true, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(enabled = enabled, role = Role.Button, onClick = click),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), null, tint = if (enabled) Eco.forest else Eco.grey)
        Text(title, Modifier.weight(1f), style = Eco.fonts.titleMedium, color = if (enabled) Eco.ink else Eco.grey)
        if (enabled) Arrow()
    }
}

@Composable
internal fun Arrow(down: Boolean = false) {
    Canvas(Modifier.size(20.dp)) {
        rotate(if (down) 90f else 0f) {
            val stroke = 2.dp.toPx()
            val point = center.copy(x = size.width * .64f)
            for (y in listOf(.25f,.75f)) drawLine(Eco.grey, center.copy(x = size.width * .38f, y = size.height*y),
                point, stroke, StrokeCap.Round)
        }
    }
}

@Composable
internal fun EmptyState(title: String, detail: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Image(painterResource(R.drawable.clay_nav_history), null, Modifier.size(52.dp))
        Column { Text(title, style = Eco.fonts.titleMedium); Caption(detail) }
    }
}

@Composable
internal fun ActivitySummary(rows: List<RecyclingRecord>) {
    val totals = remember(rows) { RecyclingAnalytics().totals(rows) }
    val (weight, unit) = summaryWeight(totals["kg"] ?: 0.0)
    val stats = listOf(
        "Records" to rows.size.toString(),
        "Pieces" to (totals["pieces"] ?: 0.0).toLong().toString(),
        unit to weight
    )
    val tones = listOf(Eco.pine to Eco.mint, Eco.tint("Paper"), Eco.tint("Plastic"))
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val density = LocalDensity.current
    val gap = 6.dp
    val inset = 4.dp
    val numberStyle = Eco.fonts.headlineMedium.copy(lineHeight = 34.sp)

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Measure with the same font and density used for drawing, including the rounding mark.
        val rowSpace = constraints.maxWidth - 2 * with(density) { gap.roundToPx() }
        val paddingPx = 2 * with(density) { inset.roundToPx() }
        val cardSpace = rowSpace / 3 - paddingPx
        fun widthOf(text: String, style: TextStyle) =
            measurer.measure(text, style = style, softWrap = false, maxLines = 1).size.width

        fun fittingSize(value: String, available: Int) = listOf(28, 26, 24, 21, 18).firstOrNull {
            widthOf(value, numberStyle.copy(fontSize = it.sp)) <= available
        }

        val sizes = stats.map { fittingSize(it.second, cardSpace) }
        val inline = sizes.all { it != null } &&
            stats.all { widthOf(it.first, Eco.fonts.labelLarge) <= cardSpace }

        @Composable
        fun CardContent(index: Int, modifier: Modifier) {
            val (label, value) = stats[index]
            val (ink, fill) = tones[index]
            val size = if (inline) sizes[index] else fittingSize(value, constraints.maxWidth - paddingPx)
            Column(
                modifier.background(fill, Eco.control).padding(horizontal = inset, vertical = 8.dp)
                    .semantics(mergeDescendants = true) {},
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(value, color = ink, style = numberStyle.copy(fontSize = (size ?: 18).sp),
                    textAlign = TextAlign.Center)
                Text(label, style = Eco.fonts.labelLarge, color = Eco.pine, textAlign = TextAlign.Center)
            }
        }

        if (inline) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                stats.indices.forEach { CardContent(it, Modifier.weight(1f)) }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                stats.indices.forEach { CardContent(it, Modifier.fillMaxWidth()) }
            }
        }
    }
    val packages = totals.filterKeys { it == "bags" || it == "bundles" }
    if (packages.isNotEmpty()) Caption(packages.entries.joinToString("  ·  ") { totalLabel(it.value, it.key) })
}

@Composable
internal fun RecordLine(record: RecyclingRecord, thumbnail: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MaterialImage(record.category, Modifier.size(46.dp), record.itemName)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(record.itemName, style = Eco.fonts.titleMedium)
            if (thumbnail) Caption(displayDate(record.date)) else {
                if (record.itemName != record.category) CategoryBadge(record.category)
                if (record.centre.isNotBlank()) Caption(record.centre)
            }
        }
        Text(amountLabel(record.quantity, record.unit), Modifier.widthIn(max = 112.dp),
            color = Eco.forest, style = Eco.fonts.labelLarge, textAlign = TextAlign.End)
        if (thumbnail) Arrow()
    }
}

@Composable
internal fun FieldError(message: String) {
    Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = Eco.error, style = Eco.fonts.bodyMedium)
}
