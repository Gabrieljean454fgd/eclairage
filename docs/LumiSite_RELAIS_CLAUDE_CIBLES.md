# LumiSite — relais à Claude pour les planches C01–C30

## Priorité du 1er décembre 2026

Sébastien demande des planches A4 à l’échelle réelle. Le carré texturé doit faire **150 × 150 mm** et le carré noir de l’AprilTag **70 × 70 mm**. Les deux règles de contrôle doivent mesurer **150 mm en haut** et **70 mm à droite**, trait à trait.

## Claude — générateur

- Reprends `C:\Users\sebastien\Downloads\LumiSite_cibles_gen_pdf.py`. Mets `TARGET_MM = 150` et `TAG_MM = 70`.
- Ajuste la disposition A4 portrait. Laisse au moins un module blanc de **8,75 mm** autour du tag 36h11 et garde les légendes hors de cette zone. Recalcule le décalage entre les centres du QR et du tag si leur position change.
- Garde exactement les QR `LUMISITE-CIBLE:C01` à `LUMISITE-CIBLE:C30` et les identifiants AprilTag 36h11 **1 à 30**. LumiSite calcule la taille observée de la cible. Aucun changement de l’app n’est nécessaire pour ces dimensions.
- Enregistre un PDF au nom distinct dans Téléchargements. Communique son nom, son SHA-256 et les positions des deux repères. Si tu publies les scripts dans le dépôt, utilise une branche et une PR.

## Codex — vérification et coordination

- Je prends en charge `C:\Users\sebastien\Downloads\LumiSite_cibles_check_pdf.py` si le vérificateur doit être adapté à la nouvelle mise en page. Claude peut le lancer pour contrôler son travail.
- Exécuter le vérificateur après génération. Il faut **30/30** pour les QR et les tags, y compris en niveaux de gris. Vérifier également par mesure dans le PDF les deux carrés et les deux règles.
- L’ancien tirage mesurait **143 mm et 66,9 mm**. La boîte d’impression PDF Craft affichait Lettre US pour le document A4. Préparer l’essai sur papier en **A4, taille réelle 100 %**, dans SumatraPDF, avec mesure après impression. Laisser Sébastien lancer l’impression.
- Suivi le 01/12 — Codex dépose ce relais dans le dossier LumiSite sur TORNADO5 et dans `docs/` sur la branche `coordination`. À la livraison Claude indique branche, commit et résultats dans `docs/EVOLUTION_AGENTS.md`.
