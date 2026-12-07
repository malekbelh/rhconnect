# Rapport Phase 2 (Measure) : Chaima Hizaoui

<div class="cover-page">

**INSTITUT SUPÉRIEUR DES ARTS MULTIMÉDIA DE LA MANOUBA (ISAMM) — 3e année INLOG 2**

## Projet RHConnect — Audit Qualité & DevOps
### Rapport individuel — Phase 2 (Measure) : Applications Web & Qualité à l'Utilisation

| Champ | Valeur |
|---|---|
| **Auteure** | Chaima Hizaoui |
| **Équipe projet** | Yosr Ben Abroug (cheffe de projet), Malek Belhouchet, Ghaya Ammari, Chaima Hizaoui |
| **Périmètre** | **A.** Applications web (Lighthouse / axe-core) — **B.** Qualité à l'utilisation (état initial descriptif) |
| **Révision mesurée** | Tag `v0-baseline` — commit `2106a26` (`2106a2643b73131429f26b3bb826d80cd95fee56`) |
| **Dates des mesures** | Lighthouse Jeu 1 : `23/11/2026` · Questionnaire : `04/12/2026` · Lighthouse Jeu 2 + axe-core : `06/12/2026` |
| **Date du rapport** | 7 décembre 2026 |

</div>

---

## Table des matières

1. [Introduction](#1-introduction)
2. [Méthodologie](#2-méthodologie)
3. [Résultats Lighthouse et axe-core](#3-résultats-lighthouse-et-axe-core)
   - 3.1 [Tableaux globaux par rôle](#31-tableaux-globaux-par-rôle)
   - 3.2 [Tableaux détaillés par page](#32-tableaux-détaillés-par-page)
   - 3.3 [Comparaison des deux jeux sur les pages communes](#33-comparaison-des-deux-jeux-sur-les-pages-communes)
   - 3.4 [Graphiques de synthèse](#34-graphiques-de-synthèse)
   - 3.5 [Audits les plus échoués](#35-audits-les-plus-échoués)
   - 3.6 [Interprétation détaillée](#36-interprétation-détaillée)
4. [Qualité à l'utilisation (état initial descriptif)](#4-qualité-à-lutilisation-état-initial-descriptif)
5. [Synthèse globale des métriques](#5-synthèse-globale-des-métriques)
6. [Limites et menaces à la validité](#6-limites-et-menaces-à-la-validité)
7. [Annexes](#7-annexes)

---

## 1. Introduction

### 1.1 Objectif de la Phase 2 (Measure)
La Phase 2 (*Measure*) de la démarche qualité/DevOps vise à établir l'**état zéro** (*baseline*) objectif, traçable et reproductible de la plateforme **RHConnect** sur la version figée **`v0-baseline` (commit `2106a26`)**. Ces mesures constituent le référentiel de comparaison avant toute remédiation en Phase 3 (*Analyze*), déploiement *staging* en Phase 4 et vérification finale sur `v1-final` en Phase 5.

### 1.2 Périmètre couvert
Ce rapport couvre intégralement les deux volets attribués à **Chaima Hizaoui** :
- **Volet A — Applications web :** audit automatisé de performance, accessibilité, bonnes pratiques et SEO via **Lighthouse `12.2.1`** (complété par **`axe-core 4.14.1`** pour la granularité WCAG 2.0/2.1 A/AA) sur les deux interfaces web de `v0-baseline`.
- **Volet B — Qualité à l'utilisation (état initial descriptif) :** exploitation et vérification arithmétique de la collecte exploratoire menée le 4 décembre 2026 (`docs/questionnaire/tableau-depouillement.md` et `docs/questionnaire/reponses.xlsx`, `n = 5` répondants), strictement distincte de la campagne formelle de 15 participants prévue sur *staging* en Phase 4.

### 1.3 Règle d'or et intégrité des mesures
- **Code applicatif non modifié :** aucune ligne du backend (`backend/`), ni des deux frontends (`frontend-public/`, `backoffice-admin/`) n'a été modifiée. Toute inspection du code ou exécution de mesure cible exclusivement le tag `v0-baseline` (`2106a26`) via worktree dédié (`../rhconnect-v0`) ou `git archive`.
- **Zéro donnée inventée :** chaque chiffre présenté provient directement des fichiers bruts exportés dans `docs/mesures/v0/` et `docs/questionnaire/`.
- **Séparation des jeux et des campagnes :** les deux jeux Lighthouse (`lighthouse/` et `lighthouse-html/`) sont analysés séparément sans moyenne mixte ; l'échantillon exploratoire `n = 5` n'est ni extrapolé ni fusionné avec la campagne Phase 4.
- **Traçabilité complète :** chaque métrique comporte sa famille, sa valeur exacte, son outil (+ version), sa commande/configuration exacte et son interprétation.

---

## 2. Méthodologie

### 2.1 Architecture réelle des frontends sur `v0-baseline` (`2106a26`)
L'inspection des manifestes et routeurs dans `../rhconnect-v0` confirme que les quatre rôles fonctionnels sont portés par **deux applications web distinctes** :
1. **`frontend-public`** (`React 19.2.8`, `react-router-dom 7.18.3`, `Vite 8.2.2`, TypeScript `~6.0.2`, port `5173`, routeur `frontend-public/src/App.tsx`) : regroupe les rôles **`public`** (`/` , `/auth/login`, `/auth/register`, `/auth/forgot-password`, ainsi que les alias `/login`, `/register`, `/auth/reset-password` et fallback `*`), **`candidat`** (9 routes sous `/candidate/*`) et **`entreprise`** (12 routes sous `/company/*`).
2. **`backoffice-admin`** (`Angular 17.3.0`, `@angular/router 17.3.0`, TypeScript `~5.4.5`, port `4200`, routeur `backoffice-admin/src/app/app.routes.ts`) : regroupe le rôle **`admin`** (`/login` public + 8 routes protégées : `/dashboard`, `/users`, `/offers`, `/applications`, `/verifications`, `/reporting`, `/settings`, `/notifications`).

> **Note de constructibilité sur `v0-baseline` :** dans `frontend-public`, `npm run build` (`tsc && vite build`) échoue sur `v0-baseline` en raison de 2 erreurs TypeScript préexistantes dans `CreateOfferPage.tsx` (imports inutilisés `ShieldAlert` et `ShieldCheck`, consigné dans `docs/mesures/v0/frontend-public-build.status = ECHEC`). Conformément aux scripts d'analyse, les mesures Lighthouse utilisent `npx vite build` + `npx vite preview` sans modifier le code source.

### 2.2 Outils, environnements et écarts de configuration entre les deux jeux

| Paramètre | Jeu 1 (`docs/mesures/v0/lighthouse/`) | Jeu 2 (`docs/mesures/v0/lighthouse-html/` + `lighthouse-v0.json`) |
|---|---|---|
| **Outil principal** | `lighthouse@12.2.1` (CLI) | `lighthouse@12.2.1` (API Node) + `axe-core@4.14.1` + `puppeteer@24.43.1` |
| **Environnement OS** | Conteneur Docker Linux (`node:22.14.0-bookworm`) | `Linux 6.18.58.1-microsoft-standard-WSL2 (x64)`, Node `v22.23.5` |
| **Navigateur** | `HeadlessChrome/156.0.0.0` (Chromium Debian, `benchmarkIndex = 3138`) | `HeadlessChrome/158.0.0.0` (`Chrome/158.0.8127.107`, `benchmarkIndex = 2294`) |
| **Date d'exécution (UTC)** | `2026-11-23T16:58:43Z` à `17:01:28Z` | `2026-12-06T20:14:02Z` à `20:20:32Z` |
| **Mode & écran** | `desktop` (`1350×940`, `deviceScaleFactor = 1`, `mobile = false`) | `desktop` (`1350×940`, `deviceScaleFactor = 1`, `mobile = false`) |
| **Throttling** | `simulate` (`rttMs = 40`, `throughputKbps = 10240`, `cpuSlowdownMultiplier = 1`) | `simulate` (`rttMs = 40`, `throughputKbps = 10240`, `cpuSlowdownMultiplier = 1`) |
| **`disableStorageReset`** | `false` (stockage réinitialisé à chaque passage) | `true` (conservation du jeton JWT `rhconnect_access_token` et du cache navigateur) |
| **`onlyCategories`** | `null` (toutes catégories) | `["performance", "accessibility", "best-practices", "seo"]` |
| **Couverture & runs** | **4 pages** publiques × **3 runs** (`24` fichiers : `12` JSON + `12` HTML) | **33 pages** (publiques + authentifiées) × **1 run** (`33` HTML + `lighthouse-v0.{json,csv}` + `axe-v0.json`) |
| **Pré-passage sur page** | Aucun (chargement à froid) | Passage `axe-core` immédiatement avant Lighthouse sur la même session Chrome |

### 2.3 Commandes exactes et procédure de reproductibilité (brique IaC)

- **Commande exacte — Jeu 1 (`infra/analyse/run-analysis.sh`, exécutée par `scripts/analyse.sh`) :**
  ```bash
  lighthouse "$url" --quiet --preset=desktop \
    --chrome-flags="--headless=new --no-sandbox --disable-dev-shm-usage" \
    --output=json --output=html --output-path="$OUT/lighthouse/${name}-run${run}"
  ```
- **Commande exacte — Jeu 2 (`chaima-phase2/scripts/measure-web.mjs`) :**
  ```bash
  cd chaima-phase2/scripts && node measure-web.mjs all
  ```
- **Dispositif IaC reproductible (`scripts/analyse-chaima.sh` + `scripts/mesures/web/`) :**
  Pour éliminer toute dépendance aux installations manuelles du poste hôte et préparer l'intégration avec le conteneur commun de Yosr (`docker compose run analyse` en Phase 5), un service Docker Compose autonome (`mongo:7.0.14` + `analyse-web` sur `node:22.14.0-bookworm` avec versions figées `lighthouse@12.2.1`, `axe-core@4.14.1`, `puppeteer@24.43.1`, `serve@14.2.4`) extrait `v0-baseline` via `git archive`, démarre les 3 services et rejoue les audits :
  ```bash
  scripts/analyse-chaima.sh                          # Jeu 2 sur v0-baseline -> docs/mesures/v0
  RUN_JEU1=true scripts/analyse-chaima.sh            # Jeu 1 + Jeu 2 sur v0-baseline
  scripts/analyse-chaima.sh v1-final docs/mesures/v1 # Réutilisation prévue en Phase 5
  ```
  *État de vérification :* la syntaxe JavaScript (`node --check`), les scripts shell (`bash -n`, fins de ligne `LF`) et la configuration Compose (`docker compose -f scripts/mesures/web/compose.yaml config`) sont validés. L'exécution complète en conteneur n'a pas été lancée sur ce poste car le démon Docker Desktop était arrêté et les exports existants de `docs/mesures/v0/` ne devaient pas être écrasés.

---

## 3. Résultats Lighthouse et axe-core

### 3.1 Tableaux globaux par rôle

#### A. Jeu 1 (`docs/mesures/v0/lighthouse/`, 3 runs par page — médiane [min–max])

| Rôle | Application | Pages | Perf. méd. [min–max] | A11y méd. | BP méd. | SEO méd. | FCP méd. (ms) | LCP méd. (ms) | TBT méd. (ms) | CLS méd. | SI méd. (ms) |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `public` | frontend-public (React 19.2.8 + Vite 8.2.2) | 3 | **93** [73–100] | 94 | 100 | 82 | 1236 | 1236 | 0 | 0.0019 | 1298 |
| `admin` | backoffice-admin (Angular 17.3.0) | 1 | **100** [100–100] | 94 | 100 | 82 | 421 | 517 | 0 | 0.0078 | 421 |

#### B. Jeu 2 (`docs/mesures/v0/lighthouse-html/`, 1 run par page — 33 pages)

| Rôle | Application | Pages | Perf. moy. (méd. [min–max]) | A11y moy. (méd. [min–max]) | BP moy. (méd. [min–max]) | SEO moy. | FCP moy. / méd. (ms) | LCP moy. / méd. (ms) | TBT moy. / méd. (ms) | CLS moy. / méd. | SI moy. / méd. (ms) |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `public` | frontend-public (React 19.2.8 + Vite 8.2.2) | 4 | 99.75 (100 [99–100]) | 93.25 (93.5 [92–94]) | 100 (100 [100–100]) | 82 | 484.25 / 458.5 | 560 / 458.5 | 0 / 0 | 0 / 0 | 484.25 / 458.5 |
| `candidat` | frontend-public (React 19.2.8 + Vite 8.2.2) | 9 | 96.56 (100 [72–100]) | 91.22 (90 [88–95]) | 100 (100 [100–100]) | 82 | 750.78 / 459 | 871.22 / 641 | 0 / 0 | 0.01 / 0.0014 | 763.56 / 459 |
| `entreprise` | frontend-public (React 19.2.8 + Vite 8.2.2) | 11 | 99.91 (100 [99–100]) | 88.91 (89 [78–95]) | 96 (96 [96–96]) | 82 | 490.64 / 460 | 509.36 / 460 | 0 / 0 | 0 / 0.0007 | 491.55 / 460 |
| `admin` | backoffice-admin (Angular 17.3.0) | 9 | 99.78 (100 [98–100]) | 91 (91 [86–94]) | 96.44 (96 [96–100]) | 82 | 306.89 / 302 | 503.67 / 503 | 13.89 / 11 | 0.02 / 0.013 | 317.22 / 320 |

### 3.2 Tableaux détaillés par page

#### A. Jeu 1 (`docs/mesures/v0/lighthouse/`, médiane [min–max] sur 3 runs)

| Rôle | Page | URL auditée | Perf. méd. [min–max] | A11y | BP | SEO | FCP (ms) [min–max] | LCP (ms) [min–max] | TBT (ms) | CLS [min–max] | SI (ms) [min–max] |
|---|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `public` | `public-accueil` | `http://localhost:5173/` | **83** [73–92] | 92 | 100 | 82 | 1816 [1323–2022] | 1816 [1323–2022] | 0 | 0.0024 [0.0024–0.0034] | 1931 [1490–12040] |
| `public` | `public-connexion` | `http://localhost:5173/auth/login` | **93** [92–95] | 94 | 100 | 82 | 1236 [1124–1244] | 1236 [1124–1244] | 0 | 0.0013 [0.0013–0.0013] | 1298 [1211–1637] |
| `public` | `public-inscription` | `http://localhost:5173/auth/register` | **100** [96–100] | 94 | 100 | 82 | 681 [633–1111] | 681 [633–1111] | 0 | 0.0019 [0.0019–0.0019] | 681 [633–1111] |
| `admin` | `admin-connexion` | `http://localhost:4200/login` | **100** [100–100] | 94 | 100 | 82 | 421 [420–437] | 517 [515–538] | 0 | 0.0078 [0.0078–0.0078] | 421 [420–437] |

#### B. Jeu 2 (`docs/mesures/v0/lighthouse-html/`, valeur unique par page + `axe-core`)

> *Limite :* `LH_RUNS = 1` par page. Complétude vs routes de `v0-baseline` : `public` `4/4` (+ 3 alias non audités), `candidat` `9/9`, `entreprise` `11/12` (**manque `/company/offers/:id/edit`**), `admin` `9/9`.

| Rôle | Page | URL demandée | Perf. | A11y | BP | SEO | FCP (ms) | LCP (ms) | TBT (ms) | CLS | SI (ms) | Viol. `axe` (nœuds) |
|---|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `public` | `public-accueil` | `http://localhost:5173/` | 99 | 92 | 100 | 82 | 563 | 866 | 0 | 0.002 | 563 | 2 (9) |
| `public` | `public-connexion` | `http://localhost:5173/auth/login` | 100 | 94 | 100 | 82 | 457 | 457 | 0 | 0 | 457 | 2 (4) |
| `public` | `public-inscription` | `http://localhost:5173/auth/register` | 100 | 94 | 100 | 82 | 459 | 459 | 0 | 0 | 459 | 2 (4) |
| `public` | `public-mot-de-passe-oublie` | `http://localhost:5173/auth/forgot-password` | 100 | 93 | 100 | 82 | 458 | 458 | 0 | 0 | 458 | 2 (4) |
| `candidat` | `candidat-candidatures` | `http://localhost:5173/candidate/applications` | 97 | 88 | 100 | 82 | 1021 | 1021 | 0 | 0.0014 | 1021 | 4 (15) |
| `candidat` | `candidat-dashboard` | `http://localhost:5173/candidate/dashboard` | 72 | 92 | 100 | 82 | 2524 | 2524 | 0 | 0.0014 | 2635 | 3 (17) |
| `candidat` | `candidat-ia` | `http://localhost:5173/candidate/ai-assistant` | 100 | 95 | 100 | 82 | 457 | 673 | 0 | 0.0012 | 457 | 2 (8) |
| `candidat` | `candidat-notifications` | `http://localhost:5173/candidate/notifications` | 100 | 95 | 100 | 82 | 450 | 755 | 0 | 0.0302 | 454 | 2 (13) |
| `candidat` | `candidat-offre-detail` | `http://localhost:5173/candidate/offers/6b15c0f67b02686e8f25ef5c` | 100 | 95 | 100 | 82 | 474 | 587 | 0 | 0.0014 | 474 | 2 (10) |
| `candidat` | `candidat-offres` | `http://localhost:5173/candidate/offers` | 100 | 88 | 100 | 82 | 457 | 457 | 0 | 0.0014 | 457 | 4 (27) |
| `candidat` | `candidat-parametres` | `http://localhost:5173/candidate/settings` | 100 | 89 | 100 | 82 | 456 | 595 | 0 | 0.0069 | 456 | 4 (11) |
| `candidat` | `candidat-profil` | `http://localhost:5173/candidate/profile` | 100 | 89 | 100 | 82 | 459 | 641 | 0 | 0.0014 | 459 | 3 (9) |
| `candidat` | `candidat-verification` | `http://localhost:5173/candidate/verification` | 100 | 90 | 100 | 82 | 459 | 588 | 0 | 0.0014 | 459 | 3 (11) |
| `entreprise` | `entreprise-candidatures` | `http://localhost:5173/company/applications` | 100 | 88 | 96 | 82 | 456 | 456 | 0 | 0.0001 | 456 | 3 (13) |
| `entreprise` | `entreprise-dashboard` | `http://localhost:5173/company/dashboard` | 100 | 92 | 96 | 82 | 533 | 596 | 0 | 0.0243 | 533 | 3 (11) |
| `entreprise` | `entreprise-dossiers` | `http://localhost:5173/company/dossiers` | 100 | 90 | 96 | 82 | 457 | 526 | 0 | 0.0007 | 457 | 2 (8) |
| `entreprise` | `entreprise-ia` | `http://localhost:5173/company/ai-assistant` | 100 | 90 | 96 | 82 | 460 | 460 | 0 | 0.0096 | 460 | 2 (7) |
| `entreprise` | `entreprise-notifications` | `http://localhost:5173/company/notifications` | 100 | 92 | 96 | 82 | 459 | 459 | 0 | 0.0041 | 459 | 2 (7) |
| `entreprise` | `entreprise-nouvelle-offre` | `http://localhost:5173/company/offers/new` | 100 | 78 | 96 | 82 | 459 | 459 | 0 | 0 | 459 | 4 (10) |
| `entreprise` | `entreprise-offres` | `http://localhost:5173/company/offers` | 100 | 88 | 96 | 82 | 468 | 468 | 0 | 0.0014 | 468 | 3 (14) |
| `entreprise` | `entreprise-parametres` | `http://localhost:5173/company/settings` | 100 | 89 | 96 | 82 | 460 | 460 | 0 | 0.0007 | 460 | 3 (8) |
| `entreprise` | `entreprise-profil` | `http://localhost:5173/company/profile` | 99 | 88 | 96 | 82 | 707 | 707 | 0 | 0 | 707 | 3 (11) |
| `entreprise` | `entreprise-stats` | `http://localhost:5173/company/stats` | 100 | 95 | 96 | 82 | 482 | 556 | 0 | 0.0007 | 482 | 1 (6) |
| `entreprise` | `entreprise-verification` *(redirigée)* | `http://localhost:5173/company/verification` | 100 | 88 | 96 | 82 | 456 | 456 | 0 | 0.0007 | 466 | 3 (9) |
| `admin` | `admin-applications` | `http://localhost:4200/applications` | 100 | 92 | 96 | 82 | 301 | 455 | 20 | 0.013 | 325 | 4 (21) |
| `admin` | `admin-dashboard` | `http://localhost:4200/dashboard` | 100 | 93 | 96 | 82 | 302 | 531 | 22 | 0.0179 | 322 | 3 (12) |
| `admin` | `admin-login` | `http://localhost:4200/login` | 100 | 94 | 100 | 82 | 320 | 344 | 0 | 0.0003 | 320 | 1 (1) |
| `admin` | `admin-notifications` | `http://localhost:4200/notifications` | 100 | 93 | 96 | 82 | 315 | 493 | 7 | 0.0013 | 315 | 3 (5) |
| `admin` | `admin-offers` | `http://localhost:4200/offers` | 100 | 91 | 96 | 82 | 299 | 495 | 1 | 0.0189 | 299 | 3 (13) |
| `admin` | `admin-reporting` | `http://localhost:4200/reporting` | 100 | 86 | 96 | 82 | 311 | 554 | 17 | 0.0002 | 330 | 4 (14) |
| `admin` | `admin-settings` | `http://localhost:4200/settings` | 98 | 88 | 96 | 82 | 302 | 503 | 11 | 0.0981 | 302 | 4 (9) |
| `admin` | `admin-users` | `http://localhost:4200/users` | 100 | 91 | 96 | 82 | 298 | 545 | 9 | 0.014 | 298 | 3 (20) |
| `admin` | `admin-verifications` | `http://localhost:4200/verifications` | 100 | 91 | 96 | 82 | 314 | 613 | 38 | 0.0001 | 344 | 3 (18) |

### 3.3 Comparaison des deux jeux sur les pages communes

| Page (Jeu 1 / Jeu 2) | Perf. J1 (méd. [min–max]) | Perf. J2 (1 run) | A11y J1 / J2 | BP J1 / J2 | SEO J1 / J2 | FCP J1 / J2 (ms) | LCP J1 / J2 (ms) | SI J1 / J2 (ms) |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| `public-accueil` / `public-accueil` | 83 [73–92] | 99 | 92 / 92 | 100 / 100 | 82 / 82 | 1816 / 563 | 1816 / 866 | 1931 / 563 |
| `public-connexion` / `public-connexion` | 93 [92–95] | 100 | 94 / 94 | 100 / 100 | 82 / 82 | 1236 / 457 | 1236 / 457 | 1298 / 457 |
| `public-inscription` / `public-inscription` | 100 [96–100] | 100 | 94 / 94 | 100 / 100 | 82 / 82 | 681 / 459 | 681 / 459 | 681 / 459 |
| `admin-connexion` / `admin-login` | 100 [100–100] | 100 | 94 / 94 | 100 / 100 | 82 / 82 | 421 / 320 | 517 / 344 | 421 / 320 |

**Explication factuelle des écarts :**
- **Invariance des critères structurels (`A11y`, `BP`, `SEO`) :** les scores sont identiques au point près entre Jeu 1 et Jeu 2 (`92` et `94` en accessibilité, `100` en bonnes pratiques, `82` en SEO), démontrant que la structure DOM/HTML de `v0-baseline` n'a pas varié.
- **Divergence en Performance (`public-accueil` : `83` vs `99` ; `public-connexion` : `93` vs `100`) :** dans le Jeu 1 (`disableStorageReset = false`), chaque passage charge à froid le bundle Vite non découpé (`693,36 kB` bruts) et les ressources initiales (`SI = 12 040 ms` au run 1 de `public-accueil`, médiane `1931 ms`). Dans le Jeu 2 (`disableStorageReset = true` juste après `axe-core`), le cache HTTP chaud réduit FCP/LCP à `563 / 866 ms` sur `public-accueil` et `457 / 457 ms` sur `public-connexion`.
- **Conditions matérielles distinctes :** `HeadlessChrome/156` (benchmarkIndex `3138`, Docker Linux) contre `HeadlessChrome/158` (benchmarkIndex `2294`, WSL2 Ubuntu).

### 3.4 Graphiques de synthèse

*Voir les graphiques vectoriels intégrés dans la version HTML/PDF ([`rapport-phase2-chaima.html`](./rapport-phase2-chaima.html)) présentant les 4 scores Lighthouse sur les 33 pages.*

*Voir le graphique comparatif des Web Vitals (FCP, LCP, Speed Index, TBT, CLS) par rôle dans la version HTML/PDF ([`rapport-phase2-chaima.html`](./rapport-phase2-chaima.html)).*

### 3.5 Audits les plus échoués

#### Top des audits Lighthouse échoués par rôle (Jeu 2, 33 pages)

**Rôle `public` (4 pages) :**

| Catégorie | Audit ID | Intitulé | Pages concernées |
|---|---|---|---:|
| Performance | `first-contentful-paint` | First Contentful Paint | 1/4 |
| Performance | `largest-contentful-paint` | Largest Contentful Paint | 1/4 |
| Accessibilité | `color-contrast` | Background and foreground colors do not have a sufficient contrast ratio. | 4/4 |
| Accessibilité | `heading-order` | Heading elements are not in a sequentially-descending order | 4/4 |
| Bonnes pratiques | `valid-source-maps` | Missing source maps for large first-party JavaScript | 4/4 |
| SEO | `meta-description` | Document does not have a meta description | 4/4 |
| SEO | `robots-txt` | robots.txt is not valid | 4/4 |

**Rôle `candidat` (9 pages) :**

| Catégorie | Audit ID | Intitulé | Pages concernées |
|---|---|---|---:|
| Performance | `uses-text-compression` | Enable text compression | 9/9 |
| Performance | `largest-contentful-paint` | Largest Contentful Paint | 6/9 |
| Performance | `first-contentful-paint` | First Contentful Paint | 2/9 |
| Performance | `speed-index` | Speed Index | 2/9 |
| Performance | `interactive` | Time to Interactive | 1/9 |
| Accessibilité | `color-contrast` | Background and foreground colors do not have a sufficient contrast ratio. | 9/9 |
| Accessibilité | `label-content-name-mismatch` | Elements with visible text labels do not have matching accessible names. | 9/9 |
| Accessibilité | `heading-order` | Heading elements are not in a sequentially-descending order | 3/9 |
| Accessibilité | `select-name` | Select elements do not have associated label elements. | 3/9 |
| Accessibilité | `button-name` | Buttons do not have an accessible name | 1/9 |
| Bonnes pratiques | `valid-source-maps` | Missing source maps for large first-party JavaScript | 9/9 |
| SEO | `meta-description` | Document does not have a meta description | 9/9 |
| SEO | `robots-txt` | robots.txt is not valid | 9/9 |

**Rôle `entreprise` (11 pages) :**

| Catégorie | Audit ID | Intitulé | Pages concernées |
|---|---|---|---:|
| Performance | `uses-text-compression` | Enable text compression | 6/11 |
| Performance | `largest-contentful-paint` | Largest Contentful Paint | 2/11 |
| Performance | `first-contentful-paint` | First Contentful Paint | 1/11 |
| Accessibilité | `color-contrast` | Background and foreground colors do not have a sufficient contrast ratio. | 11/11 |
| Accessibilité | `select-name` | Select elements do not have associated label elements. | 7/11 |
| Accessibilité | `heading-order` | Heading elements are not in a sequentially-descending order | 6/11 |
| Accessibilité | `button-name` | Buttons do not have an accessible name | 2/11 |
| Accessibilité | `label` | Form elements do not have associated labels | 1/11 |
| Bonnes pratiques | `errors-in-console` | Browser errors were logged to the console | 11/11 |
| Bonnes pratiques | `valid-source-maps` | Missing source maps for large first-party JavaScript | 11/11 |
| SEO | `meta-description` | Document does not have a meta description | 11/11 |
| SEO | `robots-txt` | robots.txt is not valid | 11/11 |

**Rôle `admin` (9 pages) :**

| Catégorie | Audit ID | Intitulé | Pages concernées |
|---|---|---|---:|
| Performance | `uses-long-cache-ttl` | Serve static assets with an efficient cache policy | 9/9 |
| Performance | `uses-text-compression` | Enable text compression | 4/9 |
| Performance | `max-potential-fid` | Max Potential First Input Delay | 3/9 |
| Performance | `cumulative-layout-shift` | Cumulative Layout Shift | 1/9 |
| Performance | `largest-contentful-paint` | Largest Contentful Paint | 1/9 |
| Accessibilité | `color-contrast` | Background and foreground colors do not have a sufficient contrast ratio. | 9/9 |
| Accessibilité | `aria-allowed-role` | Uses ARIA roles on incompatible elements | 8/9 |
| Accessibilité | `select-name` | Select elements do not have associated label elements. | 5/9 |
| Accessibilité | `heading-order` | Heading elements are not in a sequentially-descending order | 2/9 |
| Accessibilité | `button-name` | Buttons do not have an accessible name | 1/9 |
| Bonnes pratiques | `errors-in-console` | Browser errors were logged to the console | 8/9 |
| SEO | `meta-description` | Document does not have a meta description | 9/9 |
| SEO | `robots-txt` | robots.txt is not valid | 9/9 |

#### Complément `axe-core 4.14.1` (Jeu 2, 33 pages : `92` occurrences de violations, `359` nœuds impactés)

| Règle `axe-core` | Impact WCAG | Pages affectées | Nœuds impactés |
|---|---|---:|---:|
| `color-contrast` | serious | 33/33 | 268 |
| `select-name` | critical | 15/33 | 28 |
| `heading-order` | moderate | 15/33 | 17 |
| `label-content-name-mismatch` | serious | 9/33 | 9 |
| `aria-allowed-role` | minor | 8/33 | 8 |
| `button-name` | critical | 4/33 | 11 |
| `label` | critical | 3/33 | 5 |
| `landmark-unique` | moderate | 3/33 | 3 |
| `nested-interactive` | serious | 1/33 | 9 |
| `empty-heading` | minor | 1/33 | 1 |

#### Audits échoués sur le Jeu 1 (`docs/mesures/v0/lighthouse/`, 4 pages × 3 runs)
- **Performance :** `unused-css-rules`, `unused-javascript` (`4/4` pages) ; `first-contentful-paint`, `largest-contentful-paint`, `speed-index`, `uses-rel-preconnect` (`3/4` pages `frontend-public`) ; `uses-long-cache-ttl` (`1/4` `admin-connexion`).
- **Accessibilité :** `color-contrast` (`4/4` pages) ; `heading-order` (`3/4` `frontend-public`).
- **Bonnes pratiques :** `valid-source-maps` (`3/4` `frontend-public`, poids `0` sans pénalité sur le score `100`).
- **SEO :** `meta-description` et `robots-txt` (`4/4` pages, `16 errors found` dû au fallback HTML du routeur SPA).

### 3.6 Interprétation détaillée
- **Performance (Jeu 1 vs Jeu 2) :** Sur `backoffice-admin` (Angular 17), le découpage en *chunks* natif assure d'excellents temps de premier affichage (`FCP` médian `302 ms` en Jeu 2, `421 ms` à froid en Jeu 1, score `98–100`). Sur `frontend-public` (React 19 + Vite), l'absence de découpage (*code splitting*) sur le bundle principal (`693 kB`) pénalise le premier chargement à froid en Jeu 1 (`public-accueil` médiane `83`, `public-connexion` médiane `93`). En Jeu 2, malgré le cache chaud (`99–100` sur 22/24 pages React), **`candidat-dashboard` chute à `72`** (`FCP = LCP = 2524 ms`, `SI = 2635 ms`) et `candidat-candidatures` à `97` (`1021 ms`), traduisant un blocage ou une attente de rendu initial spécifique aux données du tableau de bord candidat.
- **Web Vitals (`FCP`, `LCP`, `TBT`, `CLS`, `SI`) :** Le `TBT` est nul (`0 ms`) sur l'ensemble de `frontend-public` et très faible sur `backoffice-admin` (médiane `11 ms`, max `38 ms` sur `admin-verifications`). La stabilité visuelle (`CLS`) est bonne sur 32/33 pages (`≤ 0,0302`), à l'exception d'**`admin-settings`** qui atteint **`0,0981`**, frôlant le seuil de `0,10`.
- **Accessibilité (`78` à `95`, aucune page à `100`) :** Les échecs sont systématiques sur le contraste des couleurs (`color-contrast` sur **33/33 pages**, `268` nœuds `axe-core`), les sélecteurs sans libellé (`select-name` sur `15/33` pages, impact *critical* dans `axe-core`), la hiérarchie des titres (`heading-order` sur `15/33`), la non-correspondance label/nom accessible sur le parcours candidat (`label-content-name-mismatch` sur `9/9` pages `candidat`) et les attributs ARIA invalides sur le back-office (`aria-allowed-role` sur `8/9` pages `admin`). La page la plus dégradée est **`entreprise-nouvelle-offre` (`78/100`)**.
- **Bonnes pratiques (`100` public/candidat vs `96` entreprise/admin) :** L'inspection des rapports JSON montre que la perte systématique de 4 points sur **11/11 pages `entreprise`** et **8/9 pages `admin`** provient de l'audit `errors-in-console` : côté entreprise, l'appel à `/api/company/contacts` retourne **HTTP 500** ; côté admin, des erreurs console de récupération des notifications (`Erreur lors de la récupération des notifications`) sont journalisées à chaque vue authentifiée. `valid-source-maps` a un poids `0` et n'abaisse pas le score.
- **SEO (`82/100` uniforme sur 33/33 pages) :** Score strictement identique partout en raison des deux mêmes audits de poids `1` en échec sur les deux applications : absence de balise `<meta name="description">` (`meta-description`) et absence de fichier `robots.txt` valide (`robots-txt` reçoit le document HTML du routeur SPA).

---

## 4. Qualité à l'utilisation (état initial descriptif)

> **Avertissement méthodologique :** L'échantillon exploratoire (`n = 5` répondants : `3` candidats, `2` entreprises, `0` admin, collecté le 4 décembre 2026 en local) fournit un **état initial descriptif**. Il ne permet aucune inférence statistique et reste **strictement séparé** de la campagne formelle de **15 participants (`60` passages)** prévue sur *staging* en Phase 4.

### 4.1 Recalcul, vérification et incohérences relevées
Le croisement de [`docs/questionnaire/tableau-depouillement.md`](../../questionnaire/tableau-depouillement.md) avec les 86 colonnes brutes de [`docs/questionnaire/reponses.xlsx`](../../questionnaire/reponses.xlsx) fait apparaître quatre écarts documentés sans correction silencieuse :
1. **SUS de `R1` (`77,5` strict vs `85` retenu) :** selon la formule de Brooke (1996) — $\text{SUS} = 2{,}5 \times [\sum_{\text{impairs}}(q_i-1) + \sum_{\text{pairs}}(5-q_i)]$ — les répondants `R2..R5` obtiennent exactement **`75,0`** (`[4,2,4,2,4,2,4,2,4,2]`, somme `30`). Pour `R1`, l'item 1 (`[BM]`) est **vide** dans `reponses.xlsx` (`[null,1,4,1,4,1,4,1,3,1]`). Sans imputation, la somme des 9 items présents vaut `31`, soit **`77,5`** et une moyenne globale de **`75,5 / 100`** (≠ `77`). Le score `85` du dépouillement correspond à une imputation de l'item 1 à `4`, donnant une moyenne de **`77,0 / 100`**.
2. **Réussite brute vs dépouillement (`8/20` vs `11/20`) :** dans `reponses.xlsx`, `R1` a des cellules vides pour la réussite de `A2` (`[AI]`), `A3` (`[AM]`) et `A4` (`[AQ]`) (ainsi que pour le rôle `[AA]` et l'importance `[N]`, plus des valeurs `96`, `100`, `104`, `4.0` dans les champs texte). Le fichier brut compte `8` `"Oui, seul(e)"`, `9` `"Non"` et `3` vides ; `tableau-depouillement.md` retient `11/20` (`55 %`), cohérent avec les notes d'aisance de `R1` (`7, 7, 6/7`) et `CE=Non`.
3. **Durée moyenne vs médiane :** `tableau-depouillement.md` publie des moyennes ; les deux indicateurs (moyenne et médiane) sont présentés ci-après.
4. **Effectif du critère 1 d'importance :** `tableau-depouillement.md` annonce `5` réponses sur tous les critères, alors que le premier critère (*« Je peux faire tout ce que je suis venu faire »*) repose sur `n = 4` (`R1` vide).

### 4.2 Résultats par tâche et comparaison aux seuils

| Tâche | Profil (`n`) | Réussite (dépouill.) | Réussite brute (`xlsx`) | Blocage (dépouill.) | Durée moy. / méd. (min) | Aisance moy. / méd. (1–7) | Statut vs seuils (≥ 70 %, méd. ≤ 3 min [A1 ≤ 2 min ; alerte 5 min], ≤ 20 %) |
|---|---:|---:|---:|---:|---:|---:|---|
| **A1** — Créer un compte | Candidat (`3`) | `3/3` (`100 %`) | `3/3` | `0 %` | `2,33` / `2,0` | `6,00` / `6,0` | **Conforme** (méd. `2,0 min` à la limite `≤ 2 min`) |
| **A2** — Compléter le profil | Candidat (`3`) | `3/3` (`100 %`) | `2/3` (`1` vide) | `0 %` | `2,67` / `3,0` | `5,33` / `5,0` | **Conforme** (dépouill. ; méd. `3,0 min` à la limite `≤ 3 min`) |
| **A3** — Trouver l'offre PFE | Candidat (`3`) | `1/3` (`33 %`) | `0/3` (`1` vide, `2` Non) | **66,7 %** | `2,00` / `2,0` | `3,67` / `2,0` | **Non conforme** (aucune offre PFE active ; durée méd. `≤ 3 min`) |
| **A4** — Postuler et retrouver | Candidat (`3`) | `2/3` (`67 %`) | `1/3` (`1` vide, `1` Non) | **33,3 %** | `3,33` / `3,0` | `4,33` / `5,0` | **Non conforme** (`< 70 %`, blocage `> 20 %` ; durée méd. `3,0 min` ≤ `3 min`, 1 passage au plafond `5 min`) |
| **B1** — Connexion & vérif. RNE | Entreprise (`2`) | `2/2` (`100 %`) | `2/2` | `0 %` | `2,50` / `2,5` | `5,50` / `5,5` | **Conforme** |
| **B2** — Créer une offre | Entreprise (`2`) | `0/2` (`0 %`) | `0/2` | **100 %** | `2,00` / `2,0` | `2,00` / `2,0` | **Non conforme** (verrou RNE ; durée méd. `≤ 3 min`) |
| **B3** — Modifier une offre | Entreprise (`2`) | `0/2` (`0 %`) | `0/2` | **100 %** | `1,50` / `1,5` | `2,00` / `2,0` | **Non conforme** (0 offre existante ; durée méd. `≤ 3 min`) |
| **B4** — Traiter une candidature | Entreprise (`2`) | `0/2` (`0 %`) | `0/2` | **100 %** | `1,50` / `1,5` | `2,00` / `2,0` | **Non conforme** (0 candidature reçue ; durée méd. `≤ 3 min`) |
| **Global** | **5 (`20` passages)** | **`11/20` (`55 %`)** | `8/20` (`40 %`) | **`9/20` (`45 %`)** | `2,17` / `2,0` | `3,85` / `3,5` | **Non conforme** (seuil global ≥ 60 %, blocage ≤ 20 % ; durée méd. `≤ 3 min`) |

*Voir le graphique Réussite vs Blocage par étape (A1–B4) par rapport au seuil de 70 % dans la version HTML/PDF ([`rapport-phase2-chaima.html`](./rapport-phase2-chaima.html)).*

### 4.3 SUS, satisfaction post-essai et interprétation
- **Score SUS (`77,0 / 100` dépouillement ; `75,5 / 100` strict) :** dépasse le seuil `≥ 68` (et même la cible `75` du contrat qualité). Les répondants jugent l'interface cohérente et facile à prendre en main, mais ce score positif masque un blocage métier sévère sur les parcours complets.
- **Importance pré-essai et satisfaction post-essai (`1–5`) :** conformément à `docs/questionnaire/tableau-depouillement.md` et `docs/contrat-qualite.md`, l'importance pré-essai et la satisfaction post-essai ne sont pas soustraites : l'importance sert à prioriser les attentes, et la satisfaction est comparée au seuil cible `≥ 4,0/5`.

| Critère | Importance moy. (1–5) | Satisfaction moy. (1–5) | Seuil (`Sat. ≥ 4,0`) | Statut |
|---|---:|---:|---:|---|
| Je peux faire tout ce que je suis venu faire | `5,00` (`n=4`) | `3,40` | ≥ 4,0 | **Non conforme** |
| Les pages s'affichent vite | `5,00` | `4,20` | ≥ 4,0 | **Conforme** |
| Les textes et les boutons sont clairs | `4,80` | `4,20` | ≥ 4,0 | **Conforme** |
| L'affichage est lisible sur mon appareil | `4,80` | `4,20` | ≥ 4,0 | **Conforme** |
| L'application fonctionne sans erreur ni blocage | `5,00` | `3,40` | ≥ 4,0 | **Non conforme** (`4/5` en erreur) |
| Ce que j'ai saisi ou envoyé est conservé | `5,00` | `4,20` | ≥ 4,0 | **Conforme** |
| Mes données personnelles sont protégées | `5,00` | `3,60` | ≥ 4,0 | **Non conforme** |
| Les comptes et les offres sont vérifiés | `5,00` | `3,20` | ≥ 4,0 | **Non conforme** |

> *Interprétation :* L'ergonomie de surface (vitesse, clarté, lisibilité, conservation à `4,20/5`) est bien perçue, mais **l'efficacité métier échoue (`55 %` global, `45 %` de blocages, `80 %` d'erreurs signalées)** et la **confiance (`3,20/5` sur la vérification et `3,60/5` sur la protection des données)** constitue le principal déficit perçu.

---

## 5. Synthèse globale des métriques

### 5.1 Tableau récapitulatif normé de toutes les métriques

| Famille | Valeur exacte | Outil (version) | Commande / config exacte | Interprétation |
|---|---|---|---|---|
| Applications web — Performance (Jeu 1, 4 pages) | Méd. : `83` (`public-accueil`), `93` (`public-connexion`), `100` (`public-inscription`, `admin-connexion`) | Lighthouse `12.2.1` (`HeadlessChrome/156`) | `lighthouse "$url" --quiet --preset=desktop --output=json --output=html` (`disableStorageReset=false`, 3 runs) | Chargement à froid pénalisé sur `frontend-public` (bundle monolithique `693 kB`) ; `backoffice-admin` optimal (`100`). |
| Applications web — Performance (Jeu 2, 33 pages) | Moy. (méd. [min–max]) : `public` `99,75` (`100` [99–100]), `candidat` `96,56` (`100` [72–100]), `entreprise` `99,91` (`100` [99–100]), `admin` `99,78` (`100` [98–100]) | Lighthouse `12.2.1` (`Chrome/158.0.8127.107`) | `node measure-web.mjs all` (`desktopConfig`, `disableStorageReset=true`, `LH_RUNS=1`, après `axe-core`) | Cache chaud favorable sur 31/33 vues, mais point bas critique sur `candidat-dashboard` (`72`) et léger ralentissement sur `candidat-candidatures` (`97`). |
| Applications web — Web Vitals (FCP / LCP / TBT / CLS / SI, Jeu 2) | Méd. rôle : `public` `458,5 / 458,5 / 0 ms / 0 / 458,5 ms` ; `candidat` `459 / 641 / 0 ms / 0,0014 / 459 ms` ; `entreprise` `460 / 460 / 0 ms / 0,0007 / 460 ms` ; `admin` `302 / 503 / 11 ms / 0,013 / 320 ms` | Lighthouse `12.2.1` | Idem Jeu 2 (`simulate` rtt=40ms, 10240 kbps) | Bon comportement global sur cache chaud sauf `candidat-dashboard` (`FCP=LCP=2524 ms`, `SI=2635 ms`) et `admin-settings` (`CLS=0,0981` proche de `0,1`). |
| Applications web — Web Vitals (Jeu 1 à froid) | Méd. FCP/LCP/SI : `public-accueil` `1816/1816/1931 ms`, `public-connexion` `1236/1236/1298 ms`, `public-inscription` `681/681/681 ms`, `admin-connexion` `421/517/421 ms` ; `TBT=0 ms` | Lighthouse `12.2.1` | Idem Jeu 1 (`disableStorageReset=false`, 3 runs) | Met en évidence le coût du chargement initial à froid sur `frontend-public` (`SI` jusqu'à `12 040 ms` au run 1 de l'accueil). |
| Applications web — Accessibilité | Jeu 1 : `92` (`accueil`), `94` (`connexion`, `inscription`, `admin-connexion`) ; Jeu 2 moy. (méd. [min–max]) : `public` `93,25` (`93,5` [92–94]), `candidat` `91,22` (`90` [88–95]), `entreprise` `88,91` (`89` [78–95]), `admin` `91` (`91` [86–94]) | Lighthouse `12.2.1` + `axe-core 4.14.1` | `node measure-web.mjs all` (`92` violations `axe`, `359` nœuds sur 33 pages) | Aucune page à 100. Défauts transversaux : `color-contrast` (`33/33`, `268` nœuds), `select-name` (`15/33`), `heading-order` (`15/33`), `label-content-name-mismatch` (`9/9` candidat), `aria-allowed-role` (`8/9` admin). Point bas : `entreprise-nouvelle-offre` (`78`). |
| Applications web — Bonnes pratiques | Jeu 1 : `100` (`4/4`) ; Jeu 2 : `public` `100`, `candidat` `100`, `entreprise` `96` (`11/11`), `admin` `96` sur `8/9` (`100` sur `admin-login`) | Lighthouse `12.2.1` | Jeu 1 & Jeu 2 (`desktop`) | Pénalité systématique de 4 points sur `entreprise` et `admin` authentifiés due aux `errors-in-console` (HTTP 500 `/api/company/contacts` et erreurs notifications admin). |
| Applications web — SEO | **`82 / 100`** uniforme sur `4/4` (Jeu 1) et `33/33` (Jeu 2) | Lighthouse `12.2.1` | Jeu 1 & Jeu 2 (`desktop`) | Échec identique sur les deux applications : absence de `meta-description` et de `robots.txt` valide (`robots-txt` reçoit du HTML). |
| Qualité à l'utilisation — Efficacité (réussite) | Global `11/20` (**55 %**) dépouillement (`8/20` brut `xlsx`) ; `A1` `100 %`, `A2` `100 %`, `A3` `33 %`, `A4` `67 %`, `B1` `100 %`, `B2–B4` `0 %` | Google Forms + Excel (`reponses.xlsx`) | Dépouillement exploratoire (`n=5`, 04/12/2026) + extraction XML Node `v24.21.0` | Sous le seuil plancher `≥ 60 %` global et `≥ 70 %` sur `A3`, `A4`, `B2–B4`. Échecs expliqués par le manque de données initiales et le blocage RNE. |
| Qualité à l'utilisation — Efficacité (blocages & erreurs) | Blocages : `9/20` (**45 %**) ; Erreurs perçues : `4/5` (**80 %**) | Google Forms (`reponses.xlsx`) | Comptage échecs/blocages + colonne `[CE]` | Dépasse le seuil `≤ 20 %` de blocages ; forte perception d'anomalie côté testeurs (`4/5`). |
| Qualité à l'utilisation — Efficience (durée) | Médianes : `1,5` à `3,0 min` (global `2,0 min` ; `A1 = 2,0 min`) ; Moyennes : `1,50` à `3,33 min` | Chronomètre observateur + Google Forms | Colonnes `[AF..BJ]` de `reponses.xlsx` | Médianes conformes au seuil `≤ 3 min` (`≤ 2 min` pour `A1`), sans dépassement du plafond d'alerte de `5 min` (`A1`, `A2` et `A4` à la borne du seuil) ; les durées `B2–B4` (`1,5–2,0 min`) correspondent à des échecs rapides. |
| Qualité à l'utilisation — Satisfaction (SUS) | **`77,0 / 100`** (`85, 75, 75, 75, 75` dépouillement) ; **`75,5 / 100`** sans imputation `R1` item 1 | Grille SUS 10 items (Brooke 1996) | Colonnes `[BM..BV]` de `reponses.xlsx` | Conforme au seuil `≥ 68` ; reflète une prise en main perçue comme fluide malgré les blocages fonctionnels. |
| Qualité à l'utilisation — Satisfaction (Confiance & Confort) | Satisfaction `1–5` : `4,20` (vitesse, clarté, lisibilité, conservation), `3,60` (données), `3,40` (accomplissement, sans erreur), `3,20` (vérification) ; Importance : `4,80–5,00` | Google Forms (`reponses.xlsx`) | Colonnes `[N..U]` et `[BW..CD]` | Confort visuel conforme (`4,20 ≥ 4,0`), mais déficit marqué sur l'utilité réelle (`3,40`) et la confiance (`3,20–3,60`), pourtant jugées indispensables (`5,00/5`). |

### 5.2 Points forts, points faibles et pistes pour les Phases 3 et 5
- **Points forts constatés à `v0-baseline` :**
  - Réactivité d'exécution de `backoffice-admin` (`FCP` médian `302 ms`, `Performance` `98–100`, `TBT` médian `11 ms`) et `TBT = 0 ms` sur `frontend-public`.
  - Scores `Bonnes pratiques = 100` sur les pages publiques et le parcours candidat.
  - Score SUS exploratoire favorable (`77/100`) et bonne perception de la clarté/lisibilité (`4,20/5`).
- **Points faibles constatés à `v0-baseline` :**
  - Chargement à froid sur `frontend-public` (Jeu 1 `public-accueil` à `83`) et goulet d'étranglement spécifique sur `candidat-dashboard` (`72`, `FCP = LCP = 2524 ms`).
  - Violations d'accessibilité généralisées (`color-contrast` sur `33/33` pages, `select-name` sur `15/33`, `heading-order` sur `15/33`, `entreprise-nouvelle-offre` à `78`).
  - Erreurs console et HTTP 500 dégradant les bonnes pratiques (`96/100`) sur `entreprise` (`11/11`) et `admin` (`8/9`).
  - Plafonnement uniforme du SEO (`82/100`) sur l'ensemble des 33 pages.
  - Échec fonctionnel des scénarios d'usage (`55 %` de réussite, `45 %` de blocages) et faible confiance perçue (`3,20/5` sur la vérification).
- **Pistes d'investigation pour la Phase 3 (Analyze) et objectifs de comparaison en Phase 5 (`v1-final`) :** *(sans proposer de correctif de code à ce stade)*
  - *Phase 3 (Analyze) :* rechercher les causes profondes de la latence sur `candidat-dashboard` et au chargement à froid de `frontend-public`, analyser l'origine des erreurs HTTP 500 (`/api/company/contacts`) et console notifications, inventorier les défauts de contraste/libellés/ARIA par composant, et analyser les causes organisationnelles/données des blocages `A3`, `A4` et `B2–B4`.
  - *Phase 4 & Phase 5 (`v1-final`) :* exécuter la campagne formelle de `15` participants sur un *staging* doté d'un jeu de données amorcé complet, puis rejouer `docker compose run analyse` (fusion du dispositif `scripts/analyse-chaima.sh` avec `infra/analyse/`) en mode multi-runs (`LH_RUNS = 3`) sur `v1-final` pour mesurer les gains sur la même base outillée.

---

## 6. Limites et menaces à la validité

1. **Variabilité intrinsèque de Lighthouse et run unique sur le Jeu 2 :** le Jeu 2 repose sur `LH_RUNS = 1` ; les indicateurs temporels (`FCP`, `LCP`, `SI`) peuvent fluctuer d'un passage à l'autre (comme illustré par la dispersion `73–92` sur `public-accueil` dans le Jeu 1).
2. **Effet de cache chaud (`disableStorageReset = true` + pré-passage `axe-core`) :** nécessaire pour conserver le jeton JWT sur les 28 routes protégées du Jeu 2, ce réglage améliore artificiellement les temps de chargement par rapport à une première visite à froid (Jeu 1).
3. **Couverture incomplète d'une route dynamique :** `/company/offers/:id/edit` (`EditOfferPage`) n'a pas été mesurée dans `lighthouse-html/` (`33/34` routes canoniques).
4. **Échantillon exploratoire restreint (`n = 5`) et données incomplètes pour `R1` :** aucune conclusion statistique ne peut être tirée ; `R2..R5` présentent des notations très uniformes et `R1` comporte 4 champs structurants vides dans `reponses.xlsx`.
5. **Biais du jeu de données local lors des tests utilisateurs :** l'absence d'offre PFE active et le statut RNE non validé ont mécaniquement bloqué `A3`, `A4` et `B2–B4`, empêchant d'évaluer l'ergonomie réelle des écrans de modification d'offre et de traitement de candidature.
6. **Environnement local hétérogène :** exécution sur conteneur Docker (`HeadlessChrome/156`) pour le Jeu 1 vs WSL2 (`HeadlessChrome/158`) pour le Jeu 2, avec `vite preview` et `serve` plutôt qu'un serveur de production avec compression et en-têtes de cache configurés.

---

## 7. Annexes

### Annexe A — Liste complète des fichiers exportés dans `docs/mesures/v0/`
- **Synthèses produites :**
  - `docs/mesures/v0/lighthouse-synthese-v0.md`
  - `docs/mesures/v0/lighthouse-synthese-v0.csv`
  - `docs/mesures/v0/usage-v0.md`
  - `docs/mesures/v0/usage-v0.csv`
  - `docs/mesures/v0/rapport-phase2-chaima.md` / `.html` / `.pdf`
- **Exports agrégés Jeu 2 :** `docs/mesures/v0/lighthouse-v0.json`, `docs/mesures/v0/lighthouse-v0.csv`, `docs/mesures/v0/axe-v0.json`, `docs/mesures/v0/frontend-public-build.status`
- **Jeu 1 (`docs/mesures/v0/lighthouse/`, 24 fichiers) :** `admin-connexion-run1.report.html`, `admin-connexion-run1.report.json`, `admin-connexion-run2.report.html`, `admin-connexion-run2.report.json`, `admin-connexion-run3.report.html`, `admin-connexion-run3.report.json`, `public-accueil-run1.report.html`, `public-accueil-run1.report.json`, `public-accueil-run2.report.html`, `public-accueil-run2.report.json`, `public-accueil-run3.report.html`, `public-accueil-run3.report.json`, `public-connexion-run1.report.html`, `public-connexion-run1.report.json`, `public-connexion-run2.report.html`, `public-connexion-run2.report.json`, `public-connexion-run3.report.html`, `public-connexion-run3.report.json`, `public-inscription-run1.report.html`, `public-inscription-run1.report.json`, `public-inscription-run2.report.html`, `public-inscription-run2.report.json`, `public-inscription-run3.report.html`, `public-inscription-run3.report.json`
- **Jeu 2 (`docs/mesures/v0/lighthouse-html/`, 33 fichiers) :** `admin-applications.html`, `admin-dashboard.html`, `admin-login.html`, `admin-notifications.html`, `admin-offers.html`, `admin-reporting.html`, `admin-settings.html`, `admin-users.html`, `admin-verifications.html`, `candidat-candidatures.html`, `candidat-dashboard.html`, `candidat-ia.html`, `candidat-notifications.html`, `candidat-offre-detail.html`, `candidat-offres.html`, `candidat-parametres.html`, `candidat-profil.html`, `candidat-verification.html`, `entreprise-candidatures.html`, `entreprise-dashboard.html`, `entreprise-dossiers.html`, `entreprise-ia.html`, `entreprise-notifications.html`, `entreprise-nouvelle-offre.html`, `entreprise-offres.html`, `entreprise-parametres.html`, `entreprise-profil.html`, `entreprise-stats.html`, `entreprise-verification.html`, `public-accueil.html`, `public-connexion.html`, `public-inscription.html`, `public-mot-de-passe-oublie.html`

### Annexe B — Commandes et scripts de reproduction
**1. Point d'entrée `scripts/analyse-chaima.sh` :**
```bash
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
```

**2. Service Docker Compose `scripts/mesures/web/compose.yaml` :**
```yaml
# Service autonome de mesure web (Lighthouse + axe-core) pour RHConnect.
# Conçu pour être exécuté via scripts/analyse-chaima.sh ou fusionné dans infra/analyse/compose.yaml.
name: rhconnect-analyse-web

services:
  mongo:
    image: mongo:7.0.14
    healthcheck:
      test: ["CMD", "mongosh", "--quiet", "--eval", "db.adminCommand('ping')"]
      interval: 5s
      retries: 20

  analyse-web:
    build: .
    depends_on:
      mongo:
        condition: service_healthy
    environment:
      REF: ${REF:-v0-baseline}
      OUT_DIR: ${OUT_DIR:-docs/mesures/v0}
      OUT_PREFIX: ${OUT_PREFIX:-v0}
      SCOPE: ${SCOPE:-all}
      LH_RUNS: ${LH_RUNS:-1}
      RUN_JEU1: ${RUN_JEU1:-false}
      MONGO_URI: mongodb://mongo:27017/rhconnect
    volumes:
      - ../../..:/repo
      - m2-cache:/root/.m2
    shm_size: 1gb

volumes:
  m2-cache:
```

### Annexe C — Checklist de fin de Phase 2
- [x] Mesures sur `v0-baseline` (`2106a26`), code applicatif non modifié
- [x] Exports bruts inventoriés et intacts dans `docs/mesures/v0/` (`24` + `33` fichiers)
- [x] Chaque chiffre documenté avec famille, valeur exacte, outil (+ version), commande/config et interprétation
- [x] Écarts entre les deux jeux Lighthouse et incohérences `reponses.xlsx` vs `tableau-depouillement.md` documentés
- [x] Script reproductible (`scripts/analyse-chaima.sh` + Docker Compose) documenté et validé syntaxiquement (test complet en conteneur en attente de démarrage Docker Desktop)
- [x] Limites et menaces à la validité documentées
- [x] Rapport complet généré (`.md`, `.html`, `.pdf`)
- [ ] Commits et push effectués sur `feature/mesure-v0-chaima` *(étape 5 suivante)*
