package com.ecosort.app

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Brush
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

const val EXTRA_ITEM_NAME = "itemName"
const val EXTRA_CATEGORY = "category"
const val EXTRA_CENTRE = "centre"
const val EXTRA_RECORD_ID = "recordId"

internal const val EXTRA_HOME_TAB = "ecosort.home_tab"

internal enum class EcoTab(val label: String, val image: Int, val destination: Class<out ComponentActivity>?) {
    Home("Home", R.drawable.clay_nav_home, null),
    Guide("Guide", R.drawable.clay_nav_guide, WasteGuideActivity::class.java),
    Add("Log", R.drawable.clay_nav_add, AddRecordActivity::class.java),
    Centres("Centres", R.drawable.clay_nav_centres, NearbyCentresActivity::class.java),
    History("History", R.drawable.clay_nav_history, RecyclingHistoryActivity::class.java)
}

@Composable
internal fun TabIcon(tab: EcoTab) {
    Image(painterResource(tab.image), null, Modifier.size(if (tab == EcoTab.Add) 38.dp else 32.dp).clip(RoundedCornerShape(10.dp)))
}

abstract class EcoActivity : ComponentActivity() {
    internal val accountKey by lazy { AccountSession.active(this).orEmpty() }

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        if (AccountSession.active(this) != accountKey ||
            (intent.hasExtra("notificationOwner") && intent.getStringExtra("notificationOwner") != accountKey) ||
            (savedInstanceState != null && savedInstanceState.getString("owner", "") != accountKey)) {
            AccountSession.restart(this, AccountActivity::class.java)
        }
    }

    override fun onSaveInstanceState(outState: android.os.Bundle) {
        outState.putString("owner", accountKey)
        super.onSaveInstanceState(outState)
    }

    fun go(destination: Class<out ComponentActivity>, vararg extras: Pair<String, String>) {
        startActivity(Intent(this, destination).apply {
            extras.forEach { (key, value) -> putExtra(key, value) }
        })
    }

    protected var onLog: () -> Unit = { go(AddRecordActivity::class.java) }

    private fun openTab(tab: EcoTab) {
        if (this is WelcomeActivity) {
            tab.destination?.let { go(it) }
        } else {
            startActivity(Intent(this, WelcomeActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(EXTRA_HOME_TAB, tab.name)
            })
        }
    }

    protected var profile by mutableStateOf(EcoProfile("", "Leaf", ""))
        private set

    override fun onResume() {
        super.onResume()
        if (isFinishing) return
        if (AccountSession.active(this) != accountKey) {
            AccountSession.restart(this, AccountActivity::class.java)
            return
        }
        if (this is WelcomeActivity) profile = UserProfileRepository(this).read()
    }

    @Composable
    private fun BottomNavigation(active: EcoTab?) {
        Surface(color = Eco.white) {
            Column(Modifier.navigationBarsPadding()) {
                HorizontalDivider()
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(),
                    verticalAlignment = Alignment.CenterVertically) {
                    EcoTab.entries.forEach { tab ->
                        val activeTab = active == tab
                        val log = tab == EcoTab.Add
                        val ink = if (activeTab || log) Eco.forest else Eco.grey
                        val fill by animateColorAsState(if (activeTab) Eco.sage.copy(alpha = .55f) else Color.Transparent,
                            tween(200), label = "Active tab")
                        Column(Modifier.weight(1f).fillMaxHeight().selectable(activeTab, role = if (log) Role.Button else Role.Tab,
                            onClick = { if (log) onLog() else if (!activeTab) openTab(tab) })
                            .padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center) {
                            Box(Modifier.size(52.dp, 40.dp).background(fill, Eco.control), contentAlignment = Alignment.Center) {
                                TabIcon(tab)
                            }
                            Text(tab.label, color = ink, textAlign = TextAlign.Center, style = Eco.fonts.labelSmall,
                                fontWeight = if (activeTab || log) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }

    fun screen(title: String, home: Boolean = false, content: @Composable () -> Unit) {
        val active = if (home) EcoTab.Home else EcoTab.entries.firstOrNull { it.destination == javaClass }
        val root = active != null && active != EcoTab.Add && !intent.hasExtra(EXTRA_CATEGORY)
        setContent {
            MaterialTheme(colorScheme = Eco.palette, typography = Eco.fonts,
                shapes = Shapes(small = Eco.control, medium = Eco.control, large = Eco.panel, extraLarge = Eco.hero)) {
                Scaffold(topBar = {
                    Row(Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 64.dp)
                        .padding(start = if (root) Eco.gutter else 4.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        if (!root) IconButton(onClick = { onBackPressedDispatcher.onBackPressed() }) {
                            Icon(painterResource(R.drawable.ic_back), "Back", tint = Eco.forest)
                        }
                        Text(title, Modifier.weight(1f).semantics { heading() }, color = Eco.pine,
                            style = if (root) Eco.fonts.headlineMedium else Eco.fonts.titleLarge)
                        if (home) {
                            IconButton(onClick = { go(RemindersActivity::class.java) }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_bell),
                                    contentDescription = "Open recycling reminders",
                                    tint = Eco.forest
                                )
                            }
                        }
                        if (home) IconButton(onClick = { go(ProfileActivity::class.java) },
                            modifier = Modifier.semantics { contentDescription = "Open profile" }) {
                            ProfileAvatar(profile.avatar, Modifier.size(46.dp).background(Eco.sage, androidx.compose.foundation.shape.CircleShape).padding(2.dp).clip(androidx.compose.foundation.shape.CircleShape))
                        }
                    }
                }, bottomBar = { if (root) BottomNavigation(active) }) { padding ->
                    Box(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize().imePadding()) {
                        content()
                    }
                }
            }
        }
    }
}

@Composable
fun EcoField(
    value: String,
    onValueChange: (String) -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    singleLine: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier = modifier,
        placeholder = placeholder,
        trailingIcon = trailingIcon,
        leadingIcon = leadingIcon,
        enabled = enabled,
        singleLine = singleLine,
        keyboardOptions = keyboardOptions,
        shape = Eco.control,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Eco.white,
            unfocusedContainerColor = Eco.white,
            unfocusedBorderColor = Eco.grey
        )
    )
}

@Composable
internal fun EcoOptionButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    tone: ActionTone = ActionTone.Green,
    content: @Composable RowScope.() -> Unit
) {
    Button(
        onClick = onClick, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(
            containerColor = tone.fill,
            contentColor = tone.ink
        ),
        content = content
    )
}



@Composable
fun EcoSection(
    colour: Color = Eco.white,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colour)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

internal enum class ActionTone(val fill: Color, val ink: Color) {
    Sky(Eco.tint("Paper").second, Eco.pine), Lilac(Eco.tint("E-waste").second, Eco.pine),
    Green(Eco.mint, Eco.pine), Primary(Eco.forest, Eco.white), Rose(Eco.white, Eco.error)
}

@Composable
internal fun ActionLabel(icon: Int, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        when (icon) {
            R.drawable.action_gallery -> ClayIllustration(false, Modifier.size(30.dp))
            R.drawable.action_camera -> Image(painterResource(R.drawable.clay_action_camera), null, Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)))
            R.drawable.action_pin -> Image(painterResource(R.drawable.clay_action_location), null, Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)))
            else -> Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp))
        }
        Text(label)
    }
}

@Composable
internal fun EcoActionButton(
    icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: ActionTone = ActionTone.Green
) {
    Button(
        onClick = onClick, modifier = modifier.heightIn(min = 48.dp), enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(containerColor = tone.fill, contentColor = tone.ink),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    ) {
        ActionLabel(icon, label)
    }
}

@Composable
fun SimplePage(horizontalPadding: Dp = 20.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(horizontal = horizontalPadding, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp), content = content)
}

@Composable
internal fun MaterialImage(category: String, modifier: Modifier = Modifier.size(56.dp), item: String = "") {
    val resource = itemImage(item) ?: guideGroups.firstOrNull { it.name == category }?.image
        ?: R.drawable.welcome_earth_hug
    Image(painterResource(resource), contentDescription = null,
        modifier = modifier.clip(RoundedCornerShape(14.dp)))
}

@Composable
internal fun ClayIllustration(clock: Boolean, modifier: Modifier) {
    Canvas(modifier.clip(RoundedCornerShape(28)).background(Eco.tint(if (clock) "Plastic" else "E-waste").second)) {
        val d = size.minDimension / 100f
        fun at(x: Int, y: Int) = Offset(x*d, y*d)
        fun bead(x: Int, y: Int, radius: Int, light: Color, dark: Color) {
            drawCircle(Brush.radialGradient(listOf(light, dark), at(x-radius/3, y-radius/2), radius*d*1.55f),
                radius*d, at(x,y))
        }
        val orange = Color(0xFFF28A50)
        val cream = Color(0xFFFFF8DC)
        drawOval(Color(0x1A442949), at(17,79), Size(66*d,10*d))
        if (clock) {
            for (x in listOf(27,73)) {
                bead(x,26,14,cream,orange)
                bead(x,79,6,Eco.sage,Eco.forest)
            }
            bead(50,52,34,Color(0xFF9CECD7), Eco.forest)
            bead(50,51,27,Eco.white,cream)
            drawLine(Eco.pine,at(50,51),at(50,34),5*d,StrokeCap.Round)
            drawLine(Eco.pine,at(50,51),at(63,58),5*d,StrokeCap.Round)
            bead(50,51,4,cream,orange)
        } else {
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFD2C6FF),Color(0xFF644A9F))),
                at(9,15), Size(82*d,71*d), CornerRadius(15*d))
            drawRoundRect(Brush.verticalGradient(listOf(Eco.white,Color(0xFFB6DFF8))),
                at(16,21), Size(68*d,56*d), CornerRadius(10*d))
            bead(63,37,10,cream,orange)
            drawLine(Color(0xFF40997B),at(25,66),at(41,49),13*d,StrokeCap.Round)
            drawLine(Color(0xFF40997B),at(41,49),at(57,66),13*d,StrokeCap.Round)
            drawLine(Color(0xFF79CC9D),at(54,66),at(67,55),12*d,StrokeCap.Round)
            drawLine(Color(0xFF79CC9D),at(67,55),at(75,66),12*d,StrokeCap.Round)
        }
    }
}
