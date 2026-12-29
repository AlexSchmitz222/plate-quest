// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/**
 * Words of everyday German and English that are codes too ("da" is Darmstadt, "in" Ingolstadt, "rot" Rothenburg) or a
 * word in the name of a place ("nicht" of "nicht zugeteilt"), folded with [SpokenInput.fold]. Within a sentence they
 * are words, not codes; [Sentence] says when they count all the same.
 */
internal object OrdinaryWords {
    private const val GERMAN =
        "ab ah als am an bad bar bei bin bot bus da das dem den der des die dir du dud eck eh ein eine eis em er es ha hab ham hat her hin hol hopp hor hos hot " +
            "im in ist ja je lag las lau le lob los mai mal man mehr met mir mit mo muss na nah neu nicht nie noch nor nun nur ob oder oh ok ost pro rad rar rat red rot ruf rum " +
            "sah sag see sie sim so sog sol sud tag tat tee ton tor tot tu tue tun tut uhr um und uns vom von vor wan war warm was web weg wem wen wer wie wir wo zu zum zur " +
            "alt alte alten auch auf aus ausser bald dann dass doch dort euch euro eure fur gar ganz gross gut hier hoch hohe ich ihr kam kann kein kommt nach nord oben ohne sein seine sich sind ski toll uber viel wenn wird"
    private const val ENGLISH =
        "a an as at be bed bid big bit bog bra bud but by cal can car cry did do dog don for get go god got gun had has have he her hi him hip his ho hog how i if ill it its lab lip lot low " +
            "may me med men mil mod my new nib nil no nod nor nos not now nu nut odd of off oh old on one op or our out ow pan par peg per pet pot put rid rod row rug run " +
            "sad saw say see set she sir sit six sob son the to too top try tub two up us use vie wan was way we web wet who why wit wo won wot yes yet you"
    private const val OTHER = "au de del des di du el en est et il je la las le les los lo ma mes mi moi ni nous par pas ses si son sur ta te tu un una une var vi vous"

    /** Units and what stands behind the name of a car. */
    private const val UNITS = "ccm cdi cm dm gb gti kg km kmh kw kwh l mm mph ps std tdi tsi"

    /** What stands in front of the word "Kennzeichen" and is no place: H plates of old cars, E plates of electric ones, EU plates, a make of car. */
    private val kindsOfPlates: Set<String> = "h e eu cd cc un gb nrw bw vw".split(' ').toSet()

    private val words: Set<String> = "$GERMAN $ENGLISH $OTHER $UNITS".split(' ').toSet()

    /** Places whose name is an everyday word too: "Das Essen", "der Hof", "Regen". */
    private val places: Set<String> = (
        "baden bogen brake buchen burg china essen forst halle hof horn japan jura kehl laufen leer lot main manche minden mond norden olten prim regen roth siegen singen springe wanne waren weiden wurzen zug zelle"
        ).split(' ').toSet()

    operator fun contains(folded: String): Boolean = folded in words

    fun isKindOfPlate(folded: String): Boolean = folded in kindsOfPlates

    fun isPlace(folded: String): Boolean = folded in places
}
