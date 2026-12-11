package com.captureanimals.app

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.DateFormat
import java.util.Date
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.roundToInt

// "An unknown bug": the words the website uses for a category.
private val CATEGORY_WORD = mapOf("invertebrate" to "bug", "marine" to "ocean animal")

/** Full-page Field Guide entry for one species. */
@Composable
fun DexEntryScreen(number: Int, s: Species, badge: Badge?, dex: FieldGuide, sets: List<String> = emptyList(),
                   metric: Boolean = false, seenByFriend: Boolean = false, named: Boolean = true,
                   photos: @Composable () -> Unit = {}, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val details = dex.details[s.slug]
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
            Text("‹ Field Guide")
        }
        // Another state's species (opened from Photos) has no number in this state's guide.
        val kind = s.category.replaceFirstChar { it.uppercase() }
        Text(if (number > 0) "#%03d · %s".format(number, kind) else kind,
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.outline)
        // As on the website and the Field Guide tiles: the name is the reward for capturing it
        // (or for a friend capturing it).
        Text(if (named) s.commonName else "???", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (named) s.scientificName else "An unknown ${CATEGORY_WORD[s.category] ?: s.category}",
                style = MaterialTheme.typography.bodySmall)
            RarityTag(s.rarity)
        }
        if (!named) Text("Capture it, or have a friend capture it, to learn its name.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)

        // Sized to the screen's height when the phone is held sideways, so it isn't taller than the screen.
        Box(Modifier.align(Alignment.CenterHorizontally).fitSideways(4f / 3f).clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            // Signed in, the photo is on the game server; offline it's a file on the phone.
            val remote = badge?.photo?.takeIf { it.startsWith("/") && !java.io.File(it).exists() }
            val photo = produceState<android.graphics.Bitmap?>(null, badge?.photo) {
                value = badge?.photo?.takeIf { remote == null }?.let { LocalPhotos.load(it, 1280) }
            }.value
            if (remote != null) {
                RemoteImage(remote, "Your ${s.commonName}", Modifier.fillMaxSize())
            } else if (photo != null) {
                Image(photo.asImageBitmap(), contentDescription = "Your ${s.commonName}",
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PixelSprite(s.slug, caught = false, Modifier.size(128.dp))
                    Text("Not captured yet", color = MaterialTheme.colorScheme.outline)
                    // As on the website: a friend's capture is why you can see its name.
                    if (seenByFriend) Text("A friend has captured it", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline)
                }
            }
        }
        details?.takeIf { it.safety == "caution" || it.safety == "danger" }?.let { SafetyCard(it) }
        if (badge != null) {
            InkStamp("Captured")
            Text("Captured ${badge.count}× — first on " +
                DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(badge.firstCaughtAt)),
                style = MaterialTheme.typography.bodyMedium)
        }

        if (details != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Size", details.size, Modifier.weight(1f))
                StatCard("Weight", details.weight, Modifier.weight(1f))
            }
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(
                containerColor = rarityColor(s.rarity).copy(alpha = 0.12f))) {
                Column(Modifier.padding(16.dp)) {
                    Text("Fun facts", style = MaterialTheme.typography.labelLarge, color = rarityColor(s.rarity))
                    // Same as the web page: the facts are the reward for catching it.
                    if (badge == null) Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        TabIcon("ui_ic_lock", Modifier.size(20.dp))
                        Text("  Capture it to read its fun facts.", style = MaterialTheme.typography.bodyMedium)
                    }
                    else {
                        val context = LocalContext.current
                        // facts.json is read off the main thread the first time.
                        val facts = produceState(listOf(details.funFact).filter { it.isNotBlank() }, s.slug, details.funFact) {
                            value = listOf(details.funFact).filter { it.isNotBlank() } +
                                withContext(Dispatchers.IO) { FunFacts.of(context, s.slug) }
                        }.value
                        facts.forEach { Text("• $it", style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(top = 4.dp)) }
                    }
                }
            }
        }

        dex.seasons[s.slug]?.takeIf { it.months.any { n -> n > 0 } }?.let { season ->
            WhenToLook(season, dex.dayNight(s.slug), rarityColor(s.rarity))
        }

        Text("Where to find it", style = MaterialTheme.typography.titleMedium)
        RangeMap(dex, s.slug, rarityColor(s.rarity), Modifier.align(Alignment.CenterHorizontally))
        details?.whereToFind?.takeIf { it.isNotBlank() }?.let {
            IconText("pin", it, style = MaterialTheme.typography.bodyMedium)
        }
        details?.activeTime?.takeIf { it.isNotBlank() }?.let { LabeledLine("Most active", it) }
        details?.spottingTip?.takeIf { it.isNotBlank() }?.let { LabeledLine("Spotting tip", it) }
        // No known parks for this animal (many in Europe): leave the line out, as on the website.
        dex.hotspotsFor(s.slug).takeIf { it.isNotEmpty() }?.let { LabeledLine("Hotspots", it.joinToString(", ")) }
        if (sets.isNotEmpty()) LabeledLine("Sets", sets.joinToString(", "))
        // Which minigames it can play once you have it, as on the website.
        if (badge != null) {
            val context = LocalContext.current
            produceState(emptyList<String>(), s.slug) { value = withContext(Dispatchers.IO) { MinigameKinds.of(context, s.slug) } }
                .value.takeIf { it.isNotEmpty() }?.let { LabeledLine("Minigames", it.joinToString(", ")) }
        }
        // A grid step of 0.25° is about 25 km; NC's finer 0.125° grid is about 12 km.
        val km = (dex.ranges.step * 100).roundToInt()
        // Miles first in the US, km first elsewhere, like the sizes above.
        val mi = (km * 0.62).roundToInt()
        Text("Each square is about ${if (metric) "$km km ($mi mi)" else "$mi mi ($km km)"} across; darker means more of the " +
            "${dex.ranges.sightings(s.slug)} recent iNaturalist sightings in ${dex.region}.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
        // Signed in: everyone's photos of it, as on the website.
        photos()
    }
}

/** Same wording as the web page: watch from a distance, never approach. */
@Composable
fun SafetyCard(d: SpeciesDetails) {
    val danger = d.safety == "danger"
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(
        containerColor = (if (danger) Color(0xFFD64545) else Color(0xFFE0A100)).copy(alpha = 0.15f))) {
        IconText("warn", (if (danger) "Dangerous: " else "") + d.safetyNote +
            (if (d.safeDistance.isNotBlank()) " Stay at least ${d.safeDistance} away." else ""),
            Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

/** "When to look": best months, a day/night hint and a bar per month, as on the website. */
@Composable
private fun WhenToLook(season: Season, dayNight: String?, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("When to look", style = MaterialTheme.typography.titleMedium)
        Text("Best months: ${season.bestMonths()}", style = MaterialTheme.typography.bodyMedium)
        dayNight?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        val max = season.months.maxOrNull()?.coerceAtLeast(1) ?: 1
        Row(Modifier.fillMaxWidth().height(56.dp), horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.Bottom) {
            season.months.forEachIndexed { i, n ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    val frac = (n.toFloat() / max).coerceAtLeast(0.05f)
                    Box(Modifier.fillMaxWidth().height((40 * frac).dp).clip(RoundedCornerShape(2.dp))
                        .background(if (n >= 0.6 * max) color else color.copy(alpha = 0.3f)))
                    Text("JFMAMJJASOND"[i].toString(), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline)
                }
            }
        }
    }
}

@Composable
private fun LabeledLine(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier) {
    Card(modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
            Text(value, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/**
 * Equirectangular frame around a state outline, with longitudes squeezed by the cosine
 * of its middle latitude, which is close enough at state scale. With a drawn map, its
 * own frame; otherwise widened a little to the west so offshore sightings (whales,
 * seals) stay on the California map.
 */
class StateFrame(o: Outline) {
    val minLon = o.frame?.get(0) ?: (o.minLon - 0.6)
    val maxLon = o.frame?.get(1) ?: (o.maxLon + 0.2)
    val minLat = o.frame?.get(2) ?: (o.minLat - 0.2)
    val maxLat = o.frame?.get(3) ?: (o.maxLat + 0.2)
    private val kx = cos(Math.toRadians((minLat + maxLat) / 2))
    val aspect = (o.frame?.get(4) ?: ((maxLon - minLon) * kx / (maxLat - minLat))).toFloat()

    fun x(lon: Double, width: Float) = ((lon - minLon) / (maxLon - minLon) * width).toFloat()
    fun y(lat: Double, height: Float) = ((maxLat - lat) / (maxLat - minLat) * height).toFloat()

    fun outlinePath(o: Outline, size: Size): Path = Path().apply {
        for (ring in o.rings) {
            moveTo(x(ring[0], size.width), y(ring[1], size.height))
            for (i in 2 until ring.size step 2) lineTo(x(ring[i], size.width), y(ring[i + 1], size.height))
            close()
        }
    }
}

/**
 * The state's drawn map (or its plain outline) with the species' sightings as soft
 * green washes on top, like a field guide's range map.
 */
private val mapPlates = java.util.concurrent.ConcurrentHashMap<String, ImageBitmap>()

@Composable
fun RangeMap(dex: FieldGuide, slug: String, color: Color, modifier: Modifier = Modifier) {
    val g = dex.ranges
    val frame = remember(dex) { StateFrame(dex.outline) }
    val context = LocalContext.current
    // The state's drawn map plate, decoded off the main thread once per state.
    val map = produceState(dex.mapAsset?.let { mapPlates[it] }, dex.mapAsset) {
        val a = dex.mapAsset
        value = if (a == null) null else mapPlates[a] ?: withContext(Dispatchers.IO) {
            runCatching { context.assets.open(a).use(BitmapFactory::decodeStream)?.asImageBitmap() }.getOrNull()
        }?.also { mapPlates[a] = it }
    }.value
    val wash = Color(0xFF2F7D4F)
    val land = MaterialTheme.colorScheme.surfaceVariant
    val sea = MaterialTheme.colorScheme.surface
    val border = MaterialTheme.colorScheme.outline
    val cells = g.cells[slug].orEmpty()
    val maxCount = cells.maxOfOrNull { it[2] } ?: 1

    Canvas(modifier.fitSideways(frame.aspect, share = .85f).clip(RoundedCornerShape(16.dp)).background(sea)) {
        val path = frame.outlinePath(dex.outline, size)
        if (map != null) drawImage(map, dstSize = IntSize(size.width.toInt(), size.height.toInt()),
            filterQuality = FilterQuality.High)
        else drawPath(path, land)
        val cw = frame.x(frame.minLon + g.step, size.width)
        for ((col, row, n) in cells) {
            val lon = g.lon0 + (col + 0.5) * g.step
            val lat = g.lat0 + (row + 0.5) * g.step
            // Log scale so a few sightings still show next to city hotspots.
            val t = (0.25 + 0.75 * ln(1.0 + n) / ln(1.0 + maxCount)).toFloat()
            val c = Offset(frame.x(lon, size.width), frame.y(lat, size.height))
            val r = cw * 1.1f
            val ink = if (map != null) wash else color
            drawCircle(Brush.radialGradient(listOf(ink.copy(alpha = 0.8f * t), ink.copy(alpha = 0f)), c, r), r, c)
        }
        if (map == null) drawPath(path, border, style = Stroke(width = 1.5.dp.toPx()))
    }
}
