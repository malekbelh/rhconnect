# RHConnect

Plateforme de recrutement tunisienne : des entreprises publient des offres, des candidats postulent, une
administration vérifie les comptes et les offres.

Ce dépôt est le projet de fin de module **DevOps & Qualité du Logiciel** (ISAMM, 3INLOG, 2026-2027).
L'application existait déjà ; le projet l'industrialise **sans fonctionnalité nouvelle**, selon la démarche
DMAIC : contrat de qualité ISO/IEC 25010, mesure à l'état zéro (`v0-baseline`), corrections, re-mesure
(`v1-final`) et verrous dans le pipeline.

## Sommaire

1. [Technologies](#technologies)
2. [Prérequis](#prérequis)
3. [Lancer l'application avec Docker](#lancer-lapplication-avec-docker)
4. [Lancer l'application en local (sans Docker)](#lancer-lapplication-en-local-sans-docker)
5. [Exécuter les tests](#exécuter-les-tests)
6. [Le pipeline](#le-pipeline)
7. [Le Quality Gate et ses seuils](#le-quality-gate-et-ses-seuils)
8. [Ce qui empêche la qualité de se dégrader](#ce-qui-empêche-la-qualité-de-se-dégrader)
9. [Contribuer](#contribuer)
10. [Mesurer la qualité](#mesurer-la-qualité)
11. [Taille des images](#taille-des-images)
12. [Documentation](#documentation)

## Technologies

| Partie | Dossier | Technologies |
|---|---|---|
| API | `backend/` | Java 17, Spring Boot 3.5, Spring Security (JWT), Maven |
| Base de données | — | MongoDB |
| Site public (candidats, entreprises) | `frontend-public/` | React 19, TypeScript, Vite |
| Administration | `backoffice-admin/` | Angular 17, TypeScript |
| Conteneurs | `*/Dockerfile`, `compose.yaml` | Docker multi-étapes, Docker Compose |
| CI/CD | `.github/workflows/` | GitHub Actions, images publiées sur `ghcr.io` |
| Qualité et sécurité | `infra/analyse/`, `scripts/` | SonarQube, JaCoCo, CK, Lighthouse, axe-core, Gitleaks, Trivy, npm audit |

## Prérequis

- **Avec Docker (recommandé)** : Docker avec Compose. Rien d'autre.
- **Sans Docker** : Java 17+, Maven 3.9+, Node.js 22, MongoDB 6+ sur `localhost:27017`.
- Ports libres : **8080** (API), **5173** (site public), **4200** (administration), et **27017** en local.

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
ensuite ne modifie pas une base existante. Les données MongoDB sont gardées dans un volume Docker.

Aucun secret n'est dans le dépôt : toute la configuration sensible passe par `.env`, et `.env.example`
documente les variables attendues.

## Lancer l'application en local (sans Docker)

MongoDB doit tourner sur `localhost:27017` (ou définir `MONGO_URI`).

```bash
# 1. API (http://localhost:8080)
cd backend
cp .env.example .env        # puis renseigner JWT_SECRET
mvn spring-boot:run

# 2. Site public (http://localhost:5173)
cd frontend-public
npm ci
npm run dev

# 3. Administration (http://localhost:4200)
cd backoffice-admin
npm ci
npm start
```

Le site public appelle `http://localhost:8080/api` par défaut (variable `VITE_API_URL` pour changer).
Détails de l'API : [`backend/README.md`](backend/README.md).

## Exécuter les tests

```bash
cd backend
mvn test      # tests unitaires (Surefire)
mvn verify    # tests unitaires + tests d'intégration (Failsafe) + couverture JaCoCo
```

Le rapport de couverture (tests unitaires et d'intégration fusionnés) est produit dans `backend/target/site/jacoco-merged/`. En CI, il est publié comme artefact
(`couverture-jacoco`) et envoyé à SonarQube.

Vérifier que les frontends se construisent :

```bash
cd frontend-public && npm ci && npm run build
cd backoffice-admin && npm ci && npm run build
```

## Le pipeline

Quatre workflows GitHub Actions :

| Workflow | Déclencheur | Ce qu'il fait |
|---|---|---|
| **CI** (`ci.yml`) | push et PR vers `develop` et `main` | Build → Tests unitaires → Tests d'intégration → Analyse SonarQube et **Quality Gate** → Publication du JAR. Un job « Audit des endpoints (M1) » vérifie que chaque endpoint sensible est audité. |
| **Sécurité** (`securite.yml`) | push et PR vers `develop` et `main` | Gitleaks (secrets), Trivy (CVE critiques des dépendances Java, avec vérification des exceptions de `.trivyignore.yaml`), npm audit niveau critique sur les 3 projets npm. |
| **Analyse** (`analyse.yml`) | push sur `develop` | Mesure complète de la qualité (`scripts/analyse.sh`) : mêmes outils qu'aux phases Measure et Control. |
| **Déploiement** (`deploiement.yml`) | CI verte sur `main` (ou lancement manuel) | Construit les 3 images avec un tag versionné, les publie sur `ghcr.io`, puis lance `scripts/deploy.sh` sur le staging. |

**Après chaque déploiement**, `scripts/deploy.sh` vérifie automatiquement que tout répond :
`/api/public/health` (l'API), `/api/public/stats` (l'API et MongoDB), le site public et l'administration.
Si une adresse ne répond pas à temps, le script affiche l'état des conteneurs et leurs journaux, et le
pipeline échoue.

Déployer une version à la main : `scripts/deploy.sh 1.0.3` (nécessite `.env`).

## Le Quality Gate et ses seuils

Le Quality Gate SonarQube est configuré avec les seuils du [contrat de qualité](docs/contrat-qualite.md),
pas ceux par défaut de l'outil. Il est **bloquant** : s'il échoue, l'étape « Analyse » de la CI passe au
rouge et la PR ne peut pas être fusionnée.

| Condition | Code global | Code ajouté par la PR |
|---|---|---|
| Couverture des tests du backend | ≥ 30 % | ≥ 80 % |
| Note de maintenabilité | A | A |
| Duplication | ≤ 3 % | ≤ 3 % |

Preuves : la PR #50 (code sans test, couverture du code ajouté à 0 %) a été refusée ; les PR #47 et #48
(code ajouté couvert à 78,6 %) ont été bloquées jusqu'à l'ajout de tests.

| Pipeline vert (PR #74) | Pipeline rouge (PR #50, Quality Gate) |
|---|---|
| ![Pipeline vert](docs/captures/pipeline-vert.png) | ![Pipeline rouge](docs/captures/pipeline-rouge.png) |

## Ce qui empêche la qualité de se dégrader

| Verrou | Ce qu'il bloque |
|---|---|
| `main` protégée : fusion uniquement par PR, 1 approbation, 10 contrôles verts, administrateurs inclus | un push direct, une fusion sans revue ou avec un contrôle rouge |
| `develop` protégée : 10 contrôles verts, ni *force push* ni suppression | une fusion vers `develop` avec un contrôle rouge |
| Quality Gate SonarQube | une baisse de couverture, de maintenabilité ou une hausse de duplication |
| Gitleaks (règles du projet) | un nouveau secret, y compris l'ancien mot de passe de démonstration |
| Trivy CRITICAL + vérification des exceptions | une CVE critique non justifiée, ou une justification devenue fausse |
| npm audit `--audit-level=critical` | une dépendance npm critique |
| Tests de sécurité (`ApplicationStatusRoutesSecurityTest`…) | le retour d'une faille corrigée, par exemple un candidat qui change le statut d'une candidature |
| Audit des endpoints (M1) | un endpoint sensible sans journalisation |

Les 10 contrôles obligatoires : build, tests unitaires, tests d'intégration, Gitleaks, Trivy, npm audit
(3 projets), Quality Gate SonarQube, audit des endpoints (M1).

## Contribuer

1. **Partir de `develop`** à jour, et créer une branche par tâche :
   `feature/…`, `fix/…`, `refactor/…`, `test/…`, `ci/…` ou `docs/…`.
2. **Commits** au format *Conventional Commits* : `type(portée): message`, avec le type parmi
   `feat`, `fix`, `refactor`, `test`, `ci`, `docs`, `chore`. Exemple : `fix(securite): refuser le rôle CANDIDATE sur PUT`.
3. **Ne jamais commiter de secret** : les valeurs vont dans `.env` (ignoré par Git). Une nouvelle variable
   se documente dans `.env.example`, sans valeur réelle.
4. **Tester avant de pousser** : `mvn verify` dans `backend/`. Tout code ajouté doit être couvert à 80 %.
5. **Ouvrir une PR vers `develop`**, qui doit être relue et commentée par un autre membre. Les 10 contrôles
   doivent être verts.
6. **Livraison** : une PR `develop` → `main`, approuvée par un autre membre, déclenche le déploiement sur le staging.
7. **Changer un seuil** : uniquement dans `docs/contrat-qualite.md`, avec un commit
   `docs(qualite): [seuil] [ancienne] -> [nouvelle] - [motif]`. Un seuil FERME ne peut être que resserré.

## Mesurer la qualité

La mesure est reproductible et conteneurisée : seul Docker est nécessaire.

```bash
scripts/analyse.sh                          # mesure v0-baseline -> docs/mesures/v0
scripts/analyse.sh v1-final docs/mesures/v1 # mesure v1-final    -> docs/mesures/v1
```

Le comparatif avant/après est dans [`docs/tableau-de-bord.md`](docs/tableau-de-bord.md).

## Taille des images

Avant : image en une seule étape, qui garde les outils de compilation. Après : image multi-étapes.

| Image | Avant | Après | Gain |
|---|---|---|---|
| backend | 955 Mo | 371 Mo | -61 % |
| frontend-public | 500 Mo | 82,7 Mo | -83 % |
| backoffice-admin | 912 Mo | 82,6 Mo | -91 % |

Mesure du 19/12/2026 avec `docker images` (espace disque). Pour refaire la mesure « avant » :
`docker build --target build -t rhc-avant backend`.

## Documentation

| Document | Contenu |
|---|---|
| [`docs/contrat-qualite.md`](docs/contrat-qualite.md) | Modèle ISO/IEC 25010, métriques, outils et seuils |
| [`docs/tableau-de-bord.md`](docs/tableau-de-bord.md) | Comparatif `v0-baseline` / `v1-final` |
| [`docs/mesures/v0/`](docs/mesures/v0/), [`docs/mesures/v1/`](docs/mesures/v1/) | Rapports des outils à l'état zéro et à l'état final |
| [`docs/usage-staging/`](docs/usage-staging/) | Campagne de qualité à l'utilisation sur le staging |
| [`docs/IA.md`](docs/IA.md) | Déclaration d'usage de l'IA |
| [`docs/architecture.md`](docs/architecture.md) | Architecture de l'application |

Tags : `v0-baseline` (état zéro, avant toute modification) et `v1-final` (état final re-mesuré).

**Équipe** : Yosr Ben Abroug (cheffe de projet), Chaima Hizaoui, Ghaya Ammari, Malek Belhouchet.
