#!/usr/bin/env bash
# Lance de façon reproductible les mesures web de Chaima (Lighthouse 12.2.1 + axe-core 4.14.1)
# dans un conteneur Docker isolé, sans installation manuelle ni modification du code applicatif.
#
# Usage :
#   scripts/analyse-chaima.sh                          # mesure v0-baseline -> docs/mesures/v0 (Jeu 2)
#   RUN_JEU1=true scripts/analyse-chaima.sh            # rejoue aussi Jeu 1 (4 pages x 3 runs)
#   scripts/analyse-chaima.sh v1-final docs/mesures/v1 # réutilisation en Phase 5
set -euo pipefail
cd "$(dirname "$0")/.."

export REF="${1:-v0-baseline}"
export OUT_DIR="${2:-docs/mesures/v0}"
export OUT_PREFIX="${OUT_PREFIX:-$(basename "$OUT_DIR")}"
export SCOPE="${SCOPE:-all}"
export LH_RUNS="${LH_RUNS:-1}"
export RUN_JEU1="${RUN_JEU1:-false}"

COMPOSE=(docker compose -f scripts/mesures/web/compose.yaml)

git rev-parse --verify --quiet "${REF}^{commit}" >/dev/null || {
  echo "Révision Git inconnue : $REF"
  exit 1
}

echo "Mesure web reproductible : REF=$REF -> OUT_DIR=$OUT_DIR (SCOPE=$SCOPE, LH_RUNS=$LH_RUNS, RUN_JEU1=$RUN_JEU1)"
trap '"${COMPOSE[@]}" down --remove-orphans >/dev/null 2>&1' EXIT
"${COMPOSE[@]}" build analyse-web
"${COMPOSE[@]}" run --rm analyse-web
