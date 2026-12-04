package app.lumisite.core.position

import app.lumisite.core.geo.Vec2
import app.lumisite.core.journal.LumiJson
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Une cible imprimée (QR « LUMISITE-CIBLE:C07 ») à sa place sur le plan du site.
 *
 * [yawMapRad] : orientation plan de l'axe x du QR, apprise après un calage fiable ; [rmsM] : résidu du calage qui l'a donnée.
 * [locked] : position de référence (cotée, ou issue d'un réseau ajusté) — un point touché au doigt ne la remplace jamais.
 */
@Serializable
data class SiteTarget(
    val id: String,
    val e: Double,
    val n: Double,
    val yawMapRad: Double? = null,
    val rmsM: Double? = null,
    val source: String = TargetNetworks.SOURCE_TAP,
    val locked: Boolean = false,
    val updatedUtcMs: Long = 0,
    val sessionId: String? = null,
    val note: String? = null,
) {
    val plan: Vec2 get() = Vec2(e, n)
}

/**
 * Réseau de cibles d'un site (04/12/2026). Terrain du 03/12 : la position d'une cible sur le plan était redonnée au doigt à chaque
 * session et sur chaque téléphone (0,5 à 2,4 m d'écart d'une prise à l'autre) alors que l'AR mesurait la géométrie entre cibles à
 * quelques centimètres. Le réseau est enregistré avec le SITE : toute session s'y cale en voyant les cibles, sans rien toucher.
 */
@Serializable
data class TargetNetwork(
    val version: Int = 1,
    val siteId: String? = null,
    val targets: List<SiteTarget> = emptyList(),
    val updatedUtcMs: Long = 0,
    /** D'où vient le réseau : « session ses-… », « import reseau.json »… */
    val origin: String? = null,
    /**
     * Origine (WGS84) du repère plan dans lequel sont données les positions. Deux téléphones ont chacun leur identifiant de site,
     * mais les mêmes coordonnées plan dès que l'origine du site est la même : c'est elle qui est contrôlée à l'import.
     */
    val originLat: Double? = null,
    val originLon: Double? = null,
) {
    fun byId(): Map<String, SiteTarget> = targets.associateBy { it.id }
    operator fun get(id: String): SiteTarget? = targets.firstOrNull { it.id == id }
    val lockedCount: Int get() = targets.count { it.locked }
}

object TargetNetworks {
    /** Fichier du réseau dans le dossier du site (et, au format d'origine, copie dans le dossier de chaque session). */
    const val FILE = "cibles.json"

    const val SOURCE_TAP = "TAP"
    const val SOURCE_MEASURED = "MEASURED"
    const val SOURCE_ADJUSTED = "ADJUSTED"

    /** En deçà (m), un nouveau point touché désigne la même place : l'orientation apprise est gardée. */
    const val SAME_PLACE_M = 0.3
    /** Au-delà (m), la cible a changé de place (feuille réutilisée ailleurs) : l'orientation apprise ne vaut plus. */
    const val MOVED_M = 3.0
    /** Coordonnée plan maximale admise à l'import (m autour de l'origine du site). */
    const val MAX_COORD_M = 100_000.0
    /** Écart admis (m) entre l'origine d'un réseau importé et celle du site. */
    const val ORIGIN_TOLERANCE_M = 1.0

    /**
     * Distance (m) entre l'origine du réseau [n] et l'origine ([lat], [lon]) du site qui le reçoit ; null si le réseau ne dit pas
     * son origine (fichier d'origine par session, réseau écrit à la main). Au-delà de [ORIGIN_TOLERANCE_M], les positions du
     * réseau ne sont pas dans le repère du site : import à refuser.
     */
    fun originOffsetM(n: TargetNetwork, lat: Double, lon: Double): Double? {
        val la = n.originLat ?: return null
        val lo = n.originLon ?: return null
        val north = (la - lat) * 111_320.0
        val east = (lo - lon) * 111_320.0 * kotlin.math.cos(Math.toRadians(lat))
        return hypot(east, north)
    }

    private val ID = Regex("^[A-Z0-9_-]{1,16}$")
    private val pretty = Json(LumiJson) { prettyPrint = true }

    @Serializable
    private data class LegacyTarget(val e: Double, val n: Double, val yawMapRad: Double? = null, val rmsM: Double? = null)

    /**
     * Lit un réseau : format courant (`{"version":1,"targets":[…]}`) ou format d'origine par session
     * (`{"C01":{"e":…,"n":…,"yawMapRad":…,"rmsM":…}}`), dont les cibles sont des points touchés, non verrouillés.
     */
    fun decode(text: String): TargetNetwork {
        val root: JsonObject = LumiJson.parseToJsonElement(text).jsonObject
        if ("targets" in root) return LumiJson.decodeFromJsonElement<TargetNetwork>(root)
        return TargetNetwork(targets = root.entries.map { (id, v) ->
            val t = LumiJson.decodeFromJsonElement<LegacyTarget>(v)
            SiteTarget(id, t.e, t.n, t.yawMapRad, t.rmsM)
        })
    }

    fun encode(n: TargetNetwork): String = pretty.encodeToString(TargetNetwork.serializer(), n)

    /** Format d'origine (copie par session, relue par les versions antérieures et par les exports). */
    fun encodeLegacy(n: TargetNetwork): String =
        pretty.encodeToString(MapSerializer(String.serializer(), LegacyTarget.serializer()),
            n.targets.associate { it.id to LegacyTarget(it.e, it.n, it.yawMapRad, it.rmsM) })

    /** Défauts qui interdisent d'utiliser [n] (liste vide = réseau valide). */
    fun problems(n: TargetNetwork): List<String> {
        val out = ArrayList<String>()
        n.targets.groupBy { it.id }.filter { it.value.size > 1 }.keys.forEach { out += "cible $it en double" }
        for (t in n.targets) {
            if (!ID.matches(t.id)) out += "identifiant de cible invalide : « ${t.id} »"
            if (!t.e.isFinite() || !t.n.isFinite() || abs(t.e) > MAX_COORD_M || abs(t.n) > MAX_COORD_M) out += "cible ${t.id} : position hors du site"
            if (t.yawMapRad != null && !t.yawMapRad.isFinite()) out += "cible ${t.id} : orientation invalide"
        }
        return out
    }

    /**
     * Un point touché sur le plan pour la cible [id] (Session > Calibrer). Une cible verrouillée ne bouge pas ; sinon la position
     * est remplacée, et l'orientation apprise n'est gardée que si la place est la même (< [SAME_PLACE_M]).
     */
    fun withTap(n: TargetNetwork, id: String, e: Double, north: Double, nowUtcMs: Long, sessionId: String?): TargetNetwork {
        val old = n[id]
        if (old != null && old.locked) return n
        val same = old != null && hypot(old.e - e, old.n - north) < SAME_PLACE_M
        val t = SiteTarget(id, e, north, if (same) old!!.yawMapRad else null, if (same) old!!.rmsM else null, SOURCE_TAP, false, nowUtcMs, sessionId)
        return put(n, t, nowUtcMs)
    }

    /**
     * Orientation plan de l'axe x du QR, apprise après un calage de résidu [rmsM]. Gardée seulement si elle est meilleure que celle
     * déjà connue (résidu plus petit). Sans effet si la cible n'est pas dans le réseau.
     */
    fun withYaw(n: TargetNetwork, id: String, yawMapRad: Double, rmsM: Double, nowUtcMs: Long): TargetNetwork {
        val old = n[id] ?: return n
        if (old.yawMapRad != null && (old.rmsM ?: Double.MAX_VALUE) <= rmsM) return n
        return put(n, old.copy(yawMapRad = yawMapRad, rmsM = rmsM, updatedUtcMs = nowUtcMs), nowUtcMs)
    }

    data class Merge(val network: TargetNetwork, val added: List<String>, val replaced: List<String>, val kept: List<String>)

    /**
     * Import d'un réseau calculé ailleurs (cotes mesurées, ajustement en bloc) dans le réseau du site : les cibles importées
     * remplacent celles de même numéro, les autres sont gardées. L'orientation déjà apprise est conservée quand l'import n'en donne
     * pas et que la cible n'a pas changé de place (< [MOVED_M]).
     */
    fun merge(base: TargetNetwork, imported: TargetNetwork, nowUtcMs: Long, origin: String?): Merge {
        val old = base.byId()
        val added = ArrayList<String>(); val replaced = ArrayList<String>()
        val incoming = imported.targets.map { t ->
            val o = old[t.id]
            if (o == null) added += t.id else replaced += t.id
            val keepYaw = t.yawMapRad == null && o?.yawMapRad != null && hypot(o.e - t.e, o.n - t.n) < MOVED_M
            t.copy(yawMapRad = if (keepYaw) o!!.yawMapRad else t.yawMapRad, rmsM = if (keepYaw) o!!.rmsM else t.rmsM,
                updatedUtcMs = if (t.updatedUtcMs > 0) t.updatedUtcMs else nowUtcMs)
        }
        val ids = incoming.mapTo(HashSet()) { it.id }
        val kept = base.targets.filter { it.id !in ids }
        return Merge(base.copy(targets = (incoming + kept).sortedBy { it.id }, updatedUtcMs = nowUtcMs, origin = origin ?: base.origin),
            added, replaced, kept.map { it.id })
    }

    private fun put(n: TargetNetwork, t: SiteTarget, nowUtcMs: Long): TargetNetwork =
        n.copy(targets = (n.targets.filter { it.id != t.id } + t).sortedBy { it.id }, updatedUtcMs = nowUtcMs)

    // ---- Calage automatique en début de session, sur les cibles du réseau ----

    /** Écart admis (m) entre la distance AR et la distance réseau de deux cibles verrouillées. */
    const val PAIR_TOLERANCE_LOCKED_M = 0.25
    /** Même écart quand une des deux cibles n'est qu'un point touché (imprécis par nature). */
    const val PAIR_TOLERANCE_TAP_M = 1.0

    /**
     * Deux cibles vues dans le même repère AR ([localA], [localB] : plan AR x, −z) : écart (m) entre leur distance mesurée et leur
     * distance dans le réseau. Grand écart = une cible a été déplacée, ou le réseau est faux : ne pas se caler dessus.
     */
    fun pairMismatchM(a: SiteTarget, localA: Vec2, b: SiteTarget, localB: Vec2): Double =
        abs((localA - localB).norm() - (a.plan - b.plan).norm())

    fun pairToleranceM(a: SiteTarget, b: SiteTarget): Double = if (a.locked && b.locked) PAIR_TOLERANCE_LOCKED_M else PAIR_TOLERANCE_TAP_M

    /** Écart (m) à partir duquel une cible verrouillée revue recale la position : sa place est sûre, on vise les 10 cm. */
    const val RECAL_LOCKED_M = 0.10

    /**
     * Écart (m) entre la place connue d'une cible et l'endroit où le calage courant la voit, au-delà duquel on recale sur elle :
     * [RECAL_LOCKED_M] pour une cible verrouillée, [tapThresholdM] (25 cm) pour un point touché, imprécis par nature.
     */
    fun recalThresholdM(t: SiteTarget?, tapThresholdM: Double): Double = if (t != null && t.locked) RECAL_LOCKED_M else tapThresholdM
}
