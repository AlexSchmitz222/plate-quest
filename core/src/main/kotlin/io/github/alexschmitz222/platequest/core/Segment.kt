// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import io.github.alexschmitz222.platequest.core.SpokenInput.fold

/** What stands around the words that may be a plate. */
internal enum class Place {
    /** Nothing, or only a word like "Kennzeichen" or a country. */
    ALONE,

    /** The sentence announces a plate, and these are all the words behind it that say something ("Das Kennzeichen ist MB"). */
    ANNOUNCED,

    /** Some of the words of a sentence that announces a plate ("Das Kennzeichen MB habe ich gesehen"). */
    NEAR,

    /** Only filler words; nothing says that it is a plate ("Ich habe MB gesehen"). */
    FILLED,

    /** Beside words that say where and when ("MB da vorne"), or anywhere in a sentence ("Auf der Autobahn fuhr M AB 123 vor mir"). */
    AROUND,
}

/** What to do with a hit. */
internal enum class Verdict { TAKE, OFFER, LEAVE }

/**
 * Some [words] of a sentence that may be its plate. [accepts] limits what they may be recognised by.
 *
 * [isOrdinary] tells whether a word (in a part with a number or without one) is an everyday word in this sentence;
 * [afterArticle] says that a word like "ein" or "die" stands in front, [isOwner] that they have a plate ("Berlin hat ein
 * neues Kennzeichen"), and [isAsked] that the sentence is a question. [weighed] is the verdict where the words around
 * have decided it already ("ein Auto aus Stuttgart").
 */
internal class Segment(
    val words: List<String>, val place: Place, val accepts: Set<How>, private val isOrdinary: (String, Boolean) -> Boolean, val afterArticle: Boolean,
    private val isOwner: Boolean, private val isAsked: Boolean, private val weighed: Verdict? = null,
) {
    val text = words.joinToString(" ")
    private val hasDigit = words.any { w -> w.any { it.isDigit() } }
    private val letters = words.filter { w -> w.none { it.isDigit() } }
    private val startsOrdinary = letters.firstOrNull()?.let { isOrdinary(it, hasDigit) } == true
    private val allOrdinary = letters.isNotEmpty() && letters.all { isOrdinary(it, hasDigit) }
    private val isOrdinaryText = if (hasDigit) startsOrdinary else allOrdinary
    private val onlyDigits = letters.isEmpty() && words.all { w -> w.all { it.isDigit() } }
    private val isWrittenAlike = letters.all { w -> w.all { it.isUpperCase() } } || letters.all { w -> w.length <= 2 && w.all { it.isLowerCase() } }

    /** "Oh no"; also "Wo war 12", though an Austrian plate may be written like that. But "in ab 123" is one of Ingolstadt. */
    private val isPhrase = letters.size > 1 && if (hasDigit) letters.drop(1).any { it.length > PlateParser.MAX_SERIES && isOrdinary(it, true) } else allOrdinary
    private val isCodeInCapitals = text.length in 2..PlateParser.MAX_CODE && text.all { it.isUpperCase() }
    private val isEverydayPlace = OrdinaryWords.isPlace(fold(text))

    /** The sentence asks for a plate or tells who has one: it has not seen it. */
    val isUnsure: Boolean = isAsked || isOwner || weighed == Verdict.OFFER

    /** A hit is taken only where the sentence leaves no doubt that it is a plate; where it does, the hit is offered. */
    fun verdict(how: How): Verdict {
        val isDoubtful = how != How.WHOLE && isAsked || isOwner && (how == How.NAME || how == How.SPELLED)
        return verdictOnPlace(how).let { if (it == Verdict.TAKE && isDoubtful) Verdict.OFFER else it }
    }

    private fun verdictOnPlace(how: How): Verdict {
        val isWord = if (how == How.NAME || how == How.PART_OF_NAME) allOrdinary else startsOrdinary
        return when {
            how !in accepts -> Verdict.LEAVE
            weighed != null -> weighed
            how == How.WHOLE -> verdictOnWhole(isWord)
            place == Place.ALONE -> if (isWord && (how == How.SERIES || how == How.PART_OF_NAME)) Verdict.LEAVE else Verdict.TAKE
            isWord -> when {
                place != Place.ANNOUNCED || how == How.SERIES || how == How.PART_OF_NAME -> Verdict.LEAVE
                else -> if (how == How.NUMBER) Verdict.TAKE else Verdict.OFFER
            }
            // One name may be the driver's ("Das Kennzeichen von Paul").
            place == Place.ANNOUNCED || place == Place.NEAR ->
                if (how == How.PART_OF_NAME || how == How.SPELLED && words.size == 1 || how == How.NUMBER && afterArticle) Verdict.OFFER else Verdict.TAKE
            isEverydayPlace -> if (place == Place.FILLED) Verdict.OFFER else Verdict.LEAVE
            place == Place.AROUND -> if (how == How.NUMBER && accepts == ANY && !afterArticle) Verdict.TAKE else Verdict.OFFER
            else -> verdictOnFilled(how)
        }
    }

    private fun verdictOnWhole(isWord: Boolean): Verdict = when (place) {
        Place.ALONE -> if (isPhrase) Verdict.OFFER else Verdict.TAKE
        Place.ANNOUNCED -> if (allOrdinary) Verdict.OFFER else Verdict.TAKE
        Place.NEAR -> if (isWord) Verdict.LEAVE else Verdict.TAKE
        Place.AROUND, Place.FILLED -> when {
            isWord && place == Place.AROUND -> Verdict.LEAVE
            // "Das war um 12", "die S Bahn 3", "ein Mercedes E 220 D".
            allOrdinary || !isWrittenAlike || isCar(text) -> Verdict.OFFER
            else -> Verdict.TAKE
        }
    }

    /** "Ich habe MB 12 gesehen", but "ein GT 3" is a car, "Das ist Paul" a man and "Das kostet 75" no number of a French département. */
    private fun verdictOnFilled(how: How): Verdict = when (how) {
        How.NAME -> Verdict.TAKE
        How.CODE, How.NUMBER -> if (afterArticle || onlyDigits) Verdict.OFFER else Verdict.TAKE
        How.SPELLED -> if (letters.size > 1) Verdict.TAKE else Verdict.OFFER
        else -> Verdict.OFFER
    }

    /**
     * Whether a text that is no plate of the asked country is looked up elsewhere, in the other countries and among
     * the formats. There nothing is left of the sentence around it, so it must be beyond doubt.
     */
    val standsAlone: Boolean = when (place) {
        Place.ALONE -> !isPhrase
        Place.ANNOUNCED -> !isOrdinaryText
        Place.NEAR -> !startsOrdinary && (looksLikePlate || isCodeInCapitals && !OrdinaryWords.isKindOfPlate(fold(text)))
        Place.FILLED -> !isOrdinaryText && !onlyDigits && !isEverydayPlace && !(afterArticle && (hasDigit || text.length <= PlateParser.MAX_CODE)) &&
            letters.none { SpellingAlphabet.letterFor(it) != null }
        Place.AROUND -> weighed != null || accepts == WHOLE_ONLY && !startsOrdinary
    }

    /** Whether it may be spelled with names no alphabet has: no word in it is an everyday one ("heute 12"). */
    val maySpell: Boolean = letters.none { w -> isOrdinary(w, hasDigit) || fold(w) in SpokenInput.AROUND }

    /** Short groups of letters and a number, whatever the country. */
    val looksLikePlate: Boolean
        get() = PlateFormat.isShaped(text) && (place == Place.ALONE || letters.none { isOrdinary(it, true) })

    /** Whether it may be a plate that none of the formats lists: nothing in it is an everyday word. */
    val mayBeUnlisted: Boolean get() = hasDigit && isWrittenAlike && !afterArticle && letters.none { isOrdinary(it, true) }

    /** Whether this can be the plate of a country without regions that the sentence says the plate is from. */
    val mayBeAnyPlate: Boolean get() = looksLikePlate && (!onlyDigits || place == Place.ALONE || place == Place.ANNOUNCED)

    companion object {
        /** A Mercedes or the like is written as an Austrian plate: "E 220 D". */
        private val CAR = Regex("\\p{L}{1,3} \\d{2,3} (D|E|I|CDI|TDI|TSI|GTI|AMG)", RegexOption.IGNORE_CASE)
        fun isCar(text: String) = CAR.matches(text)
        val WHOLE_ONLY = setOf(How.WHOLE)
        val WITH_NUMBER = setOf(How.WHOLE, How.NUMBER, How.TOGETHER)
        val ANY = How.entries.toSet()
    }
}
