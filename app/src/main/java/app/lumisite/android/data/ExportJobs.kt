package app.lumisite.android.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import app.lumisite.core.export.ExportJobTracker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/**
 * Exports de l'Accueil et de Synchro (v320) : portés par le processus, pas par l'écran. Replier/déplier le téléphone recrée
 * l'activité ; l'export continue et l'écran se ré-abonne à [state] (pourcentage, résultat).
 */
object ExportJobs {
    val tracker = ExportJobTracker()
    private val flow = MutableStateFlow(tracker.state)
    val state: StateFlow<ExportJobTracker.State> = flow
    init { tracker.addListener { flow.value = it } }

    /** Copie dans Téléchargements (Android 10+), puis feuille de partage ; retourne le message de réussite. */
    fun publishAndShare(app: Context, repo: Repository, zip: File, shareTitle: String, packetReadyMsg: String): String {
        val msg = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            repo.publishToDownloads(zip); "Enregistré dans Téléchargements : ${zip.name}"
        } else packetReadyMsg
        runCatching {
            val uri = FileProvider.getUriForFile(app, app.packageName + ".files", zip)
            app.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/zip")
                .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), shareTitle)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { DiagLog.e("EXPORT", "Feuille de partage non ouverte (export déjà enregistré)", it) }
        return msg
    }
}
