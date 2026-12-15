<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Änderungen (Kurzfassung auf Deutsch)

Die vollständige, englische Liste steht in `CHANGELOG.md`. Hier steht pro Version nur, was man als Nutzer merkt.

## [Unreleased]

## [0.9.1] - 2026-12-15

### Geändert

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
