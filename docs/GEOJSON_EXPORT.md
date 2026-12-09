# Paquet d'export GeoJSON LumiSite (`lumisite-geojson-export` 1.0.0)

Format d'échange avec l'outil de bureau. **L'appli n'écrit pas de DXF** (D1) : le DXF/DWG est produit au bureau (D3).

## Arborescence

```
LumiSite_<project_id>/
  manifest.json                          schema, schema_version, project_id, catalog_version, devices[], sessions[], files[{path, bytes, sha256}]
  catalog/equipment_catalog.json
  sessions/<device_id>/<session_id>.geojsonl      GeoJSONSeq (RFC 8142), une Feature par ligne
  sessions/<device_id>/<session_id>.frames.json   origine du site (WGS84), calibrations, recalages, synchros
  photos/<device_id>/<session_id>/<photo_id>.jpg  (fichiers séparés, jamais en base64)
  raw/<device_id>/<session_id>.zip                export lumisite.session inchangé (relisible par SessionImporter)
  refs/osm_source.json                            réponses OSM brutes datées (si le site en a)
```

Le ZIP est en mode « store » (sans recompression) et contient le dossier `LumiSite_<project_id>/`.

## Écriture pendant la session

`<session>/features.geojsonl` est écrit en ajout pendant le relevé, avec un fsync après chaque objet.
Une correction ou une suppression ajoute une ligne avec le **même `id`**, `rev + 1` et `op = update | delete`. Les lignes précédentes ne sont jamais réécrites.
Le lecteur ignore une dernière ligne tronquée (appli tuée) et la signale (`sessions[].truncated_lines`).
L'état courant d'un objet est sa ligne de plus haute `rev` ; un objet dont la dernière `op` vaut `delete` est retiré.
Les sessions au format 0.1, sans fichier vivant, sont reconstituées à partir de `events.ndjson`.

## Feature

- `geometry` : `Point` [lon, lat] WGS84 (RFC 7946, sans membre `crs`) ; `null` si la position absolue est inconnue, ou si l'objet est supprimé.
- `properties.local` : `{frame_id: "site", x, y, z}` en mètres (X est, Y nord, Z haut, origine du site). **Lambert 93 n'est pas écrit par l'appli** (D8).
- Propriétés obligatoires : `rev, op, kind, block_name, catalog_version, layer ("RES - Elec"), status, local, accuracy {sigma_xy_m, sigma_z_m, method}, time {captured_utc, device_monotonic_ns, clock_offset_ms, clock_sigma_ms, sync_ref}, device_id, session_id, operator`.
- Facultatives : `aim, height_m, height_ref, details, label, note, voice_notes[], photos[], registration, duplicate_of, supersedes` ; `event_id` = identifiant de l'événement du journal.

Schéma : [`lumisite-feature.schema.json`](lumisite-feature.schema.json) (JSON Schema draft-07).

## Formes, annotations et zones (lot 7)

`kind` = `shape` | `annotation` | `zone`. `geometry` : `Polygon` (rectangle, cercle à 32 côtés, polygone), `LineString` (ligne, polyligne, flèche) ou `Point` (annotation), en WGS84.
`properties.local = {frame_id, points: [[x, y, z]…], radius_m?}` en mètres. Autres propriétés : `shape, label, note, annotation_type, style, attached_to`.
Les photos sont dans `photos/` avec `role` ; les notes vocales sont dans `audio/` et listées dans `voice_notes[] {path, sha256, start_utc, device_monotonic_ns}`.
Le schéma JSON publié ne couvre que les Features `equipment`.

## État actuel (lot 6)

- `status` vaut `existant` tant que l'appli ne propose pas de choix (lot 7).
- `sigma_xy_m`, `sigma_z_m` et les champs d'horloge valent `null` : l'appli ne connaît pas ces valeurs et n'en invente pas. `accuracy.method` contient la source de la position (`AR_POSE`, `MANUAL_MAP`, `MANUAL_EDIT`).
- Les identifiants sont ceux du journal (`srv-xxxxxxxx-xxxx`), pas des UUID v7.
- `operator` vaut `null` (aucune saisie d'opérateur).

## Paquet v6 (08/11) — chemins dans l'export ZIP de session

- Dans `releves.geojson` de l'export ZIP, `photos[].path` et `voice_notes[].path` désignent l'entrée du ZIP : `media/<nom>` (avant : chemin interne de la session, introuvable dans le ZIP).
- À côté de chaque photo, `media/<photo>.json` (sidecar) reprend la photo, son SHA-256, son rôle et les tags métier du relevé (catégorie, type, propriétés). Les EXIF (GPS, orientation, date) restent dans le JPEG.
- Les enregistrements de synchro `sync_*.wav` présents dans la session sont exportés dans `media/`.
- Les segments encore ouverts (session non terminée) sont exportés jusqu'à leur dernière ligne complète, et signalés dans les notes du manifeste ; ils ne sont plus exclus silencieusement.

## v176f F2 — `releves.geojson` de l'export ZIP de session (JOSM/QGIS)

Le `releves.geojson` du ZIP de session (pas le `.geojsonl` du paquet bureau) gagne :

- **Repères de calibrage** : une Feature `Point` par point actif de `control_point` du journal, `id = "cp-<event_id>"`, `properties.name` = étiquette (« Calibrage 1 », « Recalage 2 », « Contrôle »…), `properties."lumisite:kind" = "control_point"`, `lumisite:role` = `CALIBRATION`/`RELOCALIZATION`, `lumisite:statut` = retenu / rejeté / ancre / contrôle / en attente / session précédente, `lumisite:residu_m` = écart résidu. `properties.accuracy.sigma_xy_m` = ce résidu ; la qualité (`lumisite:qualite` et le libellé) suit les seuils de `CalibrationQuality` : bon ≤ 0,5 m, moyen ≤ 1 m, insuffisant au-delà. `marker-symbol = "flag"`, `marker-color = "#FF8C00"` (style JOSM). Les repères d'un épisode AR précédent (après reprise) sont « session précédente » sans résidu.
- **Propriétés plates** sur toutes les Features : `name` (note du relevé sinon famille, ou `label` pour les formes) et `lumisite:kind|code|methode|qualite|hauteur|residu_m`. `lumisite:code` = nom de bloc catalogue en attendant les codes `LS_*`. Pour un équipement positionné par AR, `accuracy.sigma_xy_m` = résidu RMS de la calibration qui l'a positionné (`null` pour les points carte et les recalages).
- Le résidu des repères est recalculé à l'export depuis le journal (visée/pose enregistrée) ; l'app affine en direct avec les ancres ARCore, qui ne sont pas journalisées — voir `docs/LOCAL_EXPORT_ZIP.md`.

## Capture AR et conditions de visée (v318)

Chaque Feature `equipment` peut porter, tous facultatifs : `cap_deg` (cap de la caméra, degrés depuis le nord), `inclinaison_deg` (négatif = vers le bas), `visee` (`precision_boussole`, `distance_visee_m`, `hauteur_camera_m`, `pose_t_ns`) et, quand la position finale résulte d une correction faite après une saisie par la réalité augmentée, `capture_ar` (`event_id`, `position_source`, `captured_utc`, `local`) : la position AR d origine reste exportée à côté de la position finale. `sigma_xy_m` reste null (sens à décider).
