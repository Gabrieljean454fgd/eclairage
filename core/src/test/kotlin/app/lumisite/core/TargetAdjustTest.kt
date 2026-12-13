package app.lumisite.core

import app.lumisite.core.geo.Enu
import app.lumisite.core.geo.Vec2
import app.lumisite.core.model.ControlPointEvent
import app.lumisite.core.model.LocalObservation
import app.lumisite.core.model.ReferencePoint
import app.lumisite.core.model.SessionEvent
import app.lumisite.core.position.TargetAdjust
import app.lumisite.core.position.TargetNetwork
import app.lumisite.core.time.Stamp
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Géométrie fictive : trois cibles, un repère AR tourné de 40°, des points touchés faux d'environ un mètre. */
class TargetAdjustTest {
    private val truth = mapOf("C01" to Vec2(0.0, 0.0), "C02" to Vec2(6.0, 0.0), "C03" to Vec2(6.0, 4.0))
    private val tapError = mapOf("C01" to Vec2(0.9, 0.4), "C02" to Vec2(-0.7, -0.8), "C03" to Vec2(0.2, 1.0))

    private fun point(id: String, local: Vec2, i: Int): SessionEvent {
        val tap = truth.getValue(id) + tapError.getValue(id)
        return ControlPointEvent(
            "cp$i", Stamp(i.toLong(), i.toLong(), "tb"), "CALIBRATION",
            LocalObservation(null, ReferencePoint("Cible $id", Enu(tap.x, tap.y), source = "MAP_TAP")),
            null, null, aimSession = listOf(local.x, 0.0, -local.y), aimSource = "TARGET:$id",
        )
    }

    private fun inFrame(p: Vec2): Vec2 {
        val a = Math.toRadians(40.0)
        return Vec2(cos(a) * p.x - sin(a) * p.y + 3.0, sin(a) * p.x + cos(a) * p.y - 2.0)
    }

    @Test
    fun `la geometrie vient de l'AR et les cibles sont verrouillees`() {
        val events = truth.keys.mapIndexed { i, id -> point(id, inFrame(truth.getValue(id)), i) }
        val r = TargetAdjust.adjust(TargetNetwork(), listOf(events), 1000)!!
        assertEquals(listOf("C01", "C02", "C03"), r.locked)
        assertTrue(r.network.targets.all { it.locked })
        fun d(a: String, b: String) = (r.network[a]!!.plan - r.network[b]!!.plan).norm()
        assertEquals(6.0, d("C01", "C02"), 0.1)
        assertEquals(4.0, d("C02", "C03"), 0.1)
    }

    @Test
    fun `une seule cible ne suffit pas`() {
        assertNull(TargetAdjust.adjust(TargetNetwork(), listOf(listOf(point("C01", Vec2(0.0, 0.0), 0))), 1000))
    }

    @Test
    fun `des mesures contradictoires ne verrouillent rien`() {
        val good = truth.keys.mapIndexed { i, id -> point(id, inFrame(truth.getValue(id)), i) }
        // Même repère annoncé, mais la cible C02 « mesurée » 2 m plus loin la seconde fois.
        val bad = truth.keys.mapIndexed { i, id ->
            point(id, inFrame(truth.getValue(id)) + if (id == "C02") Vec2(2.0, 0.0) else Vec2(0.0, 0.0), 10 + i)
        }
        assertNull(TargetAdjust.adjust(TargetNetwork(), listOf(good, bad), 1000))
    }
}
