package app.lumisite.android.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lumisite.core.survey.Details

/**
 * Mini-menus de la carte (retour terrain du 04/12) : on agit sur un objet là où il est, carte en plein écran comprise,
 * sans rouvrir le panneau ni l'onglet Annoter. Chaque bouton fait au moins 48 dp de haut.
 */
@Composable
private fun MenuBox(tag: String, content: @Composable RowScope.() -> Unit) {
    // Discret : fond translucide, ombre légère (la carte reste lisible dessous), même taille de boutons.
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f), shadowElevation = 2.dp, tonalElevation = 0.dp, modifier = Modifier.testTag(tag)) {
        Row(Modifier.padding(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

@Composable
private fun MenuItem(icon: String, label: String, tag: String, tint: Color = Color.Unspecified, onClick: () -> Unit) {
    Column(Modifier.heightIn(min = 48.dp).widthIn(min = 52.dp).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 4.dp).testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(icon, fontSize = 18.sp, color = tint)
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

/**
 * Objet sélectionné sur la carte (symbole de relevé ou annotation) : Déplacer, Dupliquer, [Texte], Supprimer, Fermer.
 * Pendant un déplacement (un doigt glisse l'objet, deux doigts la carte) : Valider / Annuler.
 * Supprimer demande une confirmation (exigence de l'utilisateur : ne pas la retirer) ; « ↩ Annuler » reste proposé ensuite.
 * Le symbole sélectionné se glisse aussi directement, enregistré au lâcher.
 */
@Composable
fun ObjectMapMenu(objectId: String, moving: Boolean, onMove: () -> Unit, onDuplicate: () -> Unit, onText: (() -> Unit)?, onDelete: () -> Unit,
                  onClose: () -> Unit, onValidate: () -> Unit, onCancel: () -> Unit) {
    var confirmDelete by remember(objectId) { mutableStateOf(false) }
    MenuBox("carte_menu_objet") {
        if (moving) {
            MenuItem("✓", "Valider", "carte_menu_valider", MaterialTheme.colorScheme.primary, onValidate)
            MenuItem("✕", "Annuler", "carte_menu_annuler", onClick = onCancel)
        } else if (confirmDelete) {
            MenuItem("🗑", "Supprimer ?", "carte_menu_supprimer_confirmer", MaterialTheme.colorScheme.error, onDelete)
            MenuItem("✕", "Garder", "carte_menu_garder") { confirmDelete = false }
        } else {
            MenuItem("✥", "Déplacer", "carte_menu_deplacer", onClick = onMove)
            MenuItem("⧉", "Dupliquer", "carte_menu_dupliquer", onClick = onDuplicate)
            if (onText != null) MenuItem("✎", "Texte", "carte_menu_texte", onClick = onText)
            MenuItem("🗑", "Supprimer", "carte_menu_supprimer", MaterialTheme.colorScheme.error) { confirmDelete = true }
            MenuItem("✕", "Fermer", "carte_menu_fermer", onClick = onClose)
        }
    }
}

/** Appui long sur la carte : poser à cet endroit le dernier type de symbole choisi, ou une annotation, en un appui. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickAddMenu(symbolLabel: String?, onSymbol: () -> Unit, onAnnotation: (String) -> Unit, onClose: () -> Unit) {
    Surface(shape = RoundedCornerShape(12.dp), shadowElevation = 6.dp, tonalElevation = 2.dp, modifier = Modifier.widthIn(max = 320.dp).testTag("carte_menu_ajout")) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ajouter ici", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                MenuItem("✕", "Fermer", "carte_menu_ajout_fermer", onClick = onClose)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (symbolLabel != null) AssistChip(onSymbol, { Text("📍 $symbolLabel") }, modifier = Modifier.testTag("carte_menu_ajout_symbole"))
                Details.ANNOTATIONS.forEach { a ->
                    AssistChip({ onAnnotation(a) }, { Text(a) }, modifier = Modifier.testTag("carte_menu_ajout_" + a.lowercase().replace(Regex("[^a-z0-9]+"), "_")))
                }
            }
        }
    }
}

/** Texte d'une annotation (libellé court + commentaire), depuis le mini-menu de la carte. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun ShapeTextDialog(title: String, label0: String, comment0: String, onSave: (label: String, comment: String) -> Unit, onDismiss: () -> Unit) {
    var label by remember { mutableStateOf(label0) }
    var comment by remember { mutableStateOf(comment0) }
    AlertDialog(onDismissRequest = onDismiss, modifier = Modifier.semantics { testTagsAsResourceId = true },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(label, { label = it }, label = { Text("Libellé") }, singleLine = true, modifier = Modifier.testTag("carte_texte_libelle"))
                OutlinedTextField(comment, { comment = it }, label = { Text("Commentaire (facultatif)") }, modifier = Modifier.testTag("carte_texte_commentaire"))
            }
        },
        confirmButton = { Button({ onSave(label.trim(), comment.trim()) }, Modifier.testTag("carte_texte_enregistrer")) { Text("Enregistrer") } },
        dismissButton = { OutlinedButton(onDismiss, Modifier.testTag("carte_texte_annuler")) { Text("Annuler") } })
}
