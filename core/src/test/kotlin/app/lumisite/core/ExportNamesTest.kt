package app.lumisite.core

import app.lumisite.core.export.ExportNames
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExportNamesTest {
    private val paris = ZoneId.of("Europe/Paris")
    @Test fun stampIsMonthDayThenHourMinuteSecond() {
        // 2026-12-02 16:11:04 à Paris (UTC+1) = 15:11:04 UTC
        val ms = java.time.ZonedDateTime.of(2026, 12, 2, 16, 11, 4, 0, paris).toInstant().toEpochMilli()
        assertEquals("12-02_16h11m04s", ExportNames.stamp(ms, paris))
        assertEquals("LumiSite_Serrabone-prieure_12-02_16h11m04s_visite-3751.zip", ExportNames.zip("Serrabone prieure", ms, "visite 3751", paris))
    }
    /** 04/12 : seuls les ZIP de projet / de captation sont nettoyés du dossier privé ; jamais un export de visite ni autre chose. */
    @Test fun onlyProjectAndCaptureZipsArePrunable() {
        listOf(
            "LumiSite_Captation-synchro_12-03_15h30m56s_captation.zip",
            "LumiSite_sans-site_synchro_20261130-205456.zip",
            "LumiSite_39-Rue-des-Saules-31400-Toulouse_12-03_17h24m05s_projet.zip",
        ).forEach { assertTrue(ExportNames.isPackageZip(it), it) }
        listOf(
            "LumiSite_39-Rue-des-Saules-31400-Toulouse_12-03_15h09m42s_visite-6d5f.zip",
            "LumiSite_site_01-05_00h00m00s.zip",
            "ses-0d73389c-b564-11f072839e",
            "lumisite-journal-20261203-171500.txt",
            "LumiSite_x_projet.zip.tmp",
            "autre_projet.zip",
        ).forEach { assertFalse(ExportNames.isPackageZip(it), it) }
        val ms = java.time.ZonedDateTime.of(2026, 12, 4, 9, 0, 0, 0, paris).toInstant().toEpochMilli()
        assertTrue(ExportNames.isPackageZip(ExportNames.zip("Serrabone Mas", ms, "projet", paris)))
        assertTrue(ExportNames.isPackageZip(ExportNames.zip("Captation synchro", ms, "captation", paris)))
        assertFalse(ExportNames.isPackageZip(ExportNames.zip("Serrabone Mas", ms, "visite 3751", paris)))
    }

    @Test fun emptyNamesStayReadable() {
        assertEquals("LumiSite_site_01-05_00h00m00s.zip", ExportNames.zip("???", java.time.ZonedDateTime.of(2027, 1, 5, 0, 0, 0, 0, paris).toInstant().toEpochMilli(), "", paris))
    }
}
