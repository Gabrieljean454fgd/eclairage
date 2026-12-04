package app.lumisite.core

import app.lumisite.core.model.Attachment
import app.lumisite.core.survey.SurveyEdits
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** v176a A3/A5/A8: Session > Relevé > Détail. */
class SurveyEditsTest {
    @Test fun clearedNoteIsRemovedAndUneditedNoteIsKept() {
        assertNull(SurveyEdits.note("ancienne note", ""), "a note emptied by the user is erased")
        assertNull(SurveyEdits.note("ancienne note", "   "))
        assertEquals("ancienne note", SurveyEdits.note("ancienne note", null), "not edited: kept")
        assertEquals("nouvelle", SurveyEdits.note("ancienne note", "nouvelle"))
    }

    @Test fun attachmentsAreCountedPerRole() {
        val a = listOf(
            Attachment("attachments/ph_1.jpg", "image/jpeg", role = "etiquette"),
            Attachment("attachments/ph_2.jpg", "image/jpeg", role = "vue"),
            Attachment("attachments/ph_3.jpg", "image/jpeg", role = "vue"),
            Attachment("attachments/ph_4.jpg", "image/jpeg"),
            Attachment("attachments/vn_1.m4a", "audio/mp4", role = "voix"),
        )
        assertEquals(mapOf("etiquette" to 1, "vue" to 3, "voix" to 1), SurveyEdits.attachmentCounts(a))
    }

    @Test fun duplicateIsANewManualRecordWithoutAttachments() {
        val stamp = app.lumisite.core.time.Stamp(1000, 1, "tb")
        val old = app.lumisite.core.model.SurveyEvent("srv-1", stamp, "LS_ECLAIRAGE_DOWNLIGHT", note = "à remplacer",
            tracking = app.lumisite.core.model.TrackingState.TRACKING, positionSource = "MANUAL_EDIT",
            manualSite = app.lumisite.core.geo.Enu(1.0, 2.0, 0.0), attachments = listOf(Attachment("attachments/ph_1.jpg", "image/jpeg")), supersedes = "srv-0")
        val at = app.lumisite.core.geo.Enu(1.5, 1.5, 0.0)
        val copy = SurveyEdits.duplicate(old, "srv-2", app.lumisite.core.time.Stamp(2000, 2, "tb"), at)
        assertEquals("srv-2", copy.id); assertNull(copy.supersedes); assertNull(copy.deleted)
        assertEquals(old.kind, copy.kind); assertEquals("à remplacer", copy.note)
        assertEquals(emptyList(), copy.attachments, "les photos restent à l'original")
        // les deux objets existent, chacun à sa place
        val all = app.lumisite.core.compute.SurveyPositions.resolveAll(listOf(old, copy))
        assertEquals(2, all.size)
        assertEquals(at, all.first { it.event.id == "srv-2" }.site)
        assertEquals(app.lumisite.core.geo.Enu(1.0, 2.0, 0.0), all.first { it.event.id == "srv-1" }.site)
    }
}
