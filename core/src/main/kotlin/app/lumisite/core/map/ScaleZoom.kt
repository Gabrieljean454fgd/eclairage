package app.lumisite.core.map

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln

/**
 * Niveau de zoom osmdroid (tuiles de 256 px non remises à l'échelle de la densité) pour qu'un pouce d'écran (xdpi pixels,
 * c'est la longueur maximale de la barre d'échelle d'osmdroid) représente [inchM] mètres au sol, à la latitude [lat].
 * Avec 22 m au pouce, la barre d'échelle affiche « 20 m » (la suivante, 50 m, ne tient pas).
 */
object ScaleZoom {
    const val SITE_INCH_M = 22.0
    private const val EQUATOR_M_PER_PX_Z0 = 156_543.03392804097

    fun zoomForInch(lat: Double, xdpi: Float, inchM: Double = SITE_INCH_M): Double {
        val x = if (xdpi in 80f..800f) xdpi.toDouble() else 320.0
        val z = ln(EQUATOR_M_PER_PX_Z0 * cos(Math.toRadians(lat.coerceIn(-85.0, 85.0))) * x / inchM) / ln(2.0)
        return z.coerceIn(3.0, Basemap.MAX_ZOOM)
    }

    /** Mètres représentés par un pouce d'écran au zoom [z] (réciproque de [zoomForInch]). */
    fun inchMetres(lat: Double, xdpi: Float, z: Double): Double =
        EQUATOR_M_PER_PX_Z0 * cos(Math.toRadians(lat)) * xdpi / Math.pow(2.0, z)
}
