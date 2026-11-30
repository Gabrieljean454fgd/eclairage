# Compte rendu v176f — Annoter, export ZIP unique, Recaler sur 2 repères, menu synchro enrichi

Branche `etape-3-v176f-annoter-export-reprise`, empilée sur v176i (#31) ← v176h (#30) ← v176g (#29) ← v176e @ 3253f3f (build 213).
Le numéro de build est celui affiché à l'Accueil (« Build N · v176f »). Aucun essai sur téléphone n'est revendiqué ici.

## Annoter
- « Se déplacer » devient **Carte libre** (glisser la carte, aucun appui ne pose ni ne sélectionne).
- « Poser » devient **Poser un symbole**, avec une ligne d'aide (catalogue → appui sur la carte → photo si activée).
- Ligne d'état : **Création : <outil>** ou **Édition de l'objet sélectionné** (une modification ajoute une version, rien n'est effacé).
- **Annuler** + **Refaire** : Refaire réajoute la version qu'Annuler a remplacée (journal en ajout seul). Une nouvelle action vide la pile Refaire.
- Flow : `v176f_annoter_barre.yaml`.

## Export
- Un seul ZIP : `raw/<appareil>/<session>/`, IMU compressé `raw/imu.csv.gz`, repères en `control_point` dans le GeoJSON
  (propriétés plates `name`, `lumisite:*`, `sigma_xy_m` = résidu). Tests JVM : GeoJsonExportTest, SegmentFormatsTest, LongExportMemoryTest.
- Flow : `v176f_export_zip_unique.yaml`.
- Non vérifié ici : taille d'un export de 30 min sur téléphone (< 20 Mo visé), ouverture dans JOSM/QGIS.

## Reprise « Recaler sur 2 repères »
- Session > Calibrer affiche les repères des visites précédentes (« Repère N »), en gris **à confirmer** sur la carte.
- Choisir un repère place la croix sur lui ; « Valider » deux fois donne la nouvelle transformation (même calcul que le calibrage multipoint).
- **Contrôler sur le 3e repère** : écart affiché, accepté si < 0,5 m, sinon « recalez sur 2 autres repères ». Le contrôle n'entre pas dans le calcul.
- Sans Augmented Images, sans Cloud Anchors ; le GPS ne sert qu'à l'extérieur.
- À faire sur téléphone : écart du 3e repère < 0,5 m dans le bureau éclairé.

## Menu synchro enrichi (Accueil > Sync et Session > Synchro, maître et esclave)
- **Profondeur (LiDAR/ToF)** : capteur présent ou absent (images non enregistrées).
- **Précision horloge** (maître) : esclaves alignés / connectés et incertitude max ; jamais 0 inventé.
- **GPS** : état et précision du dernier point (le maître enregistre aussi `gps.csv` dans son dossier de synchro).
- Le bandeau de connexion et le ping des cartes d'appareil restent en place. Flow : `v176f_synchro_etat.yaml`.

## Non modifié
Modèle Site / Session / visite, rectangle de sélection du Nouveau site.
