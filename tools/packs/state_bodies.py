# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""The digit after a state code (NRW 5, BWL 4, ...) and the body it stands for, from German Wikipedia (CC BY-SA 4.0).

The article "Kfz-Kennzeichen (Deutschland)" says that a state vehicle (NRW, BYL, THL, ...) carries a digit before
the hyphen: a recommended assignment for all states (1 state parliament, 3 minister-president and state
chancellery, 4 interior, 5 justice, 6 finance, 7 transport), a rule of its own for North Rhine-Westphalia (4 to 6
interior with police, 7 and 8 interior with civil protection) and the police patterns of some states (BBL 4,
BWL 4, RPL 4, SAL 4, LSA 4, SH 3, MVL 3). The assignment of the other states is a recommendation, not a binding rule:
the source entry says so. Berlin, Bremen and Hamburg have no such codes. Nothing here is guessed; if the article changes
shape the parse stops with an assertion.
"""
import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import bd_wikipedia  # noqa: E402
import common  # noqa: E402

# state code -> (German state name, English state name). The names come from the pack, see entries().
STATE_CODES = {
    "BBL": "brandenburg", "BWL": "baden-wuerttemberg", "BYL": "bayern", "HEL": "hessen", "LSA": "sachsen-anhalt",
    "LSN": "sachsen", "MVL": "mecklenburg-vorpommern", "NL": "niedersachsen", "NRW": "nordrhein-westfalen",
    "RPL": "rheinland-pfalz", "SAL": "saarland", "SH": "schleswig-holstein", "THL": "thueringen",
}
ENGLISH = {
    "Landtag": "state parliament",
    "Landesregierung": "state government",
    "Staatskanzlei": "state chancellery",
    "Ministerpräsident, Staatskanzlei": "minister-president and state chancellery",
    "Innenministerium": "Ministry of the Interior",
    "Justizministerium": "Ministry of Justice",
    "Finanzministerium": "Ministry of Finance",
    "Verkehrsministerium": "Ministry of Transport",
    "Innenministerium (mit Polizei)": "Ministry of the Interior (with police)",
    "Innenministerium (mit Katastrophenschutz)": "Ministry of the Interior (with civil protection)",
    "Ministerpräsident, Staatskanzlei (auch Polizei)": "minister-president and state chancellery (also police)",
}


def parse(page_html: str) -> dict[str, dict[str, str]]:
    """State code to {digit: German body}."""
    text = bd_wikipedia.plain(page_html)
    start = text.find("Empfehlung für die Benutzung der Ziffer vor dem Trennstrich:")
    end = text.find("Die Ziffern 2, 8 und 9 sind nicht belegt.", start)
    assert 0 < start < end, "recommended digits not found: the article changed"
    recommended = {d: name.strip() for d, name in re.findall(r"(\d) 00 (.+?)(?= \d 00 |$)", text[start:end])}
    assert set(recommended) == {"1", "3", "4", "5", "6", "7"}, recommended

    start = text.find("Die dem Unterscheidungszeichen nachfolgende Ziffer ist wie folgt zugeordnet:")
    end = text.find("Der Mobilitätsbedarf", start)
    assert 0 < start < end, "NRW rule not found: the article changed"
    nrw: dict[str, str] = {}
    for digits, name in re.findall(r"(\d(?:, \d)*) 0+,? (.+?)(?= \d(?:, \d)* 0+,? |$)", text[start:end]):
        for d in digits.split(", "):
            nrw[d] = name.strip()
    assert set(nrw) == {"1", "3", "4", "5", "6", "7", "8"}, nrw

    police = text.find("werden für Polizeifahrzeuge derzeit die Unterscheidungszeichen")
    end = text.find("In Baden-Württemberg war ursprünglich", police)
    assert 0 < police < end, "police patterns not found: the article changed"
    block = text[police:end]
    police4 = set(re.findall(r"\b([A-Z]{2,3}) 4–XXXX", block)) - {"NRW"}
    assert police4 == {"BBL", "RPL", "SAL", "BWL"}, police4
    other = set(re.findall(r"\b(SH|MVL) 3XXXX", block)), set(re.findall(r"\b(LSA) 4XXXX", block))
    assert other == ({"SH", "MVL"}, {"LSA"}), other

    result: dict[str, dict[str, str]] = {}
    for code in STATE_CODES:
        if code == "NRW":
            result[code] = dict(nrw)
            continue
        bodies = dict(recommended)
        if code in police4 | other[1]:
            bodies["4"] = "Innenministerium (mit Polizei)"
        if code in other[0]:
            bodies["3"] += " (auch Polizei)"
        result[code] = bodies
    return result


def entries(german_states: dict[str, str], english_states: dict[str, str]) -> tuple[list[tuple[str, str]], dict[str, str], str]:
    """[(code, German name)], {code: English name} and the article revision."""
    import json as _json
    data = _json.loads(common.fetch(bd_wikipedia.API))["parse"]
    parsed = parse(data["text"])
    german, english = [], {}
    for code, key in STATE_CODES.items():
        for digit, body in sorted(parsed[code].items()):
            plate = f"{code} {digit}"
            german.append((plate, f"{german_states[key]}: {body}"))
            assert body in ENGLISH, f"no English text for {body!r}"
            english[plate] = f"{english_states[key]}: {ENGLISH[body]}"
    return german, english, str(data["revid"])


if __name__ == "__main__":
    pack = json.loads(common.pack_path("de").read_text(encoding="utf-8"))
    en = json.loads((common.TEXTS / "en.json").read_text(encoding="utf-8"))["countries"]["DE"]["states"]
    de, eng, revision = entries(pack["states"], en)
    for (code, name) in de:
        print(code, "|", name, "|", eng[code])
    print("revision", revision)
