# Proposition : relevé extérieur sans calibrage AR, GPS comme aide (tranche 7, 27/12/2026)

**Statut : proposition pour arbitrage. Aucun code, aucun écran. Lecture du code existant seulement ; les précisions chiffrées ci-dessous sont des ordres de grandeur du GPS d'un téléphone, à mesurer sur les deux appareils.**

## But
Relever l'éclairage public sans calibrage AR : l'utilisateur pose chaque objet directement sur la carte, et le GPS du téléphone l'aide à se situer.

## Ce qui existe déjà
- Pose « point carte » (`MANUAL_MAP`) : le relevé stocke déjà `lastGps` (position, précision) au moment de la pose, et `manualSite`.
- Seuils GNSS (`gnss.thresholds`, « seuils D7 ») dans le contrôleur ; aucune interface ne les montre.
- Aucune nouvelle valeur de `positionSource` n'est nécessaire.

## Précision à attendre (à mesurer)
- GPS seul d'un téléphone, ciel dégagé : environ 3 à 5 m (précision annoncée par Android à 68 %). Rue étroite, immeubles hauts, arbres : 10 à 30 m, avec des sauts.
- Le plan (carte) a sa propre erreur : un point touché au doigt à l'échelle de la rue vaut 1 à 3 m. Donc le GPS aide à **se repérer** sur la carte, pas à **fixer** la position de l'objet.

## Proposition
1. **Position de l'objet = point touché sur la carte** (comme aujourd'hui), jamais la position GPS brute. Le GPS sert d'aide visuelle : point bleu du téléphone et cercle de précision sur la carte, carte qui se centre au besoin.
2. **Raccourci « Poser ici »** (objet au pied de l'utilisateur, par exemple sous un mât) : propose le point GPS, **uniquement si la précision annoncée est bonne** (seuil par défaut proposé : 5 m). Au-delà : bouton grisé avec le texte « Précision GPS insuffisante (12 m). Touchez le point sur la carte. »
3. **Précision conservée à chaque relevé** : `lastGps.accuracy` déjà journalisée ; elle est exportée telle quelle dans le CSV et le GeoJSON (colonne ou champ à ajouter plus tard si Sébastien le veut : `precision_gps_m`).
4. **Pose en série (tranche 1)** : A et B touchés sur la carte, le GPS peut servir à se placer avant de toucher ; les objets intermédiaires sont interpolés, donc leur précision est celle de A et B.
5. **Contrôle** : un relevé posé avec précision GPS supérieure à un second seuil (proposé : 20 m) reçoit une note automatique « position à vérifier » (comme `positionUncertain` pour l'AR), visible dans le contrôle avant de partir.

## Coût
- Carte avec point et cercle GPS : faible si la carte affiche déjà la position (à vérifier), sinon moyen.
- Bouton « Poser ici » avec seuil : faible.
- Note « position à vérifier » et colonne de précision : faible.
- Maquette d'abord (frontend-design), puis tests sur le Pixel et le Xiaomi en extérieur. Aucun changement du calcul ni du journal.

## Décisions pour l'arbitrage
- Seuils : 5 m pour « Poser ici », 20 m pour « à vérifier » : à confirmer par une mesure terrain.
- Une colonne `precision_gps_m` dans l'inventaire CSV (changement de format, à décider avant diffusion).
- Faut-il aussi un mode où le GPS pose seul sans toucher la carte ? Recommandation : non, tant que la précision reste de l'ordre du pas entre deux candélabres.
