# Analyse : service de premier plan pendant une visite et exclusion d'optimisation de batterie (26/12/2026)

**Statut : analyse pour arbitrage, aucun code. Lecture du manifeste et de `SynchroService`, plus connaissances générales d'Android et d'ARCore : les points marqués « à vérifier » ne sont pas confirmés sur les téléphones.**

## Constat de départ
Le journal réel d'une visite montre un redémarrage de l'appli juste après deux mises en arrière-plan de 3 à 5 minutes, avec des segments « réparés après arrêt brutal » : l'appli a très probablement été **tuée par le système en arrière-plan**. Des rafales de POSE_JUMP apparaissent environ 11 s après chaque retour au premier plan.

## 1. Ce qui existe déjà
Un service de premier plan existe : `SynchroService` (types `connectedDevice|microphone`, démarré par `NearbyMesh`, arrêté avec lui). Donc, **pendant une visite sans maillage Nearby actif ni dictée, aucun service de premier plan ne protège le processus**. Le manifeste déclare déjà `FOREGROUND_SERVICE`, `_DATA_SYNC`, `_CONNECTED_DEVICE`, `_MICROPHONE`, `WAKE_LOCK`, `POST_NOTIFICATIONS`. Pas de type `camera` ni `location`.

## 2. La session AR survit-elle à l'arrière-plan ?
**Non, pas telle quelle, service ou pas.** ARCore doit être mis en pause quand l'activité quitte le premier plan, et Android retire l'accès à la caméra aux applis en arrière-plan : le suivi s'arrête, puis reprend au retour. Au retour, ARCore doit se relocaliser ; les POSE_JUMP à 11 s en sont la trace probable (à vérifier : rapprocher de l'événement `TrackingStateChanged` et des ancres).
Ce que change un service de premier plan : **le processus n'est pas tué**. Restent alors en mémoire l'objet de session ARCore, les ancres (qui se relocalisent souvent au même repère si la pause est courte et la scène reconnue), la transformation active et l'état du contrôleur. Sans service, le système peut tuer le processus : tout est perdu sauf le journal (voir `ANALYSE_REDEMARRAGE_EN_VISITE.md`).
Donc le service **évite la perte totale du repère** (cas des 58 objets), **mais pas la pause du suivi** ni les sauts possibles au retour. Les deux protections sont complémentaires, pas équivalentes.

## 3. Coût
- Service « visite en cours » : démarré à l'ouverture d'une visite, arrêté à sa clôture. Petite classe (réutilisable à partir de `SynchroService`), type déclaré dans le manifeste, notification. **Faible à moyen** (environ une demi-journée avec tests sur appareil) ; les essais sur Pixel et Xiaomi sont indispensables.
- Exclusion d'optimisation de batterie : un écran ou un message qui renvoie l'utilisateur vers le réglage système de l'appli (réglage « sans restriction »). **Faible**, mais manuel et propre à chaque téléphone.

## 4. Risques
- **Notification permanente** pendant toute la visite (obligatoire pour un service de premier plan). Acceptable si le texte est clair (« Visite en cours »), à valider par Sébastien.
- **Type de service (Android 14 et plus, cible 35)** : le type doit correspondre à l'usage réel. `dataSync` est borné dans le temps (6 h par jour, à vérifier) et mal adapté ; `connectedDevice` et `microphone` ne décrivent pas une visite ; `camera` et `location` correspondent mieux, avec des conditions de démarrage (appli visible, permission accordée) et une consommation plus forte. **Le choix du type est la vraie décision technique.**
- **Politique Google Play** (si l'appli est un jour diffusée par Play) : déclaration obligatoire de chaque type de service dans la console, avec justification et vidéo ; et `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` y est restreinte aux usages dont la fonction principale en dépend. Envoyer l'utilisateur vers le réglage système, sans cette permission, reste permis. Aujourd'hui l'appli est installée hors Play : sans effet immédiat.
- **Batterie** : un service de premier plan ne maintient pas la caméra ouverte ; il garde le processus, donc la consommation reste faible tant que l'AR est en pause.
- **Constructeurs** : Xiaomi (et d'autres) ajoutent leurs propres tueurs (démarrage automatique, économiseur) qui ignorent parfois le service ; réglage manuel nécessaire. À vérifier sur le Xiaomi.
- Un service de premier plan **n'empêche pas** l'arrêt par l'utilisateur ou par manque de mémoire extrême, ni un plantage.

## 5. Options
- **1. Service « visite en cours »** (processus protégé) + notification claire. Recommandé, avec la piste B de l'analyse précédente : la piste B couvre les cas où l'appli est quand même perdue.
- **2. Seulement le guidage utilisateur** : message à l'ouverture d'une visite (« Pour ne pas perdre le repère, réglez la batterie de LumiSite sur sans restriction ») avec lien vers le réglage. Coût très faible, efficacité inégale.
- **3. Rien** : on ne traite que la reprise (piste B).

## 6. Recommandation
Option 1, après décision sur le type de service, plus l'option 2 comme texte d'aide au premier démarrage. À mesurer avant : le nombre de reprises par visite et le temps passé en arrière-plan dans les journaux réels (sur TORNADO5 seulement). Aucun code tant que l'arbitrage n'est pas rendu.
