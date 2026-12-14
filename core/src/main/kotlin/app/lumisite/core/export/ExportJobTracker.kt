package app.lumisite.core.export

import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * Suivi d'un export long, porté par le PROCESSUS et non par l'écran (v320, retour terrain 14/12 : replier l'écran recrée
 * l'activité, l'ancien code lançait l'export dans la portée de l'écran : travail abandonné et pourcentages perdus).
 * Le travail tourne sur son propre thread ; l'écran ne fait que lire [state] (et se ré-abonner après une recréation).
 */
class ExportJobTracker(private val executor: Executor = Executors.newSingleThreadExecutor { r -> Thread(r, "export-job").apply { isDaemon = false } }) {
    data class State(
        /** Identifiant de l'export en cours (site, captation…), null si rien ne tourne. */
        val key: String? = null,
        val pct: Int = 0,
        /** Résultat ou erreur du dernier export terminé (null avant le premier). */
        val message: String? = null,
        val failed: Boolean = false,
        val finishedAtMs: Long = 0L,
    )

    @Volatile var state = State()
        private set
    private val listeners = CopyOnWriteArrayList<(State) -> Unit>()
    private val lock = Any()

    /** Abonne [l] (appelé tout de suite avec l'état courant). Retourne la fonction de désabonnement. */
    fun addListener(l: (State) -> Unit): () -> Unit { listeners += l; l(state); return { listeners -= l } }

    private fun set(s: State) { state = s; listeners.forEach { runCatching { it(s) } } }

    /** Message du dernier export, tant qu'il est récent ([maxAgeMs]) : l'écran le réaffiche après une recréation sans le garder indéfiniment. */
    fun recentMessage(nowMs: Long, maxAgeMs: Long = 10 * 60_000L): String? =
        state.takeIf { it.key == null && it.message != null && nowMs - it.finishedAtMs <= maxAgeMs }?.message

    /**
     * Lance [work] (qui rend le message de réussite) si aucun export ne tourne ; faux sinon. Le pourcentage passé à [work] est
     * relayé à [state]. Une exception devient un message d'échec : le travail n'est jamais annulé par la fermeture d'un écran.
     */
    fun start(key: String, nowMs: () -> Long = System::currentTimeMillis, work: (progress: (Int) -> Unit) -> String): Boolean {
        synchronized(lock) {
            if (state.key != null) return false
            set(State(key = key, pct = 0))
        }
        executor.execute {
            val result = try { work { p -> if (state.key == key) set(state.copy(pct = p.coerceIn(0, 100))) } to false }
            catch (e: Throwable) { "Échec de l'export : ${e.message ?: e}" to true }
            set(State(key = null, pct = if (result.second) 0 else 100, message = result.first, failed = result.second, finishedAtMs = nowMs()))
        }
        return true
    }
}
