# Étape 1 : compilation du site (Node), jetée à la fin
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build

# Étape 2 : image livrée (Nginx sans droits root + fichiers statiques)
FROM nginxinc/nginx-unprivileged:1.28-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/backoffice-admin/browser /usr/share/nginx/html
# Utilisateur non-root de l'image de base (uid 101), écrit ici pour que Trivy le voie
USER 101
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=3s --retries=6 \
  CMD wget -qO /dev/null http://127.0.0.1:8080/ || exit 1
