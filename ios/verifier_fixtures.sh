#!/usr/bin/env bash
# Contrôle de dérive des fixtures communes Android / iOS.
# 1) Strict : les copies iOS (fixtures/*.json) correspondent aux empreintes enregistrées (fixtures/EMPREINTES_FIXTURES.txt).
# 2) Information : comparaison avec la branche Android publiée (origin/etape-3-claude-integration-1207). Une différence
#    n'échoue pas : elle signale une copie à rafraîchir (::warning::).
set -u
cd "$(dirname "$0")/.."
norm() { tr -d '\r'; }
rc=0
while read -r sum name; do
  case "$sum" in ''|'#'*) continue;; esac
  got=$(norm < "fixtures/$name" | sha256sum | cut -d' ' -f1)
  if [ "$got" != "$sum" ]; then echo "::error::fixtures/$name modifiée sans mise à jour de EMPREINTES_FIXTURES.txt"; rc=1; else echo "ok  $name (copie iOS = empreinte enregistrée)"; fi
done < fixtures/EMPREINTES_FIXTURES.txt
if git fetch -q --depth=1 origin etape-3-claude-integration-1207 2>/dev/null; then
  for f in serie_ab controle_depart numero_point; do
    a=$(git show "FETCH_HEAD:fixtures/$f.json" 2>/dev/null | norm | sha256sum | cut -d' ' -f1)
    i=$(norm < "fixtures/$f.json" | sha256sum | cut -d' ' -f1)
    if [ "$a" = "$i" ]; then echo "ok  $f.json identique à la branche Android publiée"
    else echo "::warning::$f.json : la branche Android publiée diffère de la copie iOS (copie iOS à rafraîchir, ou Android pas encore poussé)"; fi
  done
else
  echo "::warning::branche Android non récupérable : comparaison ignorée"
fi
exit $rc
