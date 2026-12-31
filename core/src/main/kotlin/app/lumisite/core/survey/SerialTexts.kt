package app.lumisite.core.survey

import java.util.Locale

/** Textes de l'écran « Pose en série » (maquette validée le 31/12). Pure, testée. */
object SerialTexts {
    private fun m1(v: Double) = String.format(Locale.FRANCE, "%.1f", v)
    private fun m2(v: Double) = String.format(Locale.FRANCE, "%.2f", v)

    fun refusal(r: SerialPlacement.Reason): String = when (r) {
        SerialPlacement.Reason.DISTANCE -> "A et B sont trop proches (0,3 m minimum). Choisissez deux points plus éloignés."
        SerialPlacement.Reason.COUNT -> "Nombre d'objets : de 2 à 200."
        SerialPlacement.Reason.SPACING -> "Écart trop petit : 0,3 m minimum entre deux objets."
        SerialPlacement.Reason.COORD -> "Point hors du plan : touchez de nouveau la carte."
    }

    fun summaryByCount(n: Int, distM: Double): Pair<String, String> =
        "$n objets, de A à B : ${m1(distM)} m" to "A et B comptent parmi les $n. Écart régulier de ${m2(distM / (n - 1))} m."

    fun summaryBySpacing(n: Int, distM: Double, spacingM: Double): Pair<String, String> {
        val title = "$n objets, de A à B : ${m1(distM)} m"
        val last = (n - 1) * spacingM
        val rest = distM - last
        return title to (if (rest < 1e-6 * maxOf(1.0, distM)) "B est atteint. Écart de ${m2(spacingM)} m." else "Dernier objet à ${m1(last)} m, à ${m1(rest)} m de B.")
    }

    fun postButton(n: Int) = "Poser les $n objets"
    fun undoTitle(n: Int) = "Retirer les $n objets de la série ?"
}
