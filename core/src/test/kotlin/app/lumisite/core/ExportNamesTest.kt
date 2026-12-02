package app.lumisite.core

import app.lumisite.core.export.ExportNames
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals

class ExportNamesTest {
    private val paris = ZoneId.of("Europe/Paris")
    @Test fun stampIsMonthDayThenHourMinuteSecond() {
        // 2026-12-02 16:11:04 à Paris (UTC+1) = 15:11:04 UTC
        val ms = java.time.ZonedDateTime.of(2026, 12, 2, 16, 11, 4, 0, paris).toInstant().toEpochMilli()
        assertEquals("12-02_16h11m04s", ExportNames.stamp(ms, paris))
        assertEquals("LumiSite_Serrabone-prieure_12-02_16h11m04s_visite-3751.zip", ExportNames.zip("Serrabone prieure", ms, "visite 3751", paris))
    }
    @Test fun emptyNamesStayReadable() {
        assertEquals("LumiSite_site_01-05_00h00m00s.zip", ExportNames.zip("???", java.time.ZonedDateTime.of(2027, 1, 5, 0, 0, 0, 0, paris).toInstant().toEpochMilli(), "", paris))
    }
}
