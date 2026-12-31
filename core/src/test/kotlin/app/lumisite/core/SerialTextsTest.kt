package app.lumisite.core

import app.lumisite.core.survey.SerialPlacement
import app.lumisite.core.survey.SerialTexts
import kotlin.test.Test
import kotlin.test.assertEquals

class SerialTextsTest {
    @Test fun refusalTextsMatchTheApprovedMockup() {
        assertEquals("A et B sont trop proches (0,3 m minimum). Choisissez deux points plus éloignés.", SerialTexts.refusal(SerialPlacement.Reason.DISTANCE))
        assertEquals("Nombre d'objets : de 2 à 200.", SerialTexts.refusal(SerialPlacement.Reason.COUNT))
        assertEquals("Écart trop petit : 0,3 m minimum entre deux objets.", SerialTexts.refusal(SerialPlacement.Reason.SPACING))
        assertEquals("Point hors du plan : touchez de nouveau la carte.", SerialTexts.refusal(SerialPlacement.Reason.COORD))
    }

    @Test fun summaryByCount() {
        val s = SerialTexts.summaryByCount(6, 21.0)
        assertEquals("6 objets, de A à B : 21,0 m", s.first)
        assertEquals("A et B comptent parmi les 6. Écart régulier de 4,20 m.", s.second)
    }

    @Test fun summaryBySpacingTellsWhenBIsNotReached() {
        assertEquals("6 objets, de A à B : 21,0 m" to "Dernier objet à 20,0 m, à 1,0 m de B.", SerialTexts.summaryBySpacing(6, 21.0, 4.0))
        assertEquals("5 objets, de A à B : 10,0 m" to "B est atteint. Écart de 2,50 m.", SerialTexts.summaryBySpacing(5, 10.0, 2.5))
    }

    @Test fun postButtonAndMessages() {
        assertEquals("Poser les 6 objets", SerialTexts.postButton(6))
        assertEquals("Retirer les 6 objets de la série ?", SerialTexts.undoTitle(6))
    }
}
