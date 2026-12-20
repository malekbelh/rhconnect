# Backend RhConnect

## Prérequis

- Java 17+
- Maven 3.9+
- MongoDB 6+ en local ou via Docker

## Démarrage

```bash
cd backend
cp .env.example .env      # puis renseigner JWT_SECRET (obligatoire)
mvn spring-boot:run
```

`JWT_SECRET` est une clé Base64 d'au moins 256 bits, par exemple `openssl rand -base64 48`.
Le fichier `.env` est chargé automatiquement depuis le dossier courant.

## Tests

```bash
mvn test
```

## Variables d’environnement utiles

| Variable | Rôle | Défaut |
|---|---|---|
| `JWT_SECRET` | Clé de signature des tokens (obligatoire) | – |
| `MONGO_URI` | Connexion MongoDB, nom de base compris | `mongodb://localhost:27017/rhconnect` |
| `OLLAMA_URL`, `OLLAMA_MODEL` | IA locale | `http://localhost:11434`, `llama3.1:latest` |
| `SEED_PASSWORD` | Mot de passe des comptes de démonstration, à leur création | – (vide : aucun compte créé) |
| `RATE_LIMIT_LOGIN`, `RATE_LIMIT_REGISTER` | Connexions / 15 min et inscriptions / h, par IP | `30`, `10` |
| `TRUST_FORWARDED_HEADERS` | À activer uniquement derrière un proxy de confiance | `false` |

## Endpoints principaux

- `POST /api/auth/register`
- `POST /api/auth/login`
- `POST /api/auth/refresh-token`
- `GET /api/public/health`
- `GET /api/offers`
- `POST /api/offers`
- `GET /api/admin/stats/dashboard`

## Swagger

La documentation OpenAPI est disponible sur :

- `http://localhost:8080/swagger-ui/index.html`

## Seed

Le seed exige `SEED_PASSWORD` : sans cette variable, aucun compte de démonstration n’est créé.
Il démarre automatiquement au lancement si la base est vide, ou si `SEED_FORCE=true` (**efface toutes les données**).
Sur une base existante, le démarrage ne modifie aucune donnée ; un administrateur est créé uniquement s’il n’en existe aucun.
