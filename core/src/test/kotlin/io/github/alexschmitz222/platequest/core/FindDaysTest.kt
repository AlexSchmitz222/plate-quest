// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals

class FindDaysTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()
    private fun days(vararg s: Sighting) = FindDays.of(s.toList(), zone)

    @Test fun `no finds give no days`() = assertEquals(emptyList(), days())
    @Test fun `newest day and newest find first, split at midnight of the place`() {
        val days = days(
            Sighting("DE", "M", at("2026-12-25T23:59:00")), Sighting("DE", "MB", at("2026-12-26T00:01:00")), Sighting("AT", "W", at("2026-12-26T18:00:00")),
        )
        assertEquals(listOf(LocalDate.of(2026, 12, 26), LocalDate.of(2026, 12, 25)), days.map { it.date })
        assertEquals(listOf(listOf("W", "MB"), listOf("M")), days.map { d -> d.finds.map { it.sighting.regionCode } })
    }
    @Test fun `a find seen again on a later day stands under both days`() {
        val days = days(Sighting("DE", "M", at("2026-12-20T10:00:00"), 3, at("2026-12-26T10:00:00")))
        assertEquals(listOf(true, false), days.map { it.finds.single().again })
    }
    @Test fun `seen twice on one day it stands there once`() =
        assertEquals(1, days(Sighting("DE", "M", at("2026-12-26T10:00:00"), 2, at("2026-12-26T11:00:00"))).single().finds.size)
    @Test fun `a find with an unknown first date stands under the day it was seen again`() {
        val days = days(Sighting("DE", "M", 0, 2, at("2026-12-26T10:00:00")))
        assertEquals(listOf(LocalDate.of(2026, 12, 26) to true, null to false), days.map { it.date to it.finds.single().again })
    }
    @Test fun `the finds of one day are those listed under it`() {
        val edges = listOf("2026-12-25T23:59:59", "2026-12-26T00:00:00", "2026-12-26T12:00:00", "2026-12-26T23:59:59", "2026-12-27T00:00:00").map(::at) + 0L
        val all = edges.flatMapIndexed { i, first -> edges.mapIndexed { j, last -> Sighting("DE", "$i-$j", first, 2, last) } }
        for (date in listOf(25, 26, 27, 28).map { LocalDate.of(2026, 12, it) }) assertEquals(
            FindDays.of(all, zone).firstOrNull { it.date == date }?.finds.orEmpty().map { it.sighting }.toSet(),
            FindDays.seenOn(all, date, zone).toSet(), "$date",
        )
    }
    @Test fun `finds without a date come last`() =
        assertEquals(listOf(LocalDate.of(2026, 12, 26), null), days(Sighting("DE", "M", 0), Sighting("NL", null, at("2026-12-26T10:00:00"))).map { it.date })
}
