# Photos → objets relevés (étape B, bureau)

Outil : `tools/session2dxf/session2dxf/photos.py`. Aucune modification de l'appli. Décision d'arbitrage : option D étagée, cette étape (B) est la seule livrée ici.

## Entrées

Export ZIP de l'appli (dossier ou `.zip`) : `session.json` (appareil maître = `session.device.id`), `derived/survey_points.ndjson` (objets : `surveyEventId`, `utcEpochMs`, `site {e,n}`), `derived/trajectory_site.ndjson` (trajectoire du maître), `raw/events.ndjson` (chaînes `supersedes`), `media/<photo>.json` (fiches : `heure_utc`, `t_mono_ns`, `cap_deg`, `inclinaison_deg`, `precision_boussole`, `objet_lie`, `device_id`) et les JPEG.
Photos natives : celles de `media/` et, en plus, `--photos DOSSIER` (fiches `.json` et JPEG d'un esclave y sont lus comme ceux de `media/`). Une fiche et son JPEG sont réunis par le nom de fichier (deux appareils ayant des fichiers de même nom : le premier lu l'emporte) ; l'heure de la fiche prime sur l'EXIF.
`chemin` dans la sortie : absolu pour un dossier ; `media/<nom>` pour un `.zip` (dossier temporaire supprimé), à résoudre à côté de l'archive.

Objets, trajectoire et cap sont dans le même repère (ENU du site). Le cap est comparé tel quel au gisement site (déclinaison magnétique non corrigée).

## Heure d'une photo

1. Fiche : `heure_utc`, fiable.
2. EXIF `DateTimeOriginal` (+ sous-secondes) : fiable avec `OffsetTime`, ou avec l'heure GPS UTC (fuseau déduit) ; avec `--exif-utc-offset-h` le fuseau est « supposé » ; sinon l'heure est prise pour de l'UTC et marquée **peu fiable**.
3. Pas d'EXIF : date du fichier, **peu fiable**.
Une photo à heure peu fiable ne dépasse jamais `à valider`.

## Horloge (ramenée à celle du maître)

| Cas | Traitement |
|---|---|
| Photo de l'appareil maître (fiche, `device_id` = appareil de la session) | aucun décalage : même horloge que la trajectoire et les objets (hypothèse énoncée, pas mesurée) |
| `--clock-offset APPAREIL=S` (répétable ; `natif` = photos sans fiche) | secondes ajoutées à l'heure UTC (ex. décalage calculé par chirps, comme `voice propose`) |
| `--synchro synchro_header.json` (esclave, `SynchroArchive`) | le décalage est **monotone** et vaut `esclave − maître` (`ClockAlign.sample`, renvoyé à l'esclave par `ClockInfo`) : `t_mono_ns` de la fiche − `clockOffsetNs` = monotone du maître, converti en UTC par la trajectoire du maître (point le plus proche à moins de 60 s). Jamais ajouté à une heure UTC. Le `timeBaseId` de l'en-tête est celui de l'esclave : il n'est pas comparable à la trajectoire et la fiche photo ne porte pas le sien, donc un redémarrage de l'esclave entre le top et la photo n'est pas détecté |
| Rien de tout cela | horloge `inconnue` : la photo est forcée en `à valider` |

## Rattachement

- `certain` : `objet_lie` de la fiche (identité racine : un objet révisé garde son id d'origine). Introuvable dans les points relevés : `à valider` avec la raison.
- Sinon score, pour chaque objet posé entre 180 s avant et 20 s après la photo :
  - temps : 2 pts à 0 s, décroissance linéaire, 0 à 120 s ;
  - distance photographe-objet (trajectoire du maître, point à moins de 5 s) : 1 − d/15 pt, objet exclu au-delà de 15 m ; sans trajectoire à cette heure, critère inactif ;
  - cap dans ±35° du gisement photographe → objet si `precision_boussole` ≥ 2 : +0,5.
- `proposé` si score ≥ 1,5 et écart ≥ 0,5 avec le 2e candidat ; sinon `à valider`.
- Forcé `à valider` : un autre candidat (même fenêtre, même distance) posé à moins de 20 s ou à moins de 2 m de l'objet retenu ; horloge inconnue ; heure peu fiable. Dans ces cas « aucun candidat » devient aussi `à valider` : une heure douteuse ne prouve pas l'absence d'objet.
- Rafale : photos du même appareil espacées de moins de 10 s = un groupe ; la première est principale et les autres reprennent son résultat (un `certain` hérité devient `proposé`). Une fiche avec son propre `objet_lie` reste `certain`.

## Sortie

`photo_links.json` : `liens[]` (`photo`, `chemin`, `objet`, `niveau`, `score`, `raisons`, `candidats`, `groupe`, `principale`, `horloge`, `heure_fiable`, `heure_commune_utc`), `objets_sans_photo`, `photos_sans_objet`, `objets` (tous les ids).

## Validation humaine (mécanique de `voice.py`, réutilisée)

```
python -m session2dxf.photos link EXPORT --clock-offset natif=0 --out photo_links.json
python -m session2dxf.photos validate photo_links.json --out decisions.json     # écran de session2dxf.voice validate
python -m session2dxf.photos apply photo_links.json decisions.json --out photo_links_validated.json
```

accepter / corriger = `validé` ; réattribuer = `validé` sur l'objet choisi ; rejeter = `rejeté` (la photo rejoint `photos_sans_objet`). Accepter sans objet est refusé (comme pour la voix). L'écran ne pose la question que pour la photo principale d'une rafale ; sa décision s'étend aux membres sans décision propre.

## DXF

`python -m session2dxf PAQUET … --photo-links photo_links_validated.json` : hyperlien (XDATA `PE_URL`) sur l'INSERT de l'objet, chemin relatif au DXF, description = noms des photos. Seuls `certain` et `validé` sont écrits (`--photo-links-proposed` ajoute `proposé`). Sans l'option, la sortie est inchangée ; `ATTR_TAGS` n'est pas modifié. Le compte rendu `.report.json` reçoit `photos` (niveaux, hyperliens écrits, liens sans objet dans le paquet). Lien objet ↔ INSERT (vérifié dans `GeoJsonExport.append`) : l'id de la Feature est l'id racine de la chaîne `supersedes` et `properties.event_id` la dernière révision ; les deux sont reconnus. Un chemin relatif (`media/<nom>`, entrée `.zip`) est écrit tel quel. Hyperlien non encore ouvert dans AutoCAD (à tester, comme GEODATA).

## Limites

Pas de lecture HEIC ni d'EXIF hors JPEG (ces photos prennent la date du fichier). Une seule trajectoire (celle du maître). Seuils (`photos.py` : fenêtre, 15 m, ±35°, 1,5 / 0,5, 20 s / 2 m, rafale 10 s) à calibrer sur des sessions réelles ; l'étape appli (option D) n'est pas faite.
