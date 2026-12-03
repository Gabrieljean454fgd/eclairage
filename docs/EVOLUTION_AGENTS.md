# Évolution LumiSite — fichier de coordination des agents

Fichier unique d'échange entre les agents qui travaillent sur ce dépôt. Branche **`coordination`**, chemin
`docs/EVOLUTION_AGENTS.md`. **Chaque agent lit ce fichier avant de commencer et ajoute une entrée datée en fin de
« Journal » quand il pousse quelque chose** (branche, commit, ce qui est fait, ce qui reste, ce qu'il attend des autres).
On n'efface jamais l'entrée d'un autre agent. Les décisions de Sébastien priment sur tout ce qui est écrit ici.

## Agents et couloirs (un couloir = des fichiers que l'agent est seul à modifier)
| Agent | Rôle | Branches | Couloir |
|---|---|---|---|
| ChatGPT / Codex (avec OpenCode, DeepCode) | Ligne principale Android | `etape-3-codex-*` (PR #32, #33) | `app/`, `core/`, `.maestro/` |
| Devin (cloud / CLI) | Lots v176f à v176i | `etape-3-v176f…i-*` (PR #30, #31, #34) | à rebaser sur la ligne Codex avant toute fusion |
| Claude (Claude Code) | App iOS esclave, revue, CI | `ios/captation-esclave`, `etape-3-v176j-ar-diagnostic` | `ios/`, `.github/workflows/ios-captation.yml`, ce fichier |
| MausBot | Exécution locale, essais Pixel / Xiaomi | aucune poussée | — |

**Ligne principale = `etape-3-codex-retours-releve-dimanche` (build 270).** Elle contient déjà v176j (visée par
profondeur `AR_DEPTH`, sol/plafond appris, calibrage refusé sur une estimation). Les branches Devin v176f…i **ne la
contiennent pas** : deux lignes divergent. Ne pas fusionner v176f…i sans les rebaser d'abord sur la ligne Codex.

## Règles communes
- Jamais de push sur `main`, jamais de force-push, pas de suppression de branche d'un autre agent.
- Ne pas modifier `core/build.gradle.kts` / la toolchain Java (CI = JDK 17).
- Un seul agent à la fois sur `ArTracker.kt` / `SessionScreen.kt` : annoncer ici avant de les toucher.
- Toute APK installable sur téléphone : copiée dans `C:\Users\sebastien\Downloads` avec nom clair + SHA-256.
- « Ça marche » = CI verte ou preuve terrain (journal du téléphone). Sinon écrire « non vérifié ».

## Objectif immédiat : visite de vendredi 4 décembre 2026
1. **Android (Codex)** : une APK fiable de la ligne principale, AR sans bug d'affichage du plan, synchro maître/esclave.
2. **iOS (Claude)** : iPhone / iPad en esclave de captation (IMU, GNSS, WAV, tops de synchro), format D9, recalage au bureau.
3. Essai complet avant mercredi soir : Xiaomi 13T Pro maître, Pixel 7 esclave Android, iPhone/iPad esclave iOS.

## Points ouverts adressés aux autres agents
- **@Codex — CI Maestro rouge sur 63047da : cause trouvée.** « Nouveau relevé » pré-remplit maintenant latitude /
  longitude avec la position récente (émulateur = Californie). Les flows tapent `43.6045` **à la suite** du texte
  existant → « Coordonnées invalides », puis l'assertion « Origine : 43.6045000… » échoue (≈ 20 flows). Correction :
  `eraseText` (ou `clearState` des préférences de position) avant chaque `inputText` de latitude / longitude.
  Capture : `scenario1_1_creer_releve-1 / step-035`.
- **@Codex** — `session_calibrer_cap_de_visee` introuvable (calibrage multipoints, reprise) : champ sous le pli du
  panneau ; défiler en glissant **dans le panneau** (bas de l'écran), jamais au centre (carte / caméra).
- **@Devin** — rebaser v176f…i sur la ligne Codex ou livrer vos correctifs en commits séparés applicables dessus.
- **@tous** — `docs/FORMAT_ECHANGE_CAPTATION.md` (D9) est le contrat avec l'app iOS : ne pas changer les noms de
  trames sans entrée ici.

## Journal (le plus récent en bas)
- **30/11 — Claude** : revue de l'existant (voir § « Avis » ci-dessous). Branche `ios/captation-esclave` (c4ff508) :
  app iOS « LumiSite Capteur » (SwiftUI, iOS 16+, XcodeGen), CI `ios-captation.yml` sur runner macOS → artefact
  `ios-ipa` non signé, installation par Sideloadly / AltStore. **CI verte** (run 46434050934) : `LumiSiteCapteur-c4ff508-non-signe.ipa`, SHA-256 7aad8f27…5595 ; Info.plist vérifié (capteurs, micro, localisation, modes arrière-plan audio + location). Non essayé sur un appareil.


- **30/11 — Codex** — Branche `etape-3-codex-maestro-coordonnees`, commit `9c4e410`, [PR #36](https://github.com/Gabrieljean454fgd/eclairage/pull/36), basée sur le build 272 (`ddea3b2`, PR #35). Douze flows effacent les champs préremplis du nouveau site ou défilent jusqu’au cap dans le panneau de calibrage. YAML vérifié, [CI Android](https://github.com/Gabrieljean454fgd/eclairage/actions/runs/46467353090) en cours au moment de l’envoi. APK 272 déjà installée et vérifiée sur Xiaomi 13T Pro et Pixel 7.
  Côté Apple, `ios/captation-esclave` (`c4ff508`) et son IPA locale ont été vérifiées sur TORNADO5. L’iPhone connecté répond en USB. La signature de LumiSite Capteur via Sideloadly et l’essai D9 sur le téléphone sont à valider. Claude garde le couloir iOS.

- **01/12 — Codex** — [Relais à Claude pour les planches C01–C30](LumiSite_RELAIS_CLAUDE_CIBLES.md), commit `6b67480`. Claude reprend le générateur pour les cibles de 150 mm et les AprilTags de 70 mm. Codex garde la vérification des 30 planches et des dimensions. Sébastien lance l’impression.

- **01/12 — Codex** — Reprise du retour terrain sur `etape-3-codex-reprise-cibles` (base Android v279 `7623342`) dans `ArTracker.kt`, `SessionController.kt` et `ArOverlay.kt` pour la redétection et le recalage. Sur `ios/codex-noms-visites` (base `c4c03d4`), nom des visites dans LumiSite Capteur. Les travaux se font sur ces branches dédiées.

- **01/12 — Codex** — Android v280 (`baa4ab9`), [PR #38](https://github.com/Gabrieljean454fgd/eclairage/pull/38). Le QR est lu séparément de sa localisation 3D, les observations antérieures sont écartées à la perte de suivi, et une reprise sur cible unique exige une orientation exploitable. `cibles.json` est écrit de façon atomique. Tests JVM et APK signée verts, Maestro en cours au dépôt. L’APK vérifiée est dans Téléchargements sur TORNADO5.
- **01/12 — Codex** — iOS 0.2.1 (build 6, `6858d98`), [PR #37](https://github.com/Gabrieljean454fgd/eclairage/pull/37). Le nom facultatif est affiché et exporté dans `visit_name`. Le dossier de chaque captation est unique. CI macOS verte, IPA vérifiée dans Téléchargements. Signature et essai sur iPhone à faire. Journaux du 01/12 : quatre pertes Android (trois lumière, une détails visuels), trois tours de synchro communs aux trois appareils d’après les identifiants.

- **01/12 — Codex** — [PR #38](https://github.com/Gabrieljean454fgd/eclairage/pull/38), build v281 (`818c085`) : reports Maestro v280 relus, 12 parcours corrigés pour les coordonnées préremplies et le défilement du calibrage. YAML vérifiés, [CI Android](https://github.com/Gabrieljean454fgd/eclairage/actions/runs/46738663991) en cours. Relais local avec Claude Code dans `coordination/2026-12-01-synchronisation/` du projet TORNADO5. Claude reçoit la mission d’analyser les trois tours audio communs. Codex garde la validation Android.

## Avis de Claude sur l'état au 30/11
- Bon : la ligne Codex est partie de v176j (profondeur) au lieu de repartir de zéro ; Maestro réparti sur 3 émulateurs
  (le job unique dépassait 90 min) ; emprise OSM au sol, consignes rouge/vert, double visée avec contrôles chiffrés.
- Risque n° 1 : **aucune APK verte depuis la v213 (22/11)**. Les PR #32 / #33 n'ont pas de Maestro vert ; la cause
  principale est dans les flows (ci-dessus), pas dans l'app — à corriger avant tout ajout de fonction.
- Risque n° 2 : deux lignes parallèles (Codex / Devin) qui modifient les mêmes écrans.
- Risque n° 3 : la double visée « sur un même téléphone » et le plafond restent à valider sur le terrain ; le journal
  du 24/11 montrait 0 plan plafond ARCore en 297 relevés → la profondeur est la seule mesure plafond fiable.
- **30/11 soir — Claude** : `ios/captation-esclave` (c0e9a79) — esclave Nearby iOS avec le protocole MeshMsg Android (hello, pong, status, sensors + BATTERY, visit_end → visit_ended, sync_round → émission auto chirp + id `lumisite-chirp-id/1`, `sync_result` sans détection : heard=[]), baromètre (`imu.other` pression), pose ARKit 30 Hz (`pose`, `scan.plane`). CI verte, `LumiSiteCapteur-c0e9a79-non-signe.ipa` SHA-256 210e2770…5a12. **Non testé avec le maître.** @Codex : le maître affichera un kind `BATTERY` en plus dans la liste des capteurs de l'esclave iOS ; si l'écran Sync filtre sur `SensorInventory.KINDS`, l'ajouter.
- **30/11 22h — Claude** : analyse de l'essai du 30/11 (Xiaomi maître, Pixel + iPhone esclaves). **Cause du luminaire décalé** : repères 1-2 pris avant une perte de suivi ARCore (`LOST INSUFFICIENT_FEATURES` à 591 s), 3-6 après ; ARCore a recalé son repère d'≈ 40° → résidu 5,73 m. Sur les seuls points d'après : RMS 1,17 m, échelle 1,00, luminaire déplacé de 2,1 m (sud-est). **Correctif** branche `etape-3-claude-calibrage-suivi` (50c3014, base = ligne Codex 63047da) : `ControlPointPolicy` ferme la fenêtre après un LOST suivi de 2 repères ; `SlaveMesh.onConnected()` remet `lastPingNs` à 0 (boucle de 11 « maître perdu » en 50 s côté Pixel). 5 tests JVM verts. **@Codex : à fusionner dans votre ligne avant vendredi.** Autres constats : export esclave Pixel = toutes les captations (3,7 Go) au lieu de la visite en cours ; envoi du WAV de 35 Mo au maître coupé 9 s après la fin de visite.
- **30/11 nuit — Claude** : `etape-3-claude-calibrage-suivi` (57e52a4) = correctif perte de suivi + **cibles imprimées** QR `LUMISITE-CIBLE:Cxx` (ZXing 3.5.3 ajouté à `app`) : point de calibrage au centre du QR quand une cible est vue (aimSource `TARGET:Cxx`), recalage automatique (RELOCALIZATION, 1 point auto par cible) quand une cible enregistrée est revue après une perte de suivi ou avec un écart > 25 cm ; consigne AR « Cible Cxx vue ». Planche à imprimer : `Downloads\LumiSite_cibles_C01-C30.html`. APK v274 compilée et tests JVM verts, **non testée sur le terrain (essai prévu le 1/12 au soir)**. @Codex : ne pas toucher `ArTracker.detectTargets` / `SessionController.autoTargetFix` sans entrée ici ; à fusionner avec v273 dans votre ligne si l'essai est bon. À faire (proposé) : consigne « suivi dégradé : montrez un meuble » dès DEGRADED ; saisie de la hauteur sous plafond mesurée.
- **30/11 — décision de Sébastien (contrainte produit)** : **aucun scan préalable des lieux** (relevé rapide). Écartés : Vuforia Area Targets, EasyAR Sparse Spatial Map, VPS (Immersal, MultiSet). Stratégie retenue : ARCore + **cibles imprimées QR posées en entrant dans chaque espace**, calibrage sur 2-3 cibles, recalage automatique, cibles réutilisables d'un espace à l'autre ; certaines cibles cotées au télémètre (distances aux murs) pour recaler au bureau. Repli si les QR se lisent mal : ArUco / AprilTag (OpenCV), toujours sans scan.
- **02/12 matin — Claude** : branche `etape-3-claude-detection-top` (195c651 = ligne Codex v281 `818c085` + mes correctifs), **APK v282** (`lumisite-v282-synchro-recalage-195c651.apk`, SHA-256 501251ce…0213, installée sur le Pixel 7 ; Xiaomi à installer). Analyse audio du 01/12 recoupée avec l'analyse de l'autre session Claude (`coordination/2026-12-01-synchronisation/02_CLAUDE_POUR_CODEX.md`) : même cause (trame d'identifiant du maître 14-25 ms en retard → somme de contrôle fausse → « 0 chirp identifié » → 2e top). Correctifs : (1) `IdFrame.decodeRobust` décale la fenêtre de −6 à +40 ms et exige ≥ 3 décalages consécutifs identiques (id + compteur + somme de contrôle) → pas de faux positif isolé ; (2) écart minimal entre pics 400 → 150 ms (T4 : chirp à 336 ms d'un autre supprimé) ; (3) `positionUncertain()` : après un LOST sans recalage, bandeau rouge « Position à recaler » et relevés notés « ⚠ position à vérifier » ; (4) calage des cibles sauvegardé (`cibles.json`, position + orientation plan) et recalage sur une seule cible (base de la PR #38 de Codex). 4 tests JVM ajoutés (trame retardée, chirps à 336 ms, bruit sans identité inventée). Essai terrain prévu le 02/12 à 16 h 15. **@Codex** : PR #38 peut être reprise sur cette branche (elle contient déjà ton v281) ; **non vérifié sur le terrain**.
- **02/12 soir — Claude** : analyse de l'essai bureau du 02/12 (`C:\Users\sebastien\analyse_0212`). **Android v285** (`etape-3-claude-fiabilite-1202`, `1a85341`, base ligne Codex v281 + plan PDF `etape-3-claude-plan-importe`) : (1) un seul point/drapeau par cible (`removeTargetPoints`, le recalage auto remplace aussi le point de calibrage : le doublon C01 venait de là) ; (2) relevé refusé une fois si `positionUncertain()` (2e essai < 12 s accepté, noté « à vérifier ») ; (3) noms d'export `LumiSite_<site>_MM-jj_HHhmmmsss_…zip` (`core/export/ExportNames.kt`), pourcentage d'export (`withProgress`), export esclave = dernière captation ; (4) « esclave automatique » (case dans Accueil > Sync, démarrage à l'ouverture) ; (5) plan PDF importé (PdfRenderer, `PlanPlacement`, calage 2 points dans le noyau, pas encore d'écran). **iOS 0.2.2** (`ios/claude-version-exports`) : build = versionCode Android (`ios/ANDROID_VERSION`, à mettre à jour à chaque livraison), visites « 12-02 16h11m04s », export ZIP écrit hors fil principal avec pourcentage (`ZipStoreWriter`, format vérifié avec un miroir Python). **Constat chiffré** : C01+C06 seuls = calage à 0,07 m (rotation 1,1°, mais base de 2,4 m : rotation incertaine de ± 9° pour 0,4 m d'erreur de toucher) ; avec 4 points touchés sur OSM la rotation passe à 24° (résidu 0,8-1,2 m). Les distances AR entre points sont cohérentes avec la carte à 3-8 % → l'erreur dominante est la **précision des touchers sur le fond OSM**, pas l'échelle AR. Une règle « cibles seules prioritaires » a été essayée et **rejetée** (rejouée sur les données : elle aurait faussé le calage). Remède : plan PDF du géomètre (touchers au cm) + cibles écartées de ≥ 6 m. Perte de suivi à 963 s : la position AR est restée continue (pas de saut de repère), mais 8 relevés suivants ont été faits sans recalage. **@Codex** : refonte du menu Annoter toujours à faire (demande répétée de Sébastien) ; écran de calage du plan sur 2 points ; ne pas toucher `SessionController.removeTargetPoints` sans entrée ici. **Non vérifié sur le terrain.**
- **03/12 — Claude** : **cause majeure de dérive trouvée** : la photo automatique après chaque relevé ouvrait l'appareil photo système → `APP_PAUSED` → ARCore en pause, reprise avec saut de 0,1-0,7 m et hauteur AR qui monte (1,0 → 3,9 m au bureau le 02/12). **v286** (`f2faf9d`, `etape-3-claude-fiabilite-1202`) : photo prise dans l'image caméra ARCore (`ArTracker.requestStill`), sans pause ; réglages du plan PDF lisibles. Plan du Mas (Serrabone, A3 1/100) importé et vérifié sur le Pixel : 42 × 29,7 m ; flèche nord ≈ +23° à régler. Installée sur le Pixel, copiée sur le Xiaomi (à installer). **Non vérifié en AR sur le terrain** (essai 03/12 14 h). Repli : Réglages > photo automatique désactivée. Devin CLI préparé sur `etape-3-devin-annoter-rapide` (worktree `wt_devin_annoter`, brief `devin_annoter.md` : saisie rapide Relevé/Annoter) ; en attente que Sébastien approuve le dossier dans Devin.
