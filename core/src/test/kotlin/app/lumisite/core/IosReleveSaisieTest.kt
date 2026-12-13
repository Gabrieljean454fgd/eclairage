package app.lumisite.core

import app.lumisite.core.export.ResumableExport
import app.lumisite.core.journal.LumiJson
import app.lumisite.core.journal.SessionReader
import app.lumisite.core.model.Site
import app.lumisite.core.model.SurveyEvent
import app.lumisite.core.survey.Counts
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.zip.ZipFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Saisie complète du relevé écrite par l'iPad / l'iPhone : fiche objet (statut, sous-type, puissance...), photo rattachée,
 * commentaire et changement de famille (versions), comptage identique des deux côtés.
 * Sans la variable LUMISITE_VISITE_IOS (CI Android ordinaire), le test ne fait rien.
 */
class IosReleveSaisieTest {
    private fun details(e: SurveyEvent) = e.payload?.get("details") as? JsonObject

    @Test
    fun `la saisie complete ecrite par Swift se relit, se compte et s'exporte`() {
        val parent = System.getenv("LUMISITE_VISITE_IOS") ?: return
        val dir = File(parent).listFiles().orEmpty().single { it.isDirectory && it.name.startsWith("ses-") }
        val data = SessionReader.read(dir)
        val surveys = data.events.filterIsInstance<SurveyEvent>()
        val current = app.lumisite.core.compute.SurveyPositions.current(data.events)
        assertEquals(3, current.size)

        // Fiche objet complète du témoin : mêmes clés que la fiche Android.
        val temoin = current.single { it.note == "témoin" }
        val d = details(temoin)!!
        assertEquals("existant", d["status"]!!.jsonPrimitive.content)
        assertEquals("PAR20", d["sous_type"]!!.jsonPrimitive.content)
        assertEquals("LED", d["technologie"]!!.jsonPrimitive.content)
        assertEquals("GU10", d["culot"]!!.jsonPrimitive.content)
        assertEquals(36.0, d["puissance_W"]!!.jsonPrimitive.double, 1e-9)
        assertEquals(3000.0, d["temp_couleur_K"]!!.jsonPrimitive.double, 1e-9)
        assertEquals("ref-fictive", d["ref_etiquette"]!!.jsonPrimitive.content)

        // Objet modifié : la dernière version porte le commentaire, la famille et la quantité ; les anciennes sont remplacées.
        val modifie = current.single { it.note == "après" }
        assertTrue(modifie.kind.startsWith("LS_"), modifie.kind)
        assertTrue(modifie.kind != "LS_ECLAIRAGE_DOWNLIGHT")
        assertEquals(4, details(modifie)!!["quantite"]!!.jsonPrimitive.content.toInt())
        assertTrue(surveys.any { it.note == "avant" && it.id in surveys.mapNotNull { s -> s.supersedes } })

        // Photo rattachée : fichier présent, SHA-256 exact, rôle et cap normalisé (370 -> 10).
        val deplace = current.single { it.attachments.isNotEmpty() }
        val a = deplace.attachments.single()
        assertEquals("vue", a.role)
        assertEquals("image/jpeg", a.mediaType)
        assertEquals(10.0, a.capDeg!!, 1e-9)
        assertEquals(-12.5, a.inclinaisonDeg!!, 1e-9)
        assertEquals(8, a.precisionBoussole)
        val bytes = File(dir, a.file).readBytes()
        assertEquals(MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }, a.sha256)

        // Comptage : la règle du carnet iPad (Counting.swift) et celle d'Android (Counts.kt) donnent les mêmes totaux.
        val counts = Counts.byLevelAndRoom(data.events)
        assertEquals(listOf("N-1" to 3, "RDC" to 6), counts.map { it.niveau to it.total })
        assertEquals(listOf("Hall fictif" to 6), counts[1].rooms.map { it.piece to it.total })

        // Export : les champs de la fiche ressortent dans releves.geojson.
        val site = LumiJson.decodeFromString(Site.serializer(), File(dir, "site.json").readText())
        val out = Files.createTempDirectory("exp-ios-saisie").toFile()
        val result = ResumableExport.run(site, dir, out, "test iPad", data.header.createdUtcMs + 1000)
        val geo = ZipFile(result.zip).use { zf ->
            val e = zf.getEntry("releves.geojson") ?: error("releves.geojson absent du ZIP")
            zf.getInputStream(e).use { LumiJson.parseToJsonElement(it.readBytes().decodeToString()) }.jsonObject
        }
        val props = (geo["features"] as JsonArray).map { it.jsonObject["properties"]!!.jsonObject }
        val exportes = props.mapNotNull { it["details"] as? JsonObject }
        assertNotNull(exportes.firstOrNull { it["puissance_W"]?.jsonPrimitive?.double == 36.0 }, "fiche du témoin absente de l'export")
        assertTrue(props.any { it.toString().contains("après") }, "commentaire modifié absent de l'export")
        File(parent, "saisie.ok").writeText(props.size.toString())
    }
}
