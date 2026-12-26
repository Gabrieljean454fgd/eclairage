# Analyse : saut du repère AR reporté (v323) et fenêtre des points de contrôle (26/12/2026)

**Statut : analyse par lecture du code, pour arbitrage. Aucune modification faite. Rien n'a été vérifié sur téléphone.**

## Question
Quand un saut net et isolé du repère AR (> 3 m, `PoseJumpPolicy.CARRY`) est « reporté sur le calage » (`SessionController.carryFrameJump`), aucun
`TrackingStateChanged(LOST)` n'est journalisé. Or `ControlPointPolicy.windowStart` ne referme la fenêtre que sur un `TimeBaseAdded` ou un `LOST` suivi d'au
moins un point repris. La fenêtre courante continue donc : le calcul (`solveEvents`) et le contrôle de contradiction mélangent-ils des points pris avant et après le saut ?

## Ce que fait le report (lu dans le code)
1. `carryFrameJump` crée un événement `RelocalizationEvent` (c'est un `ControlPointEvent`) : même point du site avant le saut, pose d'après le saut.
   Il entre donc dans `active(events)` comme un point de plus de la fenêtre courante.
2. `carryPendingNs` force la cible à faire autorité au prochain `autoTargetFix`.
3. Les drapeaux restent affichés (ils sont masqués seulement par `markFrameJump`, saut non reporté).

## Risque identifié
Les points d'avant le saut sont exprimés dans l'ancien repère ARCore ; le point de report l'est dans le nouveau. Selon que les ancres ARCore
(`anchorPoses`, utilisées par `observationNow`) ont suivi le saut ou non :
- **Si les ancres ont suivi** (leur pose est relue dans le nouveau repère) : tout est cohérent, le report est correct et rien à changer.
- **Si les ancres n'ont pas suivi** (dérive du suivi, pas déplacement du monde) : les anciens points gardent leur pose d'avant dans un repère décalé.
  Le prochain point (manuel, ou cible à plus de 0,35 m) provoque un recalcul sur un mélange d'observations incohérentes, et le contrôle « contradictoire »
  (`ControlPointCheck`) compare à travers le saut : refus à tort, ou recalage erroné silencieux. Le report serait alors défait sans message.

Je n'ai pas pu trancher entre les deux cas par la lecture : cela dépend du comportement d'ARCore sur un saut (les ancres sont recalées par ARCore avec le monde, mais le journal du 14/12 n'enregistre pas la pose des ancres avant et après).

## Ce qu'il faudrait vérifier avant tout correctif
- Au prochain essai terrain avec saut, journaliser la pose des ancres des points actifs juste avant et juste après le saut (diagnostic seul, sans changer le calcul).
- Rejouer un journal avec saut (ex. celui du 14/12, sur TORNADO5, jamais dans le dépôt) pour voir si le résidu change à travers le saut.

## Options pour l'arbitrage (aucune appliquée)
- **A. Ne rien changer** tant que la mesure ci-dessus ne montre pas d'incohérence (conforme à « ne pas changer un seuil sans test qui échoue avant »).
- **B. Fermer la fenêtre au report** : journaliser un événement de fin de fenêtre au saut reporté (type à définir, ou réutiliser `LOST`), comme pour la perte de suivi. Simple, mais perd les anciens points dans le calcul.
- **C. Recaler les anciens points** par la rotation/translation du saut (déjà connue dans `Relocalizer`) au moment du report. Plus fidèle, plus risqué.

Recommandation : A + le diagnostic de pose des ancres, puis choisir B ou C selon la mesure.
