package app.lumisite.core

import app.lumisite.core.session.UndoStacks
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UndoStacksTest {
    private fun series(u: UndoStacks, vararg ids: String) { ids.forEach(u::push); u.markGroup(ids.size) }

    @Test fun singleActionsUndoOneByOne() {
        val u = UndoStacks(); u.push("a"); u.push("b")
        assertEquals(1, u.nextUndoSize())
        assertEquals(listOf("b"), u.takeUndo()); u.recordUndone(listOf("b"))
        assertTrue(u.canRedo)
        assertEquals(listOf("b"), u.takeRedo()); u.recordRedone(listOf("b2"))
        assertFalse(u.canRedo)
        assertEquals(listOf("b2"), u.takeUndo())
    }

    @Test fun aSeriesIsUndoneAndRedoneInOneGesture() {
        val u = UndoStacks(); u.push("x"); series(u, "s1", "s2", "s3")
        assertEquals(3, u.nextUndoSize())
        val undone = u.takeUndo()
        assertEquals(listOf("s3", "s2", "s1"), undone)
        u.recordUndone(undone)
        assertEquals(3, u.nextRedoSize())
        val redone = u.takeRedo()
        assertEquals(listOf("s1", "s2", "s3"), redone, "même ordre qu'à la création")
        u.recordRedone(listOf("t1", "t2", "t3"))
        assertEquals(3, u.nextUndoSize(), "la série rétablie s'annule encore d'un geste")
        assertEquals(listOf("t3", "t2", "t1"), u.takeUndo())
        u.recordUndone(listOf("t3", "t2", "t1")); u.takeRedo(); u.recordRedone(emptyList())
        assertEquals(listOf("x"), run { u.takeUndo() }.takeLast(1), "l'objet d'avant la série reste")
    }

    @Test fun anActionAfterAnUndoClearsRedo() {
        val u = UndoStacks(); series(u, "a", "b"); u.recordUndone(u.takeUndo())
        assertTrue(u.canRedo); u.push("c"); assertFalse(u.canRedo)
    }

    @Test fun emptyStacksGiveNothing() {
        val u = UndoStacks()
        assertEquals(0, u.nextUndoSize()); assertEquals(emptyList(), u.takeUndo()); assertEquals(emptyList(), u.takeRedo())
    }
}
