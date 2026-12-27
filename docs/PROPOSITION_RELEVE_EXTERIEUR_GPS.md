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

---

# Complément (27/12) : fond de carte, fond absent, téléchargement préalable, 2 options chiffrées

## Rôle du fond IGN / cadastre
- Le fond (plan IGN, orthophoto IGN, OSM, Esri) et la couche cadastre sont des tuiles osmdroid servies **en ligne**, avec un cache disque (`SqlTileWriter`, politique `TileCachePolicy`). Ils servent à **toucher le bon point** : trottoir, mât, bâtiment. L'orthophoto est le fond le plus utile en extérieur (on voit les mâts, les ombres, les façades).
- Précision du fond : le fond IGN est précis à quelques dizaines de centimètres ; le cadastre vectoriel peut être décalé de 1 à 3 m en zone rurale (à ne pas prendre pour une référence de position). La précision d'un point touché reste donc celle du doigt et de l'échelle (1 à 3 m), pas celle du fond.

## Afficher la précision du GPS
- Point bleu du téléphone et **cercle de rayon = précision annoncée** (Android donne un rayon à 68 %). Couleur : bleu si la précision est de 5 m ou mieux, ambre de 5 à 20 m, rouge au-delà, avec le chiffre dans un petit libellé (« ± 8 m »). Le cercle est dessiné à l'échelle de la carte.
- **Seuil d'avertissement** : 20 m (ambre foncé, puis rouge) : à partir de là, message « GPS peu précis : repérez-vous sur le fond de carte avant de toucher le point », et le relevé reçoit la note « position à vérifier » (voir plus haut). Seuil de 5 m pour « Poser ici ». À confirmer par une mesure sur les deux téléphones en extérieur.

## Quand le fond est absent
Le chantier de référence a donné **49 échecs DNS** : pas de réseau, donc pas de tuiles (carte grise ou vide). Constat : le GPS marche sans réseau, mais l'utilisateur ne voit plus où toucher, et la pose à la carte perd son intérêt.
Comportement proposé : bandeau « Fond de carte indisponible (pas de réseau). Les points posés restent enregistrés ; repérez-vous au GPS. » + fond neutre (grille avec échelle) pour garder la possibilité de poser. Aucun blocage.

## Téléchargement préalable du fond (avant de partir)
Bouton ou étape « Préparer le chantier » (au bureau, en Wi-Fi) : télécharge dans le cache disque les tuiles du fond choisi, pour un **rectangle autour du site** et pour quelques niveaux de zoom utiles. Ordres de grandeur (à mesurer) : un rectangle de 1 km sur 1 km, zoom 15 à 19, orthophoto : de l'ordre de 1 500 à 2 500 tuiles, soit 40 à 120 Mo ; plan IGN : 10 à 30 Mo ; cadastre : moins de 10 Mo. Contrôles : estimation de taille avant téléchargement, reprise après coupure, indication « fond disponible hors ligne » sur la liste des sites, et respect des conditions d'usage des tuiles IGN (téléchargement massif encadré : à vérifier avant de livrer ; limite de débit à prévoir).

## Deux options chiffrées (ordres de grandeur, à confirmer)
| | Option 1 : GPS en aide + fond en ligne (minimum) | Option 2 : option 1 + fond préchargé (recommandée) |
|---|---|---|
| Contenu | point bleu + cercle, « Poser ici » sous 5 m, avertissement à 20 m, bandeau « fond indisponible » | tout l'option 1 + « Préparer le chantier » : téléchargement du fond du site avant de partir, avec taille estimée et reprise |
| Coût de développement | 2 à 3 jours (maquette, UI, tests Pixel et Xiaomi) | 5 à 8 jours (en plus : téléchargeur de tuiles, gestion du cache, écran de préparation, tests hors ligne) |
| Données mobiles / espace | aucun préchargement : le cache se remplit en roulant | 10 à 120 Mo par site selon le fond |
| Risque | carte vide sans réseau (cas des 49 échecs) | conditions d'usage IGN ; espace disque ; fond périmé |
| Effet sur le terrain | le relevé continue sans fond, mais sans repère visuel | le fond est là même sans réseau |

Recommandation : option 2, en livrant l'option 1 d'abord (utile seule), puis le préchargement.
