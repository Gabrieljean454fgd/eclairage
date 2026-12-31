# Spécification : gains terrain, core commun Android / Apple (26/12/2026)

Trois fonctions pures, sans dépendance à l'interface ni à l'appareil, pour être portées à l'identique en Swift. Les rejeux se font sur les
fichiers JSON de `fixtures/` (données SYNTHÉTIQUES, aucune donnée de chantier). Tolérance des comparaisons de coordonnées : 1e-6 m.
Le code Kotlin de référence est dans `core/src/main/kotlin/app/lumisite/core/survey/` (`SerialPlacement.kt`, `PreDepartureCheck.kt`,
`PointNumbers.kt`), les tests dans `core/src/test/kotlin/app/lumisite/core/`.

Modèle d'objet : un seul modèle générique (`SurveyEvent` + `payload.details`). Rien ici n'ajoute de mode ni de famille (mât, armoire :
familles de détails plus tard). Aucune clé de payload n'est créée sauf `numero_point` (§ 3), validée le 26/12.

---

## 1. Pose en série A → B  (`SerialPlacement`)

**But.** Poser n objets identiques régulièrement répartis entre un point A et un point B (une rue, une file). Le résultat est une liste de
positions plan ; l'application crée ensuite UN relevé par position (source `MANUAL_MAP`, comme un point touché sur la carte).

**Entrées.** `a`, `b` : positions plan (E, N) en mètres, repère du site. Deux modes :
- `byCount(a, b, n)` : n ≥ 2 positions, A et B inclus, pas régulier d/(n-1).
- `bySpacing(a, b, spacingM)` : positions A + k·s·u (u = vecteur unitaire de A vers B), k = 0..⌊d/s⌋ ; B n'est inclus que si d est un multiple de s
  (tolérance 1e-9 relative). Le nombre d'objets en découle (`countForSpacing`).

**Sortie.** `Result.Ok(points: List<(e, n)>)` ou `Result.Refused(raison)`. Raisons, dans cet ordre de contrôle : `COORD` (valeur non finie ou
|coord| > 100 000 m), `COUNT` (n < 2 ou n > 200), `DISTANCE` (d < 0,3 m : A ≈ B), `SPACING` (pas < 0,3 m, ou pas ≤ 0 ou non fini).

**Règles.**
- Les relevés de la série n'ont PAS de `quantite` : les détails communs sont copiés sans cette clé (`detailsForSeries`, qui retire aussi `numero_point` : jamais le même numéro pour tous), sinon `Counts.total`
  compterait n × q. Après une série de n, `Counts.total` augmente exactement de n.
- Une série = n relevés indépendants (déplaçables, supprimables un à un). « Annuler » retire la série entière (un seul geste d'annulation) :
  les n identifiants sont rattachés à une même entrée de la pile d'annulation (décision d'interface, voir la maquette).
- Pas de nouvelle valeur de `positionSource` : `MANUAL_MAP`.
- Une seule photo automatique demandée par série, pas n (côté interface).
- `drafts(points, details, existingNumbers?)` : les n relevés à créer (détails sans `quantite`, `numero_point` consécutifs si demandé) ; le contrôleur boucle dessus par le chemin « point carte ».
- Annuler : retire la série entière en un geste, avec la confirmation habituelle (décision 26/12).

**Exemples chiffrés** (fixtures `fixtures/serie_ab.json`).
1. `byCount((0,0),(10,0),5)` → (0,0), (2.5,0), (5,0), (7.5,0), (10,0).
2. `byCount((0,0),(3,4),6)` (d = 5, pas 1) → (0,0), (0.6,0.8), (1.2,1.6), (1.8,2.4), (2.4,3.2), (3,4).
3. `bySpacing((0,0),(10,0),4)` → (0,0), (4,0), (8,0) ; B (10,0) non atteint. Refus : `byCount((0,0),(0.2,0),3)` → `DISTANCE` ; `byCount(.., 1)` → `COUNT`.

**Cas limites.** n = 2 : A et B seuls. A = B (d = 0) : `DISTANCE`. n = 200 : accepté si le pas ≥ 0,3 m, sinon `SPACING`. Le pas de `byCount` est contrôlé
(d/(n-1) < 0,3 → `SPACING`).

---

## 2. Contrôle avant de partir  (`PreDepartureCheck`)

**But.** Avant de quitter un site : lister, par zone (niveau, pièce), les relevés auxquels il manque une photo, une puissance ou un état.

**Entrée.** Liste d'éléments dans l'ordre de création, un par relevé COURANT (dernière version, supprimés exclus, même règle que `Counts`) :
`{ id, niveau, piece, hasPhoto, puissanceW, etat }`. Côté Kotlin, `PreDepartureCheck.items(events)` les construit depuis les `SurveyEvent` :
`hasPhoto` = au moins une pièce jointe de type `image/*` (les notes vocales `role = "voix"` ne comptent pas) ; `puissanceW` = `details.puissance_W`
(absent = null, jamais 0) ; `etat` = `details.etat` non vide.

**Sortie.** Liste de lignes `Row { niveau, piece, total, sansPhoto, sansPuissance, sansEtat, incomplets, ids }` + `allComplete`.
`incomplets` = nombre de relevés auxquels manque au moins un des trois ; `ids` = identifiants de ces relevés, dans l'ordre de création.
Ne sont listées que les zones avec `incomplets > 0`. Tri comme `Counts` : niveau puis pièce, valeurs nommées par ordre alphabétique, « non renseigné » (null) en dernier.
Les relevés comptent pour 1 chacun, quelle que soit leur `quantite` (le contrôle porte sur des fiches, pas sur des quantités).

**Exemples chiffrés** (fixtures `fixtures/controle_depart.json`).
1. RDC / Hall : trois relevés (photo, puissance, état) = (oui, oui, oui), (non, oui, non), (oui, non, oui) → `total 3, sansPhoto 1, sansPuissance 1,
   sansEtat 1, incomplets 2`. `allComplete = false`.
2. Un relevé sans niveau ni pièce, tout manquant → ligne (null, null) `total 1, sansPhoto 1, sansPuissance 1, sansEtat 1, incomplets 1`, placée en dernier.
3. Aucun relevé, ou tous complets → liste vide, `allComplete = true`.

**Cas limites.** Puissance 0 ou négative : considérée manquante (`Details` refuse déjà ≤ 0). État blanc : manquant. Exemptions (décision 26/12) : une famille sans champ puissance (ou état) dans le catalogue (annotation, câble)
est exemptée de ce manque : `Item.exemptPower` / `exemptEtat` (défaut faux), calculés côté appli depuis le catalogue (`items(events, exempt)`), configurables. La photo reste exigée.
Exemple 4 : deux annotations sans puissance ni état, une seule avec photo → `sansPhoto 1`, `incomplets 1`.

---

## 3. Numéro de point automatique  (`PointNumbers`)

**But.** Proposer le numéro du prochain point (étiquette de chantier) sans le saisir. La photo de l'étiquette est un rôle de pièce jointe qui existe
déjà (`etiquette`) : elle n'entre pas dans cette fonction.

**Clé validée (26/12, décision de routine du coordinateur, révisable).** `details.numero_point` : texte libre, facultatif, jamais obligatoire. Ajoutée à la liste des détails
communs Android / Apple et journalisée dans `payload.details`. Dans une série (§ 1), `SerialPlacement.drafts(..., existingNumbers)` donne à chaque relevé le numéro suivant
(P09, P10, P11 après P08).

**Entrée.** `existing` : les `numero_point` des relevés COURANTS dans l'ordre de création (null ou blanc ignorés).
**Sortie.** Le numéro suivant (texte).

**Règles.**
- Un numéro = un préfixe quelconque (éventuellement vide) + un entier final (zéros de tête admis) : `P07`, `A-12`, `3`. Un texte sans entier final est ignoré.
- Le préfixe retenu est celui du DERNIER numéro valide créé ; on prend le plus grand entier parmi les numéros de CE préfixe, plus 1.
- Largeur : celle du dernier numéro de ce préfixe, élargie si le résultat est plus long (`P09` → `P10`, `P99` → `P100`).
- Pas de trous comblés : les numéros supprimés ne sont pas réutilisés ; le plus grand fait foi.
- Aucun numéro valide : `defaultPrefix + "1"` (préfixe par défaut vide).

**Exemples chiffrés** (fixtures `fixtures/numero_point.json`).
1. `["1","2","3"]` → `"4"`. `[]` → `"1"`.
2. `["P01","P02","P09"]` → `"P10"` ; `["P9"]` → `"P10"` ; `["P99"]` → `"P100"`.
3. `["A-7","A-8","?","B-2","A-3"]` : le dernier numéro valide est `A-3` (préfixe `A-`), le plus grand de ce préfixe est 8 → `"A-9"`.

**Cas limites.** Entier très long (> 9 chiffres) : le texte est ignoré (pas de dépassement). Préfixe contenant des chiffres (`C2-5`) : le préfixe est tout ce qui précède
le dernier groupe de chiffres (`C2-`).
