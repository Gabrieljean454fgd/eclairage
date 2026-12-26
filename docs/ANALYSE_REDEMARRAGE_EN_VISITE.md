# Analyse : que devient le calibrage AR quand l'appli est tuée ou redémarrée en cours de visite (26/12/2026)

**Statut : analyse par lecture du code (`SessionController`, `ControlPointPolicy`, `TrajectoryCorrector`, `SessionScreen`), pour arbitrage. Aucune modification de code. Aucune donnée de chantier dans ce texte.**
Constat de départ (rejeu d'un diagnostic réel, hors dépôt) : un redémarrage de l'appli en cours de relevé a fait perdre le calibrage AR ; la majorité des objets posés ensuite l'ont été à la carte, sans AR.

## 1. Ce qui est persisté sur le disque
- Le **journal de session** (append-only) : relevés, points de contrôle (`ControlPointEvent`, avec leur observation : pose AR au moment du point et point du site), relocalisations, changements d'état du suivi, positions de poses, notes, photos.
- La **table des cibles du site** (réseau de cibles) et le plan : ils vivent côté site, pas côté repère AR.
- À la reprise, `SessionReader` relit tout ça ; le journal contient donc tout l'historique du calibrage **exprimé dans l'ancien repère AR**.

## 2. Ce qui n'est PAS persisté
- Le **repère ARCore lui-même** : une session ARCore neuve démarre avec un repère neuf (origine et orientation différentes). ARCore ne sait pas le restituer après la mort du processus.
- Les **ancres ARCore** (drapeaux, luminaires, ancres de groupe) : elles n'existent que dans la session ARCore vivante. Elles sont recréées par `restoreAnchors` *depuis le segment actif*, donc seulement si un calibrage valable existe dans le nouveau repère.
- L'état en mémoire : cible vue, `carryPendingNs`, drapeaux masqués, point carte choisi, etc.

## 3. Ce qui se passe à la reprise (code actuel)
1. `SessionController` relit le journal et ajoute un événement `TimeBaseAdded` (« session resumed »). Par règle (`ControlPointPolicy.windowStart`), **il ferme la fenêtre des points de contrôle** : les points d'avant passent en « session précédente » et ne pilotent plus le calcul.
2. `activeSegment()` devient `null` : il n'y a plus de transformation repère AR → site tant qu'aucun nouveau point n'est pris. `needsReposition()` vaut vrai.
3. Il y a deux sorties :
   - **Cible vue** : `autoTargetFix` recale seul (cas `reopened`) si la cible est connue du réseau. Il suffit de cadrer une cible.
   - **Sinon** : l'utilisateur doit toucher 2 points déjà calibrés (« Recaler sur 2 repères », 1 point = calage approximatif translation + cap).
4. **Ce que voit l'utilisateur** : un bandeau persistant « Position du téléphone perdue à la fermeture. Touchez 2 points déjà calibrés pour reprendre. » avec le nombre de relevés, le nombre de points de la session précédente, et les boutons « Calibrer » et « Recaler sur 2 repères ». Dans Relever : « Position du téléphone perdue à la fermeture : relevé par point visé AR impossible. Touchez la carte, ou Calibrer… ».
5. **Pendant ce temps**, l'AR est bloqué pour le relevé (`arBlocked`) : le panneau Relever passe automatiquement en mode « point sur la carte » (`useMap`). Tout objet posé l'est alors à la carte, **sans AR**, sans message supplémentaire à chaque pose.

## 4. Pourquoi 58 objets sur 75 se sont retrouvés sans AR (hypothèse la plus probable)
Le bandeau existe, mais rien n'oblige à recaler : le relevé à la carte continue de fonctionner et paraît normal. Le bandeau est discret (texte `bodySmall`), le texte parle de « 2 points déjà calibrés » (jargon), et il ne mentionne ni les cibles ni le fait que **chaque objet posé à la carte perd la précision AR**. Si le téléphone redémarre plusieurs fois, ou si aucune cible n'est à portée, l'utilisateur garde la carte. À vérifier dans le journal réel : le nombre de `TimeBaseAdded` et le délai avant le premier point de contrôle qui suit chacun.

## 5. Piste A : restaurer le repère depuis le disque
Idée : persister, périodiquement et à chaque point de contrôle, la transformation active et les ancres utiles, pour réappliquer après le redémarrage.
- **Limite technique de fond** : le repère ARCore d'une nouvelle session est sans rapport avec l'ancien. Persister la transformation ne sert à rien sans **relocaliser** la nouvelle session dans l'ancienne, ce qu'ARCore ne fait pas (pas d'ancres persistantes locales ; Cloud Anchors demandent le réseau et un compte, hors périmètre).
- Il faudrait donc de toute façon **une observation dans le nouveau repère** (cible, ou 2 points) pour calculer la nouvelle transformation. La persistance ne ferait gagner que le *chargement* des ancres et le *cap* provisoire.
- **Coût** : élevé et incertain (stockage d'un état dérivé, invalidation, cohérence avec le journal append-only, tests sur appareil). Gain : faible tant qu'une cible ou 2 points restent nécessaires. **Déconseillée seule.**

## 6. Piste B : invitation claire à recaler avec les cibles
Idée : accepter que le recalage est inévitable, et le rendre évident et rapide.
- À la reprise (et seulement si un calibrage existait) : écran ou bandeau **plein et net** : « L'appli a redémarré : le repère AR est perdu. Montrez une cible au téléphone pour reprendre (quelques secondes). » avec bouton « Chercher une cible » et, en repli, « Recaler sur 2 repères ».
- Tant que non recalé, **chaque pose à la carte affiche une mention** : « Position à la carte, sans AR (précision réduite) », et le journal garde `positionSource = MANUAL_MAP` (déjà le cas). Compteur visible : « 12 objets posés sans AR depuis le redémarrage ».
- Aide à la reprise : si une cible est connue (réseau du site), `autoTargetFix` fait déjà le recalage seul ; il faut surtout **le dire** et guider le cadrage (message `guideAim` existant).
- **Coût** : faible à moyen (textes, un bandeau en première ligne, un compteur depuis le dernier `TimeBaseAdded`, scénario Maestro). Aucun changement du calcul ni du journal. À valider visuellement par Sébastien (maquette d'abord).
- **Complément peu coûteux** : au redémarrage, ne pas couper automatiquement l'AR du panneau Relever sans le dire ; garder le choix à l'utilisateur avec le message ci-dessus.

## 7. Recommandation
Piste **B** d'abord (coût faible, gain direct sur le constat), après maquette du bandeau et des textes. Piste A abandonnée sauf si une technique de relocalisation locale apparaît. Pour mesurer l'efficacité de B, journaliser (diagnostic seul) le délai entre chaque `TimeBaseAdded` et le premier point de contrôle suivant.

## 8. À vérifier avant de trancher (non vérifié ici)
- Combien de reprises dans la visite concernée, et le délai avant recalage après chacune (journal réel, sur TORNADO5 seulement).
- Si l'appli a été tuée par le système (mémoire, économie d'énergie) ou fermée par l'utilisateur : une cause système peut se prévenir (service de premier plan, exclusion de l'optimisation de batterie) et réduirait le nombre de reprises.
