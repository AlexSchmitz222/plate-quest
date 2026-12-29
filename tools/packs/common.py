# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Helpers shared by the country pack builders."""
import json
import re
import sys
import unicodedata
import datetime
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

UA = {"User-Agent": "plate-data-check/0.1"}
COUNTRIES = Path("app/src/main/assets/countries")
TEXTS = Path("app/src/main/assets/texts")


# How old a source's data is, in one of the phrases core/SourceVersion.kt reads: "retrieved <day>" (fetched by a script),
# "checked <day>" (compared by hand), "status <day or year>" (the source's own edition), "revision <n>" (Wikipedia).
NOT_RECORDED = "date not recorded"


def retrieved() -> str:
    """For data this run has fetched from the source itself; never for a saved file."""
    return f"retrieved {datetime.date.today().isoformat()}"


def pack_path(code: str) -> Path:
    """The raw data of a country: assets/countries/<code>/pack.json (the offline map is shapes.json next to it)."""
    return COUNTRIES / code.lower() / "pack.json"


def shapes_path(code: str) -> Path:
    return COUNTRIES / code.lower() / "shapes.json"


def fetch(url: str, timeout: int = 120) -> bytes:
    with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=timeout) as response:
        return response.read()


def wikidata(query: str) -> list[dict]:
    """Runs a SPARQL query on Wikidata (CC0). The endpoint allows about one request per minute."""
    url = "https://query.wikidata.org/sparql?" + urllib.parse.urlencode({"query": query})
    request = urllib.request.Request(url, headers={**UA, "Accept": "application/sparql-results+json"})
    for attempt in range(5):
        try:
            with urllib.request.urlopen(request, timeout=120) as response:
                return json.load(response)["results"]["bindings"]
        except urllib.error.HTTPError as error:
            if error.code != 429 or attempt == 4:
                raise
            print("Wikidata is rate limiting, waiting a minute ...", file=sys.stderr)
            time.sleep(70)
    raise AssertionError("unreachable")


def compare(label: str, ours: set[str], theirs: set[str]) -> None:
    """Reports the differences between our codes and a second source; changes nothing."""
    print(f"{label}: {len(ours)} codes, second source {len(theirs)}", file=sys.stderr)
    print(f"  only here ({len(ours - theirs)}): {' '.join(sorted(ours - theirs))}", file=sys.stderr)
    print(f"  only in the second source ({len(theirs - ours)}): {' '.join(sorted(theirs - ours))}",
          file=sys.stderr)


def check(regions: list[dict]) -> list[str]:
    """Structural problems of a region list."""
    codes = [r["code"] for r in regions]
    problems = []
    dup = sorted({c for c in codes if codes.count(c) > 1})
    if dup:
        problems.append("duplicate codes: " + ", ".join(dup))
    empty = [r["code"] for r in regions if not r["name"].strip()]
    if empty:
        problems.append("codes without a name: " + ", ".join(empty))
    return problems


# The groups that are no real state get fixed keys; every other state key is made from its name once.
STATE_KEYS = {"Bundesweit": "nationwide", "Schweizweit": "nationwide", "National": "nationwide", "Diplomaten": "diplomats"}


def state_key(name: str) -> str:
    """A stable key for a state name: "Baden-Württemberg" -> "baden-wuerttemberg"."""
    text = name.lower().replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss")
    text = "".join(c for c in unicodedata.normalize("NFKD", text) if not unicodedata.combining(c))
    return re.sub(r"[^a-z0-9]+", "-", text).strip("-")


def keyify_states(pack: dict) -> dict:
    """Regions point to their states by key; the pack's "states" holds the names in its own language.

    Idempotent: values that already are keys stay, names of known keys map to them, a new name gets a new key.
    """
    names = dict(pack.get("states", {}))
    by_name = {v: k for k, v in names.items()}

    def key_of(value: str) -> str:
        if value in names:
            return value
        if value not in by_name:
            key = STATE_KEYS.get(value) or state_key(value)
            assert names.get(key, value) == value, f"state key {key} is used for two names"
            names[key], by_name[value] = value, key
        return by_name[value]

    for region in pack["regions"]:
        if region.get("states"):
            region["states"] = [key_of(v) for v in region["states"]]
        elif region.get("state"):
            region["state"] = key_of(region["state"])
    used = {k for r in pack["regions"] for k in (r.get("states") or [r.get("state")]) if k}
    regions = pack.pop("regions")
    pack.pop("states", None)
    if used:
        pack["states"] = {k: names[k] for k in sorted(used)}
    pack["regions"] = regions
    return pack


def state_names(pack: dict, region: dict) -> list[str]:
    """The state names of a region in the language of the pack."""
    keys = region.get("states") or ([region["state"]] if region.get("state") else [])
    return [pack.get("states", {}).get(k, k) for k in keys]


def set_source(pack: dict, id: str, name: str, license: str, covers: str, url: str | None = None,
               version: str = NOT_RECORDED, default: bool = False) -> None:
    """Adds a source to the pack's list, or replaces the one with the same id.

    Every datum has to be traceable: regions without a "src" list come from the "default" sources,
    all others name theirs with `tag`. The app shows the list under Settings, Licences.
    """
    entry = {k: v for k, v in dict(id=id, name=name, license=license, covers=covers, url=url, version=version).items() if v}
    sources = pack.setdefault("sources", [])
    if "defaultSources" not in pack and sources:
        pack["defaultSources"] = [sources[0]["id"]]  # stored implicitly: the first source is the default
    for i, old in enumerate(sources):
        if old["id"] == id:
            sources[i] = entry
            break
    else:
        sources.append(entry)
    defaults = pack.setdefault("defaultSources", [])
    if default and id not in defaults:
        defaults.append(id)


def tag(region: dict, *ids: str) -> None:
    """Says which sources an entry comes from (stored only if that differs from the pack's defaults)."""
    region["src"] = list(ids)


def wiki_types(country: str, article: str, checked: str = "") -> dict:
    return dict(id="plate-types", name=f"Wikipedia: Vehicle registration plates of {country} (plate varieties)", license="CC BY-SA 4.0",
                covers="Descriptions of special plate kinds (colours, prefixes)" + checked, url=f"https://en.wikipedia.org/wiki/{article}",
                version=NOT_RECORDED)


def wiki_formats(article: str, title: str, version: str) -> dict:
    return dict(id="plate-formats", name=f"Wikipedia: {title} (plate formats)", license="CC BY-SA 4.0",
                covers="How a whole plate is written, for the search by format", url=f"https://en.wikipedia.org/wiki/{article}",
                version=version)


EUROPE_FORMATS = ("European_vehicle_registration_plate", "European vehicle registration plate")

# How whole plates are written (see core/PlateFormat.kt: @ letter, # digit, {m,n} repeats, separators are loose).
# Current formats plus older ones still on the road, from the article named in each source.
PLATE_FORMATS = {
    "de": (["@{1,3} @{1,2} #{1,4}", "@{1,3} @{1,2} #{1,4}@"], ("Vehicle_registration_plates_of_Germany", "Vehicle registration plates of Germany")),
    "at": (["@{1,2} #{1,5} @{1,3}", "@{1,2} @{1,5} #{1,5}"], ("Vehicle_registration_plates_of_Austria", "Vehicle registration plates of Austria")),
    "ch": (["@@ #{1,6}"], ("Vehicle_registration_plates_of_Switzerland", "Vehicle registration plates of Switzerland")),
    "fr": (["@@-###-@@", "#{1,4} @{1,3} ##", "#{1,4} @{1,3} 2@", "#{1,4} @{1,3} 97#"], ("Vehicle_registration_plates_of_France", "Vehicle registration plates of France")),
    "cz": (["#@# ####", "#@@ ####", "@{2,3} ##-##"], ("Vehicle_registration_plates_of_the_Czech_Republic", "Vehicle registration plates of the Czech Republic")),
    "ro": (["@@ ## @@@", "@ ## @@@", "@ ### @@@"], ("Vehicle_registration_plates_of_Romania", "Vehicle registration plates of Romania")),
    "bg": (["@{1,2} #### @@"], EUROPE_FORMATS),
    "ie": (["##-@{1,2}-#{1,6}", "###-@{1,2}-#{1,6}"], ("Vehicle_registration_plates_of_the_Republic_of_Ireland", "Vehicle registration plates of the Republic of Ireland")),
    "nl": (["@@-##-##", "##-##-@@", "##-@@-##", "@@-##-@@", "@@-@@-##", "##-@@-@@", "##-@@@-#", "#-@@@-##", "@@-###-@", "@-###-@@", "@@@-##-@"],
           ("Vehicle_registration_plates_of_the_Netherlands", "Vehicle registration plates of the Netherlands")),
    "be": (["#-@@@-###", "@@@-###", "###-@@@"], ("Vehicle_registration_plates_of_Belgium", "Vehicle registration plates of Belgium")),
    "it": (["@@ ### @@"], EUROPE_FORMATS),
    "es": (["#### @@@", "@{1,3} #### @{1,2}"], ("Vehicle_registration_plates_of_Spain", "Vehicle registration plates of Spain")),
    "pt": (["@@ ## @@", "##-@@-##", "##-##-@@", "@@-##-##"], ("Vehicle_registration_plates_of_Portugal", "Vehicle registration plates of Portugal")),
    "hu": (["@@ @@-###", "@@@-###"], EUROPE_FORMATS),
    "dk": (["@@ ## ###"], EUROPE_FORMATS),
    "se": (["@@@ ###", "@@@ ##@"], ("Vehicle_registration_plates_of_Sweden", "Vehicle registration plates of Sweden")),
    "fi": (["@{2,3}-#{1,3}"], ("Vehicle_registration_plates_of_Finland", "Vehicle registration plates of Finland")),
    "ax": (["ÅL #####"], ("Vehicle_registration_plates_of_Finland", "Vehicle registration plates of Finland, Åland")),
    "lu": (["@@ ####", "#{4,5}", "@@ ###", "@ ####"], EUROPE_FORMATS),
    "lt": (["@@@ ###"], EUROPE_FORMATS),
    "ee": (["### @@@"], EUROPE_FORMATS),
    "no": (["@@ #{4,5}"], ("Vehicle_registration_plates_of_Norway", "Vehicle registration plates of Norway")),
    "sk": (["@@ ### @@"], ("Vehicle_registration_plates_of_Slovakia", "Vehicle registration plates of Slovakia")),
    "si": (["@@ ###-@@", "@@ @@-###"], ("Vehicle_registration_plates_of_Slovenia", "Vehicle registration plates of Slovenia")),
    # cars, trucks and buses: two or three letters, then four or five digits and letters (B, D, I, O, Z are left out of the series)
    "pl": (["@@ #####", "@@ ####@", "@@ ###@@", "@@ #@###", "@@ #@@##",
            "@@@ @###", "@@@ ##@@", "@@@ #@##", "@@@ #@@#", "@@@ @@##", "@@@ #####", "@@@ ####@", "@@@ ###@@"],
           ("Vehicle_registration_plates_of_Poland", "Vehicle registration plates of Poland")),
}

# When the formats of a country were last compared with its article; change it when you do so again.
FORMATS_CHECKED = {code: "checked 2026-12-17" for code in PLATE_FORMATS if code not in ("pl", "si")}


def set_formats(pack: dict) -> None:
    """Writes the pack's plate formats and their source (see PLATE_FORMATS)."""
    entry = PLATE_FORMATS.get(pack.get("code", "").lower())
    if entry is None:
        return
    patterns, (article, title) = entry
    set_source(pack, **wiki_formats(article, title, FORMATS_CHECKED.get(pack["code"].lower(), NOT_RECORDED)))
    pack["formats"] = {"patterns": patterns, "src": ["plate-formats"]}


# Where the descriptions of plate varieties (assets/texts, "plateKinds") come from; they are texts, not regions.
PLATE_TYPE_SOURCES = {
    "cz": wiki_types("the Czech Republic", "Vehicle_registration_plates_of_the_Czech_Republic"),
    "ro": wiki_types("Romania", "Vehicle_registration_plates_of_Romania"),
    "bg": wiki_types("Bulgaria", "Vehicle_registration_plates_of_Bulgaria"),
    "ie": wiki_types("Ireland", "Vehicle_registration_plates_of_Ireland", ' (ZV and ZZ examples from the Revenue page on ZZ registrations and ZV plates)'),
    "nl": wiki_types("the Netherlands", "Vehicle_registration_plates_of_the_Netherlands"),
    "be": wiki_types("Belgium", "Vehicle_registration_plates_of_Belgium"),
    "it": wiki_types("Italy", "Vehicle_registration_plates_of_Italy"),
    "es": wiki_types("Spain", "Vehicle_registration_plates_of_Spain", ' (colours and formats checked against the DGT page "Matrículas de todos los colores", 2021)'),
    "pt": wiki_types("Portugal", "Vehicle_registration_plates_of_Portugal"),
    "hu": wiki_types("Hungary", "Vehicle_registration_plates_of_Hungary"),
    "dk": wiki_types("Denmark", "Vehicle_registration_plates_of_Denmark"),
    "se": wiki_types("Sweden", "Vehicle_registration_plates_of_Sweden"),
    "fi": wiki_types("Finland", "Vehicle_registration_plates_of_Finland", ' (diplomatic plate checked against Traficom, "Registration plates used in Finland")'),
    "lu": wiki_types("Luxembourg", "Vehicle_registration_plates_of_Luxembourg"),
    "lt": wiki_types("Lithuania", "Vehicle_registration_plates_of_Lithuania"),
    "ee": wiki_types("Estonia", "Vehicle_registration_plates_of_Estonia"),
    "no": wiki_types("Norway", "Vehicle_registration_plates_of_Norway"),
    "sk": wiki_types("Slovakia", "Vehicle_registration_plates_of_Slovakia"),
    "pl": wiki_types("Poland", "Vehicle_registration_plates_of_Poland"),
    "si": wiki_types("Slovenia", "Vehicle_registration_plates_of_Slovenia"),
}


PACK_KEYS = ("code", "language", "name", "partOf", "license", "sources", "defaultSources", "layout", "plate", "plateKinds", "formats", "states", "regions")


def normalise_sources(pack: dict) -> None:
    pack.pop("source", None)
    unknown = {i for r in pack["regions"] for i in r.get("src", [])} | set(pack.get("defaultSources", []))
    unknown -= {s["id"] for s in pack.get("sources", [])}
    assert not unknown, f"unknown sources: {sorted(unknown)}"
    defaults = pack.get("defaultSources", [])
    for r in pack["regions"]:
        if r.get("src") == defaults or not r.get("src"):
            r.pop("src", None)
    if not pack.get("sources"):
        assert not pack["regions"], "a pack with regions needs sources"
        pack.pop("sources", None)
        pack.pop("defaultSources", None)
    elif pack.get("defaultSources") in ([], [pack["sources"][0]["id"]]):
        pack.pop("defaultSources")  # the first source is the default
    for key in [k for k in PACK_KEYS if k in pack]:
        pack[key] = pack.pop(key)


def dump_pack(path: Path, pack: dict) -> None:
    if pack.get("code", "").lower() in PLATE_TYPE_SOURCES and pack["code"].lower() not in ("de", "at", "ch", "fr"):
        set_source(pack, **PLATE_TYPE_SOURCES[pack["code"].lower()])
    set_formats(pack)
    keyify_states(pack)
    normalise_sources(pack)
    path.write_text(json.dumps(pack, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")


def write_pack(out: Path, pack: dict, problems: list[str]) -> int:
    for problem in problems:
        print("PROBLEM:", problem, file=sys.stderr)
    out.parent.mkdir(parents=True, exist_ok=True)
    if out.exists():  # data that is written by hand stays when a pack is built again
        old = json.loads(out.read_text(encoding="utf-8"))
        for key in ("plate", "plateKinds"):
            if key in old and key not in pack:
                pack[key] = old[key]
    dump_pack(out, pack)
    print(f"written {out} ({len(pack['regions'])} regions)", file=sys.stderr)
    return 1 if problems else 0
