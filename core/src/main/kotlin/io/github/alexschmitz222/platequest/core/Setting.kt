// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/**
 * Every setting of the app: the [key] it is stored under (never change one) and the version that brought it ([since]), or null
 * if it is older than the introduction (0.3.0). After an update the app shows the newer ones once with their control
 * ("New settings" in Onboarding.kt), so a new setting is entered here first, with the version that ships it.
 */
enum class Setting(val key: String, val since: String? = null) {
    LANGUAGE("language"),
    HOME_COUNTRY("default_country"),
    THEME("theme"),
    DYNAMIC_COLOURS("dynamic"),
    PLACES("remember_location"),
    ONLINE_MAPS("online_maps"),
    CAR_VOICE("car_voice"),
    COUNTRY_NAMES("country_names", "0.5.1"),
    UPDATE_CHECK("update_check", "0.6.0"),
    COUNTRIES("disabled_countries", "0.12.0"),
    TRIP_MODE("trip_mode", "0.7.0"),
    GAMIFICATION("gamification", "0.10.0"),
    DAY_STREAK("chill_mode", "0.7.0"),
    RANK_ICON("rank_icon", "0.7.0"),
    FEMININE("feminine", "0.10.0"),
    CONFETTI("confetti", "0.8.0"),
    CELEBRATION_SOUND("celebration_sound", "0.6.0"),
    HAPTICS("haptics", "0.8.0"),
    VEHICLE_SOUND("vehicle_sound", "0.7.0"),
    ;

    companion object {
        /** The settings that came after [version], in the order in which they are shown. */
        fun newSince(version: String): List<Setting> = entries.filter { it.since != null && Versions.isNewer(it.since, version) }
    }
}
