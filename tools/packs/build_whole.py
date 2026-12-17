#!/usr/bin/env python3
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Writes the packs of countries that are collected as a whole.

Their current plates carry no regional code, only a serial number issued for the whole country
(Netherlands, Belgium, Italy, Spain, Portugal, Hungary, Denmark, Sweden, Finland, Luxembourg,
Lithuania, Estonia, Norway, Slovakia; checked against the English Wikipedia articles "Vehicle registration plates of
<country>" on 2026-12-14), so there are no regions to collect: the country counts as one item. The
packs contain no third-party data; the sample plate (`plate`) is written by hand and kept.
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import common  # noqa: E402

COUNTRIES = {  # code: (language, name)
    "nl": ("nl", "Nederland"), "be": ("nl", "België"), "it": ("it", "Italia"), "es": ("es", "España"),
    "pt": ("pt", "Portugal"), "hu": ("hu", "Magyarország"), "dk": ("da", "Danmark"), "se": ("sv", "Sverige"),
    "fi": ("fi", "Suomi"), "ax": ("sv", "Åland"), "lu": ("lb", "Lëtzebuerg"), "lt": ("lt", "Lietuva"), "ee": ("et", "Eesti"),
    "no": ("nb", "Norge"), "sk": ("sk", "Slovensko"),
}


def main() -> int:
    for code, (language, name) in COUNTRIES.items():
        pack = {
            "code": code.upper(), "language": language, "name": name,
            "license": "CC-BY-SA-4.0",  # no external data: the plates carry no regional code
            "regions": [],
        }
        if code == "ax":  # the one place with plates of its own: ÅL plus digits
            pack["partOf"] = "FI"  # an autonomous region of Finland: shown and counted with it, its finds stay under AX
            common.set_source(
                pack, id="wikipedia", name="Wikipedia: Vehicle registration plates of Finland (section Åland)", license="CC BY-SA 4.0",
                covers="The ÅL prefix, the international code AX (since 2025); the number of digits differs between sources, so the example is only an example",
                url="https://en.wikipedia.org/wiki/Vehicle_registration_plates_of_Finland")
            pack["plate"] = {"background": "#FFFFFF", "ink": "#1B1B1B", "eu": "AX", "parts": [{"text": "ÅL 12345"}]}
        common.write_pack(common.pack_path(code), pack, [])
    return 0


if __name__ == "__main__":
    sys.exit(main())
