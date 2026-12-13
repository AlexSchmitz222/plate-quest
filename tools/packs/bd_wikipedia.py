# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""The numbered BD plates of the federal bodies and the codes 0-1 to 0-4, from German Wikipedia (CC BY-SA 4.0).

The article "Kfz-Kennzeichen (Deutschland)" lists which federal body drives with which BD number
("BD 7 ... Auswärtiges Amt") and names the plates of the state leadership (0-1 federal president,
0-2 chancellor, 0-3 foreign minister, 0-4 first state secretary at the Foreign Office). Entries that
give a number twice are dropped as unclear, sub numbers (BD 5-1) are not taken.
"""
import html
import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import common  # noqa: E402

PAGE = "Kfz-Kennzeichen_(Deutschland)"
API = ("https://de.wikipedia.org/w/api.php?action=parse&page=" + PAGE + "&prop=text%7Crevid&format=json&formatversion=2")
ARTICLE_URL = "https://de.wikipedia.org/wiki/" + PAGE


def plain(page_html: str) -> str:
    page_html = re.sub(r"<sup.*?</sup>", "", page_html, flags=re.S)
    return re.sub(r"\s+", " ", html.unescape(re.sub(r"<[^>]+>", " ", page_html))).strip()


def parse(page_html: str) -> tuple[dict[str, str], dict[str, str]]:
    """(BD numbers to body, leader codes "0-1" to office)."""
    text = plain(page_html)
    start = text.find("beginnen mit BD")
    end = text.find("Die nicht vergebenen", start)
    assert 0 < start < end, "BD list not found: the article changed"
    block = text[start:end]
    seen: dict[str, list[str]] = {}
    for number, name in re.findall(r"BD (\d+) … (?:0 )?(.+?)(?= BD \d+[ –]|$)", block):
        seen.setdefault(number, []).append(name.split(", speziell:")[0].strip())
    bodies = {n: names[0] for n, names in seen.items() if len(names) == 1}
    leaders = {}
    for first, second, office in re.findall(r"\b([01]) – (\d) 0 (.+?)(?= [01] – \d 0 | Die Kennzeichen)", text[:end]):
        leaders[f"{first}-{second}"] = office.strip()
    return bodies, leaders


def fetch() -> tuple[dict[str, str], dict[str, str], str]:
    data = json.loads(common.fetch(API))["parse"]
    bodies, leaders = parse(data["text"])
    return bodies, leaders, str(data["revid"])
