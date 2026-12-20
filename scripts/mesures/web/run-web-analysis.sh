#!/usr/bin/env bash
# Rejoue les mesures web (Lighthouse 12.2.1 + axe-core 4.14.1) sur une révision Git (REF)
# sans modifier le dépôt principal et sans installation manuelle sur le poste hôte.
set -euo pipefail

REF="${REF:-v0-baseline}"
OUT_DIR_REL="${OUT_DIR:-docs/mesures/v0}"
OUT_DIR="/repo/${OUT_DIR_REL}"
OUT_PREFIX="${OUT_PREFIX:-v0}"
SCOPE="${SCOPE:-all}"
LH_RUNS="${LH_RUNS:-1}"
RUN_JEU1="${RUN_JEU1:-false}"
MONGO_URI="${MONGO_URI:-mongodb://mongo:27017/rhconnect}"
SRC="/work/src"
LOG_DIR="/tmp/rhconnect-web-logs"

mkdir -p "$OUT_DIR" "$LOG_DIR"
rm -rf "$SRC" && mkdir -p "$SRC"

COMMIT_SHORT="$(git -C /repo rev-parse --short "${REF}^{commit}")"
echo "[INFO] Extraction de ${REF} (${COMMIT_SHORT}) via git archive -> ${SRC}"
git -C /repo archive "$REF" | tar -x -C "$SRC"

export JWT_SECRET="${JWT_SECRET:-$(head -c 48 /dev/urandom | base64 -w0)}"
export MONGO_URI

# Mot de passe des comptes de démonstration, jamais versionné.
# v0-baseline le contient en dur : il est lu dans la révision mesurée pour que la mesure reste rejouable.
# Les révisions suivantes le lisent dans l'environnement : à défaut, on en génère un.
SEEDER="$SRC/backend/src/main/java/com/rhconnect/seeder/DatabaseSeeder.java"
LEGACY_PASSWORD="$(sed -n 's/.*String rawPassword = "\([^"]*\)".*/\1/p' "$SEEDER" | head -1)"
SEED_PASSWORD="${LEGACY_PASSWORD:-${SEED_PASSWORD:-$(head -c 24 /dev/urandom | base64 | tr -d '/+=')}}"
export SEED_PASSWORD

PIDS=()
cleanup() {
  for pid in "${PIDS[@]:-}"; do
    kill "$pid" >/dev/null 2>&1 || true
  done
}
trap cleanup EXIT

echo "[1/4] Démarrage du backend Spring Boot (:8080)..."
(
  cd "$SRC/backend"
  mvn -B -ntp spring-boot:run -Dspring-boot.run.arguments="--spring.data.mongodb.uri=${MONGO_URI}" >"$LOG_DIR/backend.log" 2>&1
) &
PIDS+=($!)

echo "[2/4] Build et démarrage de frontend-public (:5173)..."
(
  cd "$SRC/frontend-public"
  npm ci --no-audit --no-fund >"$LOG_DIR/frontend-public-build.log" 2>&1
  if npm run build >>"$LOG_DIR/frontend-public-build.log" 2>&1; then
    echo "OK" >"$OUT_DIR/frontend-public-build.status"
  else
    echo "ECHEC" >"$OUT_DIR/frontend-public-build.status"
    npx vite build >>"$LOG_DIR/frontend-public-build.log" 2>&1
  fi
  npx vite preview --port 5173 --strictPort --host 127.0.0.1 >"$LOG_DIR/frontend-public.log" 2>&1
) &
PIDS+=($!)

echo "[3/4] Build et démarrage de backoffice-admin (:4200)..."
(
  cd "$SRC/backoffice-admin"
  npm ci --no-audit --no-fund >"$LOG_DIR/backoffice-admin-build.log" 2>&1
  npx ng build >>"$LOG_DIR/backoffice-admin-build.log" 2>&1
  npx --prefix /opt/measure-web serve -s dist/backoffice-admin/browser -l 4200 >"$LOG_DIR/backoffice-admin.log" 2>&1
) &
PIDS+=($!)

echo "[4/4] Attente des services (:8080, :5173, :4200)..."
READY=0
for _ in $(seq 1 150); do
  if curl -fs -o /dev/null http://127.0.0.1:8080/v3/api-docs \
    && curl -fs -o /dev/null http://127.0.0.1:5173/ \
    && curl -fs -o /dev/null http://127.0.0.1:4200/; then
    READY=1
    break
  fi
  sleep 2
done

if [ "$READY" -ne 1 ]; then
  echo "[ERREUR] Au moins un service n'a pas démarré dans le délai imparti."
  tail -n 30 "$LOG_DIR/backend.log" || true
  tail -n 30 "$LOG_DIR/frontend-public-build.log" || true
  tail -n 30 "$LOG_DIR/backoffice-admin-build.log" || true
  exit 1
fi
echo "[OK] Services prêts."

if [ "$RUN_JEU1" = "true" ]; then
  echo "[JEU 1] Exécution CLI Lighthouse (4 pages publiques x 3 runs) -> ${OUT_DIR}/lighthouse/"
  mkdir -p "${OUT_DIR}/lighthouse"
  PAGES="public-accueil=http://localhost:5173/ public-connexion=http://localhost:5173/auth/login public-inscription=http://localhost:5173/auth/register admin-connexion=http://localhost:4200/login"
  for entry in $PAGES; do
    name="${entry%%=*}"
    url="${entry#*=}"
    for run in 1 2 3; do
      lighthouse "$url" --quiet --preset=desktop \
        --chrome-flags="--headless=new --no-sandbox --disable-dev-shm-usage" \
        --output=json --output=html --output-path="${OUT_DIR}/lighthouse/${name}-run${run}"
    done
  done
fi

echo "[JEU 2] Exécution measure-web.mjs (scope=${SCOPE}, LH_RUNS=${LH_RUNS}) -> ${OUT_DIR}"
cd /opt/measure-web
OUT_DIR="$OUT_DIR" OUT_PREFIX="$OUT_PREFIX" REF="$REF" COMMIT_SHORT="$COMMIT_SHORT" LH_RUNS="$LH_RUNS" \
  node /opt/measure-web/measure-web.mjs "$SCOPE"
