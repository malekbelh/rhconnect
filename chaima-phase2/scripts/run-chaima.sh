#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/../.." && pwd)"
V0_DIR="${V0_DIR:-$(cd "$REPO_ROOT/.." && pwd)/rhconnect-v0}"
MONGO_URI="${MONGO_URI:-mongodb://localhost:27017/rhconnect}"
JWT_SECRET="${JWT_SECRET:-$(head -c 48 /dev/urandom | base64 -w0 2>/dev/null || openssl rand -base64 48)}"
LOG_DIR="${LOG_DIR:-/tmp/rhconnect-v0-logs}"
SCOPE="${1:-all}"

mkdir -p "$LOG_DIR"

if [ ! -d "$V0_DIR" ]; then
  echo "[ERREUR] Worktree v0-baseline introuvable : $V0_DIR"
  echo "Executez : git -C \"$REPO_ROOT\" worktree add ../rhconnect-v0 v0-baseline"
  exit 1
fi

COMMIT_SHORT="$(git -C "$V0_DIR" rev-parse --short HEAD 2>/dev/null || git -C "$REPO_ROOT" rev-parse --short v0-baseline 2>/dev/null || echo '2106a26')"
echo "[INFO] Worktree v0-baseline : $V0_DIR (commit $COMMIT_SHORT)"

PIDS=()
cleanup() {
  for pid in "${PIDS[@]:-}"; do
    kill "$pid" >/dev/null 2>&1 || true
  done
}
trap cleanup EXIT

echo "[1/5] Demarrage du backend Spring Boot sur :8080 (MongoDB: $MONGO_URI)..."
(
  cd "$V0_DIR/backend"
  export JWT_SECRET
  export MONGO_URI
  mvn -B spring-boot:run >"$LOG_DIR/backend.log" 2>&1
) &
PIDS+=($!)

echo "[2/5] Build et demarrage de frontend-public sur :5173..."
(
  cd "$V0_DIR/frontend-public"
  npm ci --no-audit --no-fund >"$LOG_DIR/frontend-public-build.log" 2>&1
  if ! npm run build >>"$LOG_DIR/frontend-public-build.log" 2>&1; then
    echo "[WARN] npm run build (tsc && vite build) a echoue sur v0-baseline ; repli sur npx vite build." | tee -a "$LOG_DIR/frontend-public-build.log"
    npx vite build >>"$LOG_DIR/frontend-public-build.log" 2>&1
  fi
  npx vite preview --port 5173 --strictPort --host 127.0.0.1 >"$LOG_DIR/frontend-public.log" 2>&1
) &
PIDS+=($!)

echo "[3/5] Build et demarrage de backoffice-admin sur :4200..."
(
  cd "$V0_DIR/backoffice-admin"
  npm ci --no-audit --no-fund >"$LOG_DIR/backoffice-admin-build.log" 2>&1
  npx ng build >>"$LOG_DIR/backoffice-admin-build.log" 2>&1
  npx serve -s dist/backoffice-admin/browser -l 4200 >"$LOG_DIR/backoffice-admin.log" 2>&1
) &
PIDS+=($!)

echo "[4/5] Attente que les 3 services repondent (:8080, :5173, :4200)..."
READY=0
for _ in $(seq 1 120); do
  if curl -fs -o /dev/null http://127.0.0.1:8080/v3/api-docs \
    && curl -fs -o /dev/null http://127.0.0.1:5173/ \
    && curl -fs -o /dev/null http://127.0.0.1:4200/; then
    READY=1
    break
  fi
  sleep 2
done

if [ "$READY" -ne 1 ]; then
  echo "[ERREUR] Au moins un service n'a pas repondu a temps."
  echo "--- backend.log (tail) ---"; tail -n 30 "$LOG_DIR/backend.log" || true
  echo "--- frontend-public-build.log (tail) ---"; tail -n 30 "$LOG_DIR/frontend-public-build.log" || true
  echo "--- backoffice-admin-build.log (tail) ---"; tail -n 30 "$LOG_DIR/backoffice-admin-build.log" || true
  exit 1
fi
echo "[OK] Les 3 services sont prets."

echo "[5/5] Installation dependances et execution de measure-web.mjs ($SCOPE)..."
cd "$SCRIPT_DIR"
PUPPETEER_SKIP_DOWNLOAD=true npm install --no-audit --no-fund
OUT_DIR="$REPO_ROOT/docs/mesures/v0" node measure-web.mjs "$SCOPE"
