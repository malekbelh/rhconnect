#!/usr/bin/env bash
# Exécute toutes les mesures de qualité sur une révision Git donnée (REF)
# et exporte les rapports dans OUT_DIR. Exécuté dans le conteneur "analyse".
set -uo pipefail

REF="${REF:-v0-baseline}"
OUT="/repo/${OUT_DIR:-docs/mesures/v0}"
SRC=/work/src
SONAR_URL="${SONAR_HOST_URL:-http://sonarqube:9000}"
PROJECT=rhconnect
FAILED=()

log()  { echo -e "\n\033[1;34m==> $*\033[0m"; }
step() { local name="$1"; shift; log "$name"; if ! "$@"; then echo "!! Échec : $name"; FAILED+=("$name"); return 1; fi; }

# Mode « diff » (CI des PR) : le nouveau code est exactement la différence entre
# NOUVEAU_CODE_DEPUIS et REF. SonarQube classe une ligne d'après la date de son commit ;
# or les commits d'une PR sont souvent plus anciens que le dernier commit de develop et
# passeraient pour de l'ancien code. La copie analysée reçoit donc un historique de deux
# commits : la base à sa vraie date, puis REF à la date du jour. /repo n'est pas modifié.
historique_diff() {
  local copie="$1" base tete date_base c1 c2
  local g=(git -C "$copie" -c user.name=analyse -c user.email=analyse@localhost)
  base=$("${g[@]}" rev-parse --verify "$NOUVEAU_CODE_DEPUIS^{commit}") || return 1
  tete=$("${g[@]}" rev-parse --verify "$REF^{commit}") || return 1
  date_base=$("${g[@]}" log -1 --format=%cI "$base") || return 1
  c1=$(GIT_AUTHOR_DATE="$date_base" GIT_COMMITTER_DATE="$date_base" \
    "${g[@]}" commit-tree "$base^{tree}" -m "base") || return 1
  c2=$("${g[@]}" commit-tree "$tete^{tree}" -p "$c1" -m "nouveau code") || return 1
  # Un clone partiel (.git/shallow) ferait ignorer l'historique par SonarQube.
  rm -f "$copie/.git/shallow"
  "${g[@]}" reset -q "$c2"
}

# ---------------------------------------------------------------------------
prepare() {
  rm -rf "$SRC" && mkdir -p "$SRC" "$OUT"
  git -C /repo archive "$REF" | tar -x -C "$SRC"
  # Historique Git pour SonarQube (date de chaque ligne), seulement si le nouveau
  # code est mesuré : le contenu analysé reste celui de l'archive.
  if [ -n "${NOUVEAU_CODE_DEPUIS:-}" ]; then
    cp -r /repo/.git "$SRC/.git"
    if [ "${NOUVEAU_CODE_MODE:-historique}" = "diff" ]; then
      historique_diff "$SRC" || { echo "!! Historique du nouveau code non construit"; return 1; }
    else
      git -C "$SRC" reset -q "$(git -C /repo rev-parse "$REF^{commit}")"
    fi
  fi
  jq -n --arg ref "$REF" \
        --arg commit "$(git -C /repo rev-parse "$REF^{commit}")" \
        --arg date "$(date -u +%Y-%m-%dT%H:%M:%SZ)" \
        --arg sonarqube "10.7.0-community" \
        --arg scanner "$(sonar-scanner --version 2>/dev/null | grep -o 'SonarScanner CLI [0-9.]*' | head -1)" \
        --arg ck "0.7.0" --arg gitleaks "$(gitleaks version)" \
        --arg trivy "$(trivy --version | head -1)" --arg lighthouse "$(lighthouse --version)" \
        --arg java "$(java -version 2>&1 | head -1)" --arg node "$(node -v)" \
        --arg maven "$(mvn -version | sed -n '1p')" \
        --arg powershell "$(pwsh -NoLogo -NoProfile -Command '$PSVersionTable.PSVersion.ToString()')" \
        '{ref:$ref, commit:$commit, date:$date, outils:{sonarqube:$sonarqube, scanner:$scanner, ck:$ck, gitleaks:$gitleaks, trivy:$trivy, lighthouse:$lighthouse, java:$java, node:$node, maven:$maven, powershell:$powershell}}' \
        > "$OUT/meta.json"
  cat "$OUT/meta.json"
}

# --- 1. Build backend + tests + couverture JaCoCo ---------------------------
# Si les tests sont désactivés dans le pom, ils ne s'exécutent pas et la
# couverture reste nulle (c'est une mesure).
# - pom sans JaCoCo (v0-baseline) : on ajoute l'agent JaCoCo en ligne de commande ;
# - pom avec JaCoCo (depuis Y2) : on garde sa configuration, qui fusionne la
#   couverture des tests unitaires et d'intégration (target/site/jacoco-merged).
#   Ajouter un second agent en ligne de commande ferait écrire deux agents dans
#   le même fichier.
# Les tests d'intégration (Testcontainers) utilisent le Docker de l'hôte,
# monté dans le conteneur par compose.yaml.
JACOCO_XML=backend/target/site/jacoco/jacoco.xml
build_backend() {
  local jacoco_cli=()
  if grep -q "jacoco-maven-plugin" "$SRC/backend/pom.xml"; then
    JACOCO_XML=backend/target/site/jacoco-merged/jacoco.xml
  else
    jacoco_cli=(org.jacoco:jacoco-maven-plugin:0.8.12:prepare-agent)
  fi
  local jacoco_report=()
  [ ${#jacoco_cli[@]} -gt 0 ] && jacoco_report=(org.jacoco:jacoco-maven-plugin:0.8.12:report)
  ( cd "$SRC/backend" && mvn -B -ntp \
      "${jacoco_cli[@]}" \
      verify \
      "${jacoco_report[@]}" \
      dependency:copy-dependencies -DincludeScope=compile -DoutputDirectory=target/dependency \
    ) > "$OUT/maven-build.log" 2>&1
  local rc=$?
  grep -E "Tests run:|BUILD|Tests are skipped" "$OUT/maven-build.log" | tail -5
  mkdir -p "$OUT/jacoco"
  local rapport; rapport="$(dirname "$SRC/$JACOCO_XML")"
  if [ -f "$SRC/$JACOCO_XML" ]; then
    cp "$rapport/jacoco.xml" "$rapport/jacoco.csv" "$OUT/jacoco/"
  else
    echo "Aucun rapport JaCoCo (aucun test exécuté)" | tee "$OUT/jacoco/ABSENT.txt"
  fi
  return $rc
}

# --- 2. SonarQube : métriques ISO 5055 ---------------------------------------
# Le jeton est passé à curl par un fichier de configuration lu sur un flux (-K),
# et non par -u : il n'apparaît pas dans la liste des processus.
sonar_auth() { printf 'user = "%s:"\n' "$SONAR_TOKEN"; }
sonar_api() { curl -fsS -K <(sonar_auth) "$SONAR_URL/api/$1"; }
sonar_post() { local route="$1"; shift; curl -fsS -K <(sonar_auth) -X POST "$SONAR_URL/api/$route" "$@" >/dev/null; }

# Quality Gate du projet : seuils de docs/contrat-qualite.md (section 1.2), à la
# place du gate « Sonar way » par défaut. Bloquant dans la CI depuis la phase 5
# (QUALITY_GATE_BLOQUANT=true dans ci.yml) ; affiché seulement dans les autres cas.
# Le nombre de méthodes S3776 (complexité cognitive > 15) n'est pas une métrique
# SonarQube : il est compté dans la synthèse (summarize.js).
QG_NOM="RHConnect - contrat qualite"
QG_CONDITIONS=(
  "coverage LT 30"                    # Testabilité : couverture globale >= 30 %
  "new_coverage LT 80"                # Testabilité : nouveau code >= 80 %
  "sqale_rating GT 1"                 # Analysabilité : note de maintenabilité A
  "new_maintainability_rating GT 1"   # Analysabilité : note A sur le nouveau code
  "duplicated_lines_density GT 3"     # Analysabilité : duplication globale <= 3 %
  "new_duplicated_lines_density GT 3" # Analysabilité : duplication du nouveau code <= 3 %
)
configurer_quality_gate() {
  sonar_post qualitygates/create --data-urlencode "name=$QG_NOM" || return 1
  # Un gate créé par SonarQube 10.7 contient déjà les conditions « Clean as You
  # Code » (dont 0 nouvelle issue et 100 % de hotspots revus, absents du contrat) :
  # on les retire pour que le gate porte exactement les seuils du contrat.
  local id
  for id in $(sonar_api "qualitygates/show?name=$(jq -rn --arg n "$QG_NOM" '$n|@uri')" | jq -r '.conditions[].id'); do
    sonar_post qualitygates/delete_condition -d "id=$id" || return 1
  done
  local c metrique op seuil
  for c in "${QG_CONDITIONS[@]}"; do
    read -r metrique op seuil <<< "$c"
    sonar_post qualitygates/create_condition --data-urlencode "gateName=$QG_NOM" \
      -d "metric=$metrique&op=$op&error=$seuil" || return 1
  done
  sonar_post projects/create -d "project=$PROJECT&name=RHConnect" || return 1
  sonar_post qualitygates/select --data-urlencode "gateName=$QG_NOM" -d "projectKey=$PROJECT"
}

sonar() {
  # Instance éphémère : mot de passe admin aléatoire, jamais stocké.
  local pass; pass="A1!$(head -c 24 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 20)"
  curl -fsS -u admin:admin -X POST "$SONAR_URL/api/users/change_password" \
       -d "login=admin&previousPassword=admin&password=$pass" || true
  SONAR_TOKEN=$(curl -fsS -u "admin:$pass" -X POST "$SONAR_URL/api/user_tokens/generate" \
       -d "name=analyse-$(date +%s)" | jq -r .token) || return 1
  export SONAR_TOKEN
  configurer_quality_gate || { echo "!! Quality Gate du contrat non configuré"; return 1; }

  # Couverture : Java du backend seulement (contrat qualité, Testabilité) ; sans cette
  # exclusion, SonarQube compte les fichiers TypeScript des frontends à 0 %.
  local args=(
      -Dsonar.host.url="$SONAR_URL" -Dsonar.token="$SONAR_TOKEN"
      -Dsonar.projectKey=$PROJECT -Dsonar.projectName=RHConnect
      -Dsonar.sources=backend/src/main/java,frontend-public/src,backoffice-admin/src
      -Dsonar.tests=backend/src/test/java
      -Dsonar.java.source=17
      -Dsonar.java.binaries=backend/target/classes
      -Dsonar.java.test.binaries=backend/target/test-classes
      -Dsonar.java.libraries="backend/target/dependency/*.jar"
      -Dsonar.coverage.jacoco.xmlReportPaths="$JACOCO_XML"
      -Dsonar.exclusions="**/node_modules/**,**/dist/**,**/*.spec.ts"
      -Dsonar.coverage.exclusions="frontend-public/**,backoffice-admin/**"
  )

  # Nouveau code depuis NOUVEAU_CODE_DEPUIS (contrat : « post-v0-baseline »).
  # L'instance est neuve à chaque fois : une première analyse, datée de l'heure
  # exacte du commit de référence, ouvre la période « nouveau code » ; la seconde
  # la mesure. SonarQube classe chaque ligne grâce à l'historique Git (copié par
  # prepare). Sans cette variable, les conditions sur le nouveau code n'ont pas
  # de valeur et le gate ne juge que le code global.
  if [ -n "${NOUVEAU_CODE_DEPUIS:-}" ] && [ "$NOUVEAU_CODE_DEPUIS" != "$REF" ]; then
    local date_ref
    date_ref=$(git -C /repo log -1 --format=%cd --date=format:%Y-%m-%dT%H:%M:%S%z "$NOUVEAU_CODE_DEPUIS") || return 1
    echo "Période « nouveau code » : depuis $NOUVEAU_CODE_DEPUIS ($date_ref)"
    ( cd "$SRC" && sonar-scanner "${args[@]}" \
        -Dsonar.projectVersion="$NOUVEAU_CODE_DEPUIS" -Dsonar.projectDate="$date_ref" \
      ) > "$OUT/sonar-scanner-reference.log" 2>&1 || { echo "!! Analyse de référence en échec"; return 1; }
    sonar_post new_code_periods/set -d "project=$PROJECT&type=PREVIOUS_VERSION" || return 1
  fi

  ( cd "$SRC" && sonar-scanner "${args[@]}" \
      -Dsonar.projectVersion="$REF" \
      -Dsonar.qualitygate.wait=true -Dsonar.qualitygate.timeout=600 \
    ) > "$OUT/sonar-scanner.log" 2>&1
  # Un Quality Gate en échec n'est pas une erreur de mesure : il est jugé à la fin.
  grep -E "ANALYSIS SUCCESSFUL|QUALITY GATE|EXECUTION" "$OUT/sonar-scanner.log" | tail -3

  local d="$OUT/sonarqube"; mkdir -p "$d"
  local metrics="ncloc,lines,files,classes,functions,statements,complexity,cognitive_complexity,\
bugs,reliability_rating,reliability_remediation_effort,vulnerabilities,security_rating,security_hotspots,\
security_review_rating,code_smells,sqale_index,sqale_debt_ratio,sqale_rating,duplicated_lines_density,\
duplicated_lines,duplicated_blocks,coverage,line_coverage,tests,violations,blocker_violations,\
critical_violations,major_violations,minor_violations,info_violations,comment_lines_density"
  sonar_api "measures/component?component=$PROJECT&metricKeys=$metrics" > "$d/mesures.json"
  sonar_api "qualitygates/project_status?projectKey=$PROJECT" > "$d/quality-gate.json"
  sonar_api "issues/search?componentKeys=$PROJECT&ps=1&facets=rules,severities,types,languages,directories" > "$d/issues-facettes.json"
  sonar_api "hotspots/search?projectKey=$PROJECT&ps=500" > "$d/hotspots.json"

  # Toutes les issues (pagination, limite API 10 000)
  local p=1 total; echo '[]' > "$d/issues.json"
  while :; do
    sonar_api "issues/search?componentKeys=$PROJECT&ps=500&p=$p" > /tmp/page.json || break
    jq -s '.[0] + .[1].issues' "$d/issues.json" /tmp/page.json > /tmp/acc.json && mv /tmp/acc.json "$d/issues.json"
    total=$(jq .total /tmp/page.json)
    [ $((p * 500)) -ge "$total" ] || [ $p -ge 20 ] && break
    p=$((p + 1))
  done

  # Mesures par fichier (points chauds de dette technique)
  p=1; echo '[]' > "$d/fichiers.json"
  while :; do
    sonar_api "measures/component_tree?component=$PROJECT&qualifiers=FIL&ps=500&p=$p&metricKeys=ncloc,complexity,cognitive_complexity,code_smells,bugs,vulnerabilities,sqale_index,duplicated_lines_density,coverage" > /tmp/page.json || break
    jq -s '.[0] + .[1].components' "$d/fichiers.json" /tmp/page.json > /tmp/acc.json && mv /tmp/acc.json "$d/fichiers.json"
    total=$(jq .paging.total /tmp/page.json)
    [ $((p * 500)) -ge "$total" ] && break
    p=$((p + 1))
  done
  jq length "$d/issues.json" "$d/fichiers.json"

  local statut; statut=$(jq -r '.projectStatus.status // "INCONNU"' "$d/quality-gate.json")
  echo "Quality Gate « $QG_NOM » : $statut"
  if [ "${QUALITY_GATE_BLOQUANT:-false}" = "true" ] && [ "$statut" != "OK" ]; then
    echo "!! Quality Gate bloquant en échec. Conditions non respectées :"
    jq -r '.projectStatus.conditions[] | select(.status == "ERROR")
      | "   - \(.metricKey) : \(.actualValue) (échec si \(if .comparator == "GT" then ">" else "<" end) \(.errorThreshold))"' \
      "$d/quality-gate.json"
    return 1
  fi
}

# --- 3. CK : métriques orientées objet ---------------------------------------
ck_metrics() {
  mkdir -p "$OUT/ck"
  # Arguments : <source> <useJars=false> <maxFiles=0> <variablesAndFields=false> <sortie>
  ( cd "$OUT/ck" && java -jar /opt/ck.jar "$SRC/backend/src/main/java" false 0 false "$OUT/ck/" ) > /tmp/ck.log 2>&1
  ls "$OUT/ck"
  [ -s "$OUT/ck/class.csv" ]
}

# --- 4. Sécurité : Gitleaks, Trivy, npm audit --------------------------------
security() {
  mkdir -p "$OUT/securite"
  # Historique Git jusqu'à REF
  gitleaks detect --source /repo --log-opts="$REF" --redact \
      --report-format json --report-path "$OUT/securite/gitleaks-historique.json" --exit-code 0
  # Contenu de l'arborescence à REF. Lancé depuis $SRC : chemins relatifs (docs/…), sinon les
  # exceptions de .gitleaks.toml (ancrées sur ^docs/…) ne s'appliquent pas.
  ( cd "$SRC" && gitleaks detect --no-git --source . --redact \
      --report-format json --report-path "$OUT/securite/gitleaks-arborescence.json" --exit-code 0 )
  trivy fs --quiet --scanners vuln,secret,misconfig --format json \
      --output "$OUT/securite/trivy-fs.json" "$SRC"
  trivy convert --format table --output "$OUT/securite/trivy-fs.txt" "$OUT/securite/trivy-fs.json"
  for p in backend frontend-public backoffice-admin test-automation; do
    [ -f "$SRC/$p/package-lock.json" ] || continue
    ( cd "$SRC/$p" && npm audit --package-lock-only --json > "$OUT/securite/npm-audit-$p.json" ) || true
  done
  # Indicateurs du contrat (Confidentialité, Intégrité), pour toute révision.
  bash /repo/scripts/mesures/securite/securite-audit.sh "$REF" "$SRC" "$OUT"
}

# --- 5. Lighthouse : métriques web (application démarrée) --------------------
start_apps() {
  export JWT_SECRET; JWT_SECRET=$(head -c 48 /dev/urandom | base64 -w0)
  ( cd "$SRC/backend" && nohup java -jar target/rhconnect-backend-*.jar \
        --spring.data.mongodb.uri="$MONGO_URI" > "$OUT/backend-run.log" 2>&1 & )
  # Le résultat de "npm run build" (tsc + vite) est lui-même une mesure. S'il échoue,
  # on construit sans vérification de types (vite build) pour pouvoir mesurer Lighthouse.
  ( cd "$SRC/frontend-public" && npm ci --no-audit --no-fund \
      && { if npm run build; then echo OK > "$OUT/frontend-public-build.status"; \
           else echo ECHEC > "$OUT/frontend-public-build.status"; npx vite build; fi; } \
      && (nohup npx vite preview --port 5173 --strictPort --host 127.0.0.1 > /tmp/front.log 2>&1 &) ) > "$OUT/frontend-public-build.log" 2>&1
  ( cd "$SRC/backoffice-admin" && npm ci --no-audit --no-fund && npx ng build \
        && (nohup serve -s dist/backoffice-admin/browser -l 4200 > /tmp/bo.log 2>&1 &) ) > "$OUT/backoffice-build.log" 2>&1
  for i in $(seq 1 90); do
    curl -fs -o /dev/null http://localhost:8080/v3/api-docs \
      && curl -fs -o /dev/null http://localhost:5173/ \
      && curl -fs -o /dev/null http://localhost:4200/ && return 0
    sleep 2
  done
  echo "Applications non démarrées"; tail -20 "$OUT/backend-run.log"; return 1
}

lighthouse_runs() {
  mkdir -p "$OUT/lighthouse"
  # Pages publiques (sans authentification), 3 passages chacune, preset desktop.
  local pages="public-accueil=http://localhost:5173/ public-connexion=http://localhost:5173/auth/login public-inscription=http://localhost:5173/auth/register admin-connexion=http://localhost:4200/login"
  for entry in $pages; do
    local name="${entry%%=*}" url="${entry#*=}"
    for run in 1 2 3; do
      lighthouse "$url" --quiet --preset=desktop \
        --chrome-flags="--headless=new --no-sandbox --disable-dev-shm-usage" \
        --output=json --output=html --output-path="$OUT/lighthouse/${name}-run${run}" || return 1
    done
  done
}

# ---------------------------------------------------------------------------
# ETAPES choisit les étapes (séparées par des virgules) : build, sonar, ck,
# securite, ghaya, web. Par défaut, toutes. La CI des PR lance « build,sonar ».
ETAPES="${ETAPES:-tout}"
veut() { [ "$ETAPES" = "tout" ] || [[ ",$ETAPES," == *",$1,"* ]]; }

step "Préparation de $REF"            prepare
veut build    && step "Build backend + tests + JaCoCo" build_backend
veut sonar    && step "SonarQube (ISO 5055)"           sonar
veut ck       && step "CK (métriques OO)"              ck_metrics
veut securite && step "Sécurité (Gitleaks, Trivy, npm audit, C1/C2/I1)" security
# Mesures de Ghaya (M1, M2b, CBO, cycles) pour toute révision. Les fichiers prennent le nom
# du dossier de sortie (v0, v1...) : avec OUT_DIR=docs/mesures/v0 on retrouve les noms de la phase 2.
if veut ghaya; then
  SUF="$(basename "$OUT")"
  step "M1 (audit statique des endpoints)" \
    node /repo/scripts/mesures/responsabilite/m1-endpoints-sensibles/m1-audit.js --ref "$REF" \
    --output "$OUT/responsabilite/m1-endpoints-sensibles/m1-audit-$SUF.md"
  step "M2b (audit d'impersonation)" \
    pwsh -NoLogo -NoProfile -File /repo/scripts/mesures/responsabilite/m2b-impersonation/m2b-audit.ps1 \
    -Ref "$REF" -Output "$OUT/responsabilite/m2b-impersonation/m2b-impersonation-$SUF.md" \
    -MongoUri "$MONGO_TEST_URI"
  step "CBO (CKJM Extended)" \
    pwsh -NoLogo -NoProfile -File /repo/scripts/mesures/modularite/cbo/ckjm-audit.ps1 \
    -Ref "$REF" -Output "$OUT/modularite/cbo/cbo-ckjm-$SUF.md" \
    -CsvOutput "$OUT/modularite/cbo/cbo-ckjm-$SUF.csv"
  step "Cycles inter-packages (ArchUnit)" \
    pwsh -NoLogo -NoProfile -File /repo/scripts/mesures/modularite/cycles/cycles-audit.ps1 \
    -Ref "$REF" -Output "$OUT/modularite/cycles/cycles-archunit-$SUF.md" \
    -Results "$OUT/modularite/cycles/cycles-archunit-junit-$SUF.txt"
fi
veut web && { step "Démarrage des applications" start_apps && step "Lighthouse" lighthouse_runs; }
step "Synthèse"                       node /opt/analyse/summarize.js "$OUT"

log "Rapports dans ${OUT#/repo/}"
if [ ${#FAILED[@]} -gt 0 ]; then printf 'Étapes en échec : %s\n' "${FAILED[@]}"; exit 1; fi
