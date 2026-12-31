# LumiSite Capteur (iOS) — relevé et esclave de captation (version Apple 0.5.0, bulle 320)

## Structure (calquée sur Android)
Accueil : « Nouveau relevé / Réglages / Sync », thème ☀ ☾ ● en haut à droite, liste des relevés avec « ⇪ Exporter ».
Nouveau site : carte OpenStreetMap, nom repris de la ville, recherche d'adresse (Nominatim), coordonnées, rectangle élastique.
Relevé ouvert : plan / fond OSM / grille, mini-menu sur la carte (Déplacer, Dupliquer, Supprimer, Fermer), barre d'actions
Synchro · Calibrer · Relevé · Annoter · Recaler · Export · Terminer. L'écran « Capteur » (captation, ARKit, LiDAR) s'ouvre depuis Sync et Réglages.
Pas encore : calibrage et recalage (attendent la stabilisation côté Android : le panneau le dit), contours OSM du rectangle, tracé libre,
placement du plan PDF sur la carte (le plan reste dans son repère en mètres), rôle maître de la synchro (Apple = esclave seulement).
Tuiles OSM : User-Agent propre, cache disque, attribution affichée (politique d'usage d'OpenStreetMap).

## Outil de test d'interface (équivalent de Maestro)
Parcours XCUITest (`ios/LumiSiteUITests/ParcoursTests.swift`) rejoués par la CI « iOS captures d'écran (iPad et iPhone) »
(`.github/workflows/ios-captures.yml`) dans le simulateur iPad ET iPhone : l'appli est lancée avec `-uitest` (pas de synchro Nearby ni de
position réelle, plan PDF synthétique `UITestMode`), chaque étape appelle `shot("nom")` qui joint une capture au résultat et l'écrit dans
`/tmp/lumi_shots`. Artefacts `captures-iPad` et `captures-iPhone` : `parcours/<parcours>/NN_etape.png`, `xcresult/`, `test.log`, `resume.txt`.
Lecture locale (Windows) : `bash C:\Users\sebastien\analyse_0412\ios_captures.sh [copie git] [dossier] [minutes] [--lancer]` attend la CI du
commit courant, télécharge les captures dans `analyse_0412\ios_captures\<date>_<sha7>\{iPad,iPhone}` et liste les échecs ; ouvrir les PNG avec Read.
Ajouter un parcours : une méthode `test…` dans `ParcoursTests`, identifiants d'accessibilité (`accessibilityIdentifier`, mêmes noms que les testTag d'Android),
`shot("étape")` après chaque action. Version sur appareil réel (WebDriverAgent, `iphone-bridge`) : plus tard, elle demande l'identifiant Apple.

## Relevé
Saisie du relevé comme sur Android : choix d'un type du catalogue commun (`catalog/lumisite_catalog_2.json`, 99 entrées, lu dans l'application, jamais copié dans le dépôt), pose au doigt sur un plan importé (PDF ou image, échelle réglée par deux points et une distance) ou sur une grille en mètres, fiche objet (niveau, pièce, quantité, état, statut, sous-type, technologie, culot, puissance, température, référence, commentaire), photos rattachées (étiquette, vue), déplacement, suppression et rétablissement par versions (`supersedes`, `deleted`), compteurs par niveau et pièce, partage du dossier de visite (zip scellé, `copies.json`) relu par le code Kotlin. Voir `CONTRAT_CHAMPS.md`.
Sur l'iPhone, l'objet sélectionné est transmis au mode mesure : les images portent son identifiant (`objet_lie`).
Dossiers : `Documents/LumiSiteReleve/ses-…` (visible dans l'app Fichiers).
Carte : toucher un objet ou une forme ouvre le mini-menu (Déplacer, Dupliquer, Texte, Supprimer avec confirmation « Supprimer ? / Garder », Fermer ; identifiants `carte_menu_*`, `carte_mini_menu`) ; appui long sur la carte : « Ajouter ici » (`carte_menu_ajout_*`). Les modifications de formes sont des événements `shape` avec `supersedes`. Le panneau fait au plus 45 % de la largeur (iPad) avec « Plein » et « Replier ». Synchro : `hello` annonce `proto: 2` (`MeshWire`).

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


## Esclave de synchro complet (T3, tranche 1)

- **Top de synchro** : à la réception de `sync_round`, l'appareil écoute `windowMs` (prise `AVAudioEngine`, instants pris sur l'horloge matérielle des tampons), émet son chirp + identifiant à un instant aléatoire de la fenêtre, détecte les chirps (`MultiChirp`, port de `Sync.kt` dans `LumiSiteCore/ChirpId.swift`) hors du fil principal et renvoie **un** `sync_result` à la fin de la fenêtre (`heard` = chirps identifiés, `error` si le tour échoue). L'identifiant acoustique est `IdFrame.idOf` (même valeur qu'Android, fixture `fixtures/sync/ids.json`).
- **Média** : à l'arrêt d'une capture demandée par le maître, le WAV continu est annoncé par `media` (`payloadId`, `sha256`, instants en ns de l'appareil) puis envoyé en charge utile FILE ; `visit_ended` n'est envoyé qu'une fois les envois terminés ou abandonnés (l'audio reste alors sur l'appareil).
- **Archive** : `Documents/Synchro/<horodatage>-<appareil>/` (`synchro_header.json`, `synchro.ndjson`, `capteurs.csv`), même format que `SynchroArchive.kt` ; reprise si le dossier n'est pas marqué « synchro arrêtée » (moins de 12 h). Relue par `SynchroArchive.open` d'Android en CI.
- **CI** : le mode `-uitest` propose « Simuler un maître (test) » (`ScriptedMaster`) : une séance complète rejouée par le même chemin que Nearby, avec des chirps synthétiques. Cela prouve le protocole, la détection et l'archive ; **pas** la propagation du son entre deux téléphones ni le transfert de fichier Nearby vers un maître Android, non vérifiés sur appareil.

## Maître de synchro, niveau A (T3, tranche 2)

- **Rôles** : l'écran Sync propose « Saisie (maître) » et « Captation-synchro (esclave) » comme Android ; l'appareil démarre esclave en attente d'un maître. Touchez « Saisie (maître) » pour diriger : l'esclave Nearby s'arrête (une seule radio à la fois), « Arrêter la synchro » ramène l'appareil esclave.
- **Maître** (`NearbyMaster`, décisions dans `LumiSiteCore/MasterMesh.swift`, port de `MasterMesh`, `ClockAlign`, `SyncRoundCalc`, `Peer`, `SyncDisplay` d'Android) : annonce le service `app.lumisite.synchro` (P2P_STAR), accepte les esclaves, ping toutes les 5 s (alignement à partir de 3 échantillons, ± demi aller-retour), marque « perdu » après 15 s de silence, démarre / arrête la capture des esclaves, lance un top (fenêtre 12 s : le maître écoute et émet aussi, calcul BeepBeep par esclave) et range les médias reçus dans `Documents/Synchro/<horodatage>-<appareil>/media/` (SHA-256 vérifié, étiquette `.json` comme Android).
- **Écran** : bandeau de connexion, résumé « k/N synchronisé(s) », « Scène active », et pour chaque esclave les quatre états séparés (connexion, alignement temporel, capture, repère spatial) plus ping, dernier message, top et capteurs. L'esclave affiche les mêmes quatre lignes.
- **CI** : en mode `-uitest`, « Saisie (maître) » démarre avec un esclave simulé (« Esclave simulé (CI) », horloge décalée de 2,5 ms) qui répond par le même chemin que Nearby ; le top rend un décalage de 2,5 ms.
- **Hors niveau A** : partage du site et des cibles (niveau B), lien avec la visite ouverte du relevé (`visit_bind` / `visit_end`), enregistrement audio continu du maître. **Non vérifié sur appareil** : annonce et acceptation Nearby avec un esclave Android réel, micro réel du maître, propagation du son, réception d'un fichier FILE.
- **Pose en série, contrôle avant départ, numéro de point** : port Swift du core Android (`SerialPlacement`, `PreDepartureCheck`, `PointNumbers`) rejoué sur les fixtures communes `fixtures/serie_ab.json`, `controle_depart.json`, `numero_point.json` (copiées du commit 596d715). Pas encore d écran.
- **`details.numero_point`** : texte libre facultatif (contrat commun Android / Apple, validé le 26/12). Contrôle de dérive des fixtures : `ios/verifier_fixtures.sh` (job `derive-fixtures`), copies iOS comparées aux empreintes enregistrées et à la branche Android publiée.
- **En-tête fixe (Retour + titre)** : sur Nouveau site, Réglages et Sync, le bouton de retour et le titre sont hors du `ScrollView` (`FixedHeader`, `safeAreaInset` en haut) et restent entiers quand la page défile sous le clavier (le rognage vu sur iPhone venait du défilement, pas d une marge). Décision de Sébastien du 31/12 ; le test ne remonte plus la page avant les captures.
- **Pose en série, de A à B** (demande de Sébastien du 31/12, maquette `docs/maquettes/pose_en_serie` et écran Android 11e0316) : section repliée « Pose en série, de A à B » dans l'onglet Relever (`SerieAB.swift`, `ReleveStore`). A puis B par deux appuis sur le plan (« Refaire A / B »), modes nombre (2–200) et écart (≥ 0,3 m), trait A–B et résumé chiffré, 4 refus, case de numérotation automatique (P09, P10…), un seul geste « ↩ Annuler » avec la boîte « Retirer les n objets de la série ? » (Garder / Retirer les n) puis « Refaire ». Les textes viennent de `SerialTexts` (copie de `SerialTexts.kt`, testée). La demande de photo unique est la fiche du dernier objet (sélectionné après la pose). `detailsForSeries` ne copie plus `numero_point` (comme Android).


