<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Änderungen (Kurzfassung auf Deutsch)

Die vollständige, englische Liste steht in `CHANGELOG.md`. Hier steht pro Version nur, was man als Nutzer merkt.

## [Unreleased]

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
