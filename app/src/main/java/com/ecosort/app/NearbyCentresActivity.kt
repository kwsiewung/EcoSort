package com.ecosort.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class LocationTracker(private val context: Context) {
    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun permitted() = granted(Manifest.permission.ACCESS_FINE_LOCATION) ||
        granted(Manifest.permission.ACCESS_COARSE_LOCATION)

    @SuppressLint("MissingPermission")
    suspend fun current(): Location? {
        check(permitted()) { "Location permission was denied." }
        val priority = if (granted(Manifest.permission.ACCESS_FINE_LOCATION))
            Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY
        val token = CancellationTokenSource()
        return try {
            LocationServices.getFusedLocationProviderClient(context)
                .getCurrentLocation(priority, token.token).await()
        } finally {
            token.cancel()
        }
    }

    @Suppress("DEPRECATION")
    suspend fun fromAddress(query: String): Location? {
        val address = query.trim()
        // The existing demo centres are in Kuching. A city-only search can work offline.
        val city = address.trimEnd(',').lowercase(Locale.ROOT)
        if (city in listOf("kuching", "kuching, sarawak", "kuching sarawak")) {
            return Location("kuching city reference").apply {
                latitude = 1.5535
                longitude = 110.3593
            }
        }
        check(Geocoder.isPresent()) { "Address search is unavailable on this device." }
        return withContext(Dispatchers.IO) {
            Geocoder(context, Locale.getDefault()).getFromLocationName(address, 1)
                ?.firstOrNull()?.takeIf { it.hasLatitude() && it.hasLongitude() }?.let { match ->
                    Location("address lookup").apply {
                        latitude = match.latitude
                        longitude = match.longitude
                    }
                }
        }
    }

    fun distance(location: Location, centre: Centre): Float {
        val result = FloatArray(1)
        Location.distanceBetween(location.latitude, location.longitude, centre.latitude, centre.longitude, result)
        return result[0] / 1000
    }
}

@OptIn(ExperimentalLayoutApi::class)
class NearbyCentresActivity : EcoActivity() {
    private val tracker by lazy { LocationTracker(this) }
    private var current by mutableStateOf<Location?>(null)
    private var status by mutableStateOf("")
    private var loading by mutableStateOf(false)
    private val permission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (tracker.permitted()) {
            locate()
        } else {
            current = null
            status = "Location access declined. Enter a town or address instead."
        }
    }

    private fun locate() {
        if (loading) return
        if (!tracker.permitted()) {
            permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            return
        }
        loading = true
        status = "Getting your location…"
        lifecycleScope.launch {
            try {
                current = tracker.current()
                if (current == null) {
                    status = "Device location is unavailable. Try entering an address."
                } else {
                    status = "Sorted by straight-line distance from your device location."
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                current = null
                status = "Could not get device location. Try entering an address."
            } finally {
                loading = false
            }
        }
    }

    private fun searchAddress(value: String) {
        if (loading) return
        val query = value.trim()
        if (query.length !in 2..160) {
            status = "Enter a town or street address of 2–160 characters."
            return
        }
        current = null
        loading = true
        status = "Finding your location…"
        lifecycleScope.launch {
            try {
                current = tracker.fromAddress(query)
                status = if (current != null) "Sorted by straight-line distance from $query."
                    else "No location found. Try a town name with its state."
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                status = "Address lookup is unavailable. Try again or use Kuching as a demo location."
            } finally {
                loading = false
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (isFinishing) return
        val category = intent.getStringExtra(EXTRA_CATEGORY).orEmpty()
        screen("Nearby Centres") {
            var address by rememberSaveable { mutableStateOf("") }
            val position = current
            val centres = sampleCentres.filter { category.isBlank() || category in it.materials }
                .sortedBy { centre -> position?.let { tracker.distance(it, centre) } ?: 0f }
            SimplePage {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Caption("Use your location or enter a starting point to see how far away each centre is.")
                    Caption("Tap Log recycling on a centre card to include that centre in your record.")
                    EcoField(address, { address = it; current = null; status = "" }, label = { Text("Town or address") },
                        placeholder = { Text("e.g. Kuching, Sarawak") },
                        modifier = Modifier.fillMaxWidth(), enabled = !loading, singleLine = true)
                    if (status.isNotBlank()) Text(status, style = Eco.fonts.bodyMedium,
                        color = when {
                            loading -> Eco.grey
                            status.startsWith("Sorted") -> Eco.forest
                            else -> Eco.error
                        })
                    EcoActionButton(R.drawable.action_search, "Sort by distance", { searchAddress(address) },
                        Modifier.fillMaxWidth(), enabled = !loading, tone = ActionTone.Primary)
                    EcoActionButton(R.drawable.action_pin, "Use my location", ::locate,
                        modifier = Modifier.fillMaxWidth(), enabled = !loading)
                    if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())

                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionTitle(if (category.isEmpty()) "Sample centres" else "Centres for $category")
                    if (position != null) Caption("Straight-line distances · Nearest first")
                }
                if (centres.isEmpty()) Text("No centres found for this category.")
                centres.forEachIndexed { index, centre ->
                    val nearest = position != null && index == 0
                    EcoSection(if (nearest) Eco.mint else Eco.white) {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) { ActionLabel(R.drawable.action_pin, centre.name) }
                            position?.let {
                                Text(String.format(Locale.US, "%.1f km", tracker.distance(it, centre)),
                                    color = Eco.forest, style = Eco.fonts.titleMedium)
                            }
                        }
                        if (nearest) Text("Nearest centre", style = Eco.fonts.labelLarge, color = Eco.forest)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            centre.materials.forEach { CategoryBadge(it) }
                        }
                        HorizontalDivider()
                        TextButton(onClick = {
                            go(AddRecordActivity::class.java, EXTRA_CATEGORY to category, EXTRA_CENTRE to centre.name,
                                EXTRA_ITEM_NAME to intent.getStringExtra(EXTRA_ITEM_NAME).orEmpty())
                        }, modifier = Modifier.fillMaxWidth()) {
                            ActionLabel(R.drawable.action_add, "Log recycling")
                            Spacer(Modifier.weight(1f))
                            Arrow()
                        }
                    }
                }
            }
        }
    }
}
