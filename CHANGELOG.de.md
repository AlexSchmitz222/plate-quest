<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Änderungen (Kurzfassung auf Deutsch)

Die vollständige, englische Liste steht in `CHANGELOG.md`. Hier steht pro Version nur, was man als Nutzer merkt.

## [Unreleased]

## [0.17.0] - 2027-01-02

### Neu

- „So benutzt du die App“: eine kurze animierte Anleitung mit einem Handgriff pro Seite: eintippen, mit dem Haken sammeln, sagen, einen Fund ansehen oder entfernen, ein anderes Land wählen, die Sammlung öffnen. Nach einer Neuinstallation kommt sie einmal nach der Einführung und lässt sich jederzeit überspringen. Du findest sie immer in den Einstellungen unter „Hilfe“.
- Nach einem Update zeigt die App alle Einstellungen, die seit deiner letzten Version dazugekommen sind, auf einer Seite mit den echten Schaltern.
- Die Einführung hat eine Seite für Töne und Effekte und einen Schalter für die weiblichen Formen.

### Geändert

- Die Einstellungen haben einen Abschnitt „Hilfe“ mit der Anleitung und der Einführung.
- Einführung: Hältst du das Handy quer, stehen „Überspringen“ und die Punkte neben den anderen Knöpfen, so ist mehr von der Seite zu sehen.

## [0.16.0] - 2027-01-01

### Neu

- Ränge: Tippst du auf den Kreis eines Rangs, den du schon erreicht hast, fährt das Fahrzeug dorthin zurück. Die Straße öffnet sich an dieser Station, unterwegs verwandelt sich das Fahrzeug in das jedes Rangs, am Ziel hörst du sein Geräusch, und nach einer Weile fährt es von selbst wieder zurück.
- „Im Auto erscheint nichts?“ in den Einstellungen unter „Spracheingabe“ erklärt Schritt für Schritt, was Android Auto und das Handy brauchen, und öffnet die Einstellungen von Android Auto.
- Die App erkennt, warum die Nachricht im Auto nicht erscheint, und öffnet die passende Einstellung: Die Nachricht wird am Handy nicht eingeblendet, oder „Bitte nicht stören“ ist an (viele Handys schalten es beim Fahren ein).

### Geändert

- Die Android-Auto-Nachricht erscheint kurz nach dem Verbinden von selbst, auch wenn die App geschlossen ist, und verschwindet nach der Fahrt. Dafür fragt die App nach der Berechtigung „Geräte in der Nähe“ (ab Android 12): So erfährt sie über Bluetooth vom Auto. Sie sucht nicht nach Geräten und merkt sich keine. Geprüft mit Googles Auto-Simulator, im echten Auto noch nicht.
- Auch eine Nachricht, die du während der Fahrt mit dem Knopf anzeigst, verschwindet danach.
- „Zuletzt gehört“ zeigt jetzt auch, wann die Nachricht angezeigt, vorgelesen oder entfernt wurde und was sie zurückgehalten hat.

### Behoben

- Im echten Auto kam die Nachricht nie von selbst: Sie wartete auf den Auto-Bildschirm der App, und den öffnet Android Auto nur bei Apps aus dem Play Store.

## [0.15.6] - 2026-12-29

### Neu

- Umzug auf ein neues Gerät: Kopierst du deine Daten beim Einrichten direkt vom alten Gerät, kommen Funde und Einstellungen mit. In die Cloud geht nichts.
- Ein Land allein zählt, wenn seine Kennzeichen keine Region zeigen („Italien“, „Niederlande“). Ein Land mit Regionen („Österreich“) wird ausgewählt; im Auto fragt die Antwort nach dem Ort.
- Ein Ort darf vor dem Rest des Kennzeichens stehen: „München AB 123“ ist M AB 123.
- Mehr Alltagssätze werden verstanden: „Schreib Miesbach auf“, „Trag HH ein“, „Dresdner Kennzeichen“, „Ein Auto aus Norwegen“, „Schweizer Kennzeichen aus Bern“.
- Zahlwörter gelten als Nummer: „M A B eins zwei drei“.

### Geändert

- Ohne Lücke buchstabierte oder geschriebene Kennzeichen werden richtig getrennt: „Siegfried Anton Berta 12“ ist S AB 12. Gibt es mehrere Möglichkeiten („MAB123“: München oder Mannheim), fragt die App nach.
- Ohne Heimatland startet die App mit dem Land der Region deines Geräts, sonst mit dem Land mit den meisten Kürzeln, nicht mehr mit dem ersten im Alphabet (auf Deutsch Belgien, auf Englisch Österreich). Auto, Assistent, „Kennzeichen sagen“ und geteilter Text wählen genauso (ohne Heimatland nahmen sie Österreich).
- Der Schritt „Dein Heimatland“ in der Einführung zeigt dieses Land zuerst; wählen musst du es selbst.
- Die Seite „Erfassen“ hat das Eingabefeld bei jedem Land, auch bei Ländern ohne Regionen; „Als gesehen markieren“ steht darunter.
- „Überspringen“ in der Einführung lässt die Suche nach Updates aus, wenn du die Frage danach noch nicht gesehen hast. Einschalten kannst du sie in den Einstellungen. Wer die App schon nutzt, behält seine Einstellung.
- Import und Export halten die App nicht mehr an. „Backup gespeichert“ erscheint erst, wenn die Datei wirklich gespeichert ist.
- Dateien mit mehr als 20 MB werden beim Import abgelehnt.
- „Rang als App-Symbol“ wechselt das Symbol, wenn du die App verlässt.
- „Orte merken“ zeigt „aus“, solange die Berechtigung fehlt, zum Beispiel auf einem neuen Gerät.
- „Zurück“ führt von „Sammlung“ und „Fortschritt“ erst zu „Erfassen“, dann aus der App.
- Zahlen ab 1.000 haben Tausendertrennzeichen.
- Ein eingeschalteter Knopf (Suche, Filter, Online-Karte) ist auch an seiner Form erkennbar.
- Die App startet schneller, vor allem mit vielen Funden. Die kleinen Karten der letzten Funde erscheinen einen Moment nach der Seite.
- Unter „Lizenzen“ steht bei jeder Quelle, wie alt ihre Daten sind, in der Sprache der App; wo sich kein Datum belegen lässt, steht das da.

### Behoben

- Ein Kürzel mit einer Zahl dahinter wird nicht mehr für ein anderes Land gespeichert: War zum Beispiel Niederlande gewählt, zählte „SAB 12“ als Finnland und „B 1234“ als Luxemburg. Jetzt fragt die App nach dem Land und bietet Deutschland mit an.
- „Italien“ oder „Belgien“ speichern nicht mehr das deutsche Diplomatenkennzeichen des Landes. Für ein Diplomatenkennzeichen muss immer „Diplomat“ dabeistehen („Diplomat Italien“, „Diplomat Angola“) oder das Kürzel („0-65“).
- Orte werden so gefunden, wie man sie schreibt, auch in der Suche der Sammlung: „Rostock“, „Frankfurt am Main“, „Sankt Wendel“. „toel ab 12“ ist TÖL.
- Ist der Speicher voll, stürzt die App nicht mehr ab. Sie sagt, dass nichts gespeichert wurde, und die bisherigen Funde bleiben erhalten.
- Die Online-Karte schreibt nicht mehr ins Systemprotokoll, welche Kartenteile sie nicht laden konnte.
- TalkBack liest jede Zeile als einen Knopf mit Namen, Zahlen zusammen mit ihrer Bezeichnung. Flaggen, Balken und Zeichnungen werden nicht mehr vorgelesen.
- Bei großer Schrift bleibt die Zahl im Fortschrittsring, Datumsangaben und Ländernamen werden nicht mehr zerrissen.
- Meldungen am unteren Rand haben die Farben der App (sie waren lila).
- Nach „Nicht gespeichert“ bleibt das Getippte im Eingabefeld stehen.

## [0.15.5] - 2026-12-27

### Geändert

- Ein Kennzeichen aus einem nicht gewählten Land wird jetzt auch im Auto und vom Assistenten gesucht, wie im Eingabefeld. Kommen mehrere Länder infrage, nennt die Antwort sie und bittet dich, das Land dazuzusagen.
- Sieht ein Kennzeichen in mehreren Ländern gleich aus, fragt die App nach, statt es dem falschen Land zuzuordnen: „B 123 ABC“ ist Bukarest oder Bregenz, nicht Belgien.
- Ein neues französisches Kennzeichen („GS-516-KF“) zeigt kein Département. Ist Frankreich gewählt, fragt die App nach, statt einen Ort in einem anderen Land zu speichern, dessen Kürzel so aussieht. Im Auto fragt die Antwort nach dem Ort oder der Nummer am Rand.
- Eine Straße ist kein Kennzeichen: „Stau auf der A 8“ findet jetzt nichts, statt nach Augsburg zu fragen.
- „Zuletzt gehört“ zeigt auch ein Kennzeichen, das in einem anderen Land gefunden wurde.

### Behoben

- Ein Kürzel mit seinem Ort wird erkannt: „HH Hamburg“, „MB wie Miesbach“, „Paris 75“, „Département 75“.
- Ein Land auf dem Weg oder in der Nähe entscheidet nicht mehr über das Kennzeichen: „Kurz vor Belgien M AB 123 gesehen“ ist München.
- Fragen und Sätze über einen Ort speichern nichts: „Welches Kennzeichen hat Miesbach“, „Berlin hat ein neues Kennzeichen“.
- „Das Kennzeichen ist Hamburg“ wird gespeichert und nicht nur angeboten.
- Ein Stück eines ausländischen Kennzeichens gilt nicht mehr als Kennzeichen: „LX-UR-09“ ist nicht Uri, „ZH-219-D“ nicht Zürich.
- „LU AB 1234“ ist Ludwigshafen und „S ABC 123“ Salzburg, nicht Luxemburg und Schweden.
- Kennzeichen des gewählten Landes in einer Form, die die App nicht kennt, werden am Kürzel erkannt („CBR 7C“ in Polen, „LJ A1-23B“ in Slowenien).
- Jedes Wort kann das Beispiel für einen Buchstaben sein: „B wie Bus“, „M as in man“.
- Ein Ort in einem anderen Land kommt vor einem, der nur ähnlich klingt: Gesprochen ist „Zürich“ bei gewähltem Deutschland Zürich und keine Auswahl aus Aurich und Norden.

## [0.15.4] - 2026-12-27

### Geändert

- In einem Satz zählt ein Kürzel nur, wenn es als Kennzeichen erkennbar ist: als ganzes Kennzeichen („M AB 123“), mit Zahl („MB 12“), buchstabiert oder allein neben Wörtern wie „ich habe gesehen“ oder „das Kennzeichen ist“. Alltagswörter, die auch Kürzel sind („da“, „in“, „um“, „so“), speichern keinen Fund mehr: „Da vorne steht ein Auto“ ist nicht Darmstadt.
- Ist etwas unklar, fragt die App nach, statt zu speichern: „MB da vorne“, „Stau auf der A 8“, „ein SLK 200“. Im Auto sagt die Antwort, wie man es bestätigt („Kennzeichen MB“).
- Das Land, in dem ein Auto steht, entscheidet nicht mehr über sein Kennzeichen: „Das Auto in Österreich hat das Kennzeichen M AB 123“ ist München.

### Behoben

- Ein Kennzeichen vor dem Wort „Kennzeichen“ wird erkannt: „M ist das Kennzeichen in München“, „MB Kennzeichen vom roten Auto“.
- „Das Kennzeichen da vorne ist M AB 123“ und „Um 12 Uhr habe ich das Kennzeichen M AB 123 gesehen“ sind M, nicht DA oder UM.
- Ein Teil eines ausländischen Kennzeichens gilt nicht mehr als deutsches („Kennzeichen CJ 12 ABC“ ist Cluj in Rumänien, nicht C).
- „Angola“ ist das Diplomatenkennzeichen von Angola, nicht A wie „Angela“.
- Der Ort, von dem ein Kürzel kommt, wird auch eingetippt und gesprochen gefunden, nicht nur in den Vorschlägen („Kehl“: KEL).
- Ein Startland ohne Regionen zählt im Auto nicht mehr bei beliebigen Worten, sondern nur bei einem Kennzeichen, und „Zuletzt gehört“ zeigt es an.
- Der Link zu OpenStreetMap auf der Karte meldet, wenn kein Browser da ist, statt die App zu beenden.
- Die englische Hilfe und die englische Einführung nennen einen Ort, den die App kennt (Hamburg); „Munich“ kennt sie nur als München.
- Auch der Titel eines Absturzberichts auf GitHub enthält keine Fehlertexte mehr.

## [0.15.3] - 2026-12-26

### Behoben

- Ein Backup kommt immer vollständig zurück: Funde mit altem Datum (vor 2000) oder sehr hoher Anzahl fehlten beim erneuten Import. Eine Zahl, die kein Datum ist (2025), kostet jetzt nur das Datum, nicht den Fund.
- Ein gesprochener Name („Rosa 1234“), den das gewählte Land nicht kennt, zählt nicht mehr für ein falsches Land.
- Nennt ein Satz zwei Länder, zählt das hinter dem Kennzeichen („Das Auto hier in Deutschland hat das Kennzeichen W 1234 aus Österreich“), und „Zürich ist das Kennzeichen in der Schweiz“ ist wieder Zürich.
- Was von einem Absturzbericht das Gerät verlässt, wird strenger geprüft, damit kein Teil eines mehrzeiligen Fehlertextes durchrutscht.

## [0.15.2] - 2026-12-26

### Geändert

- Ein getippter Vorname, der auch ein Kennzeichen ist („PAUL 12“: P wie Paul oder PA-UL 12), bietet beides an. Gesprochen steht ein Name weiter für seinen Buchstaben.
- Beim Tippen zeigt ein Vorname seinen Buchstaben und die Orte, die so anfangen („Karl“: Köln und Karlsruhe).

### Behoben

- „M ZO 123“ ist wieder München und nicht Mainz: Die Buchstaben ZO galten als der Name Zoe.
- Ein Land hinter dem Kennzeichen zählt auch in längeren Sätzen („Das Auto da vorne hat das Kennzeichen W 1234 aus Österreich“).
- „How does a licence plate work?“ öffnet die Erklärung der Kennzeichen.
- Importdateien: Ein als Zahl geschriebenes Kürzel (75) wird gelesen; eine Zahl, die kein Datum ist (2025), und unmögliche Anzahlen stehen unter „Nicht zugeordnet“.
- „Alle Funde nach Tag“ zeigt einen Fund ohne erstes Datum an dem Tag, an dem du ihn erneut gesehen hast, und „Details“ in der Meldung funktioniert dort.
- Beim Melden, Teilen und Kopieren enthält ein Absturzbericht keine Fehlertexte mehr, weil sie einen Fund nennen könnten; auf dem Gerät siehst du sie weiter. Abstürze von vor dem Update erscheinen nicht mehr als neu, und ein Bericht nennt die Version, die abgestürzt ist.
- „Weiter zur App“ nach einem Absturz wiederholt keine alte Aktion wie die Spracheingabe.

## [0.15.1] - 2026-12-26

### Neu

- Eine Importdatei kann man selbst schreiben oder von einem KI-Assistenten aus der eigenen Liste erstellen lassen (Beschreibung: `docs/import-format.md`). Daten dürfen wie `2025-03-01` geschrieben werden, außer dem Kürzel darf alles fehlen.

### Geändert

- Beim Import einer Plate-Quest-Datei werden unbekannte Einträge aufgelistet, statt unsichtbar gespeichert zu werden.

### Behoben

- „Import & Export“ lässt sich scrollen, die Details eines großen Imports sind jetzt ganz zu sehen.

## [0.15.0] - 2026-12-26

### Neu

- Nach einem Absturz zeigt die App beim nächsten Start, was passiert ist, und bietet an, ihn zu melden: als ausgefülltes GitHub-Issue, durch Teilen oder Kopieren. Von selbst wird nichts gesendet. Alle Berichte stehen in den Einstellungen unter „Absturzberichte“.

### Behoben

- Ein Gerät ohne Browser oder Dateiauswahl zeigt bei einem Link oder bei „Importieren“ eine Meldung, statt abzustürzen.

## [0.14.0] - 2026-12-26

### Neu

- „Alle Funde nach Tag“ auf der Erfassen-Seite: alle Funde von heute und von jedem Tag davor, über alle Länder. Ein Fund, den du später erneut gesehen hast, steht auch unter dem letzten Tag, an dem du ihn gesehen hast.
- Frag, wie Kennzeichen aufgebaut sind: „Wie funktionieren Kennzeichen in Österreich?“, gesprochen oder getippt, öffnet die Anleitung des Landes. Im Auto und über einen Assistenten kommt der Text zu seinen Kennzeichen als Antwort.
- Das Eingabefeld hat einen Knopf zum Leeren.

### Geändert

- Buchstabieren versteht mehr: gängige Vornamen („Marie Anton“ ist MA), andere Schreibweisen (Ulrich und Ullrich, Sophie und Sofie, Viktor und Victor), einzelne Buchstaben zwischen Wörtern („M Berta 12“) und „M wie Martha“. Steht ein gesprochenes Wort in keinem Alphabet, werden die Kürzel mit seinem ersten Buchstaben nur angeboten, nie übernommen.
- Buchstabieren geht auch nach Wörtern wie „Kennzeichen“ mitten im Satz („das Auto da vorne hat das Kennzeichen Martha Berta 12“), und vor einem Ländernamen darf „Land“ stehen.
- „Zuletzt gefunden“ zeigt fünf Funde statt drei.

## [0.13.1] - 2026-12-25

### Behoben

- Die Lizenzen-Seite stürzt nicht mehr ab, wenn ein Land ausgeschaltet ist.
- Kürzel, die auch gewöhnliche Wörter sind (OF, SAW, SEE, WAR, EIN, AN, DE, FOR, IS), fielen beim Tippen und Sprechen weg: „OF AB 123“ wurde als AB gespeichert. Sie bleiben jetzt stehen, wenn ein Kennzeichen folgt, auch wenn das Land genannt wird („OF AB 123 aus Deutschland“).
- „Åland 12345“ zählt für Åland statt für Finnland, und ein über seinen Namen gezähltes Land wird jetzt mit „Rückgängig“ gemeldet.
- Ein Import von Funden ohne Datum ersetzt das echte Datum eines Funds nicht mehr durch den 1. Januar 1970; ein solcher Fund zeigt „Datum unbekannt“. Mehr Schreibweisen werden gelesen („2025-03-01“, „01.03.2025“, mit Uhrzeit oder Zeitzone). Hat ein früherer Import deine Daten beschädigt, importiere ein älteres Backup noch einmal: Das echte Datum gewinnt.
- Funde eines ausgeschalteten Landes zählen nicht mehr in Statistik, Erfolgen, Tagesserie und Reise-Zusammenfassung. Åland zählt nicht mehr als Ausland, wenn Finnland dein Heimatland ist.
- Nach der Einführung stand „Noch keine Länderpakete installiert.“ da, wenn dein Heimatland ausgeschaltet war.
- „Einstellungen zurücksetzen“ wirkt sofort, ohne Neustart: Ausgeschaltete Länder sind wieder da, die Sprache wechselt, die zuletzt gehörten Sätze sind weg, und die Suche nach Updates ist wieder an, wie es Standard ist.
- Beim Teilen der Karte stehen keine Erfolge mehr dabei, wenn Ränge und Plaketten ausgeschaltet sind.
- Die Karte zeigt wieder das ganze Gebiet, wenn du ein anderes Bundesland oder Land wählst, statt vergrößert zu bleiben.
- Die Liste „Zuletzt gehört“ ist übersetzt.
- Bei einer Systemsprache, in die die App nicht übersetzt ist (zum Beispiel Französisch), standen Ländernamen und Datumsangaben in dieser Sprache, der Rest auf Englisch, und bei manchen Ländern fehlte der Text zu ihren Kennzeichen. Jetzt ist alles in einer Sprache: der ersten deiner Systemsprachen, die die App kann, sonst Englisch.
- Beim Drehen des Handys bleiben Suchtext und Filter der Sammlung, die Wahl zwischen Liste und Karte und der Text auf der Erfassen-Seite erhalten.
- Beim Drehen bleibt auch offen, was offen war: die Details eines Funds (als Blatt oder neben der Liste) und die Notiz, die du gerade schreibst, Erklärungen, die Auswahl von Bundesland oder Kürzel auf der Karte, eine Plakette, die Details eines Imports und das Ergebnis unter „Satz ausprobieren“.
- Beim Öffnen einer Notiz steht der Cursor am Ende statt am Anfang.
- Uhr und Symbole der Statusleiste sind lesbar, wenn die App auf Dunkel steht und das System auf Hell, und umgekehrt.
- „Autriche“ wird wie die anderen französischen Ländernamen erkannt.
- Ein Wechsel der Systemsprache bei geöffneter App kommt auch bei den Ländernamen an.

### Geändert

- Die Karte in den Details eines Funds lässt sich direkt dort vergrößern und verschieben (zwei Finger oder die Knöpfe); das Fenster mit der großen Karte gibt es nicht mehr.
- Die Datei mit deinen Funden wird sicherer geschrieben, und der Stand vor der letzten Änderung bleibt erhalten. Ist die Datei einmal beschädigt, startet die App mit diesem Stand und sagt es dir, statt gar nicht zu starten.
- Reisepass: Noch nicht gesehene Kürzel sind besser lesbar, und Screenreader sagen an, ob ein Kürzel gefunden ist.
- Eine Notiz wird nach einer kurzen Tipppause und beim Schließen gespeichert, nicht mehr nach jedem Buchstaben.
- Die Seiten im Auto bauen sich schneller auf.

## [0.13.0] - 2026-12-25

### Neu

- Polen, mit einem Kürzel für jeden Powiat (Kreis) und jede kreisfreie Stadt (410 Kürzel; Warschau hat für fast jeden Stadtbezirk eines) und dem früheren Kürzel NOG als Bonus, auf einer Karte der 380 Powiats. Kürzel aus der englischen Wikipedia (CC BY-SA 4.0, mit Wikidata geprüft), Zuordnung zum Powiat über Wikidata (TERYT-Codes), Grenzen aus dem staatlichen Grenzregister (GUGiK PRG, frei verwendbar). Kennzeichenarten: Elektro, Oldtimer, Kurz- und Ausfuhr, Erprobung, Händler, Wunschkennzeichen, Diplomatisch, Dienst und Militär.
- Slowenien, mit seinen 11 Zulassungsgebieten (LJ, MB, KP …) auf einer Karte der 58 Verwaltungseinheiten, aus denen sie bestehen (GURS, CC BY 4.0). Kennzeichenarten: Ausfuhr, Diplomatisch, Polizei.

### Geändert

- Die App zielt auf Android 17 (API 37); Release-Builds entfernen ungenutzte Ressourcen.
- Android Auto: Die Liste „Zuletzt gehört“ unter „Was du sagen kannst“ zeigt jetzt, wie weit die Verbindung zum Auto kam (Dienst gestartet, Host geprüft, Sitzung angefragt), um herauszufinden, warum der Start der Auto-App nicht immer erkannt wird.

## [0.12.0] - 2026-12-17

### Neu

- Länder, die du nicht sammeln möchtest, lassen sich ausschalten: Einstellungen, Sammeln, „Zu sammelnde Länder“. Ein ausgeschaltetes Land verschwindet von den Länder-Chips, aus Sammlung, Fortschritt, Widget und Auto; seine Funde bleiben gespeichert und sind wieder da, wenn du es einschaltest. Das letzte Land lässt sich nicht ausschalten. Die Einführung erwähnt es in einer Zeile.
- Norwegen und die Slowakei, je als ein Fund (slowakische Kennzeichen tragen seit 2023 keinen Bezirk mehr; Norwegens Serien folgen Zulassungsgebieten, die nicht aufgelistet sind), mit ihren Kennzeichenarten (Norwegen: Elektro, Grün, Diplomatisch, Händler, Abseits der Straße, Wettbewerb, Militär, Ausfuhr und Touristen, Wunschkennzeichen; Slowakei: Elektro, Diplomatisch, Händler, Kurzzeitig, Einfuhr, Wunschkennzeichen), geprüft an den englischen Wikipedia-Artikeln (CC BY-SA 4.0).
- Das Beispielkennzeichen von Norwegen zeigt den blauen Streifen ohne Sternenkreis.

## [0.11.1] - 2026-12-17

### Neu

- Import aus zwei weiteren Apps: „Kennzeichen“ (JSON-Backup oder CSV) und „Kennzeichenrallye“ (CSV), neben „License Plate Collection“. Die Dateiauswahl bietet CSV-Dateien an; was die App nicht kennt, wird aufgelistet, nicht geraten. Ein in „Kennzeichen“ abgehaktes Land zählt bei Ländern ohne Regionen; bei Deutschland und ähnlichen sagt die Meldung, dass es über seine Kürzel zählt.

### Behoben

- Das Ziel „Kärnten (AT) abgeschlossen“ las sich, als wäre es schon erreicht, obwohl Kürzel fehlen: Es heißt jetzt „Alle Kürzel in Kärnten (AT)“. Die Überschrift der Einführung wird nicht mehr getrennt („Kennzeichenat-las“).

## [0.11.0] - 2026-12-17

### Neu

- Suche nach Format: Ein ganzes Kennzeichen im Erfassen-Feld, das zu keinem Kürzel passt („1-ABC-123“), schlägt die Länder vor, deren Kennzeichen so aussehen, mit Flagge. Ein Land ohne Regionen (Belgien) wird mit einem Tippen gezählt (die Meldung bietet „Rückgängig“), mit „Fertig“ sofort, wenn nur es passt; Kürzel des gewählten Landes stehen immer zuerst; ein Land mit Regionen (Frankreich) wird gewählt, dann tippst du sein Kürzel. Die Formate stammen aus Wikipedia und stehen unter Lizenzen.
- Ein Land ohne Regionen (Belgien, Luxemburg …) lässt sich wieder aus der Sammlung entfernen: „Aus der Sammlung entfernen“ auf seiner Karte in der Sammlung, mit „Rückgängig“.
- Die Design-Galerie lässt sich in jeder Version öffnen: „#galerie“ oder „#gallery“ ins Erfassen-Feld tippen. Sie zeigt jetzt auch die runden Werkzeugknöpfe, Navigations- und Schalterzeilen, die Bundesland-Kacheln und lange Namen neben einer kleinen Karte.
- Die Screenshots in der README zeigen das aktuelle Design (deutsch und englisch, dazu die Android-Auto-Bildschirme).

### Behoben

- Die Fortschrittsseite: Die Serie steht in einer eigenen schmalen Karte neben den Zahlen (Länder, Gesehen, Diese Woche), sodass die vier nicht mehr in eine Zeile gequetscht werden.
- Android-Auto-Spracheingabe: Die Nachricht erschien im Auto nie von selbst, weil Android die Verbindungsmeldung von Android Auto nicht an eine App weitergibt, die gerade nicht läuft. Jetzt erscheint sie, wenn du den Kennzeichenatlas im Auto öffnest, und „Kennzeichen sagen“ auf seinem Auto-Bildschirm zeigt sie erneut (Android Auto bietet nur Nachrichten an, die während der Fahrt ankommen). Sie verschwindet, wenn Android Auto sich trennt.
- „Nachricht jetzt anzeigen“ fragt nach der Erlaubnis für Benachrichtigungen, wenn Android sie entzogen hat (der Knopf tat dann nichts), und der Schalter der Android-Auto-Spracheingabe zeigt ohne sie „aus“.
- Die OpenStreetMap-Quelle unter Online-Karten ist ein gefüllter Knopf wie alles, was man antippen kann.
- Die Meldung zu einem Fund steht beim Tippen über der Tastatur (sie lag darunter verborgen).
- Vorschläge zeigen immer den Namen in der App-Sprache; passte die Suche auf den englischen Namen („Ministry of Finance“), stand bisher dieser auch in der deutschen App.
- Eine Plakette, die ein Fund erreicht hat, gilt nicht mehr als erreicht, wenn der Fund entfernt oder rückgängig gemacht wird und sie damit verloren geht: Später wieder erreicht, wird sie erneut gefeiert und zeigt das richtige Datum. „Rückgängig“ beim Entfernen stellt sie wieder her.
- Ein österreichisches Kennzeichen wird nicht mehr wie ein deutsches zerlegt: „AB-123-CD“ ist kein Kürzel „A“ (Bundesorgane), weil kein österreichisches Kennzeichen nach dem Kürzel Buchstaben, Ziffern und Buchstaben hat.
- Ein belgisches Kennzeichen wie „1-ABC-123“ wird nicht mehr als tschechisches gelesen (Prag, „A“): Ein tschechisches hat nach der ersten Ziffer ein oder zwei Buchstaben.
- Das geteilte Bild nennt die Quelle der Umrisse in der App-Sprache (sie war immer englisch).

## [0.10.0] - 2026-12-17

### Neu

- Die Kopfzeile der Sammlung bleibt beim Wechsel zwischen Liste und Karte gleich: nur die Suche schiebt sich weg, der Filterknopf bleibt und wählt auf der Karte das Bundesland (der Chip über der Karte entfällt, das gezeigte Bundesland steht neben der Zahl), die Karte bekommt mehr Platz.
- Die Spracheingabe ist robuster: Wörter um das Kennzeichen („Kennzeichen …“, „das Kennzeichen ist …“) werden weggelassen, ein genanntes Land („Luxemburg AB 1234“, „AB 1234 Österreich“, „DE M AB 123“) lässt die App in diesem Land suchen, kleine Hörfehler bei Ortsnamen werden verziehen, und einzeln gehörte Buchstaben vor den Ziffern („Z H 123456“) sind ein Code. Das gilt im Eingabefeld, beim Mikrofon, bei der Antwort im Auto und bei Assistenten.
- Eine Seite „Was du sagen kannst“ (Einstellungen, Spracheingabe): was du sagen kannst, ein Feld zum Ausprobieren, das Schritt für Schritt zeigt, wie ein Satz gelesen wird, und die zuletzt gehörten Sätze.
- Einstellung „Gamification“ (Einstellungen, Sammeln): Aus bleibt die reine Sammlung mit der Statistik; keine Ränge, Plaketten, Serien, Konfetti, Fahrzeugfahrten, Rang-Symbol und kein Rang im Widget. Funde und Plaketten bleiben und sind beim Einschalten wieder da.
- Einstellung „Weibliche Formen“ (Deutsch): die Ränge als Fahranfängerin, Beifahrerin, Pendlerin, …
- Kennzeichenarten mit eigenem Aussehen: Das Beispielkennzeichen einer Art kann einen anderen Text oder keinen EU-Streifen zeigen (bulgarisch Elektro EA, spanisch diplomatisch CD, konsularisch CC, Internationale Organisationen OI und vorläufig P, finnisch diplomatisch, irisch ZV und ZZ, ungarisch diplomatisch, litauisch Elektro und Historisch, niederländisch und schwedisch diplomatisch, französisch vorläufig WW, Luxemburg historisch ohne Streifen).

### Geändert
- Wortwahl in beiden Sprachen geprüft: „Kürzel“, wo die Buchstaben gemeint sind, ein Wort für die Gebiete auf der Karte, „Nach Updates suchen“, „erneut gesehen“ und an/aus; das echte Siegel auf deutschen Kennzeichen heißt nicht mehr Plakette; Quellen, Lizenzen und Umrisse auf den Lizenzseiten stehen auch auf Deutsch da.
- Ein langer Name in einer Liste bleibt neben Kürzel und kleiner Karte, solange er dort in höchstens drei Zeilen passt, ohne ein Wort zu trennen.
- Wofür eine Datenquelle verwendet wird (Quellen und Lizenzen), steht jetzt auch auf Deutsch da.
- Die Suche nach neuen Versionen (eine Anfrage an die Release-Liste von GitHub bei jedem Start, es wird nichts heruntergeladen) ist jetzt standardmäßig an; eine selbst getroffene Wahl bleibt. Nach dem Update erklärt eine Seite der Einführung, warum, und hat den Schalter zum Ausschalten. Die App fragt erst im Netz nach, wenn die Einführung oder diese Seite gesehen wurde.
- Bei sehr großer Schrift (200 %) werden keine Wörter mehr zerteilt: Auswahlen mit zwei oder drei Optionen stehen untereinander, Schalter-Zeilen geben dem Titel die ganze Breite (ⓘ und Schalter darunter), die Statistik zeigt zwei Zahlen pro Zeile, und die Beschriftungen der Navigationsleiste bleiben einzeilig.
- Die Meldung nach dem Import zählt richtig („1 Fund“, nicht „1 Funde“).
- Screenreader nennen auf der Willkommensseite nach einem Update die Version statt eines Platzhalters.
- Screenreader lesen auf den Länder-Chips den Ländernamen, auch wenn der Chip nur das Kürzel zeigt.
- Erfassen: Beim Tippen besteht die Seite nur aus dem Feld (Zurück-Pfeil darin) und den Vorschlägen, die Leisten verschwinden; Vorschläge und „Bitte wählen“ sind antippbare, gefüllte Zeilen ohne Karte; der Hinweis heißt „Kürzel oder Ort“.
- Fortschrittsbalken und -ringe: Die Welle steht still.
- Fortschritt: Der Rang hat einen eigenen Block (Titel, Balken, „noch N bis X“), die Serie ist eine vierte Spalte in der Zahlenkarte, „Nächstes Ziel“ ersetzt „Nächste Plaketten“ und „Zuletzt erreicht“, der Ring ist wellig.
- Einstellungen: Theme und Sprache sind verbundene Knopfgruppen (Symbole nur bei normaler Schriftgröße), „Weibliche Formen“ steht unter der Sprache, Einführung wiederholen, Zurücksetzen sowie Export/Import sind Pillen (App zurücksetzen in der Fehlerfarbe).
- Listenzeilen, die etwas öffnen (Kürzel, Funde), sind gefüllte, abgerundete Flächen mit Abstand dazwischen und wirken so als Knöpfe.
- Teilen ist überall derselbe runde Knopf oben rechts (Fund-Details, Karte, Fortschrittskarte, Reiseergebnis).
- Karte: füllt die freie Höhe und ist immer komplett zu sehen; Zoom und Basiskarte sind runde Knöpfe auf der Karte, Teilen steht in der Kopfzeile; ein gewähltes Bundesland zeigt nur seine eigenen Bezirke (Umriss: nichts gefunden, schraffiert: teils, gefüllt: alles); Fortschritt und Bundesland-Filter teilen sich eine Zeile; das Bundesland-Sheet hat gefüllte, antippbare Zeilen.
- Karte: die Bundesland-Chips sind ein Filter-Chip mit Auswahl-Sheet (eine Zeile pro Land mit Fortschritt); Symbole in Kopfzeilen sind runde, getönte Knöpfe.
- Sammlung: eine Kachel pro Bundesland mit welligem Fortschrittsring, die eine Seite mit den Kürzeln des Landes öffnet; Suche und Filter sind Symbole; Liste/Karte ist eine verbundene Knopfgruppe; der Fortschrittsbalken ist wieder wellig.

- Ein Fund wird in einer Snackbar mit der Aktion „Details“ gemeldet („EBE Ebersberg · 5 von 151 in Bayern“, bei einem Wiederfund „RO Rosenheim erneut gefunden“) statt in einer Ergebniskarte unter dem Feld; die Tastatur bleibt für das nächste Kürzel offen, und Details öffnet das Detailblatt.
- In Listen steht die Herkunft als einfacher Text; die farbigen Kürzel-Buchstaben gibt es nur im Detail.
- Das Detail eines Kürzels ist ruhiger: Name unter dem Kürzel, die Karte ohne Quellenzeile (der Kartenhinweis liegt auf der Karte), die Fakten als eine dichte Liste (Bundesland, Herkunft, wie oft, erstes und letztes Datum, Ort), die Notiz als stille Zeile, die beim Tippen ihr Feld öffnet, Knöpfe in voller Breite (Entfernen in Rot) und alle Quellen und Lizenzen gesammelt unten mit Link zur Lizenzseite.
- Lange Namen sind keine Textwand mehr: Ein Sonderkennzeichen eines Bundeslands lässt das Bundesland vor dem Namen weg („Innenministerium (mit Polizei)“ unter dem Bundesland), Listenzeilen dürfen zwei Zeilen nutzen, und Ergebniskarte und Detailblatt setzen den Namen unter das Kürzel in voller Breite.
- Erklärungen stehen hinter einem (i)-Knopf, der ein Blatt öffnet; unter einer Einstellung bleibt nur eine kurze Zeile (Einstellungen, Karte, Ränge, Reisepass, Einführung, Reise). Jeder Knopf ist eine Pille; Auswahlen mit zwei oder drei Möglichkeiten sind verbundene Knopfgruppen. Kürzel-Plaketten sind zentriert und zeigen bei einem Fund ein Häkchen.
- Ruhigere Seiten: „So sind Kennzeichen aufgebaut“ ist auf der Erfassen-Seite eine Zeile (die Plakette steht im Guide), die Bundesland-Kopfzeilen in der Sammlung sind schlichte Zeilen statt getönter Blöcke, die drei Zahlen auf der Fortschrittsseite teilen sich eine Karte, „Zuletzt erreicht“ zeigt zwei Einträge, und ausgeblendete Teile unter dem Eingabefeld lassen keine Lücke mehr.
- Ohne Heimatland startet die App mit dem ersten Land nach Namen (dem ersten Chip), nicht mit dem ersten der internen Liste.
- Åland steht bei Finnland: kein eigener Chip und keine eigene Länderkarte; Finnlands Erfassen-Karte hat einen Knopf für ein Kennzeichen aus Åland, die Sammlung zeigt beide, und ein Fund aus Åland zählt als Bonus von Finnland (nicht mehr als eigenes Land). Frühere Funde aus Åland bleiben erhalten.
- Ein Datumsformat überall (mittel, in der App-Sprache); bei den letzten Funden steht „vor 5 Minuten“ oder „vor 3 Stunden“ nur am ersten Tag, danach das Datum.
- Die Suche nach „mue“, „Muenchen“ oder „koethen“ findet München und Köthen, im Eingabefeld und in der Sammlung.
- Die Gruppe der bundesweiten Kennzeichen („Bundesweit“) zeigt, wie viele davon gefunden sind.
- Belohnungen heißen in allen Texten „Plakette“ (bisher teils „Sticker“).
- Ruhigere, einheitliche Optik: überall ein flacher Kartentyp, glatte Fortschrittsbalken, dieselbe Zeile für ein Kennzeichen in der Erfassen-Liste, der Sammlung und dem Kartendialog (Kürzel, Name in einer Zeile, ein Haken, wo Gefundenes und Fehlendes gemischt sind, eine kleine Karte oder die Flagge) und eine Regel für Knöpfe (gefüllt, getönt, Text).
- Unterseiten (Einstellungen, Spracheingabe, Kennzeichen-Guide, Alle Länder, …) haben einen Zurück-Pfeil mit linksbündigem Titel und füllen den Bildschirm; die Kopfzeilen bleiben stehen. Zurück führt immer auf die Seite und in die Einstellungsgruppe, aus der du kamst.
- In der Sammlung gibt es die Bundesland-Chips nur noch auf der Karte (die Liste hat ihre Gruppen); Länder ohne Regionen haben keinen Umschalter Liste/Karte. Leere Filter und Suchen sagen das, statt nichts zu zeigen, und „Nichts gefunden“ auf der Erfassen-Seite ist eine Karte.
- Eindeutigere Symbole: eigene Icons für Import & Export, Tagesserie, Zurücksetzen, das Datum des ersten Funds, Auto, Töne und Vibration; die Ergebniskarte entfernt einen Fund mit dem Papierkorb statt mit dem Rückgängig-Pfeil; Zurücksetzen und Einführung sind Zeilen in den Einstellungen.
- Nach einem Update öffnet die App mit einer Seite, die dich in der neuen Version begrüßt und auflistet, was sich geändert hat; danach folgen die Einführungsschritte, die seitdem neu sind. Das ersetzt den Änderungsdialog.
- Die Einführung hat einen Schritt „Bring deine Funde mit“ (Import einer Sicherung) beim ersten Start mit leerer Sammlung; dort gibt es auch den Schalter für Gamification.
- Der „Chillmodus“ ist jetzt der Schalter „Tagesserie“ (an zählt die Serie, aus lässt sie weg), so bleibt das Spiel an, auch ohne Serie.
- Länder ohne Regionen zeigen in der Sammlung nur ihren Status (gesehen am …); „So sind Kennzeichen aufgebaut“ steht nur noch auf der Erfassen-Seite.
- In der Kennzeichen-Anleitung stehen die Nummern unter dem Kennzeichen, das sein normales Format behält; jede Art hat ihr Kennzeichen oben und den Text darunter; die deutschen Arten zeigen E, H und die gestapelten Monate des Saisonkennzeichens; der Europastreifen hat richtige Sterne.
- Datenordner umbenannt: `assets/i18n` heißt jetzt `assets/texts`, `assets/map` heißt `assets/basemap`, und die Umrisse stehen in `shapes.json` mit einem Bezirk pro Zeile (vorher `geo.json`). Das Format steht in `docs/data-format.md`. Gespeicherte Daten ändern sich nicht.
- Die übrigen Textknöpfe außerhalb von Dialogen sind jetzt Pillen (Einführung: Überspringen, Zurück, Weiter; Importdetails; „Release-Seite öffnen“; GitHub-Link; Sprachprotokoll leeren). Die Meldung „Entfernt · Rückgängig“ erscheint auch auf der Bundesland-Seite.
- Dunkle Kennzeichen (schwarz, dunkelblau) haben im Dunkelmodus einen Rand in der Umrissfarbe des Themes und verschwinden nicht mehr auf der Seite.
- Ein Wort pro Sache: Ein Land ohne Regionen „zählt als ein Fund“ (vorher „Eintrag“), die Statistik heißt auf Englisch „Seen“, die deutsche Sprachhilfe sagt „Kürzel“ statt „Code“. Die Begriffe stehen in der `CLAUDE.md`.
- Kennzeichentexte sagen „Fahrzeug“ statt „Auto“: Ein Kennzeichen kennzeichnet ein Fahrzeug, das nicht unbedingt ein Auto ist.
- Vorhersage-Zurück: Die Zurück-Geste zeigt, wie die Seite schrumpft und dem Finger folgt, bevor sie zurückkehrt (Android 13+ mit eingeschalteter Gesten-Vorschau). Aus bei „Animationen entfernen“.
- „Weibliche Formen“ gilt jetzt auch für die Plakettennamen „Kennzeichen-Poetin“ und „Frühaufsteherin“ und für die Hinweise, die den ersten Rang nennen.
- Eine Abstandsleiter überall (4, 8, 16, 24 aus `Spacing`): derselbe Rand zum Bildschirm auf jeder Seite, derselbe Innenabstand in Karten, dieselben Abstände zwischen Blöcken, Zeilen und Karten. In der Kartenkopfzeile brechen Bundesland-Chip und Zähler auf zwei Zeilen um, statt abgeschnitten zu werden; die Ziffernkreise der Kennzeichen-Hilfe werden bei großer Schrift nicht mehr abgeschnitten.
- Jede Zeile, die eine Seite öffnet oder eine Einstellung schaltet, ist eine gefüllte, abgerundete Zeile (Einstellungen mit Unterseiten, Links im Fortschritt) und als Knopf erkennbar. Die Einstellungsseiten haben denselben Seitenrand und denselben Abstand zwischen Zeilen wie die anderen Listen.
- Ein Bewegungsschema (`Motion.kt`): Kopf- und Navigationsleiste klappen beim Tippen ein, der Wechsel zwischen Liste, Karte und Land blendet über statt zu springen, und alle Überblendungen und Federn nutzen dieselben Zeiten. Alles steht still bei „Animationen entfernen“. „Mehr dazu“ in der Einführung ist ein Chip, und jede antippbare Zeile im Detail-Sheet ist gefüllt.
- Das Detail-Sheet listet keine Quellen mehr; eine Zeile „Quellen und Lizenzen“ öffnet eine Seite zu diesem Fund (Datenquellen mit Lizenz und Verwendung, Umriss, Online-Karte falls an) mit dem Weg zu allen Lizenzen.

### Behoben

- Ein Kennzeichen, das mit dem Länderbuchstaben beginnt oder endet („B AB 1234“, „S AB 123“, „M AB 123 E“), wird zuerst als Kennzeichen des gewählten Landes gelesen, nicht als Belgien, Schweden oder Spanien.
- Ein leicht falsch gehörter Ort wird nur zur Auswahl angeboten („meintest du“) und nur bei Sprache; Getipptes und die Live-Suche raten nie, und nichts wird auf einen Verdacht hin markiert.
- Die Live-Suche liest einen getippten Satz nur bei mehreren Wörtern wie einen gesprochenen, damit das Tippen flüssig bleibt.
- Spracheingabe im Auto, von Assistenten und in der App weicht jetzt auf das andere Land aus, das das Kennzeichen kennt, und nutzt dafür den Satz ohne Füllwörter.
- Das Sprachprotokoll führt die Einträge von Auto, Verbindung und App zusammen (ein Schreiber) und wird beim Öffnen der Seite neu gelesen.
- „Weibliche Formen“ folgt der in der App gewählten Sprache, nicht der Systemsprache.
- Ein Import mitten in der Einführung beendet sie nicht mehr.
- Nach einem Update von einer Version ohne Einführung (z. B. 0.5.x) kommt einmal die ganze Einführung; vorher kam nur das Neue daraus, und gar nichts, wenn die vorige Version nicht gespeichert war.
- Plaketten, die als erreicht zählen, aber nie im Verlauf standen (Funde aus einem Import oder einer Wiederherstellung), kommen in den Verlauf und werden durch Nachspielen der Funde datiert; die bisher undatierten werden noch einmal versucht.
- Einzeln gehörte Buchstaben („M E“) werden als ein Code gelesen (ME, Meißen) statt nur als erster Buchstabe.
- Die Kennzeichenhilfe zeigt jede Kennzeichenart so, wie ihr Text sie beschreibt: belgische Diplomatenkennzeichen beginnen mit CD, estnische sind weiß auf Blau, portugiesische rot ohne EU-Streifen, und die finnischen historischen, italienischen CD und EE, luxemburgischen CD sowie rumänischen CD- und vorläufigen Kennzeichen haben ihr Format. Das Aussehen der Arten steht jetzt in der `pack.json` des Landes (`plateKinds`, mit stabiler id) und nicht mehr in den Übersetzungen; Tests prüfen, dass Text und Bild zusammenpassen.
- Landeskennzeichen in den Listen (NRW 5, BWL 4, …) zeigen den Umriss ihres Bundeslands statt des ganzen Landes; bundesweite (BD, Bundeswehr, Diplomaten) zeigen weiter das Land.

## [0.9.1] - 2026-12-15

### Geändert

- Lint ist sauber: dokumentierte Ausnahmen in `app/lint.xml`, KTX-Erweiterungen, Plurale für Zahlen, `androidx.car.app` 1.8.0.
- „So sind Kennzeichen aufgebaut“ öffnet eine eigene Seite: das Beispielkennzeichen mit nummerierten Teilen und je einer Zeile, zu jeder Kennzeichenart ein kleines Kennzeichen in seinen Farben, die Beschreibung zuletzt.
- Die Rangfarben folgen der üblichen Seltenheitsreihenfolge: Grau, Grün, Blau, Lila, Orange, Rot, Gold (vorher: Grau, Grün, Orange, Blau, Lila, Rot, Gold).

## [0.9.0] - 2026-12-15

### Hinzugefügt

- Plaketten merken sich, wie sie verdient wurden: „Erreicht mit M am 3. Nov. 2026“ im Sticker-Dialog und unter „Zuletzt“. Ältere Plaketten werden aus den Funden in ihrer Reihenfolge nachgerechnet; versteckte Sticker zeigen „Datum unbekannt“.
- Die Live-Suche auf der Erfassen-Seite findet auch Orte und Kürzel anderer Länder (mit Flagge), und ein Kennzeichen, das nur ein anderes Land kennt, wird dort eingetragen.
- Bundesland-Chips in der Sammlung: Die Liste zeigt ein Land, die Karte zoomt darauf und schraffiert, was noch fehlt; abgeschlossene Länder haben einen Haken.

### Geändert

- Die Länder-Chips sind sortiert (Heimatland zuerst, dann nach Name oder Kürzel); das gewählte wird ins Bild gescrollt.

## [0.8.0] - 2026-12-15

### Hinzugefügt

- Einstellungen: Schalter für Konfetti und Vibrationsrückmeldung; ein kleines Konfetti für jedes neue Kennzeichen (das große bleibt für Erfolge); „Einstellungen zurücksetzen“ behält alle Funde.
- Åland als eigenes Land (Kennzeichen beginnen mit ÅL). Die Infokarte zeigt Kennzeichenarten (Elektro, Saison, Historisch, …) für alle Länder außer Åland (aus Wikipedia; was sich widerspricht, ist weggelassen).
- Einführung: Die Zeilen der Zusammenfassung führen zurück zu ihrem Schritt. Länder-Chip lang drücken zeigt die andere Schreibweise (Name oder Kürzel).

### Geändert

- Die Rangseite spielt ein Fahrzeuggeräusch nur beim Antippen eines Rangs. „Nachricht jetzt anzeigen“ erscheint auf der Erfassen-Seite nur bei verbundenem Auto. „So sind Kennzeichen aufgebaut“ ist zunächst immer zugeklappt. Hinweistexte sagen nicht mehr „Standardmäßig aus“.
- Gebietsblatt, Rangfarben, Sticker-Filter und einige Texte überarbeitet; Hanau, Rodgau und Bremerhaven sind auf der Karte.

## [0.7.3] - 2026-12-15

### Geändert

- Fahrzeugsounds nochmal überarbeitet.

## [0.7.2] - 2026-12-15

### Geändert

- Fahrzeugsounds überarbeitet.
- Der Tipp aufs Fahrzeug auf der Rangseite zeigt keine Berührungswelle mehr.

### Behoben

- In der Parade machen alle Fahrzeuge ihren Ton (vorher nur das erste). Je mehr Fahrzeuge gleichzeitig Ton machen, desto leiser wird jedes einzelne, damit sie zusammen nicht übersteuern.

## [0.7.1] - 2026-12-15

### Hinzugefügt

- Auf der Rangseite spielt der Ton deines Fahrzeugs einmal beim Öffnen der Seite und bei jedem Tipp aufs Fahrzeug (mit dem Schalter „Überraschungstöne“).

### Behoben

- Die Fahrzeugtöne und der Konfetti-Ton folgen der Medienlautstärke des Handys (vorher liefen sie über einen Kanal, den die Lautstärketasten nicht steuern, und waren viel zu laut) und sind insgesamt leiser.
- Mehrere Fahrzeuge können gleichzeitig Ton machen; vorher fehlte der Ton ab dem zweiten Fahrzeug. Die Sirenen gleiten jetzt weich (der Krankenwagen wechselt zwei Töne, die Polizei jault auf und ab).

## [0.7.0] - 2026-12-14

### Hinzugefügt

- Plakettenheft: Jeder Erfolg ist jetzt eine „Plakette“ im Stil einer Kfz-Plakette. Meilensteine (z. B. 100 Funde), Sammlungen (z. B. „Bayern komplett“ oder alle Ein-Buchstaben-Kennzeichen), ein Siegel für jedes komplette Land und versteckte Plaketten stehen auf einer Seite, dem Plakettenheft, in vier Gruppen. Offene Plaketten sind grau und zeigen ihren Fortschritt, erreichte werden bunt. Ein Rang nach Anzahl der Funde (vom Fahranfänger bis zur Kennzeichen-Legende) steht auf der Fortschrittskarte. Meilensteine zeigen mit höherer Stufe ein bis fünf Symbole (eins zentriert, zwei nebeneinander, Dreieck, Karo, Fünfeck), Staaten-Sammlungen die Flagge ihres Landes.
- Elf weitere Kleinigkeiten: goldene Plaketten für die seltensten Plaketten (Bonus-Kennzeichen und die höchste Stufe jeder Reihe); eine Tagesserie (🔥, auf der Fortschrittsseite, mit Meilensteinen bei 3, 7 und 30 Tagen; ein verpasster Tag beendet nur die laufende Serie, nichts geht verloren); eine Reisepass-Seite je Land mit einem Stempel für jedes Unterscheidungszeichen; jeder neue Rang startet sein eigenes Fahrzeug; das geteilte Fortschrittsbild zeigt die Ziele als Plaketten.
- Reisemodus (standardmäßig aus, Einstellungen, Sammeln): eine Karte „Reise starten/beenden“ auf der Erfassen-Seite; am Ende steht „12 neue Kennzeichen, 3 neue Länder“, teilbar als Text.
- Chillmodus (Einstellungen, Sammeln): schaltet die Tagesserie aus (die Zeile und ihre Plaketten).
- „Rang als App-Symbol“ (Einstellungen, Darstellung, standardmäßig aus): Das Startbildschirm-Symbol ändert seine Farbe mit deinem Rang. Das Symbol hat außerdem eine einfarbige Ebene für Android 13 und neuer.
- Die Einführung hat einen neuen Schritt „So spielst du“ (Tagesserie, Reisemodus, Rang-Symbol, Widget). Nach einem Update öffnet sich die Einführung einmal und zeigt nur die Schritte, die seit der installierten Version neu sind.
- Widget für den Startbildschirm mit Rang, Anzahl der Funde und dem, was zum nächsten Rang fehlt.
- Die Töne haben eine eigene Gruppe „Töne und Effekte“ in den Einstellungen, mit eigenem Schalter für die Überraschungstöne.
- Ein Tipp auf eine Plakette zeigt sie groß mit ihrem Status. Die Rangseite zeigt Punkte und nur das aktuelle Fahrzeug; die Straße bewegt sich darunter und beginnt an der Station davor.

### Geändert

- Die Rangseite ist eine Straße von Station zu Station: zu Fuß, Fahrrad, Traktor, Auto, Lastwagen, Sportwagen und ein goldener Oldtimer auf der Zielflagge beim höchsten Rang (danach keine Straße mehr). Die Straße läuft in einem Stück von der Station davor zur nächsten und blendet an beiden Enden aus.
- Das App-Symbol zeigt „EU“ statt „MD“ auf dem Nummernschild.
- Aufgeräumtere Fortschrittsseite: Sie zeigt nur das ausgewählte Land (seine Karte und die Plaketten, die am nächsten an der Fertigstellung sind) und die zuletzt erreichten Plaketten; alles andere ist einen Tipp weit weg: Alle Länder, das Plakettenheft und Ränge (der Weg vom Fahranfänger zur Kennzeichen-Legende mit einem Auto an deiner aktuellen Station). Die App merkt sich die Reihenfolge, in der Plaketten erreicht wurden.
- Der „Boxenstopp“: Ein Fahrzeug, von oben gezeichnet, fährt in einer geraden Linie in zufälliger Richtung über den Bildschirm (alle fünf Taps kommt ein weiteres, mehrere können gleichzeitig fahren), hinterlässt zwei Reifenspuren, die verblassen, und macht sein eigenes Motor- oder Sirenengeräusch (derselbe Schalter wie der Konfetti-Ton; still, wenn das Handy lautlos oder auf Vibration steht).
- Lebendiger, aber ruhig: weiche Übergänge zwischen den Bildschirmen und Einstellungsseiten, die Ergebniskarte klappt auf, Fortschrittsbalken und Ring laufen sanft ein (laufende Balken sind wellig). Ist „Animationen entfernen“ im System an, bewegt sich nichts. Die Welle baut sich nur einmal auf und steht dann still; leere, angefangene und volle Balken sind gleich dick. Was vorher einfach erschien oder verschwand (Live-Vorschau, Hinweise, Update-Karte, Auto-Nachricht-Knopf, Kennzeichen-Info, Kartenquelle, Update-Status), blendet jetzt weich ein und aus, die Pfeile der Gruppen drehen sich, und die Einstellungsgruppen gleiten wie die anderen Seiten.
- Die obere Leiste verschwindet beim Runterscrollen und kommt bei der ersten Bewegung nach oben zurück.
- Entfernen eines Fundes zeigt „… entfernt“ mit **Rückgängig**.
- Auf Tablets und Falt-Geräten: Navigationsschiene statt unterer Leiste, ab 840 dp zeigt die Sammlung die Details neben der Liste.
- Bessere Bedienung mit Screenreader (gefundene Regionen werden angesagt, größere Touch-Fläche beim Karten-Hinweis).
- In der Sammlung verschwinden Länderauswahl, Listen/Karten-Umschalter, Suche und Filter beim Runterscrollen und kommen bei der ersten Bewegung nach oben sofort zurück.

## [0.6.1] - 2026-12-14

### Geändert

- Die Einstellungen sind übersichtlicher: eine kurze Liste mit Gruppen (Darstellung und Sprache, Sammeln, Standort/Karten/Updates, Android Auto, Daten und Info), jede mit eigener Seite.

### Neu

- „Problem melden oder etwas vorschlagen“ auf der Einstellungs-Startseite öffnet die GitHub-Seite im Browser, mit App- und Android-Version vorausgefüllt. Die App sendet nichts selbst.
- Beim ersten Start nach einem Update zeigt ein Fenster, was sich seit der vorigen Version geändert hat (mit Knopf zur vollständigen Liste).

## [0.6.0] - 2026-12-14

### Neu

- Das Konfetti kommt wie aus Tröten von unten, dauert länger und hat einen kurzen Ton (in den Einstellungen abschaltbar). Ein Fenster sagt, wofür es das Konfetti gibt.
- „Alle Sammelziele anzeigen“ auf der Fortschrittsseite.
- Optionale Update-Meldung (standardmäßig aus): Die App fragt bei jedem Start bei GitHub nach einer neuen Version und zeigt dann eine Karte mit Link (installiert wird nichts automatisch). Dazu ein Schritt in der Einführung, der Knopf „Jetzt nach Updates suchen“ und ein Link zum Projekt auf GitHub in den Einstellungen.
- Kleine erste Erfolge: „5 Herkünfte finden“, „5 Kennzeichen eintragen“ und drei Premieren: erstes Kennzeichen aus einem anderen Land als dem Heimatland, erster Fund mit gespeichertem Ort, dasselbe Kennzeichen zweimal gesehen.
- „App zurücksetzen“ am Ende der Einstellungen (mit Rückfrage): löscht alle Funde, Orte und Einstellungen und startet die Einführung neu.

### Geändert

- Das Fenster nach dem Konfetti heißt „Neuer Erfolg“ und zeigt direkt, was erreicht wurde.
- Die Zusammenfassung der Einführung sagt „gespeichert“ statt „gemerkt“.

## [0.5.2] - 2026-12-14

### Neu

- Die Neuigkeiten-Seite zeigt auf Deutsch eine kurze deutsche Zusammenfassung pro Version.

## [0.5.1] - 2026-12-14

### Neu

- Seite „Neuigkeiten“ in den Einstellungen.
- Ländernamen oder Kürzel (DE, BE, ...) für die Länderauswahl umschaltbar, standardmäßig mit Namen.
- Einführung mit eigener Tipp-Seite und einer Zusammenfassung deiner Einstellungen in einfachen Sätzen.
- Der Knopf „Nachricht jetzt zeigen“ ist auch auf der Erfassen-Seite, und nur sichtbar, solange die Android-Auto-Spracheingabe an ist.

### Geändert

- „Startland“ heißt jetzt „Heimatland“.
- Knöpfe, die wie Text aussahen, sind jetzt echte Knöpfe; „Einführung erneut zeigen“ steht am Ende der Einstellungen unter einer eigenen Überschrift.

## [0.5.0] - 2026-12-14

### Neu

- Die Android-Auto-Sprachnachricht erscheint automatisch, wenn Android Auto sich verbindet (im echten Auto noch ungeprüft).
- Knopf „Nachricht jetzt zeigen“ in den Einstellungen.

## [0.4.0] - 2026-12-14

### Neu

- Einführung in Schritten: eine Entscheidung pro Seite, mit Erklärung.
- Schnelleinstellungs-Kachel „Auto-Spracheingabe“.
- Teilweise gesammelte Bezirke sind auf der Karte schraffiert.
- Der Fund zeigt, wie weit sein Bundesland oder Land ist.
- Neue Länder mit Regionen und Karten: Tschechien, Rumänien, Bulgarien, Irland; zehn weitere Länder als Ganzes (Italien, Spanien, Portugal, Ungarn, Dänemark, Schweden, Finnland, Luxemburg, Litauen, Estland).
- Konfetti bei neuen Erfolgen.
- Sonderkennzeichen der Länder (z. B. NRW 5, BWL 4) als Bonus-Einträge.
- Sprachassistenten können ein Kennzeichen übergeben (ab Android 16); Kurzbefehl „Kennzeichen sagen“.

### Geändert

- Die Live-Suche zeigt Treffer mitten im Wort nur noch, wenn nichts davon beginnt.
- Viele kleine Verbesserungen an Karten und Animationen.

### Behoben

- Gleichzeitige Speicherungen (z. B. durch die Auto-Antwort) überschreiben sich nicht mehr.
- Tschechische und irische Kennzeichen lassen sich zusammengeschrieben eingeben.
- Die gezoomte Karte lässt sich wieder nach oben und unten schieben, und Bezirke sind bei jeder Zoomstufe antippbar.

## [0.3.1] - 2026-12-14

### Neu

- Ein Tipp auf die Karte in den Details öffnet eine große Karte mit Zoomknöpfen.

## [0.3.0] - 2026-12-14

### Neu

- Startbildschirm: Heimatland und optionale Funktionen wählen; in den Einstellungen wieder aufrufbar.

### Behoben

- Die große Ergebniskarte verschwindet nach ein paar Sekunden.

## [0.2.1] - 2026-12-14

### Behoben

- Schalter in den Einstellungen haben einen Namen für Screenreader; die ganze Zeile ist antippbar.

## [0.2.0] - 2026-12-14

### Neu

- Sammelziele und größere Erfolge auf der Fortschrittsseite.
- Live-Suche mit Kartenvorschau.
- Sonderkennzeichen für die Schweiz und Frankreich, BD-Kennzeichen, mehr Herkunftsorte und Diplomatenkennzeichen aus Wikipedia.
- Jedes Land nennt seine Quellen; die Lizenzseite und die Details zeigen sie.

### Geändert

- Daten, Texte und Logo stehen jetzt unter CC BY-SA 4.0 (Code weiter PolyForm Noncommercial).

## [0.1.0] - 2026-12-13

### Neu

- Neues Design in Material 3 mit drei Reitern (Erfassen, Sammlung, Fortschritt), hellem und dunklem Thema.
- Der Bezirk jedes Kennzeichens wird in der Sammlung gezeigt.
