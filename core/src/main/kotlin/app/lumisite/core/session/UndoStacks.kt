package app.lumisite.core.session

/**
 * Piles « Annuler » / « Refaire » de la session. Une série (pose A → B) est un groupe : ses n identifiants sont empilés un à un,
 * le groupe est noté sur le dernier ; annuler (ou rétablir) un groupe prend ses n identifiants d'un geste.
 */
class UndoStacks {
    private val undo = ArrayDeque<String>()
    private val redo = ArrayDeque<String>()
    private val groups = HashMap<String, Int>()
    private val redoGroups = HashMap<String, Int>()

    val canRedo: Boolean get() = redo.isNotEmpty()

    /** Nouvelle action : vide « Refaire ». */
    fun push(id: String) { undo.addLast(id); redo.clear(); redoGroups.clear() }

    /** Les [n] derniers identifiants empilés forment un groupe. */
    fun markGroup(n: Int) { if (n > 1) undo.lastOrNull()?.let { groups[it] = n } }

    fun nextUndoSize(): Int = undo.lastOrNull()?.let { minOf(groups[it] ?: 1, undo.size) } ?: 0

    /** Identifiants à annuler, le plus récent d'abord. */
    fun takeUndo(): List<String> {
        val n = nextUndoSize()
        if (n == 0) return emptyList()
        groups.remove(undo.last())
        return List(n) { undo.removeLast() }
    }

    /** [ids] : ceux réellement annulés, dans l'ordre rendu par [takeUndo]. */
    fun recordUndone(ids: List<String>) {
        ids.forEach { redo.addLast(it) }
        if (ids.size > 1) redoGroups[redo.last()] = ids.size
    }

    fun nextRedoSize(): Int = redo.lastOrNull()?.let { minOf(redoGroups[it] ?: 1, redo.size) } ?: 0

    /** Identifiants à rétablir, dans l'ordre de création. */
    fun takeRedo(): List<String> {
        val n = nextRedoSize()
        if (n == 0) return emptyList()
        redoGroups.remove(redo.last())
        return List(n) { redo.removeLast() }
    }

    /** [newIds] : les nouveaux identifiants des actions rétablies, dans l'ordre. */
    fun recordRedone(newIds: List<String>) {
        newIds.forEach { undo.addLast(it) }
        if (newIds.size > 1) groups[undo.last()] = newIds.size
    }
}
