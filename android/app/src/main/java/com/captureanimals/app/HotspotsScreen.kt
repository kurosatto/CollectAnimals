package com.captureanimals.app

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Parks where many of the 100 can be spotted (species/hotspots.json), matching the
 * web page's Hotspots card: a map with a pin per park, the top parks ranked by animals
 * not captured yet and distance (rankParks), and a detail card whose species chips open their Field Guide pages.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HotspotsScreen(info: ModelInfo, dex: FieldGuide, collection: Map<String, Badge>,
                   onOpenDex: (String) -> Unit, onBack: (() -> Unit)? = null, metric: Boolean = false,
                   friendSeen: Set<String> = emptySet()) {
    if (onBack != null) BackHandler(onBack = onBack)
    val parks = remember(dex) { dex.parks.sortedByDescending { it.species.size } }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = parks.firstOrNull { it.id == selectedId }
    val bySlug = remember(info) { info.species.associateBy { it.slug } }
    val scroll = rememberScrollState()
    // "You are here": the phone's last known spot, once location is allowed.
    val context = LocalContext.current
    var me by remember { mutableStateOf(lastLocation(context)) }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        me = lastLocation(context)
    }

    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (onBack != null) {
            TextButton(onClick = onBack, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                Text("‹ Back")
            }
            Text("Hotspots", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        Text("Parks worth a trip for animals you haven't captured yet. Tap a park to see what lives there.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)

        ParksMap(dex, parks, selectedId, me, Modifier.fillMaxWidth(),
            onLocate = {
                if (hasLocationPermission(context)) me = lastLocation(context) else askLocation.launch(LOCATION_PERMISSIONS)
            }) { selectedId = it }

        selected?.let { park ->
            val caught = park.species.count { it.slug in collection }
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(park.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(park.blurb, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
                    Text("You can spot ${park.species.size} of the 100 here. You've captured $caught of them.",
                        style = MaterialTheme.typography.bodyLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        park.species.forEach { ps ->
                            val s = bySlug[ps.slug] ?: return@forEach
                            val got = ps.slug in collection
                            AssistChip(
                                onClick = { onOpenDex(ps.slug) },
                                // As in the Field Guide: a name stays "???" until you, or a friend, capture it.
                                label = { Text(if (got) "✓ ${s.commonName}" else if (ps.slug in friendSeen) s.commonName else "???") },
                                colors = AssistChipDefaults.assistChipColors(labelColor = rarityColor(s.rarity)),
                            )
                        }
                    }
                }
            }
        }

        val ranked = remember(parks, collection, me) { rankParks(parks, collection.keys, me) }
        var showAll by rememberSaveable { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (me != null) "Best parks near you for animals you haven't captured yet."
                 else "Parks with the most animals you haven't captured yet.",
                Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
            if (me == null) TextButton(onClick = {
                if (hasLocationPermission(context)) me = lastLocation(context) else askLocation.launch(LOCATION_PERMISSIONS)
            }) { Text("Use my location") }
        }
        (if (showAll) ranked else ranked.take(HOTSPOTS_TOP)).forEach { r ->
            val on = r.park.id == selectedId
            Card(
                onClick = { selectedId = r.park.id },
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor =
                    if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(r.park.name, Modifier.weight(1f))
                    Text(if (r.fresh == 0) "All captured" else "${r.fresh} new animal${if (r.fresh == 1) "" else "s"}",
                        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    r.miles?.let {
                        Text(formatMiles(it, metric), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                    }
                }
            }
        }
        if (ranked.size > HOTSPOTS_TOP) {
            TextButton(onClick = { showAll = !showAll }) {
                Text(if (showAll) "Show fewer" else "Show all ${ranked.size} parks")
            }
        }
    }
}
