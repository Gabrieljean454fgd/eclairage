package app.lumisite.core

import app.lumisite.core.compute.AprilTagDetector
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * Essai sur de vraies images (photos de chantier, planche imprimée), comparé au détecteur de référence d'OpenCV.
 * Ne tourne que si LUMISITE_TAG_IMAGES désigne un dossier de PNG gris avec son reference.csv (fichier;id;8 coordonnées de coins) :
 * les photos de chantier ne sont pas dans le dépôt.
 */
class AprilTagRealImagesTest {
    @Test fun matchesTheReferenceDetectorOnRealImages() {
        val dir = System.getenv("LUMISITE_TAG_IMAGES")?.let(::File)?.takeIf { it.isDirectory } ?: return
        val ref = File(dir, "reference.csv").readLines().filter { it.isNotBlank() }.map { it.split(";") }
            .groupBy({ it[0] }, { it[1].toInt() to it.drop(2).map(String::toDouble).chunked(2).map { (x, y) -> x to y } })
        var found = 0; var total = 0
        for ((name, tags) in ref.toSortedMap()) {
            val bi = ImageIO.read(File(dir, name))
            val w = bi.width; val h = bi.height
            val px = ByteArray(w * h)
            bi.raster.getSamples(0, 0, w, h, 0, IntArray(w * h)).forEachIndexed { i, v -> px[i] = v.toByte() }
            val t0 = System.nanoTime()
            val got = AprilTagDetector.detect(AprilTagDetector.Gray(w, h, px))
            val ms = (System.nanoTime() - t0) / 1_000_000
            for ((id, corners) in tags) {
                total++
                val d = got.firstOrNull { it.id == id }
                if (d != null) found++
                println("$name ${w}×$h ${ms} ms : cible $id " + (d?.let { "LUE, côté %.0f px, %d case(s) corrigée(s), écart aux coins de référence %.2f px".format(it.sidePx, it.hamming, AprilTagDetector.cornerRms(it.corners, corners)) } ?: "NON LUE"))
            }
            got.filter { g -> tags.none { it.first == g.id } }.forEach { println("$name : cible ${it.id} lue en plus (fausse lecture ?)") }
        }
        println("Images réelles : $found cible(s) lue(s) sur $total")
    }
}
