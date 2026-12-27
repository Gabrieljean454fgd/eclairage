# Compte rendu CI : v329 (commit 596d715), 26/12/2026

Run « APK d'étape » 51988466824 : success. Lecture complète par le script (Maestro compris) :
- jobs apk, release, maestro (mises-a-jour), maestro (parcours-1), maestro (parcours-2) : success ;
- 36 ✅ et 0 ❌, même nombre que les CI v326, v327 et v328 (aucun scénario perdu) ;
- mise à jour lumisite-etape3-v364-2d01c38.apk → v366-596d715.apk : ✅ ; réinstallation adb, reprise, calibrage et relevé : ✅.

Contenu : spec `docs/SPEC_GAINS_TERRAIN.md`, core `SerialPlacement`, `PreDepartureCheck`, `PointNumbers`, fixtures synthétiques `fixtures/`. Aucun code d'écran, aucun APK livré.
Commits suivants (en [skip ci], sans CI propre) : 50056d5, 9e78a2a, 1096af6, f2f9ff5 (core numero_point/exemptions/drafts testé en local, analyses, maquettes).
