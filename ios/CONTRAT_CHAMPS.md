# Contrat des champs communs Android / Apple

Mêmes clés, mêmes types des deux côtés. Tous les champs sont facultatifs : absent = rien de saisi (jamais de 0 ni de chaîne vide inventés). Les anciens fichiers sans ces clés restent lisibles.

## Objet relevé : `payload.details` de l'événement `survey`

| Clé | Type | Règle |
|---|---|---|
| `niveau` | texte | rogné ; vide = absent |
| `piece` | texte | rogné ; vide = absent |
| `etat` | texte | liste ouverte ; proposés : `en service`, `éteint`, `hors service` |
| `quantite` | entier ≥ 1 | absente = 1 ; une valeur < 1 lue dans un fichier est ignorée |

Autres clés de la fiche objet, écrites à l'identique d'Android (`Details.FIELDS`), toutes facultatives : `status` (`existant`, `projeté`, `à déposer`, `en défaut`), `sous_type`, `technologie`, `culot`, `puissance_W` (réel, 0 < W ≤ 5000), `temp_couleur_K` (réel, 1000 à 10000), `ref_etiquette`. Une valeur invalide lue dans un fichier étranger est ignorée.

Photos : `attachments` de l'événement `survey` (`file` relatif au dossier de visite, `mediaType`, `sha256`, `role` = `etiquette` ou `vue`, `startUtcMs`, `monotonicNs`, `capDeg`, `inclinaisonDeg`, `precisionBoussole`), mêmes noms qu'Android. `copies.json` couvre aussi ces fichiers.

Versions d'un objet : `supersedes` (identifiant remplacé) et `deleted` (suppression) sur l'événement.

## Image : `v` de la trame D9 `image` (iPhone) / fiche photo (Android)

| Clé | Type | Règle |
|---|---|---|
| `cap_deg` | réel | degrés depuis le nord, [0, 360[ |
| `inclinaison_deg` | réel | degrés ; négatif = caméra vers le bas |
| `precision_boussole` | entier | précision de la boussole en degrés |
| `objet_lie` | texte | `id` de l'objet relevé auquel l'image est liée |

Côté Android, la fiche photo exporte aussi `heure_utc` et `t_mono_ns`.

Résolution de `objet_lie` : chaque modification d'un objet (déplacement, commentaire, famille, fiche, photo) écrit un nouvel événement `srv-…` qui remplace l'ancien (`supersedes`). `objet_lie` porte l'identifiant de la version sélectionnée à la prise de l'image ; pour retrouver l'objet courant, on suit la chaîne `supersedes` vers l'avant (`Counting.head(of:in:)`, `VisitFolder.head(of:)`). Une dernière version `deleted` signifie que l'objet a été supprimé.

Plans (propres au carnet Apple) : `plans/plans.json` et `plans/<id>.png` dans le dossier de visite (nom du niveau, taille en pixels, mètres par pixel). Le cœur Android ignore ce dossier. Les positions manuelles sont en mètres dans le repère du plan (est = x · m/px, nord = (hauteur − y) · m/px) ou sur la grille libre quand aucun plan n'est affiché.

## Règle de comptage (`Counting.swift`, identique côté Android)

1. On ne garde que la dernière version de chaque objet : un événement remplacé par un autre (`supersedes`) ne compte plus, le remplaçant compte à sa place.
2. Une dernière version `deleted` retire l'objet.
3. Quantité absente = 1.
4. Niveau ou pièce absent ou vide = « non renseigné », trié en dernier.
5. Valeurs nommées triées par ordre alphabétique.
