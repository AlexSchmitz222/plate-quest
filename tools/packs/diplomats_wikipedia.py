# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Diplomatic codes the Berlin open data list lacks, from German Wikipedia (CC BY-SA 4.0).

The article "Diplomatenkennzeichen (Deutschland)" lists the country codes 10 to 299 and the codes of
international organisations (170 to 199, 300 to 399), citing the Federal Ministry of Transport.
The Berlin list (status 2012) stops at the old numbers, so this adds only codes it does not have.
Names are cleaned of footnotes and notes about closed embassies; "frei" rows are dropped.
"""
import html
import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import common  # noqa: E402

PAGE = "Diplomatenkennzeichen_(Deutschland)"
API = ("https://de.wikipedia.org/w/api.php?action=parse&page=" + PAGE + "&prop=text%7Crevid&format=json&formatversion=2")
ARTICLE_URL = "https://de.wikipedia.org/wiki/" + PAGE
ORGANISATIONS = 'id="Liste_der_Codes_der_Internationalen'


def _text(cell: str) -> str:
    cell = re.sub(r"<sup.*?</sup>", "", cell, flags=re.S)
    return re.sub(r"[ \t\r\n]+", " ", html.unescape(re.sub(r"<[^>]+>", "", cell))).strip()


def _clean(name: str) -> str:
    name = re.sub(r"\[[^\]]*\]", "", name)                              # "[bislang: ...]"
    name = re.sub(r"\((?:derzeit keine Botschaft|Botschaft geschlossen)\)", "", name)
    return re.sub(r"[ \t\r\n]+", " ", name).strip(" −–-\xa0")


def parse(page_html: str) -> dict[str, str]:
    """Code number (as text) to cleaned German name, countries and organisations."""
    split = page_html.find(ORGANISATIONS)
    assert split > 0, "organisation list not found: the article changed"
    found: dict[str, str] = {}
    for part, orgs in ((page_html[:split], False), (page_html[split:], True)):
        for row in re.findall(r"<tr>(.*?)</tr>", part, re.S):
            cells = [_text(c) for c in re.findall(r"<t[dh][^>]*>(.*?)</t[dh]>", row, re.S)]
            if not cells:
                continue
            if orgs:
                codes = re.findall(r"(?:0|BN|B)-(\d{3})-", " ".join(cells))
                if codes and len(cells) >= 3:
                    found[codes[0]] = _clean(cells[0])
            elif re.fullmatch(r"\d{1,3}", cells[0]) and len(cells) >= 2:
                name = _clean(cells[1].rsplit("\xa0", 1)[-1])  # the flag's alt text comes first
                if name and name != "frei":
                    found[cells[0]] = name
    return found


def fetch() -> tuple[dict[str, str], str]:
    """The codes of the article and its revision id."""
    data = json.loads(common.fetch(API))["parse"]
    return parse(data["text"]), str(data["revid"])
