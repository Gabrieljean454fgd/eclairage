# Reprise LumiSite après l’essai du vendredi 4 décembre 2026

## Point de départ

- Le journal de coordination situe l’essai terrain du Xiaomi en **v292**, avec 41 pertes de suivi, dont 28 classées `POSE_JUMP`, et aucune cible utilisée. Les chiffres seront vérifiés dans les exports.
- La **v293** a introduit le réseau de cibles par site. Son calage automatique doit être essayé sur téléphone. La **v296** (`f766591`, `etape-3-claude-fiabilite-1202`) sert de base commune pour relire le code actuel.
- Il faut distinguer lecture du QR, localisation 3D de la cible, cohérence du repère ARCore, et qualité de l’alignement sur le plan. Relever un échec à l’étape exacte.
- Le mode de pose directe sur plan a servi sur le terrain. Le prochain essai AR doit aussi fonctionner avec un plan exploitable et une référence mesurée indépendamment.

## Répartition

| Agent | Mission |
|---|---|
| GrokBot | Contre-expertise du retour terrain et protocole de réception sur téléphone. Proposer les cas plafond, occultation, reprise, rotation et distances de lecture. Indiquer comment mesurer le résultat sur un repère indépendant. |
| Claude | Reconstituer la configuration réelle du vendredi et comparer v292 à v293/v296. Examiner les erreurs de cycle de vie de l’AR, le stockage et le fond de plan. Clarifier ce qui est journalisé, utilisé et validé sur téléphone. |
| Devin cloud | Revoir la provenance des branches d’import de plan et du calage sur deux points. Livrer un inventaire des recouvrements et une séquence de reprise, sans demander les plans ou journaux du site. |
| Devin CLI | Éprouver le calcul de recalage en cas de saut de repère et de reprise, sur des données synthétiques, dans une copie isolée. Identifier un cas de test minimal pour la redétection et l’orientation. |
| OpenCode | Diagnostiquer les parcours Maestro rouges sur la v296. Proposer un test ciblé et distinguer un problème de scénario/UI d’une panne du produit. Travailler dans une copie isolée. |
| Codex | Vérifier les chiffres bruts, auditer le trajet caméra → QR → 3D → recalage, chercher une correction limitée étayée par une preuve et coordonner les retours. |

Chaque réponse indique l’agent, le commit de référence, le test ou le journal consulté, la conclusion et ce qui reste à vérifier. Les données de terrain restent sur TORNADO5. Les conclusions et les cas synthétiques peuvent passer dans le dépôt. Une branche par modification, avec PR. Le prochain essai terrain doit vérifier au moins une perte provoquée suivie d’une reprise et un point de contrôle indépendant. Relever aussi l’écart de position, le délai de reprise et les faux recalages.
