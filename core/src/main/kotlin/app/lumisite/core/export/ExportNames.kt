package app.lumisite.core.export

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Noms de fichiers d'export lisibles (demande du 02/12 : « une date mois-jour, puis l'heure, M pour minute, S pour seconde »).
 * Exemple : `LumiSite_Serrabone_12-02_16h11m04s_visite-3751.zip` = visite du 2 décembre à 16 h 11 min 04 s (heure locale).
 */
object ExportNames {
    private val FMT = DateTimeFormatter.ofPattern("MM-dd_HH'h'mm'm'ss's'")
    private val PACKAGE = Regex("""^LumiSite_.*(_projet|_captation|_synchro_\d{8}-\d{6})\.zip$""")

    /**
     * ZIP de projet ou de captation (« Exporter », « Tout exporter »), y compris l'ancien nom « …_synchro_AAAAMMJJ-HHMMSS.zip ».
     * Leur copie privée ne sert qu'au partage qui suit l'export et peut être supprimée ensuite (04/12 : 22 Go de ces copies
     * avaient rempli le Pixel 7). Les exports de visite (« …_visite-3751.zip »), gérés à part, ne sont pas concernés.
     */
    fun isPackageZip(name: String): Boolean = PACKAGE.matches(name)

    /** « 12-02_16h11m04s » (mois-jour_heure h minute m seconde s). */
    fun stamp(utcMs: Long, zone: ZoneId = ZoneId.systemDefault()): String = FMT.format(Instant.ofEpochMilli(utcMs).atZone(zone))

    fun slug(s: String): String = s.trim().replace(Regex("[^A-Za-z0-9À-ÿ]+"), "-").trim('-').take(32).ifEmpty { "site" }

    /** `LumiSite_<site>_<MM-jj_HHhmmmsss>_<étiquette>.zip` ; l'étiquette est vide ou courte (« visite-3751 », « synchro »). */
    fun zip(siteName: String, utcMs: Long, label: String = "", zone: ZoneId = ZoneId.systemDefault()): String =
        "LumiSite_${slug(siteName)}_${stamp(utcMs, zone)}" + (if (label.isNotBlank()) "_${slug(label)}" else "") + ".zip"
}
