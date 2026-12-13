package app.lumisite.core

import app.lumisite.core.export.ResumableExport
import app.lumisite.core.journal.LumiJson
import app.lumisite.core.journal.SessionReader
import app.lumisite.core.model.Site
import app.lumisite.core.model.SurveyEvent
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Contrat de champs communs (niveau, pièce, quantité, état dans payload.details) : la visite fictive écrite par
 * Swift les porte, Kotlin les relit dans l'événement, et ils ressortent dans releves.geojson (properties.details).
 * Sans la variable LUMISITE_VISITE_IOS (CI Android ordinaire), le test ne fait rien.
 */
class IosContractFieldsTest {
    private fun details(o: JsonObject?) = o?.get("details") as? JsonObject
    private fun fields(d: JsonObject?) = d?.let {
        listOf("niveau", "piece", "etat").map { k -> it[k]?.jsonPrimitive?.content } + it["quantite"]?.jsonPrimitive?.int
    }

    @Test
    fun `les champs communs ecrits par l'iPad sont relus et exportes`() {
        val parent = System.getenv("LUMISITE_VISITE_IOS") ?: return
        val dir = File(parent).listFiles().orEmpty().single { it.isDirectory && it.name.startsWith("ses-") }
        val data = SessionReader.read(dir)

        // 1. Événement relu : le payload conserve details tel qu'écrit (niveau, piece, etat, quantite).
        val surveys = data.events.filterIsInstance<SurveyEvent>()
        val relus = surveys.mapNotNull { fields(details(it.payload)) }
        val attendusPoseur = listOf("N-1", "Local fictif", "en service", 3)
        val attendusDeplace = listOf("RDC", "Hall fictif", "état libre", 2)
        assertTrue(attendusPoseur in relus, "details du témoin absents des événements relus : $relus")
        // Le déplacement (événement qui remplace) garde les détails.
        assertEquals(3, relus.count { it == attendusDeplace }, "pose + photo + déplacement : $relus")

        // 2. Export : releves.geojson reprend payload.details dans properties.details.
        val site = LumiJson.decodeFromString(Site.serializer(), File(dir, "site.json").readText())
        val out = Files.createTempDirectory("exp-ios-champs").toFile()
        val result = ResumableExport.run(site, dir, out, "test iPad", data.header.createdUtcMs + 1000)
        val geo = ZipFile(result.zip).use { zf ->
            val e = zf.getEntry("releves.geojson") ?: error("releves.geojson absent du ZIP")
            zf.getInputStream(e).use { LumiJson.parseToJsonElement(it.readBytes().decodeToString()) }.jsonObject
        }
        val exportes = (geo["features"] as JsonArray).mapNotNull { fields(details(it.jsonObject["properties"]?.jsonObject)) }
        assertTrue(attendusPoseur in exportes, "details du témoin absents de l'export : $exportes")
        assertTrue(attendusDeplace in exportes, "details du objet déplacé absents de l'export : $exportes")
        File(parent, "champs.ok").writeText(exportes.size.toString())
    }
}
