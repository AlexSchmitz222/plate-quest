// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.annotation.RequiresApi
import androidx.appfunctions.AppFunctionInvalidArgumentException
import androidx.appfunctions.AppFunctionSerializable
import androidx.appfunctions.AppFunctionService
import androidx.appfunctions.AppFunctionServiceEntryPoint
import androidx.appfunctions.AppFunctionDeclaration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * What happened to a licence plate that was entered.
 *
 * @property status One of: added (a new find), seen_again (it was collected before), country_added (the
 *   country has no regions, the country itself was collected), choose (several regions match, ask the user
 *   which one), choose_country (several countries have such plates, ask the user which one and pass it as country),
 *   no_code (only the country is known, because the plate shows no region code or only the country was said; ask the user for
 *   the place or the code, on a French plate the number at its edge),
 *   not_found (no region has this code), unknown_country (no pack for that country),
 *   guide (it was a question how the plates of a country are built, the message answers it, nothing was collected),
 *   not_saved (the plate was understood, but the device could not store it, for example because its storage is full).
 * @property message A short sentence for the user in the app's language, ready to be read out.
 * @property country The ISO country code the plate was entered for, for example DE.
 * @property code The region code that was collected, for example MB, or null.
 * @property name The name of the region (district or town), or null.
 * @property state The federal state or province of the region, or null.
 * @property candidates When the status is choose: the matching codes, separated by commas. When it is choose_country:
 *   the ISO codes of the countries.
 */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class PlateResult(
    val status: String,
    val message: String,
    val country: String?,
    val code: String?,
    val name: String?,
    val state: String?,
    val candidates: String?,
)

/**
 * Plate Quest collects where licence plates come from. An assistant can hand it a plate the user saw
 * ("Add M AB 123 to Plate Quest"); the app stores the find on the device. Nothing leaves the device.
 */
@RequiresApi(36)
@AppFunctionServiceEntryPoint(
    serviceName = "PlateQuestAppFunctionService",
    appFunctionXmlFileName = "plate_quest_app_functions",
)
abstract class BasePlateAppFunctionService : AppFunctionService() {
    /**
     * Collects a licence plate the user has seen: finds the region (district or town) its code stands for
     * and stores it as a find in the user's collection.
     *
     * @param plate The plate as the user said or typed it: the whole plate ("M AB 123", "NRW 5-1234"), only the
     *   code ("MB"), a place name ("Miesbach") or letters spelled with a spelling alphabet ("Martha Berta").
     * @param country Optional ISO code of the country the plate is from (for example DE, AT, CZ, IE). Leave it out
     *   to use the user's start country.
     * @return What was collected, or why nothing was.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun collectPlate(plate: String, country: String? = null): PlateResult = withContext(Dispatchers.IO) {
        if (plate.isBlank()) throw AppFunctionInvalidArgumentException("The plate is empty.")
        val result = PlateEntry.enter(this@BasePlateAppFunctionService, plate.take(80), country, "assistant")
        val message = PlateEntry.message(CarVoice.localized(this@BasePlateAppFunctionService), result)
        when (result) {
            is PlateEntry.Result.Added -> PlateResult(
                if (result.repeat) "seen_again" else "added", message, result.country.code,
                result.region.code, result.region.name, result.region.stateLabel, null,
            )
            is PlateEntry.Result.CountryAdded -> PlateResult("country_added", message, result.country.code, null, result.country.name, null, null)
            is PlateEntry.Result.Choose -> PlateResult(
                "choose", message, result.country.code, null, null, null, result.candidates.joinToString(", ") { it.code },
            )
            is PlateEntry.Result.ChooseCountry -> PlateResult("choose_country", message, null, null, null, null, result.countries.joinToString(", ") { it.code })
            is PlateEntry.Result.NoCode -> PlateResult("no_code", message, result.country.code, null, null, null, null)
            is PlateEntry.Result.OnlyCountry -> PlateResult("no_code", message, result.country.code, null, null, null, null)
            is PlateEntry.Result.Guide -> PlateResult("guide", message, result.country.code, null, null, null, null)
            is PlateEntry.Result.Missing -> PlateResult("not_found", message, null, null, null, null, null)
            is PlateEntry.Result.UnknownCountry -> PlateResult("unknown_country", message, result.code, null, null, null, null)
            is PlateEntry.Result.NotSaved -> PlateResult("not_saved", message, null, null, null, null, null)
            PlateEntry.Result.NoPacks -> PlateResult("not_found", message, null, null, null, null, null)
        }
    }
}
