package app.lumisite.core.position

/** Textes visibles du recalage à un point (v324), regroupés pour être testés et changés en un seul endroit. */
object CalibrationTexts {
    /** Message après un recalage à un seul point, orientation encore inconnue. */
    const val ORIENTATION_UNKNOWN_MESSAGE = "Position recalée, orientation inconnue : montrez ou touchez un 2e point à plus de 2 m."
    /** Bandeau court (réticule AR, guidage) dans le même cas. */
    const val ORIENTATION_UNKNOWN_CUE = "Orientation inconnue · 2e point"
}
