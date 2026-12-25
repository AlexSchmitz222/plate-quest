// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/** What an [Achievement] counts. The app turns the kind and the target into a title. */
enum class AchievementKind {
    /** Different regular origins found, all countries together. */
    FOUND,

    /** Countries with at least one find. */
    COUNTRIES,

    /** Countries with every regular region found. */
    COMPLETED_COUNTRIES,

    /** States (Bundesländer, cantons, ...) with every regular region found. */
    COMPLETED_STATES,

    /** Found retired or special codes. */
    BONUS,

    /** Sightings including repeats. */
    SIGHTINGS,

    /** A plate from another country than the home country (target 1). */
    FIRST_ABROAD,

    /** A find with its place saved (target 1). */
    FIRST_PLACE,

    /** The same plate seen a second time (target 1). */
    SEEN_AGAIN,

    /** The longest run of days in a row with a find. */
    STREAK,
}

/** One goal: [current] of [target], unlocked when it is reached. */
data class Achievement(val kind: AchievementKind, val target: Int, val current: Int) {
    val unlocked: Boolean get() = current >= target
    val fraction: Float get() = (current.toFloat() / target).coerceIn(0f, 1f)
}

/** Numbers about the whole collection. */
data class Stats(
    val found: Int,
    val total: Int,
    val bonus: Int,
    val sightings: Int,
    val countries: Int,
    val completedCountries: Int,
    val completedStates: Int,
    /** The origin seen most often, if any was seen more than once. */
    val mostSeen: Sighting?,
    /** Distinct origins first found within the last seven days. */
    val lastWeek: Int,
    /** Finds in countries other than the home country. */
    val abroad: Int = 0,
    /** Finds with a saved place. */
    val places: Int = 0,
    /** Finds seen more than once. */
    val repeated: Int = 0,
    /** The longest run of days in a row with a find or a sighting. */
    val streak: Int = 0,
)

object Achievements {
    private val targets = mapOf(
        AchievementKind.FOUND to listOf(1, 5, 10, 50, 100, 250, 500, 1000),
        AchievementKind.COUNTRIES to listOf(2, 3, 5, 10),
        AchievementKind.COMPLETED_COUNTRIES to listOf(1, 2, 5),
        AchievementKind.COMPLETED_STATES to listOf(1, 3, 10, 25),
        AchievementKind.BONUS to listOf(1, 10, 50),
        AchievementKind.SIGHTINGS to listOf(5, 25, 100, 500, 1000),
        AchievementKind.FIRST_ABROAD to listOf(1),
        AchievementKind.FIRST_PLACE to listOf(1),
        AchievementKind.SEEN_AGAIN to listOf(1),
        AchievementKind.STREAK to listOf(3, 7, 30),
    )

    /** Where [target] stands among the targets of [kind]: its index and the number of targets (for symbols that grow with the level). */
    fun tier(kind: AchievementKind, target: Int): Pair<Int, Int> {
        val list = targets.getValue(kind)
        return list.indexOf(target).coerceAtLeast(0) to list.size
    }

    private const val WEEK = 7L * 24 * 60 * 60 * 1000

    /** [homeCode] is the home country; finds elsewhere count as "abroad" (nothing does while it is null). */
    fun stats(atlas: Atlas, countries: List<Country>, nowMillis: Long, homeCode: String? = null, zone: java.time.ZoneId = java.time.ZoneId.systemDefault(), bestStreak: Int = 0): Stats {
        // An extra (Åland) adds to its parent: its finds are bonus, and it makes the parent a visited country.
        val progress = countries.main().map { atlas.progress(it) }
        val extras = countries.filter { it.isExtra }.associateWith { atlas.progress(it) }
        val visited = countries.filter { c -> atlas.progress(c).let { it.found > 0 || it.bonus > 0 } }.map { it.partOf ?: it.code }.toSet()
        // Finds of a country that is switched off are hidden everywhere, so they count nowhere.
        val all = atlas.within(countries)
        val parents = countries.associate { it.code to (it.partOf ?: it.code) }
        return Stats(
            found = progress.sumOf { it.found },
            total = progress.sumOf { it.total },
            bonus = progress.sumOf { it.bonus } + extras.values.sumOf { it.found + it.bonus },
            sightings = all.sumOf { it.count },
            countries = visited.size,
            completedCountries = progress.count { it.complete },
            completedStates = countries.filter { it.hasRegions }.sumOf { c ->
                atlas.byState(c).count { g -> g.state != null && g.progress.complete }
            },
            mostSeen = all.filter { it.count > 1 }.maxByOrNull { it.count },
            lastWeek = all.count { nowMillis - it.firstSeenMillis in 0..WEEK },
            abroad = if (homeCode == null) 0 else all.count { parents[it.countryCode] != homeCode },
            places = all.count { it.hasLocation },
            repeated = all.count { it.count > 1 },
            streak = maxOf(bestStreak, Streaks.longest(Streaks.days(all, zone))),
        )
    }

    /** Every goal with the current value, in a fixed order (kind, then target). */
    fun all(stats: Stats): List<Achievement> {
        val current = mapOf(
            AchievementKind.FOUND to stats.found,
            AchievementKind.COUNTRIES to stats.countries,
            AchievementKind.COMPLETED_COUNTRIES to stats.completedCountries,
            AchievementKind.COMPLETED_STATES to stats.completedStates,
            AchievementKind.BONUS to stats.bonus,
            AchievementKind.SIGHTINGS to stats.sightings,
            AchievementKind.FIRST_ABROAD to stats.abroad,
            AchievementKind.FIRST_PLACE to stats.places,
            AchievementKind.SEEN_AGAIN to stats.repeated,
            AchievementKind.STREAK to stats.streak,
        )
        return AchievementKind.entries.flatMap { kind ->
            targets.getValue(kind).map { Achievement(kind, it, current.getValue(kind)) }
        }
    }
}
