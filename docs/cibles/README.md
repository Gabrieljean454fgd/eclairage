# Cibles de calibrage LumiSite (C01 à C30)

Une cible par page A4 : QR `LUMISITE-CIBLE:Cxx` (ISO/IEC 18004, lu par l'app), AprilTag 36h11 de même numéro
(OpenCV, ROS, OpenXR, RealityScan), règles de contrôle 150 mm (haut) et 70 mm (droite), encadré
« MESURE EN COURS · NE PAS TOUCHER » et contact en cas de perte.

| Fichier | Usage |
|---|---|
| `LumiSite_cibles_C01-C30_A4_100pct.pdf` | Imprimante qui respecte la taille réelle (100 %). |
| `LumiSite_cibles_C01-C30_A4_Brother-MFC-L2827DW.pdf` | Brother MFC-L2827DW, qui réduit la page : agrandie x 1,05599 en largeur, x 1,04634 en hauteur (mesuré le 01/12/2026 : 149 → 150 mm, 70 mm). |

Après impression, mesurer les deux règles : 150 mm et 70 mm à ±1 mm, sinon l'imprimante met à l'échelle.

Fabrication : `source_planche_corrigee.pdf` (mise en page corrigée par Codex) → `python ajout_encadre_contact.py source_planche_corrigee.pdf sortie_100pct.pdf sortie_brother.pdf`.
Contrôle : `python verifier_planche.py planche.pdf apercu.png` doit afficher `ok 30` (QR + AprilTag relus sur chaque page).
`generer_planche.py` est le générateur d'origine (mise en page antérieure à la correction de Codex).

## Grandes cibles C31 à C99 (06/12/2026)

`python generer_grandes_cibles.py LumiSite_grandes_cibles_C31-C40_A4_100pct.pdf [premier] [dernier]` : un AprilTag 36h11 de
144 mm par page A4 (cases de 18 mm), sans QR, lisible à 5-6 m. Repère de la cible = centre du carré noir.

Depuis la v297, l'appli lit aussi l'AprilTag des cibles d'origine (C01 à C30, tag de 64 mm) quand le QR est trop loin : rien à
réimprimer. Le numéro du tag est celui de la cible ; la taille est déduite du numéro (1-30 : 64 mm ; 31-99 : 144 mm).
La table des codes vient de la bibliothèque AprilTag (licence BSD, `LICENCE_APRILTAG.md`).
