package app.lumisite.core.compute

/**
 * Cibles imprimées (QR codes `LUMISITE-CIBLE:C07`), demande terrain du 30/11 : une cible posée à un point connu du plan
 * donne un repère exact (centre du QR projeté sur le sol / mur ARCore), et recale tout automatiquement quand elle est revue,
 * y compris après une perte de suivi.
 */
object Targets {
    const val PREFIX = "LUMISITE-CIBLE:"
    /** Préfixe de `ControlPointEvent.aimSource` pour un point pris sur une cible : « TARGET:C07 ». */
    const val AIM_SOURCE_PREFIX = "TARGET:"
    /** Écart (m) entre la position prédite d'une cible enregistrée et sa position plan au-delà duquel on recale. */
    const val RECAL_THRESHOLD_M = 0.25
    /** Au-delà (m), la cible a été déplacée (réutilisée dans un autre espace) : pas de recalage automatique, à recalibrer. */
    const val MOVED_THRESHOLD_M = 3.0
    /** Dispersion (m) maximale des dernières détections pour qu'une cible soit « stable ». */
    const val STABLE_SPREAD_M = 0.05
    const val STABLE_MIN_SIGHTINGS = 3

    private val ID = Regex("^[A-Z0-9_-]{1,16}$")

    /** Identifiant de cible à partir du texte du QR, ou null si ce n'est pas une cible LumiSite. */
    fun parse(text: String?): String? {
        val t = text?.trim() ?: return null
        if (!t.startsWith(PREFIX, ignoreCase = true)) return null
        val id = t.substring(PREFIX.length).trim().uppercase()
        return id.takeIf { ID.matches(it) }
    }

    fun aimSource(id: String) = AIM_SOURCE_PREFIX + id
    fun idOfAimSource(src: String?): String? = src?.takeIf { it.startsWith(AIM_SOURCE_PREFIX) }?.removePrefix(AIM_SOURCE_PREFIX)

    /**
     * Centre et axe x d'un QR à partir des centres 3D de ses 3 motifs de repérage (ordre ZXing : bas-gauche, haut-gauche,
     * haut-droite). Le centre du QR est le milieu de la diagonale bas-gauche / haut-droite.
     */
    data class Pose(val center: V3, val xAxis: V3, val sizeM: Double)

    fun pose(bottomLeft: V3, topLeft: V3, topRight: V3): Pose? {
        val x = topRight - topLeft
        val y = bottomLeft - topLeft
        val sx = x.norm(); val sy = y.norm()
        if (sx < 0.02 || sy < 0.02) return null
        // Un QR est carré : des côtés trop différents = projection ratée (un coin hors du plan détecté).
        if (kotlin.math.abs(sx - sy) > 0.25 * maxOf(sx, sy)) return null
        return Pose((bottomLeft + topRight) * 0.5, x.unit(), (sx + sy) / 2)
    }

    /** Position stable (moyenne) si au moins [STABLE_MIN_SIGHTINGS] détections récentes tiennent dans [STABLE_SPREAD_M]. */
    fun stable(samples: List<V3>): V3? {
        val recent = samples.takeLast(6)
        if (recent.size < STABLE_MIN_SIGHTINGS) return null
        val mean = recent.reduce { a, b -> a + b } * (1.0 / recent.size)
        return mean.takeIf { recent.all { it.distanceTo(mean) <= STABLE_SPREAD_M } }
    }

    /** Observations consécutives du même QR dans le même repère AR. */
    class Sightings {
        private val centers = ArrayDeque<Pair<Long, V3>>()
        private var id: String? = null

        fun clear() {
            centers.clear()
            id = null
        }

        fun add(id: String, center: V3, nowMs: Long): V3? {
            if (id != this.id) clear()
            this.id = id
            while (centers.firstOrNull()?.let { nowMs - it.first > 1_500 } == true) centers.removeFirst()
            if (centers.size == 6) centers.removeFirst()
            centers.addLast(nowMs to center)
            return stable(centers.map { it.second })
        }
    }
}
