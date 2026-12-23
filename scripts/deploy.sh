#!/usr/bin/env bash
# Déploie une version publiée de RHConnect sur le staging (tâche Y5, plan ligne 14).
# Le même script sert au pipeline (déploiement automatique après une fusion vers
# main) et sur le PC du test utilisateurs.
#
#   scripts/deploy.sh 1.0.12
#
# Prérequis : Docker (avec Compose) et un fichier .env à la racine (copier
# .env.example, renseigner JWT_SECRET et SEED_PASSWORD).
# Variables facultatives :
#   REGISTRE      registre des images (défaut : ghcr.io/malekbelh)
#   DEPLOY_PULL=0 utiliser des images déjà présentes sur la machine, sans les télécharger
#   DELAI_SANTE   secondes d'attente maximale par vérification (défaut : 180)
#   PORT_API, PORT_SITE, PORT_ADMIN  ports publiés (défaut : 8080, 5173, 4200)
set -euo pipefail
cd "$(dirname "$0")/.."

VERSION="${1:?Usage : scripts/deploy.sh <version>}"
export APP_VERSION="$VERSION"
DELAI="${DELAI_SANTE:-180}"
export PORT_API="${PORT_API:-8080}" PORT_SITE="${PORT_SITE:-5173}" PORT_ADMIN="${PORT_ADMIN:-4200}"
COMPOSE=(docker compose -p rhconnect-staging -f compose.yaml -f deploy/compose.staging.yaml)

[ -f .env ] || { echo "Fichier .env absent : copier .env.example et renseigner JWT_SECRET."; exit 1; }

# État des services et derniers journaux, pour comprendre un échec.
diagnostic() {
  "${COMPOSE[@]}" ps
  "${COMPOSE[@]}" logs --tail 50
}

# Attend qu'une adresse réponde (code HTTP 2xx), ou échoue après DELAI secondes.
attendre() {
  local nom="$1" url="$2" fin=$((SECONDS + DELAI))
  until curl -fsS -o /dev/null "$url"; do
    if [ $SECONDS -ge $fin ]; then
      echo "!! $nom ne répond pas après ${DELAI} s ($url) : déploiement en échec."
      diagnostic
      return 1
    fi
    sleep 5
  done
  echo "OK  $nom ($url)"
}

echo "==> Déploiement de la version $VERSION"
if [ "${DEPLOY_PULL:-1}" = "1" ]; then
  "${COMPOSE[@]}" pull backend frontend backoffice
fi
# Les sites attendent un backend sain : si le backend ne démarre pas, Compose échoue ici.
if ! "${COMPOSE[@]}" up -d --no-build --remove-orphans; then
  echo "!! Les services n'ont pas démarré : déploiement en échec."
  diagnostic
  exit 1
fi

echo "==> Vérifications"
# health indique que l'API répond ; stats lit la base, donc vérifie aussi MongoDB.
attendre "API (health)"            "http://localhost:$PORT_API/api/public/health"
attendre "API et base (stats)"     "http://localhost:$PORT_API/api/public/stats"
attendre "Site public"             "http://localhost:$PORT_SITE/"
attendre "Administration"          "http://localhost:$PORT_ADMIN/"

echo "==> Version $VERSION déployée sur le staging."
echo "    Site public : http://localhost:$PORT_SITE   Administration : http://localhost:$PORT_ADMIN   API : http://localhost:$PORT_API"
