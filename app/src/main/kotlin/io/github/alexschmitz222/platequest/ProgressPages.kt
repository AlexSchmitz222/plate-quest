// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.luminance
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import io.github.alexschmitz222.platequest.core.AchievementKind
import io.github.alexschmitz222.platequest.core.Achievements
import io.github.alexschmitz222.platequest.core.GoalKind
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import io.github.alexschmitz222.platequest.core.Badge
import io.github.alexschmitz222.platequest.core.CollectionGoal
import io.github.alexschmitz222.platequest.core.CollectionGoals
import io.github.alexschmitz222.platequest.core.Country
import io.github.alexschmitz222.platequest.core.Ranks

/** The pages behind the progress overview. */
enum class ProgressPage(@StringRes val title: Int) {
    COUNTRIES(R.string.link_all_countries),
    BADGES(R.string.badges_title),
    RANKS(R.string.ranks_title),
    PASSPORT(R.string.passport_title),
}

@Composable
internal fun ProgressLink(icon: Int, title: String, value: String, onClick: () -> Unit) = ListItem(
    headlineContent = { Text(title) },
    supportingContent = { Text(value) },
    leadingContent = { SymbolIcon(icon, null) },
    trailingContent = { SymbolIcon(R.drawable.ic_chevron_right, null) },
    colors = rowColors(),
    modifier = Modifier.clickable(onClick = onClick),
)

@Composable
internal fun CountryCard(country: Country, p: io.github.alexschmitz222.platequest.core.Progress, onOpen: (Country) -> Unit) {
    AppCard(Modifier.fillMaxWidth().softSize(), onClick = { onOpen(country) }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(flag(country.code), style = MaterialTheme.typography.headlineMedium)
                Text(country.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                if (p.total > 0 && p.found >= p.total) Seal(country)
                Text(stringResource(R.string.progress_format, p.found, p.total), style = MaterialTheme.typography.titleMedium)
            }
            ProgressBar(p.fraction.toFloat(), Modifier.fillMaxWidth())
            if (p.bonus > 0) {
                var explain by rememberSaveable { mutableStateOf(false) }
                androidx.compose.material3.SuggestionChip(onClick = { explain = true }, label = { Text(stringResource(R.string.bonus_format, p.bonus)) })
                if (explain) androidx.compose.material3.AlertDialog(
                    onDismissRequest = { explain = false },
                    title = { Text(stringResource(R.string.bonus_title)) },
                    text = { Text(stringResource(R.string.bonus_explain)) },
                    confirmButton = { androidx.compose.material3.TextButton({ explain = false }) { Text(stringResource(R.string.close)) } },
                )
            }
        }
    }
}

@Composable
private fun GoalRow(g: CollectionGoal) {
    val context = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (g.complete) SymbolIcon(R.drawable.ic_check_circle, null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row {
                Text(goalTitle(context, g.kind, g.state, g.country.code), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                if (!g.complete) Text("${g.found}/${g.total}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!g.complete) ProgressBar(g.fraction, Modifier.fillMaxWidth())
        }
    }
}

/** The goals of the selected country that are under way (the overview shows only a few). */
@Composable
internal fun CountryGoalsCard(goals: List<CollectionGoal>) {
    AppCard(Modifier.fillMaxWidth().softSize()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.badges_next), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            goals.forEach { GoalRow(it) }
        }
    }
}

/** One sticker of the sticker book: a milestone, a collection, a country seal or a hidden one. */
class Sticker(val key: String, val emoji: String, val title: String, val text: String?, val progress: String?, val fraction: Float, val earned: Boolean, val count: Int = 1, val gold: Boolean = false)

private fun AchievementKind.symbol(): String = when (this) {
    AchievementKind.FOUND -> "🔎"
    AchievementKind.COUNTRIES -> "🌍"
    AchievementKind.COMPLETED_COUNTRIES -> "🏆"
    AchievementKind.COMPLETED_STATES -> "🥇"
    AchievementKind.BONUS -> "⭐"
    AchievementKind.SIGHTINGS -> "👀"
    AchievementKind.FIRST_ABROAD -> "✈️"
    AchievementKind.FIRST_PLACE -> "📍"
    AchievementKind.SEEN_AGAIN -> "🔁"
    AchievementKind.STREAK -> "🔥"
}

/** How many symbols a milestone shows (1 to 5): the higher the level the more, spread evenly over its levels. */
private fun milestoneCount(kind: AchievementKind, target: Int): Int {
    val (index, count) = Achievements.tier(kind, target)
    if (count <= 1) return 1
    return minOf(5, 1 + Math.round(index * minOf(4, count - 1).toFloat() / (count - 1)))
}

/** Rare stickers are gold: bonus plates, and the highest level of every row of milestones. */
private fun isRare(kind: AchievementKind, target: Int): Boolean {
    val (index, count) = Achievements.tier(kind, target)
    return kind == AchievementKind.BONUS || (count > 1 && index == count - 1)
}

/** A state goal wears the flag of its country, the one-letter codes a letter symbol. */
private fun goalEmoji(kind: GoalKind, countryCode: String): String = if (kind == GoalKind.STATE) flag(countryCode) else "🔤"

/** Emoji and title of something that was reached, for the "latest" list. */
@Composable
private fun reachedLabel(vm: AtlasViewModel, r: Reached): Pair<String, String> {
    val context = LocalContext.current
    return when (r) {
        is Reached.Achievement -> r.kind.symbol().repeat(milestoneCount(r.kind, r.target)) to achievementTitle(context, r.kind, r.target)
        is Reached.Goal -> goalEmoji(r.kind, r.countryCode) to goalTitle(context, r.kind, vm.shownState(r.countryCode, r.state), r.countryCode)
        is Reached.Badge -> r.badge.emoji() to stringResource(r.badge.nameRes())
        is Reached.Rank -> "🚗" to stringResource(R.string.rank_reached, stringResource(rankRes(r.rank)))
    }
}

/** All stickers in four groups; everything is derived from the collection except the hidden ones. */
class Stickers(val milestones: List<Sticker>, val collections: List<Sticker>, val countries: List<Sticker>, val hidden: List<Sticker>) {
    val all: List<Sticker> get() = milestones + collections + countries + hidden
    val earned: Int get() = all.count { it.earned }
    val total: Int get() = all.size
}

@Composable
fun rememberStickers(vm: AtlasViewModel): Stickers {
    val context = LocalContext.current
    // The texts of the hidden ones must be read in composition, not inside remember.
    val hiddenNames = Badge.entries.map { stringResource(it.nameRes()) to stringResource(it.textRes()) }
    val hiddenLabel = stringResource(R.string.badge_hidden)
    val seals = vm.mainCountries.map { stringResource(R.string.seal_complete, it.name) }
    return remember(vm.atlas, vm.countries, vm.defaultCode, vm.badges, vm.chillMode, hiddenNames, seals) {
        val stats = vm.stats()
        fun order(list: List<Sticker>) = list.sortedWith(compareBy({ !it.earned }, { -it.fraction }))
        Stickers(
            order(vm.goals(stats).map { Sticker("a-${it.kind}-${it.target}", it.kind.symbol(), achievementTitle(context, it.kind, it.target), null, "${it.current}/${it.target}", it.fraction, it.unlocked, milestoneCount(it.kind, it.target), isRare(it.kind, it.target)) }),
            order(CollectionGoals.all(vm.atlas, vm.countries).map { Sticker("g-${it.country.code}-${it.kind}-${it.state}", goalEmoji(it.kind, it.country.code), goalTitle(context, it.kind, it.state, it.country.code), null, "${it.found}/${it.total}", it.fraction, it.complete) }),
            order(vm.mainCountries.mapIndexed { i, c -> vm.atlas.progress(c).let { p -> Sticker("c-${c.code}", flag(c.code), seals[i], null, "${p.found}/${p.total}", p.fraction.toFloat(), p.total > 0 && p.found >= p.total) } }),
            Badge.entries.mapIndexed { i, b -> val earned = b.id in vm.badges; Sticker("h-${b.id}", if (earned) b.emoji() else "❔", if (earned) hiddenNames[i].first else hiddenLabel, if (earned) hiddenNames[i].second else null, null, if (earned) 1f else 0f, earned, gold = true) },
        )
    }
}

/** "Reached with M on 3 Nov 2026" for something in the log; null when nothing is known of it (a sticker not yet earned). */
@Composable
internal fun reachedWhen(vm: AtlasViewModel, key: String): String? {
    val info = vm.reachedDetail[key] ?: return null
    val millis = info.millis ?: return stringResource(R.string.reached_undated)
    val date = formatDate(millis)
    val code = info.regionCode ?: vm.countries.firstOrNull { it.code == info.countryCode }?.name
    return if (code != null) stringResource(R.string.reached_with, code, date) else stringResource(R.string.reached_on, date)
}

/**
 * When an earned sticker was reached, or null if that is not known: from the log of what was reached, and for a country
 * seal from the find that completed the country (the latest first sighting among its entries).
 */
internal fun stickerMillis(vm: AtlasViewModel, s: Sticker): Long? {
    if (s.key.startsWith("c-")) {
        val country = vm.countries.firstOrNull { "c-${it.code}" == s.key } ?: return null
        val entries = country.regions.filter { !it.bonus }.map { it.code }.ifEmpty { listOf(null) }
        return entries.map { code -> vm.atlas.sighting(country.code, code)?.firstSeenMillis ?: return null }.maxOrNull()
    }
    return stickerKey(vm, s.key)?.let { vm.reachedDetail[it]?.millis }
}

/** The line under an earned sticker: when it was reached (with which find, where the log knows it), or that the date is unknown. */
@Composable
internal fun stickerWhen(vm: AtlasViewModel, s: Sticker): String {
    stickerKey(vm, s.key)?.let { key -> reachedWhen(vm, key)?.let { if (vm.reachedDetail[key]?.millis != null) return it } }
    val millis = stickerMillis(vm, s) ?: return stringResource(R.string.reached_undated)
    return stringResource(R.string.reached_on, formatDate(millis))
}

/** The key of what a sticker stands for in the log, or null (a country seal is no log entry). */
private fun stickerKey(vm: AtlasViewModel, id: String): String? {
    val p = id.split('-', limit = 4)
    return when (p[0]) {
        "a" -> "A\t${p[1]}\t${p[2]}"
        "g" -> "G\t${p[2]}\t${p[1]}\t${vm.stableStateName(p[1], p.getOrNull(3).orEmpty().let { if (it == "null") "" else it })}"
        "h" -> "B\t${id.removePrefix("h-")}"
        else -> null
    }
}

/** The last three things reached, newest first; the whole card opens the sticker book. */
@Composable
internal fun LatestStickers(vm: AtlasViewModel, onAll: () -> Unit) {
    val latest = vm.reachedLog.reversed().mapNotNull { parseReached(it) }.take(3)
    AppCard(Modifier.fillMaxWidth().softSize(), onClick = onAll, onClickLabel = stringResource(R.string.badges_all)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.badges_latest), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                SymbolIcon(R.drawable.ic_chevron_right, null)
            }
            if (latest.isEmpty()) Text(stringResource(R.string.badges_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
            latest.forEach { r ->
                val (emoji, name) = reachedLabel(vm, r)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(emoji, style = MaterialTheme.typography.headlineSmall)
                    Column {
                        Text(name, style = MaterialTheme.typography.bodyLarge)
                        reachedWhen(vm, r.key())?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
    }
}

@Composable
fun AllCountriesPage(vm: AtlasViewModel, onOpen: (Country) -> Unit, onBack: () -> Unit) {
    val progress = vm.mainCountries.associateWith { vm.progressWithExtras(it) }
    Page(ProgressPage.COUNTRIES.title, onBack) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(vm.mainCountries, key = { it.code }) { c -> CountryCard(c, progress.getValue(c), onOpen) }
        }
    }
}

/** The sticker book: four groups of tiles. Open ones are grey, earned ones in colour, hidden ones a question mark. */
@Composable
fun BadgesPage(vm: AtlasViewModel, onBack: () -> Unit) {
    val stickers = rememberStickers(vm)
    var open: Sticker? by remember { mutableStateOf(null) }
    // Only what has been reached, unless the open ones are asked for.
    var showOpen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    Page(ProgressPage.BADGES.title, onBack) { padding ->
        LazyVerticalGrid(
            GridCells.Adaptive(104.dp), Modifier.padding(padding), contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.progress_format, stickers.earned, stickers.total), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    androidx.compose.material3.FilterChip(showOpen, { showOpen = !showOpen }, { Text(stringResource(R.string.stickers_show_open)) })
                }
            }
            listOf(
                R.string.stickers_milestones to stickers.milestones, R.string.stickers_collections to stickers.collections,
                R.string.stickers_countries to stickers.countries, R.string.stickers_hidden to stickers.hidden,
            ).forEach { (title, all) ->
                val list = if (showOpen) all else all.filter { it.earned }
                if (list.isEmpty()) return@forEach
                item(key = "t-$title", span = { GridItemSpan(maxLineSpan) }) {
                    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(title), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        Text(stringResource(R.string.progress_format, all.count { it.earned }, all.size), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(list, key = { it.key }) { StickerTile(it, stickerMillis(vm, it)) { open = it } }
            }
        }
    }
    open?.let { s ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { open = null },
            icon = { Text(s.emoji.repeat(s.count), style = MaterialTheme.typography.headlineLarge) },
            title = { Text(s.title, textAlign = TextAlign.Center) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    s.text?.let { Text(it, textAlign = TextAlign.Center) }
                    if (s.earned) Text(stickerWhen(vm, s), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
                    Text(
                        if (s.earned) stringResource(R.string.sticker_earned) else stringResource(R.string.sticker_open, s.progress ?: ""),
                        textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = { androidx.compose.material3.TextButton({ open = null }) { Text(stringResource(R.string.close)) } },
        )
    }
}

/** A sticker looks like a car plaque (as on a number plate): a scalloped disc, a ring, the symbol in the middle. Open ones are grey, with the progress as an arc on the ring. */
@Composable
private fun StickerTile(s: Sticker, reachedMillis: Long?, onClick: () -> Unit) {
    val gold = s.gold && s.earned
    val ring = if (gold) androidx.compose.ui.graphics.Color(0xFFE0A800) else if (s.earned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val face = if (gold) androidx.compose.ui.graphics.Color(0xFF5A4300) else if (s.earned) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(88.dp), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().fillMaxHeight()) {
                val c = center
                val outer = size.minDimension / 2f
                // The scalloped edge of the plaque.
                val path = androidx.compose.ui.graphics.Path()
                val teeth = 28
                for (i in 0 until teeth * 2) {
                    val r = if (i % 2 == 0) outer else outer - 3.dp.toPx()
                    val a = Math.PI * i / teeth
                    val point = Offset(c.x + (r * kotlin.math.cos(a)).toFloat(), c.y + (r * kotlin.math.sin(a)).toFloat())
                    if (i == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
                }
                path.close()
                drawPath(path, ring)
                drawCircle(face, outer - 7.dp.toPx(), c)
                // A thin ring inside; on an open sticker it fills up with the progress.
                val inner = outer - 11.dp.toPx()
                val stroke = androidx.compose.ui.graphics.drawscope.Stroke(2.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                drawCircle(ring.copy(alpha = 0.35f), inner, c, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                if (!s.earned && s.fraction > 0f) {
                    drawArc(ring, -90f, 360f * s.fraction, false, Offset(c.x - inner, c.y - inner), Size(inner * 2, inner * 2), style = stroke)
                }
            }
            // 1 centred; 2 side by side; 3 a triangle (point up); 4 a diamond (point down); 5 a pentagon (point up).
            val spots = symbolSpots(s.count)
            val size = when (s.count) { 1 -> 34.sp; 2 -> 26.sp; 3 -> 22.sp; else -> 19.sp }
            spots.forEach { (x, y) ->
                Text(
                    s.emoji, Modifier.offset(x = (x * 30).dp, y = (y * 30).dp).grayscale(!s.earned).alpha(if (s.earned) 1f else 0.75f),
                    maxLines = 1, fontSize = size,
                )
            }
        }
        Text(s.title, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis, color = if (s.earned) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
        if (s.text != null) Text(s.text, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!s.earned && s.progress != null) Text(s.progress, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // An earned sticker says when it was reached (a dash where that is not known).
        if (s.earned) Text(
            reachedMillis?.let { formatDate(it) } ?: "–",
            style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The ranks as a road: the stops reached are filled, the current one is highlighted with a car on it. */
@Composable
fun RanksPage(vm: AtlasViewModel, onBack: () -> Unit) {
    val found = vm.mainCountries.sumOf { c -> vm.atlas.progress(c).found }
    val current = Ranks.of(found)
    val motion = rememberMotion()
    // Now and then the car is a police car and the lorry an ambulance.
    val surprise = remember { kotlin.random.Random.nextInt(4) == 0 }
    // The sound of the current rank's vehicle once when the page opens, and again whenever it is tapped.
    val context = androidx.compose.ui.platform.LocalContext.current
    // The sounds stop when the page is left (or when the vehicle is tapped again).
    val playing = remember { mutableListOf<android.media.AudioTrack>() }
    fun stopSounds() { playing.forEach { runCatching { it.stop(); it.release() } }; playing.clear() }
    fun sound(v: Vehicle) { stopSounds(); playVehicleSound(context, v)?.let { playing.add(it) } }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { stopSounds() } }
    val infinite = androidx.compose.animation.core.rememberInfiniteTransition(label = "road")
    val drive = infinite.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(900, easing = androidx.compose.animation.core.LinearEasing)), label = "road")
    val blink = infinite.animateFloat(0f, 10f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(10000, easing = androidx.compose.animation.core.LinearEasing)), label = "blink")
    val shift = remember { object : androidx.compose.runtime.State<Float> { override val value: Float get() = if (motion) drive.value else 0f } }
    val roadColour = MaterialTheme.colorScheme.onSurface.copy(alpha = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) 0.26f else 0.16f)
    Page(ProgressPage.RANKS.title, onBack) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(16.dp)) {
            item {
                Column(Modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.ranks_hint), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (vm.rankIcon) Text(stringResource(R.string.ranks_icon_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(Ranks.thresholds.indices.toList(), key = { it }) { i ->
                val reached = i <= current
                val here = i == current
                val last = i == Ranks.thresholds.lastIndex
                Row(Modifier.fillMaxWidth()) {
                    // The road: a dot for every stop; only the current rank shows its vehicle, and under it the road moves.
                    // The road runs from the dot before to the dot after. It is drawn in up to three pieces (one in each of the
                    // rows it crosses, so nothing is cut off at a row's edge) that share one stripe pattern and one fade.
                    val height = if (here) (if (last) 116.dp else 176.dp) else 72.dp
                    Box(Modifier.width(64.dp).height(height)) {
                        val done = MaterialTheme.colorScheme.primary
                        val open = MaterialTheme.colorScheme.outlineVariant
                        val lead = if (current > 0) 46.dp else 0.dp              // from just under the dot before to the end of its row
                        val tail = if (current < Ranks.thresholds.lastIndex) 8.dp else 0.dp // from the top of the row after to just above its dot
                        val arrived = current == Ranks.thresholds.lastIndex
                        val hereH = if (arrived) 116.dp else 176.dp
                        val total = lead + hereH + tail
                        if (i == current - 1) RoadPiece(26.dp, 72.dp, 0.dp, total, shift, done, roadColour, fadeEnd = !arrived)
                        if (here) RoadPiece(0.dp, if (arrived) 43.dp else hereH, lead, total, shift, done, roadColour, fadeEnd = !arrived, moving = !arrived, finish = arrived)
                        if (i == current + 1) RoadPiece(0.dp, tail, lead + hereH, total, shift, done, roadColour)
                        if (here) {
                            VehicleIcon(
                                rankVehicle(i, surprise), if (motion && !arrived) blink.value else 0f,
                                Modifier.align(Alignment.TopCenter).offset(y = 28.dp).size(44.dp, 78.dp)
                                    // No ripple: it is a little extra, not a button to look at.
                                    .clickable(
                                        interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null,
                                        role = androidx.compose.ui.semantics.Role.Button, onClickLabel = stringResource(R.string.vehicle_sound),
                                    ) {
                                        if (vm.vehicleSound) sound(rankVehicle(i, surprise))
                                    },
                            )
                        } else {
                            // One line through the dot: up to the stop before, down to the next one (the road replaces it next to the current rank).
                            if (i > 0 && i - 1 != current) Box(Modifier.align(Alignment.TopCenter).width(4.dp).height(18.dp).background(if (i <= current) done else open))
                            if (!last && i + 1 != current) Box(Modifier.align(Alignment.TopCenter).padding(top = 17.dp).width(4.dp).fillMaxHeight().background(if (i < current) done else open))
                            Box(Modifier.align(Alignment.TopCenter).padding(top = 8.dp).size(18.dp).background(if (reached) done else open, CircleShape))
                        }
                    }
                    Column(Modifier.weight(1f).padding(start = 8.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // The colour the app icon has at this rank (when the rank icon is on).
                            if (vm.rankIcon) Box(Modifier.size(12.dp).background(androidx.compose.ui.res.colorResource(rankIconColour(i)), CircleShape))
                            Text(
                                stringResource(rankRes(i)),
                                style = if (here) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                                color = if (reached) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            stringResource(R.string.rank_from, Ranks.thresholds[i]) + if (here) " · " + stringResource(R.string.rank_here) else "",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (here) Ranks.missing(found)?.let { missing ->
                            val span = Ranks.thresholds[i + 1] - Ranks.thresholds[i]
                            ProgressBar((span - missing).toFloat() / span, Modifier.fillMaxWidth().padding(top = 4.dp))
                            Text(stringResource(R.string.rank_missing, missing), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

/**
 * One piece of the road of the rank page, from [from] to [to] (dp from the top of its row). [startS] is how far along the whole
 * road ([total] long) the piece starts, so that stripes and fade of the pieces fit together.
 */
@Composable
private fun RoadPiece(from: androidx.compose.ui.unit.Dp, to: androidx.compose.ui.unit.Dp, startS: androidx.compose.ui.unit.Dp, total: androidx.compose.ui.unit.Dp, shift: androidx.compose.runtime.State<Float>, stripes: androidx.compose.ui.graphics.Color, band: androidx.compose.ui.graphics.Color,
    fadeEnd: Boolean = true, moving: Boolean = true, finish: Boolean = false,
) {
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val x = size.width / 2f
        val f = from.toPx(); val t = to.toPx(); val whole = total.toPx()
        val origin = f - startS.toPx()
        val edge = 40.dp.toPx() / whole
        fun fading(colour: androidx.compose.ui.graphics.Color) = androidx.compose.ui.graphics.Brush.verticalGradient(
            0f to colour.copy(alpha = 0f), edge to colour, 1f - edge to colour, 1f to colour.copy(alpha = if (fadeEnd) 0f else 1f), startY = origin, endY = origin + whole,
        )
        drawLine(fading(band), Offset(x, f), Offset(x, t), 34.dp.toPx())
        val period = 36.dp.toPx()
        drawLine(
            fading(stripes), Offset(x, f), Offset(x, t), 3.dp.toPx(),
            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(period * 0.5f, period * 0.5f), (if (moving) shift.value * period else 0f) + startS.toPx()),
        )
        if (finish) {
            // The goal: a chequered square that the vehicle stands on.
            val cell = 8.dp.toPx()
            for (row in 0..5) for (col in 0..7) {
                drawRect(
                    (if ((row + col) % 2 == 0) androidx.compose.ui.graphics.Color.Black else androidx.compose.ui.graphics.Color.White).copy(alpha = 0.85f),
                    Offset(x - 4 * cell + col * cell, t + row * cell), androidx.compose.ui.geometry.Size(cell, cell),
                )
            }
        }
    }
}

/** Where the symbols of a sticker sit, as fractions of the disc radius (x right, y down). */
private fun symbolSpots(count: Int): List<Pair<Float, Float>> = when (count) {
    1 -> listOf(0f to 0f)
    2 -> listOf(-0.5f to 0f, 0.5f to 0f)
    3 -> listOf(0f to -0.5f, -0.52f to 0.38f, 0.52f to 0.38f)
    4 -> listOf(0f to -0.5f, -0.55f to 0f, 0.55f to 0f, 0f to 0.55f)
    else -> List(5) { i ->
        val angle = Math.toRadians(-90.0 + 72.0 * i)
        (0.6 * Math.cos(angle)).toFloat() to (0.6 * Math.sin(angle)).toFloat()
    }
}

/** The passport of the selected country: one stamp per plate code, faint outlines for the ones still missing. */
@Composable
fun PassportPage(vm: AtlasViewModel, onBack: () -> Unit) {
    val country = vm.selected
    Page(ProgressPage.PASSPORT.title, onBack) { padding ->
        if (country == null) return@Page
        val regions = remember(country) { country.regions.filter { !it.bonus } }
        val found = regions.count { vm.atlas.isFound(country.code, it.code) }
        LazyVerticalGrid(
            GridCells.Adaptive(72.dp), Modifier.padding(padding), contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Text(country.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    Text(stringResource(R.string.progress_format, found, regions.size), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.passport_hint), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(regions, key = { it.code }) { r -> Stamp(r.code, vm.atlas.isFound(country.code, r.code)) }
        }
    }
}

/** A rubber stamp with the plate code, tilted a little (always the same for a code). */
@Composable
private fun Stamp(code: String, found: Boolean) {
    val ink = if (found) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    val tilt = ((code.hashCode() % 9) - 4).toFloat()
    androidx.compose.foundation.layout.Box(
        Modifier.size(72.dp).graphicsLayer { rotationZ = tilt }
            .drawBehind {
                drawRoundRect(
                    ink, cornerRadius = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        if (found) 3.dp.toPx() else 1.5.dp.toPx(),
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 6f)),
                    ),
                )
            }.semantics { contentDescription = code },
        contentAlignment = Alignment.Center,
    ) {
        Text(code, style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = ink)
    }
}

/** The colour of the app icon at [rank] (see [LauncherIcon]). */
private fun rankIconColour(rank: Int): Int = intArrayOf(
    R.color.ic_launcher_rank0, R.color.ic_launcher_rank1, R.color.ic_launcher_rank2, R.color.ic_launcher_rank3,
    R.color.ic_launcher_rank4, R.color.ic_launcher_rank5, R.color.ic_launcher_rank6,
)[rank.coerceIn(0, 6)]
