#!/usr/bin/env python3
# SPDX-License-Identifier: CC-BY-NC-4.0
"""Adds a short description of how a plate is built to every country pack ("description": {lang: text}).

The texts are our own wording, based on the public descriptions of the authorities: FZV and KBA (DE),
oesterreich.gv.at (AT), the cantonal road traffic offices (CH), service-public.fr (FR), RDW (NL) and
the DIV of FOD Mobiliteit (BE). Run it last; it is repeatable.

Usage: tools/packs/add_descriptions.py
"""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import common  # noqa: E402

DESCRIPTIONS = {
    "de": {
        "en": "A German plate starts with the code of the district or city where the vehicle is registered "
              "(one to three letters, e.g. M for Munich, MB for Miesbach). Next come the plaque with the state's "
              "coat of arms and the seal of the registration office, then one or two letters and up to four digits "
              "(M AB 1234). The code is what you collect: it stands for the district, not for the single car. "
              "Plates of federal and state bodies, the army and diplomats count as a bonus.",
        "de": "Ein deutsches Kennzeichen beginnt mit dem Unterscheidungszeichen des Landkreises oder der Stadt, in "
              "der das Fahrzeug zugelassen ist (ein bis drei Buchstaben, z. B. M für München, MB für Miesbach). "
              "Danach folgen die Plakette mit Landeswappen und Siegel der Zulassungsbehörde und ein bis zwei "
              "Buchstaben mit bis zu vier Ziffern (M AB 1234). Gesammelt wird das Unterscheidungszeichen: Es steht "
              "für den Kreis, nicht für das einzelne Auto. Kennzeichen von Bund, Ländern, Bundeswehr und "
              "Diplomaten zählen als Bonus.",
    },
    "at": {
        "en": "An Austrian plate starts with the code of the district (Bezirk) or statutory city where the "
              "vehicle is registered (e.g. W for Vienna, KG for Klosterneuburg). Then follow the coat of arms of "
              "the state and a serial combination of digits and letters. The district code is what you collect. "
              "Plates of federal bodies, the army, police and diplomats count as a bonus.",
        "de": "Ein österreichisches Kennzeichen beginnt mit dem Kürzel des Bezirks oder der Stadt mit eigenem "
              "Statut, in der das Fahrzeug zugelassen ist (z. B. W für Wien, KG für Klosterneuburg). Danach "
              "folgen das Wappen des Bundeslandes und eine fortlaufende Kombination aus Ziffern und Buchstaben. "
              "Gesammelt wird das Bezirkskürzel. Kennzeichen von Bundesstellen, Bundesheer, Polizei und "
              "Diplomaten zählen als Bonus.",
    },
    "ch": {
        "en": "A Swiss plate shows the two-letter abbreviation of the canton that issued it, followed by a "
              "number of up to six digits (ZH 123456). The canton abbreviations are the codes you collect here.",
        "de": "Ein Schweizer Kontrollschild zeigt das Kürzel des Kantons, der es ausgegeben hat, und eine Nummer "
              "mit bis zu sechs Ziffern (ZH 123456). Gesammelt werden hier die Kantonskürzel.",
    },
    "fr": {
        "en": "Since 2009 French plates look like AB-123-CD. The letters and digits are issued in a fixed "
              "sequence and say nothing about where the car is registered. Next to them sits the territorial "
              "identifier: the logo of a region and the number of one of its départements, which the owner may "
              "choose freely. You collect these département numbers (e.g. 75 for Paris). Older plates (123 ABC 75) "
              "end in the département number.",
        "de": "Seit 2009 sehen französische Kennzeichen so aus: AB-123-CD. Buchstaben und Ziffern werden der "
              "Reihe nach vergeben und sagen nichts darüber, wo das Auto zugelassen ist. Daneben steht die "
              "Gebietskennung: das Logo einer Region und die Nummer eines ihrer Départements, die der Halter frei "
              "wählen darf. Gesammelt werden diese Département-Nummern (z. B. 75 für Paris). Ältere Kennzeichen "
              "(123 ABC 75) enden mit der Département-Nummer.",
    },
    "nl": {
        "en": "Dutch plates carry no region. The RDW issues the combinations of letters and digits (like "
              "12-AB-34) in one sequence for the whole country, and the pattern only tells when a plate was "
              "issued. So there is nothing to collect per region: the country counts as one entry.",
        "de": "Niederländische Kennzeichen enthalten keine Region. Die RDW vergibt die Kombinationen aus Buchstaben "
              "und Ziffern (z. B. 12-AB-34) landesweit in einer Reihe, und das Muster verrät nur, wann ein "
              "Kennzeichen ausgegeben wurde. Pro Region gibt es also nichts zu sammeln: Das Land zählt als ein "
              "Eintrag.",
    },
    "be": {
        "en": "Belgian plates (e.g. 1-ABC-123) are issued for the whole country by the DIV and carry no region "
              "or place. The plate belongs to the owner, not to the car, and moves with them to a new vehicle. "
              "So there is nothing to collect per region: the country counts as one entry.",
        "de": "Belgische Kennzeichen (z. B. 1-ABC-123) werden vom DIV für das ganze Land vergeben und enthalten "
              "weder Region noch Ort. Das Kennzeichen gehört dem Halter, nicht dem Auto, und zieht mit ihm auf "
              "ein neues Fahrzeug um. Pro Region gibt es also nichts zu sammeln: Das Land zählt als ein Eintrag.",
    },
}


def main() -> int:
    for code, text in DESCRIPTIONS.items():
        path = common.PACKS / f"{code}.json"
        pack = json.loads(path.read_text(encoding="utf-8"))
        pack["description"] = text
        path.write_text(json.dumps(pack, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
        print(f"{code}: description in {', '.join(text)}", file=sys.stderr)
    return 0


if __name__ == "__main__":
    sys.exit(main())
