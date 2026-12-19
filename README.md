# RHConnect

Plateforme de recrutement : API Spring Boot, site public React, administration Angular, base MongoDB.

## Lancer l'application avec Docker

Seul Docker est nécessaire (ni Java, ni Node, ni MongoDB).

1. Copier `.env.example` en `.env`.
2. Dans `.env`, renseigner `JWT_SECRET` (par exemple avec `openssl rand -base64 48`) et choisir un `SEED_PASSWORD`.
3. Lancer `docker compose up --build`.

| Adresse | Service |
|---|---|
| http://localhost:5173 | Site public |
| http://localhost:4200 | Administration (compte `admin@rhconnect.tn`, mot de passe = `SEED_PASSWORD`) |
| http://localhost:8080/api/public/health | État de l'API |

Les ports 5173, 4200 et 8080 doivent être libres. `docker compose down` arrête tout en gardant les données ;
`docker compose down -v` efface aussi la base. `SEED_PASSWORD` ne sert qu'à la création des comptes : le changer
ensuite ne modifie pas une base existante.

## Taille des images

Avant : image en une seule étape, qui garde les outils de compilation. Après : image multi-étapes.

| Image | Avant | Après | Gain |
|---|---|---|---|
| backend | 955 Mo | 371 Mo | -61 % |
| frontend-public | 500 Mo | 82,7 Mo | -83 % |
| backoffice-admin | 912 Mo | 82,6 Mo | -91 % |

Mesure du 19/12/2026 avec `docker images` (espace disque). Pour refaire la mesure « avant » :
`docker build --target build -t rhc-avant backend`.
