package app.lumisite.core

import app.lumisite.core.compute.SurveyPositions
import app.lumisite.core.export.ResumableExport
import app.lumisite.core.export.SessionImporter
import app.lumisite.core.geo.Enu
import app.lumisite.core.journal.LumiJson
import app.lumisite.core.journal.SessionReader
import app.lumisite.core.model.Site
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Relit avec le code Android un dossier de visite écrit par le carnet iPad (ios/LumiSiteCore).
 * Sans la variable LUMISITE_VISITE_IOS (CI Android ordinaire), le test ne fait rien.
 */
class IosVisitFolderTest {
    @Test
    fun `une visite ecrite par l'iPad se relit et s'exporte`() {
        val parent = System.getenv("LUMISITE_VISITE_IOS") ?: return
        val dir = File(parent).listFiles().orEmpty().single { it.isDirectory && it.name.startsWith("ses-") }

        val data = SessionReader.read(dir)
        assertEquals(dir.name, data.header.id)
        val site = LumiJson.decodeFromString(Site.serializer(), File(dir, "site.json").readText())
        assertEquals(data.header.siteId, site.id)
        // Rectangle du site tracé sur la carte Apple : relu comme celui d'Android.
        assertEquals(app.lumisite.core.model.BBox(44.9995, 2.9993, 45.0005, 3.0007), site.bbox)
        assertEquals(listOf(app.lumisite.core.model.BBox(44.9995, 2.9993, 45.0005, 3.0007)), site.rects)

        // Contours OSM et bâtiments retenus (carnet Apple) : relus et exploités comme ceux d'Android.
        assertEquals(listOf("way/10", "way/11"), site.osm!!.features.map { it.ref })
        assertEquals(listOf("way/10"), site.selectedBuildingOsmRefs)
        assertEquals("way/10", site.selectedBuildingOsmRef)
        assertEquals("ODbL 1.0", site.osm!!.license)
        val prints = app.lumisite.core.osm.OsmSelection.footprints(site, app.lumisite.core.geo.LocalTangentPlane(site.origin))
        assertEquals(1, prints.size)
        assertEquals(true, prints[0].contains(Enu(0.0, 0.0)))
        assertEquals(false, prints[0].contains(Enu(500.0, 500.0)))
        assertEquals(listOf("way/10"), app.lumisite.core.osm.OsmSelection.buildingsIn(site.rects, site.osm!!.features))

        // Annoter (Apple) : formes et annotations relues comme celles d'Android, la dernière version de chacune.
        val shapes = data.events.filterIsInstance<app.lumisite.core.model.ShapeEvent>()
        assertEquals(7, shapes.size) // note, polyligne, rectangle, cercle + sa suppression, polyligne modifiée (texte, déplacement), rectangle dupliqué
        val live = shapes.filter { s -> shapes.none { it.supersedes == s.id } && s.deleted != true }
        assertEquals(listOf("point", "rectangle", "polyline", "rectangle"), live.map { it.geometryType })
        assertEquals("Câble à nu", live[0].annotationType)
        assertEquals("annotation", live[0].kind)
        assertEquals("bleu", live[2].style.stroke)
        assertEquals(3, live[2].points.size)
        assertEquals("chemin de câbles (déplacé)", live[2].label)
        assertEquals(Enu(1.0, 2.0), live[2].points[0])
        assertEquals(Enu(3.0, 0.0), live[3].points[0])

        val positions = SurveyPositions.resolveAll(data.events).map { it.site }
        assertEquals(listOf<Enu?>(Enu(1.0, 2.0), Enu(7.5, -8.25), Enu(9.0, 9.0)), positions)

        val index = LumiJson.decodeFromString(MapSerializer(String.serializer(), String.serializer()), File(dir, "copies.json").readText())
        // en-tête, site, journal, plus la photo rattachée à l'objet déplacé
        assertEquals(4, index.size)
        index.forEach { (path, sha) ->
            val actual = MessageDigest.getInstance("SHA-256").digest(File(dir, path).readBytes()).joinToString("") { "%02x".format(it) }
            assertEquals(sha, actual, path)
        }

        val out = Files.createTempDirectory("exp-ios").toFile()
        val result = ResumableExport.run(site, dir, out, "test iPad", data.header.createdUtcMs + 1000)
        assertEquals(emptyList(), SessionImporter.verify(result.zip))
        // Preuve que la relecture a bien eu lieu (la CI l'exige).
        File(parent, "relu.ok").writeText(data.header.id)
    }
}
