// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

data class ChangelogSection(val title: String, val items: List<String>)

data class ChangelogRelease(val version: String, val date: String?, val sections: List<ChangelogSection>)

/** Reads `CHANGELOG.md` (Keep a Changelog) into releases, newest first as written; releases without entries are left out. */
object Changelog {
    private val release = Regex("""^## \[([^\]]+)](?: - (.+))?$""")
    private val link = Regex("""\[([^\]]+)]\([^)]*\)""")

    fun parse(text: String): List<ChangelogRelease> {
        val releases = mutableListOf<ChangelogRelease>()
        var version: String? = null
        var date: String? = null
        var sections = mutableListOf<ChangelogSection>()
        var title: String? = null
        var items = mutableListOf<String>()

        fun closeSection() {
            val t = title
            if (t != null && items.isNotEmpty()) sections += ChangelogSection(t, items.toList())
            title = null; items = mutableListOf()
        }
        fun closeRelease() {
            closeSection()
            val v = version
            if (v != null && sections.isNotEmpty()) releases += ChangelogRelease(v, date, sections.toList())
            version = null; date = null; sections = mutableListOf()
        }

        for (raw in text.lines()) {
            val line = raw.trimEnd()
            val r = release.matchEntire(line)
            when {
                r != null -> { closeRelease(); version = r.groupValues[1]; date = r.groupValues[2].ifEmpty { null } }
                line.startsWith("### ") -> { closeSection(); title = line.removePrefix("### ").trim() }
                line.startsWith("- ") && title != null -> items += plain(line.removePrefix("- "))
                line.startsWith("  ") && line.isNotBlank() && items.isNotEmpty() -> items[items.lastIndex] = items.last() + " " + plain(line.trim())
            }
        }
        closeRelease()
        return releases
    }

    /** Drops the Markdown marks that would show up as noise in plain text. */
    private fun plain(s: String) = link.replace(s, "$1").replace("`", "").replace("**", "")
}
