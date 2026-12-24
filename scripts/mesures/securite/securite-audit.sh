#!/usr/bin/env bash
# Mesure du périmètre Sécurité (Confidentialité & Intégrité) sur une révision Git.
# Mêmes outils qu'en phase 2 (Gitleaks, git grep, JUnit/Maven), pour pouvoir comparer
# v0-baseline et v1-final ligne à ligne (phase 5, Control).
#
#   C1  Confidentialité : secrets ajoutés après v0-baseline (indicateur du contrat, FERME = 0)
#       Gitleaks avec les règles du projet (.gitleaks.toml) sur les commits v0-baseline..REF.
#   C2  Confidentialité : relevé ciblé du mot de passe de démonstration (même commande
#       qu'en phase 2). Seuls les chemins et les nombres sont écrits, jamais la valeur.
#   I1  Intégrité : routes de changement de statut couvertes par un test HTTP négatif
#       (candidat -> 403, anonyme -> 401), avec les tests service propriété + transitions
#       (indicateur du contrat, FERME = 3/3).
#   +   Rappel des CVE critiques Trivy, en séparant celles acceptées dans .trivyignore.yaml.
#
# Appelé par infra/analyse/run-analysis.sh (étape « securite »), après Gitleaks/Trivy/npm audit :
#   securite-audit.sh REF SRC OUT
#     REF : révision mesurée (ex. v1-final) ; SRC : copie extraite de REF ; OUT : dossier des rapports
set -uo pipefail

REF="$1"; SRC="$2"; OUT="$3"
REPO="${REPO:-/repo}"
BASE=v0-baseline
D="$OUT/securite"
SUF="$(basename "$OUT")"            # v0, v1… : suffixe des fichiers produits
mkdir -p "$D"
COMMIT="$(git -C "$REPO" rev-parse "$REF^{commit}")"

# --- C1. Secrets ajoutés après v0-baseline -----------------------------------
c1_rapport="$D/gitleaks-nouveaux-commits.json"
if [ "$(git -C "$REPO" rev-parse "$BASE^{commit}")" = "$COMMIT" ]; then
  echo "[]" > "$c1_rapport"         # aucun commit après la référence
  c1_regles="sans objet (REF = $BASE)"
else
  opts=()
  if [ -f "$SRC/.gitleaks.toml" ]; then
    opts+=(--config "$SRC/.gitleaks.toml"); c1_regles="défaut + règles du projet (.gitleaks.toml)"
  else
    c1_regles="défaut (pas de .gitleaks.toml à $REF)"
  fi
  [ -f "$SRC/.gitleaksignore" ] && opts+=(--gitleaks-ignore-path "$SRC/.gitleaksignore")
  gitleaks detect --source "$REPO" --log-opts="$BASE..$COMMIT" --redact "${opts[@]}" \
      --report-format json --report-path "$c1_rapport" --exit-code 0 >/dev/null 2>&1 || true
fi
c1=$(jq 'length' "$c1_rapport" 2>/dev/null || echo "?")
c1_commits=$(git -C "$REPO" rev-list --count "$BASE..$COMMIT")

# --- C2. Mot de passe de démonstration en clair ------------------------------
# Même motif qu'en phase 2. Sortie : chemin<TAB>occurrences<TAB>catégorie.
c2_liste="$D/mot-de-passe-demo-$SUF.tsv"
printf 'fichier\toccurrences\tcategorie\n' > "$c2_liste"
git -C "$REPO" grep -c -E "RhC[a-z]+[0-9]{4}" "$COMMIT" -- . 2>/dev/null \
  | sed "s|^$COMMIT:||" \
  | while IFS= read -r ligne; do
      f="${ligne%:*}"; n="${ligne##*:}"
      case "$f" in
        */src/test/*|test-automation/*)                         cat=test ;;
        backend/src/main/*|frontend-public/src/*|backoffice-admin/src/*) cat=code ;;
        *.md|*.tex|*.txt|*.html|*.pdf)                           cat=doc ;;
        *)                                                       cat=script ;;
      esac
      printf '%s\t%s\t%s\n' "$f" "$n" "$cat"
    done >> "$c2_liste"
compte() { awk -F'\t' -v c="$1" 'NR>1 && $3==c {f++; o+=$2} END {printf "%d fichier(s), %d occurrence(s)", f, o}' "$c2_liste"; }
c2_hors_tests=$(awk -F'\t' 'NR>1 && $3!="test"' "$c2_liste" | wc -l)

# --- I1. Routes de statut couvertes par un test négatif -----------------------
ROUTES=("PATCH /api/applications/{id}/status" "PUT /api/applications/{id}" "PATCH /api/applications/admin/{id}/force-status")
TEST_HTTP=com.rhconnect.controller.ApplicationStatusRoutesSecurityTest
TEST_SERVICE=com.rhconnect.service.ApplicationServiceTest
journal="$D/integrite-tests-$SUF.log"
rapports="$SRC/backend/target/surefire-reports"
if [ -f "$SRC/backend/pom.xml" ]; then
  # -Djacoco.skip : ne pas toucher à la couverture mesurée par l'étape build.
  ( cd "$SRC/backend" && mvn -B -ntp test -Djacoco.skip=true \
      -Dtest="ApplicationStatusRoutesSecurityTest,ApplicationServiceTest" \
      -Dsurefire.failIfNoSpecifiedTests=false ) > "$journal" 2>&1 || true
fi
# Résultats JUnit -> JSON {méthode[index]: "ok" | "echec"}. L'index d'un test paramétré suit
# l'ordre de statusRoutes() dans la classe de test, vérifié plus bas sur le source.
resultats=$(node - "$rapports" "$TEST_HTTP" "$TEST_SERVICE" <<'JS'
const fs = require('fs'), path = require('path');
const [dir, ...classes] = process.argv.slice(2);
const out = {};
for (const c of classes) {
  const f = path.join(dir, `TEST-${c}.xml`);
  if (!fs.existsSync(f)) continue;
  for (const bloc of fs.readFileSync(f, 'utf8').split('<testcase').slice(1)) {
    const nom = (bloc.match(/name="([^"]*)"/) || [])[1] || '';
    const fin = bloc.indexOf('</testcase>');
    const corps = bloc.slice(0, fin < 0 ? bloc.length : fin);
    const methode = nom.replace(/\(.*?\)/, '');           // candidate_is_forbidden[2]
    out[methode] = /<(failure|error|skipped)\b/.test(corps) ? 'echec' : 'ok';
  }
}
console.log(JSON.stringify(out));
JS
)
[ -n "$resultats" ] || resultats='{}'
ok() { [ "$(jq -r --arg k "$1" '.[$k] // "absent"' <<<"$resultats")" = "ok" ]; }
# Les tests service portent sur ApplicationService.updateApplicationStatus, commun aux routes.
service_propriete=absent; service_transitions=absent
ok company_cannot_change_an_application_to_another_companys_offer && service_propriete=ok
if [ "$(jq '[to_entries[] | select(.key | startswith("company_cannot_make_an_invalid_transition"))] | length' <<<"$resultats")" -gt 0 ] \
   && [ "$(jq '[to_entries[] | select((.key | startswith("company_cannot_make_an_invalid_transition")) and .value != "ok")] | length' <<<"$resultats")" -eq 0 ]; then
  service_transitions=ok
fi
# Ordre des routes dans statusRoutes() (source de REF), pour relier [1] [2] [3] aux routes.
source_http="$SRC/backend/src/test/java/${TEST_HTTP//.//}.java"
ordre=()
[ -f "$source_http" ] && mapfile -t ordre < <(grep -oE '"/api/applications/[^"]*"' "$source_http" | head -3 | tr -d '"')
attendu=("/api/applications/a1/status" "/api/applications/a1" "/api/applications/admin/a1/force-status")
i1=0; lignes_routes=""
for i in 0 1 2; do
  idx=$((i + 1)); cand="absent"; anon="absent"
  if [ "${ordre[$i]:-}" = "${attendu[$i]}" ]; then
    ok "candidate_is_forbidden[$idx]"   && cand="ok"
    ok "anonymous_is_unauthorized[$idx]" && anon="ok"
  fi
  couvert="non"
  [ "$cand" = ok ] && [ "$anon" = ok ] && [ "$service_propriete" = ok ] && [ "$service_transitions" = ok ] \
    && couvert="oui" && i1=$((i1 + 1))
  lignes_routes+="| \`${ROUTES[$i]}\` | $cand | $anon | $couvert |"$'\n'
done
force_entreprise=absent; ok company_cannot_force_a_status && force_entreprise=ok

# --- Rappel Trivy : CVE critiques, acceptées ou non ---------------------------
trivy_json="$D/trivy-fs.json"
critiques=""; acceptees=0; non_acceptees=0
if [ -f "$trivy_json" ]; then
  critiques=$(jq -r '[.Results[]?.Vulnerabilities[]? | select(.Severity=="CRITICAL") | .VulnerabilityID] | unique | .[]' "$trivy_json")
  for cve in $critiques; do
    if [ -f "$SRC/.trivyignore.yaml" ] && grep -q "id: $cve" "$SRC/.trivyignore.yaml"; then
      acceptees=$((acceptees + 1)); else non_acceptees=$((non_acceptees + 1)); fi
  done
fi

# --- Résumé JSON (pour le tableau de bord) et rapport Markdown -----------------
jq -n --arg ref "$REF" --arg commit "$COMMIT" --arg date "$(date -u +%Y-%m-%dT%H:%M:%SZ)" \
  --argjson c1 "${c1/\?/null}" --argjson commits "$c1_commits" --argjson c2 "$c2_hors_tests" \
  --argjson i1 "$i1" --argjson acc "$acceptees" --argjson nacc "$non_acceptees" \
  '{ref:$ref, commit:$commit, date:$date,
    confidentialite:{nouveaux_secrets:$c1, commits_analyses:$commits, fichiers_mdp_demo_hors_tests:$c2},
    integrite:{routes_couvertes:$i1, routes_total:3},
    trivy_critiques:{acceptees:$acc, non_acceptees:$nacc}}' > "$D/securite-resume-$SUF.json"

statut() { [ "$1" = "$2" ] && echo "atteint" || echo "**non atteint**"; }
# Nom distinct du rapport rédigé à la main en phase 2 (mesure-confidentialite-integrite-v0.md),
# pour ne jamais l'écraser, même si OUT pointe vers docs/mesures/v0.
cat > "$D/securite-contrat-$SUF.md" <<EOF
# Sécurité — Confidentialité & Intégrité (\`$REF\`)

*Rapport produit par \`scripts/mesures/securite/securite-audit.sh\` (pas de saisie manuelle).*

**Révision mesurée :** \`$REF\` (commit \`$COMMIT\`) · **Référence :** \`$BASE\`

| Indicateur du contrat | Seuil | Valeur | Statut |
|---|---|---|---|
| Secrets ajoutés après \`$BASE\` (Gitleaks) | 0 (FERME) | **$c1** sur $c1_commits commit(s) | $(statut "$c1" 0) |
| Routes de statut couvertes par un test négatif + tests service | 3/3 (FERME) | **$i1/3** | $(statut "$i1" 3) |

## 1. Confidentialité

**C1 — Gitleaks sur les commits ajoutés** (règles : $c1_regles)

\`\`\`bash
gitleaks detect --source . --log-opts="$BASE..$REF" --redact --config .gitleaks.toml \\
  --gitleaks-ignore-path .gitleaksignore --report-format json --exit-code 0
\`\`\`

Résultat : **$c1** secret(s). Preuve : \`gitleaks-nouveaux-commits.json\` (valeurs masquées).

$(if [ "$c1" != "0" ] && [ "$c1" != "?" ]; then
  echo "| Commit | Date | Auteur | Fichier | Ligne | Règle | Fichier à \`$REF\` |"
  echo "|---|---|---|---|---|---|---|"
  jq -r '.[] | [.Commit[0:8], .Date[0:10], .Author, .File, (.StartLine|tostring), .RuleID] | @tsv' "$c1_rapport" \
    | while IFS=$'\t' read -r co da au fi li ru; do
        if git -C "$REPO" cat-file -e "$COMMIT:$fi" 2>/dev/null; then encore="fichier présent"; else encore="fichier supprimé"; fi
        echo "| \`$co\` | $da | $au | \`$fi\` | $li | $ru | $encore |"
      done
fi)

**C2 — Relevé ciblé du mot de passe de démonstration** (même commande qu'en phase 2)

\`\`\`bash
git grep -c -E "RhC[a-z]+[0-9]{4}" $REF
\`\`\`

| Catégorie | Résultat |
|---|---|
| Code applicatif (\`src/main\`, \`src\` des frontends) | $(compte code) |
| Scripts | $(compte script) |
| Documentation | $(compte doc) |
| Tests (hors mesure : valeurs jetables, liste blanche de \`.gitleaks.toml\`) | $(compte test) |

Liste des fichiers (chemins et nombres seulement, jamais la valeur) : \`mot-de-passe-demo-$SUF.tsv\`.

## 2. Intégrité

Commande : \`mvn -B -ntp test -Dtest="ApplicationStatusRoutesSecurityTest,ApplicationServiceTest"\` dans \`backend/\` de \`$REF\`.
Journal : \`integrite-tests-$SUF.log\`.

| Route | Candidat → 403 | Anonyme → 401 | Couverte |
|---|---|---|---|
$lignes_routes
Tests service communs aux 3 routes (\`ApplicationService.updateApplicationStatus\`) :
propriété de l'offre **$service_propriete**, transitions invalides refusées **$service_transitions**.
En plus : entreprise → 403 sur \`force-status\` **$force_entreprise**.

Une route n'est comptée que si ses deux tests HTTP négatifs **et** les deux tests service passent.

## 3. Rappel : CVE critiques (Trivy, même commande qu'en phase 2)

$(if [ -n "$critiques" ]; then
  echo "Trivy est lancé sans \`.trivyignore.yaml\`, comme en phase 2. Sur les CVE critiques trouvées :"
  echo "**$acceptees** sont acceptées avec justification dans \`.trivyignore.yaml\`, **$non_acceptees** ne le sont pas."
  echo
  for cve in $critiques; do
    if [ -f "$SRC/.trivyignore.yaml" ] && grep -q "id: $cve" "$SRC/.trivyignore.yaml"; then echo "- $cve : acceptée"; else echo "- $cve : **non acceptée**"; fi
  done
else
  echo "Aucune CVE critique (ou \`trivy-fs.json\` absent)."
fi)
EOF

echo "Sécurité ($REF) : C1 = $c1 nouveau(x) secret(s), C2 = $c2_hors_tests fichier(s) hors tests, I1 = $i1/3, CVE critiques non acceptées = $non_acceptees"
