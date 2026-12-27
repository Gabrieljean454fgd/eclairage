# Spécification : tableau d'inventaire CSV côté bureau (tranche 8, 26/12/2026)

Une ligne par objet relevé, toutes les informations du contrat commun, lisible directement par Excel (français). Fonction pure `InventoryCsv`
(`core/.../export/InventoryCsv.kt`), rejouable en Swift sur `fixtures/inventaire_csv.json` (SYNTHETIQUE, aucune donnée de chantier).

## Entrée : une ligne = un objet COURANT du journal
Objets dans leur dernière version, supprimés exclus (même règle que `Counts`), dans l'ordre de première création. Seuls les relevés d'équipement
(`SurveyEvent`) : formes, zones et annotations n'y figurent pas. Position = position résolue dans le repère du site (`SurveyPositions.resolveAll`),
vide si inconnue.

## Colonnes (ordre FIXE, toujours toutes présentes, vides si l'information manque)
`id ; kind ; note ; sous_type ; technologie ; culot ; puissance_W ; temp_couleur_K ; ref_etiquette ; etat ; status ; niveau ; piece ; quantite ; numero_point ;
x_m ; y_m ; z_m ; position_source ; captured_utc ; photo_etiquette ; photo_vue ; photos ; precision_gps_m`

- Colonnes 4 à 15 : les 12 champs de `Details.FIELDS` du contrat commun, mêmes noms de clés, même ordre. Un nouveau champ du contrat s'ajoute à la FIN des détails
  (avant `x_m`) dans une version suivante du format ; la ligne d'en-tête fait foi.
- `x_m, y_m, z_m` : Est, Nord, Haut du repère du site, mètres, 3 décimales.
- `captured_utc` : date UTC de l'enregistrement, ISO 8601 à la seconde (`2026-12-26T10:00:00Z`).
- `precision_gps_m` (DERNIÈRE colonne, ajoutée le 27/12, changement additif) : précision horizontale annoncée du GPS au moment du relevé (`lastGps.horizontalAccuracyM`), arrondie à 0,1 m ; vide si inconnue. Toute colonne future s'ajoute à la fin.
- `photo_etiquette` / `photo_vue` : chemin relatif de la première photo de ce rôle (`photos/<fichier>`) ; `photos` : toutes les photos, séparées par ` | `.
  Chemins relatifs au dossier qui contient le CSV : le lien reste valable si le dossier est déplacé entier. Les notes vocales ne sont pas des photos.

## Format
- Séparateur `;`. Fin de ligne CRLF. En-tête en première ligne. UTF-8 **avec BOM** (EF BB BF) pour qu'Excel lise les accents.
- Séparateur décimal en **paramètre** (`format(rows, decimal)`) : virgule par défaut (Excel français), point en option pour les outils CAO / SIG (`18.5`, `12.500`) ; rien d'autre ne change.
- Nombres avec **virgule décimale par défaut** (`18,5`), sans séparateur de milliers ; entiers sans `,0` (`18`, `3000`). Valeur absente : cellule vide, jamais 0.
- Texte entouré de guillemets s'il contient `;`, `"`, un saut de ligne ou un retour chariot ; les guillemets sont doublés. Les sauts de ligne d'une note sont conservés dans la cellule.
- **Protection formules** (colonnes de texte seulement : `note`, `ref_etiquette`, détails texte, `niveau`, `piece`, `numero_point`…) : une valeur qui commence par `=`, `+`, `-`, `@` ou une tabulation reçoit une apostrophe en tête (`'=1+1`), pour qu'Excel ne l'exécute pas.

## Exemples chiffrés (fixture `fixtures/inventaire_csv.json`)
1. Un objet complet (puissance 18,5 W, 3000 K, niveau RDC, pièce Hall, numero_point P07, deux photos) : toutes les cellules remplies, `x_m` = `12,500`.
2. Un objet sans position ni détail : seules `id`, `kind` et `position_source` sont remplies ; les autres colonnes restent vides (le nombre de `;` ne change pas).
3. Une note `= erreur; "à voir"` et un niveau `-1` : la note devient `"'= erreur; ""à voir"""`, le niveau `'-1`.

## Hors périmètre
Pas d'écran, pas de bouton d'export : **l'inventaire reste un outil séparé** tant que Sébastien n'a pas décidé du câblage dans le paquet d'export de l'appli (décision du 27/12). Aucun changement des fichiers existants du paquet GeoJSON.
