# LumiSite Capteur (iOS) — relevé (onglet « Relevé ») et esclave de captation (onglet « Capteur »)

## Onglet « Relevé » (iPad et iPhone)
Saisie du relevé comme sur Android : choix d'un type du catalogue commun (`catalog/lumisite_catalog_2.json`, 99 entrées, lu dans l'application, jamais copié dans le dépôt), pose au doigt sur un plan importé (PDF ou image, échelle réglée par deux points et une distance) ou sur une grille en mètres, fiche objet (niveau, pièce, quantité, état, statut, sous-type, technologie, culot, puissance, température, référence, commentaire), photos rattachées (étiquette, vue), déplacement, suppression et rétablissement par versions (`supersedes`, `deleted`), compteurs par niveau et pièce, partage du dossier de visite (zip scellé, `copies.json`) relu par le code Kotlin. Voir `CONTRAT_CHAMPS.md`.
Sur l'iPhone, l'objet sélectionné est transmis au mode mesure : les images portent son identifiant (`objet_lie`).
Dossiers : `Documents/LumiSiteReleve/ses-…` (visible dans l'app Fichiers).

## Esclave de captation (onglet « Capteur »)

App iPhone / iPad minimale qui **capte et horodate** pendant une visite, au format d'échange D9
(`docs/FORMAT_ECHANGE_CAPTATION.md`). Elle ne fait pas de relevé : c'est un capteur supplémentaire du maître Android.

## Ce qu'elle enregistre
- `imu.accel` (m/s², 100 Hz), `imu.gyro` (rad/s, 100 Hz), `imu.mag` (µT, 50 Hz), `imu.rotation` (quaternion CMAttitude, 100 Hz)
- `gnss` (CoreLocation, précision, âge du fix)
- `audio.file` : WAV 48 kHz mono continu, gardé pour le recalage au bureau
- `audio.chirp_emit` : bouton « Top de synchro » = même chirp que `Chirp.generate` Android (2 → 6 kHz, 60 ms, Hann)

Dossier par visite : `Documents/LumiSite/<date>-<device_id>-<uuid>/` avec `session_header.json`, `captation/<device_id>.000001.jsonl`,
`audio/<device_id>.wav`. Bouton « Partager » = zip (AirDrop, Fichiers, mail). Aussi visible dans l'app Fichiers (« Sur mon iPhone »).
Le nom facultatif, saisi avant la captation, apparaît dans la liste des visites et dans le champ `visit_name` de `session_header.json`.

## Horloge et synchro
- `t_mono_ns` = `CLOCK_UPTIME_RAW` (même base que les horodatages CoreMotion), `time_base` = `kern.bootsessionuuid`.
- `clock_offset_ns` = `null` : jamais inventé. Recalage au bureau : chirps entendus dans les WAV des deux appareils (BeepBeep).
- Pas de Nearby Connections dans cette version (pas d'état de connexion en direct avec le maître). Étape suivante possible :
  échange type NTP sur le réseau Wi-Fi local pour un `clock_offset_ns` provisoire.

## Compiler et installer (sans Mac)
1. Pousser sur une branche `ios/**` : la CI GitHub (`.github/workflows/ios-captation.yml`, runner macOS) produit
   l'artefact `ios-ipa` = `LumiSiteCapteur-<sha>-non-signe.ipa`.
2. Sur le PC Windows : Sideloadly (ou AltStore) + iTunes ; brancher l'iPhone/iPad en USB, glisser l'.ipa, se connecter
   avec son identifiant Apple. Le certificat gratuit dure **7 jours** (réinstaller avant chaque visite), 3 apps au plus.
3. Sur l'appareil : Réglages > Général > VPN et gestion de l'appareil > faire confiance au développeur ; iOS 16+ :
   activer le **Mode développeur** (Réglages > Confidentialité et sécurité).

## Usage terrain
Démarrer la captation, poser l'appareil ou le porter, faire un **top de synchro au début et à la fin** à côté du maître
(qui enregistre aussi), arrêter, partager le zip vers le PC.
