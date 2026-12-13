#!/usr/bin/env python3
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Writes the packs of countries that are collected as a whole (NL, BE).

Dutch and Belgian plates carry no regional code (Dutch ones show only a serial number, Belgian
ones a serial number under the Belgian flag), so there are no regions to collect: the country
counts as one item. The packs contain no third-party data.
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import common  # noqa: E402

COUNTRIES = {
    "nl": {"en": "Netherlands", "de": "Niederlande", "fr": "Pays-Bas"},
    "be": {"en": "Belgium", "de": "Belgien", "fr": "Belgique"},
}


def main() -> int:
    for code, names in COUNTRIES.items():
        pack = {
            "code": code.upper(), "name": names,
            "source": "Collected as a whole: plates of this country carry no regional code",
            "license": "CC-BY-NC-4.0",
            "regions": [],
        }
        common.write_pack(common.PACKS / f"{code}.json", pack, [])
    return 0


if __name__ == "__main__":
    sys.exit(main())
