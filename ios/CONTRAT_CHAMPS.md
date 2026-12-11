# Contrat des champs communs Android / Apple

Mêmes clés, mêmes types des deux côtés. Tous les champs sont facultatifs : absent = rien de saisi (jamais de 0 ni de chaîne vide inventés). Les anciens fichiers sans ces clés restent lisibles.

## Objet relevé : `payload.details` de l'événement `survey`

| Clé | Type | Règle |
|---|---|---|
| `niveau` | texte | rogné ; vide = absent |
| `piece` | texte | rogné ; vide = absent |
| `etat` | texte | liste ouverte ; proposés : `en service`, `éteint`, `hors service` |
| `quantite` | entier ≥ 1 | absente = 1 ; une valeur < 1 lue dans un fichier est ignorée |

Versions d'un objet : `supersedes` (identifiant remplacé) et `deleted` (suppression) sur l'événement.

## Image : `v` de la trame D9 `image` (iPhone) / fiche photo (Android)

| Clé | Type | Règle |
|---|---|---|
| `cap_deg` | réel | degrés depuis le nord, [0, 360[ |
| `inclinaison_deg` | réel | degrés ; négatif = caméra vers le bas |
| `precision_boussole` | entier | précision de la boussole en degrés |
| `objet_lie` | texte | `id` de l'objet relevé auquel l'image est liée |

Côté Android, la fiche photo exporte aussi `heure_utc` et `t_mono_ns`.

## Règle de comptage (`Counting.swift`, identique côté Android)

1. On ne garde que la dernière version de chaque objet : un événement remplacé par un autre (`supersedes`) ne compte plus, le remplaçant compte à sa place.
2. Une dernière version `deleted` retire l'objet.
3. Quantité absente = 1.
4. Niveau ou pièce absent ou vide = « non renseigné », trié en dernier.
5. Valeurs nommées triées par ordre alphabétique.
