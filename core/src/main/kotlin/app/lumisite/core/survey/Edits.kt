package app.lumisite.core.survey

import app.lumisite.core.catalog.CatalogEntry
import app.lumisite.core.catalog.LsCatalog
import app.lumisite.core.catalog.LsItem
import app.lumisite.core.model.Attachment

/** Pure rules of Session > Relevé > Détail (v176a). */
object SurveyEdits {
    /** [edited] null = comment not edited (kept); blank = cleared by the user (removed). */
    fun note(old: String?, edited: String?): String? = if (edited == null) old else edited.ifBlank { null }

    /**
     * Copie d'un relevé posée en [at] (mini-menu de la carte, 04/12) : même type, mêmes détails, même commentaire ; c'est un
     * nouvel objet (il ne remplace rien), placé à la main, sans les photos ni les sons de l'original, sans pose AR.
     */
    fun duplicate(old: app.lumisite.core.model.SurveyEvent, id: String, t: app.lumisite.core.time.Stamp, at: app.lumisite.core.geo.Enu) = old.copy(
        id = id, t = t, poseT = null, supersedes = null, deleted = null, pose = null, estimatedSite = null, aimSession = null,
        positionSource = "MANUAL_MAP", manualSite = at, attachments = emptyList(),
    )

    /** Number of attachments per role: "etiquette", "vue", "voix" (role-less audio counts as "voix", role-less image as "vue"). */
    fun attachmentCounts(attachments: List<Attachment>): Map<String, Int> =
        attachments.groupingBy { it.role ?: if (it.mediaType.startsWith("audio/")) "voix" else "vue" }.eachCount()

    /** « Éclairage › spot » for the current family and type of a record. */
    fun familyPath(entry: CatalogEntry?, kind: String): String =
        entry?.let { "${it.famille.replaceFirstChar(Char::uppercaseChar)} › ${it.label}" } ?: kind

    /** « Sonorisation › Amplificateur » : catalogue 2.0 d'abord (code LS_* ou ancien nom), sinon catalogue 1.0, sinon le brut. */
    fun familyPath(item: LsItem?, kind: String, legacy: CatalogEntry? = null): String =
        item?.let { "${LsCatalog.familyLabel(it.famille)} › ${it.label}" } ?: familyPath(legacy, kind)
}
