# Réseau de cibles du site

Ajouté le 04/12/2026 (`core/position/TargetNetwork.kt`, tests `TargetNetworkTest`).

## Pourquoi

Essai du 03/12 : la position d'une cible imprimée sur le plan était donnée au doigt, à chaque session et sur chaque
téléphone. D'une prise à l'autre la même cible se retrouvait à 0,5–2,4 m d'écart, alors que l'AR mesurait la distance entre
deux cibles à 3 cm près sur deux téléphones. Chaque nouveau point touché déplaçait le calage : il fallait recaler sans cesse.

Les cibles ont maintenant une position par **site**, gardée d'une session à l'autre.

## Fichier

`files/sites/<siteId>/cibles.json` (stockage privé de l'application) :

```json
{
  "version": 1,
  "siteId": "site-…",
  "originLat": 43.6045,
  "originLon": 1.4440,
  "updatedUtcMs": 1796400000000,
  "origin": "import reseau_site.json",
  "targets": [
    { "id": "C01", "e": -18.28, "n": 4.17, "source": "ADJUSTED", "locked": true },
    { "id": "C06", "e": -16.23, "n": 5.05, "yawMapRad": 0.41, "rmsM": 0.03, "source": "TAP", "locked": false }
  ]
}
```

- `originLat`, `originLon` : origine du site, qui fixe le repère des positions.
- `e`, `n` : position plan (repère ENU du site, mètres).
- `yawMapRad`, `rmsM` : orientation plan de l'axe x du QR, apprise après un calage fiable, et résidu de ce calage.
- `source` : `TAP` (point touché), `MEASURED` (cotes relevées), `ADJUSTED` (réseau ajusté en bloc).
- `locked` : position de référence. Un point touché ne la remplace jamais.

L'ancien format par session (`{"C01": {"e": …, "n": …}}`) est toujours lu : cibles `TAP`, non verrouillées. Chaque session
garde dans son dossier une copie à ce format du réseau dont elle est partie.

## Comportement

- **Premier usage sur un site sans réseau** : il est repris de la session la plus récente qui a calé des cibles.
- **Session neuve** : dès que deux cibles du réseau ont été vues à plus de 2 m l'une de l'autre, la session est calée, sans
  rien toucher. Leur distance mesurée par l'AR doit concorder avec celle du réseau (0,25 m entre cibles verrouillées, 1 m
  sinon) ; sinon une cible a été déplacée et le calage automatique est refusé, avec un message.
- **Reprise d'une session** : une cible dont l'orientation est connue suffit ; sinon deux cibles, comme ci-dessus.
- **Session > Calibrer** sur une cible verrouillée : sa position de référence est utilisée, aucun point n'est à toucher.
  Sur une cible non verrouillée, le point touché met à jour le réseau (comportement d'avant).
- **Orientation** : apprise après un calage à deux points ou plus de résidu ≤ 0,5 m, gardée si elle est meilleure.

## Import

Site > « Importer le réseau de cibles… » (en bas de l'écran) lit un fichier au format ci-dessus. Les cibles importées
remplacent celles de même numéro, les autres sont gardées. Le fichier est refusé s'il contient un numéro invalide, une
position non finie ou un doublon, ou si son origine est à plus d'un mètre de celle du site.

Chaque téléphone a son propre identifiant de site : `siteId` n'est donc pas contrôlé. C'est l'origine du site qui fixe le
repère des positions ; le même réseau s'importe sur tous les téléphones dont le site a la même origine.

Le réseau se calcule hors de l'application à partir des sessions (`reseau_cibles.py`, sur le PC) : la géométrie entre cibles
vient de l'AR, l'ajustement sur le plan se fait en bloc sur tous les points touchés ou sur des cotes mesurées.

## Limites connues

- La cible est encore lue par son QR et située par `hitTest` ARCore : il faut être à environ 1 m.
- Pas d'ajustement du réseau dans l'application, pas de partage automatique entre téléphones : import manuel.
- Le calage automatique n'est pas couvert par les parcours Maestro (pas de caméra sur l'émulateur) ; ses règles sont
  testées dans `TargetNetworkTest`.
