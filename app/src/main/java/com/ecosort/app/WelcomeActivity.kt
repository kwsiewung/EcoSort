package com.ecosort.app

import android.content.Intent
import android.os.Bundle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

class WelcomeActivity : EcoActivity() {
    private val intro = HugIntro()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (isFinishing) return
        val play = IntroLaunch.takeHome() && savedInstanceState == null
        val repository = RecyclingRecordRepository(this)
        screen("EcoSort", home = true) {
            val records by repository.records.collectAsState(initial = null)
            if (!intro.playing) GuestImport(repository, firstLogin = true)
            SimplePage {
                Surface(shape = Eco.hero, color = Eco.mint) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(if (profile.nickname.isBlank()) "Hello!" else "Hi, ${profile.nickname}!",
                                    style = Eco.fonts.headlineLarge, color = Eco.pine)
                                Text("Give everyday items a second life.", color = Eco.pine, style = Eco.fonts.bodyLarge)
                            }
                            Image(painterResource(R.drawable.welcome_earth_hug), null,
                                intro.anchor(Modifier.fillMaxWidth(.34f).aspectRatio(1f).clip(androidx.compose.foundation.shape.CircleShape)))
                        }
                        EcoActionButton(R.drawable.action_add, "Log recycling", { go(AddRecordActivity::class.java) },
                            Modifier.fillMaxWidth(), tone = ActionTone.Primary)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionTitle("Your activity")
                    if (records == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                    else ActivitySummary(records.orEmpty())
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf(EcoTab.Guide, EcoTab.Centres).forEach { tab ->
                        Surface(onClick = { go(requireNotNull(tab.destination)) }, modifier = Modifier.weight(1f),
                            shape = Eco.panel, color = Eco.white, border = BorderStroke(1.dp, Eco.line)) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    TabIcon(tab)
                                    Arrow()
                                }
                                Text(if (tab == EcoTab.Guide) "Waste guide" else "Nearby centres", style = Eco.fonts.titleMedium)
                            }
                        }
                    }
                }
                Column {
                    SectionTitle("Recent activity", "View all") { go(RecyclingHistoryActivity::class.java) }
                    if (records?.isEmpty() == true) EmptyState("No records yet", "Log your first item to see it here.")
                    records.orEmpty().take(3).forEach { record ->
                        Surface(onClick = { go(RecyclingHistoryActivity::class.java, EXTRA_ITEM_NAME to record.itemName) },
                            color = androidx.compose.ui.graphics.Color.Transparent, shape = Eco.control) {
                            RecordLine(record, thumbnail = true)
                        }
                    }
                }
            }
        }
        if (play) intro.attach(this)
        openRequestedTab(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openRequestedTab(intent)
    }

    private fun openRequestedTab(intent: Intent) {
        val key = intent.getStringExtra(EXTRA_HOME_TAB) ?: return
        intent.removeExtra(EXTRA_HOME_TAB)
        EcoTab.entries.firstOrNull { it.name == key }?.destination?.let { go(it) }
    }
}

@Composable
internal fun ProjectPurpose() {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("EcoSort helps you sort everyday waste, find recycling centres and keep a record of what you recycle.")
        Text("SDG 12 · Responsible Consumption and Production",
            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = Eco.forest)
        Text("Target 12.5 encourages waste reduction through prevention, reduction, recycling and reuse.",
            style = MaterialTheme.typography.bodySmall)
    }
}
