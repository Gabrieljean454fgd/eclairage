package app.lumisite.core

import app.lumisite.core.journal.LumiJson
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Trame D9 `image` écrite par l'iPhone (Swift) : cap_deg, inclinaison_deg, precision_boussole, objet_lie sont facultatifs,
 * typés comme dans le contrat, et une trame sans ces clés reste lisible. Sans LUMISITE_VISITE_IOS, le test ne fait rien.
 */
class IosImageFrameFieldsTest {
    private fun v(line: String): JsonObject {
        val frame = LumiJson.parseToJsonElement(line).jsonObject
        assertEquals("image", frame["type"]?.jsonPrimitive?.content)
        return frame["v"]!!.jsonObject
    }

    @Test
    fun `les trames image portent les cles facultatives du contrat`() {
        val parent = System.getenv("LUMISITE_VISITE_IOS") ?: return
        val lines = File(parent, "images.jsonl").readLines().filter { it.isNotBlank() }
        assertEquals(2, lines.size)

        val full = v(lines[0])
        val cap = full["cap_deg"]!!.jsonPrimitive
        assertFalse(cap.isString)
        assertEquals(10.5, cap.double, 1e-9)
        assertEquals(-12.0, full["inclinaison_deg"]!!.jsonPrimitive.double, 1e-9)
        val prec = full["precision_boussole"]!!.jsonPrimitive
        assertFalse(prec.isString)
        assertEquals(15, prec.int)
        val objet = full["objet_lie"] as JsonPrimitive
        assertTrue(objet.isString)
        assertEquals("obj-fictif-2", objet.content)

        // Trame sans ces clés : les champs historiques restent là, les nouveaux sont absents.
        val old = v(lines[1])
        for (k in listOf("cap_deg", "inclinaison_deg", "precision_boussole", "objet_lie")) assertFalse(k in old, k)
        for (k in listOf("path", "width", "height", "intrinsics", "p", "q", "tracking", "source")) assertTrue(k in old, k)

        File(parent, "images.ok").writeText(lines.size.toString())
    }
}
