# Synthèse Lighthouse — État zéro (`v0-baseline`, commit `2106a26`)

- **Périmètre :** Applications web (`frontend-public` et `backoffice-admin`)
- **Auteure :** Chaima Hizaoui
- **Référence mesurée :** tag `v0-baseline`, commit `2106a2643b73131429f26b3bb826d80cd95fee56`
- **Sources brutes :** `docs/mesures/v0/lighthouse/` (24 fichiers : 12 `.report.json` + 12 `.report.html`) et `docs/mesures/v0/lighthouse-html/` (33 fichiers `.html` avec `window.__LIGHTHOUSE_JSON__` embarqué)
- **Export tabulaire associé :** [`docs/mesures/v0/lighthouse-synthese-v0.csv`](./lighthouse-synthese-v0.csv)

> **Avertissement méthodologique :** Deux jeux d'exports Lighthouse existent dans `docs/mesures/v0/` avec des conditions d'exécution distinctes (nombre de runs, version de Chrome, `disableStorageReset`, pré-passage `axe-core` et cache HTTP). Conformément à la règle méthodologique, **aucune moyenne ne mélange les deux jeux** : ils sont présentés séparément puis comparés sur les 4 pages communes.

---

## 1. Architecture frontend et inventaire des exports (`v0-baseline`)

La vérification du code de `v0-baseline` (`../rhconnect-v0`) établit que les 4 rôles sont répartis sur **deux applications web distinctes** :
- **`frontend-public`** (`React 19.2.8`, `react-router-dom 7.18.3`, `Vite 8.2.2`, port `5173`, `frontend-public/src/App.tsx`) : héberge les rôles **`public`**, **`candidat`** et **`entreprise`**.
- **`backoffice-admin`** (`Angular 17.3.0`, `@angular/router 17.3.0`, port `4200`, `backoffice-admin/src/app/app.routes.ts`) : héberge le rôle **`admin`** (dont la page publique `/login` et 8 routes protégées).

### 1.1 Inventaire des deux jeux d'exports

| Jeu d'exports | Dossier | Fichiers | Pages couvertes | Runs / page | Complétude vs routes `v0-baseline` |
|---|---|---:|---:|---:|---|
| **Jeu 1** (`infra/analyse`) | `docs/mesures/v0/lighthouse/` | 24 (12 `.report.json` + 12 `.report.html`, 0 paire manquante) | 4 | 3 | 3 routes `public` (`/`, `/auth/login`, `/auth/register`) + 1 route `admin` (`/login`) ; **aucune page authentifiée** (`candidat`, `entreprise`, `admin` protégé). |
| **Jeu 2** (`measure-web.mjs`) | `docs/mesures/v0/lighthouse-html/` | 33 (`.html` autonomes avec LHR embarqué) | 33 | 1 | `public` : **4/4** routes canoniques (+ 3 alias non audités : `/login`, `/register`, `/auth/reset-password`, et fallback `*`) ; `candidat` : **9/9** ; `entreprise` : **11/12** (**manque `/company/offers/:id/edit`**) ; `admin` : **9/9**. |

**Anomalies / écarts constatés lors de l'inventaire :**
1. **Route manquante dans `lighthouse-html/` :** `/company/offers/:id/edit` (`EditOfferPage` dans `frontend-public/src/App.tsx`, l. 176) n'est pas couverte dans `lighthouse-html/` (33 pages auditées au lieu de 34 routes canoniques).
2. **Redirection constatée :** `entreprise-verification` (`/company/verification`) redirige vers `http://localhost:5173/company/profile?tab=verification` (`finalDisplayedUrl`).
3. **Limite du Jeu 2 :** `LH_RUNS=1` (un seul passage par page), ce qui expose les métriques de performance (FCP, LCP, SI) à la variabilité d'un run unique.
4. **Cohérence interne :** les valeurs extraites directement de `window.__LIGHTHOUSE_JSON__` des 33 fichiers HTML de `lighthouse-html/` correspondent à 100 % à `docs/mesures/v0/lighthouse-v0.json` (0 écart détecté).

---

## 2. Configuration et commandes exactes

| Paramètre | Jeu 1 (`docs/mesures/v0/lighthouse/`) | Jeu 2 (`docs/mesures/v0/lighthouse-html/`) |
|---|---|---|
| **Outil (version)** | `lighthouse@12.2.1` | `lighthouse@12.2.1` (+ `axe-core@4.14.1`, `puppeteer@24.43.1`) |
| **Navigateur** | `HeadlessChrome/156.0.0.0` (Chromium Debian Bookworm, benchmarkIndex `3138`) | `HeadlessChrome/158.0.0.0` (`Chrome/158.0.8127.107`, WSL2 Ubuntu, benchmarkIndex `2294`) |
| **Date d'exécution (UTC)** | `2026-11-23T16:58:43Z` → `17:01:28Z` | `2026-12-06T20:14:02Z` → `20:20:32Z` |
| **Mode & émulation écran** | `desktop` (`1350×940`, `deviceScaleFactor=1`, `mobile=false`) | `desktop` (`1350×940`, `deviceScaleFactor=1`, `mobile=false`) |
| **Throttling** | `simulate` (`rttMs=40`, `throughputKbps=10240`, `cpuSlowdownMultiplier=1`) | `simulate` (`rttMs=40`, `throughputKbps=10240`, `cpuSlowdownMultiplier=1`) |
| **`disableStorageReset`** | `false` (réinitialisation du stockage entre runs) | `true` (conservation du JWT `rhconnect_access_token` et du cache navigateur) |
| **`onlyCategories`** | `null` (toutes catégories) | `["performance","accessibility","best-practices","seo"]` |
| **Commande exacte** | `lighthouse "$url" --quiet --preset=desktop --chrome-flags="--headless=new --no-sandbox --disable-dev-shm-usage" --output=json --output=html --output-path="$OUT/lighthouse/${name}-run${run}"` (`infra/analyse/run-analysis.sh`) | `cd chaima-phase2/scripts && node measure-web.mjs all` (`desktopConfig`, `disableStorageReset: true`, `LH_RUNS=1`, après pré-visite `axe-core`) |

---

## 3. Résultats du Jeu 1 (`docs/mesures/v0/lighthouse/`, 3 runs par page)

### 3.1 Récapitulatif par rôle (Jeu 1)

| Rôle | Application | Pages | Perf. méd. [min–max] | A11y méd. [min–max] | BP méd. [min–max] | SEO méd. [min–max] | FCP méd. (ms) | LCP méd. (ms) | TBT méd. (ms) | CLS méd. | SI méd. (ms) |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| public | frontend-public (React 19 + Vite) | 3 | 93 [73–100] | 94 [92–94] | 100 [100–100] | 82 [82–82] | 1236 | 1236 | 0 | 0.0019 | 1298 |
| admin | backoffice-admin (Angular 17) | 1 | 100 [100–100] | 94 [94–94] | 100 [100–100] | 82 [82–82] | 421 | 517 | 0 | 0.0078 | 421 |

### 3.2 Détail par page — Médiane, min et max sur 3 runs (Jeu 1)

| Rôle | Page | URL demandée | Perf. méd. [min–max] | A11y | BP | SEO | FCP (ms) méd. [min–max] | LCP (ms) méd. [min–max] | TBT (ms) | CLS méd. [min–max] | SI (ms) méd. [min–max] |
|---|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| public | `public-accueil` | `http://localhost:5173/` | **83** [73–92] | 92 | 100 | 82 | 1816 [1323–2022] | 1816 [1323–2022] | 0 | 0.0024 [0.0024–0.0034] | 1931 [1490–12040] |
| public | `public-connexion` | `http://localhost:5173/auth/login` | **93** [92–95] | 94 | 100 | 82 | 1236 [1124–1244] | 1236 [1124–1244] | 0 | 0.0013 [0.0013–0.0013] | 1298 [1211–1637] |
| public | `public-inscription` | `http://localhost:5173/auth/register` | **100** [96–100] | 94 | 100 | 82 | 681 [633–1111] | 681 [633–1111] | 0 | 0.0019 [0.0019–0.0019] | 681 [633–1111] |
| admin | `admin-connexion` | `http://localhost:4200/login` | **100** [100–100] | 94 | 100 | 82 | 421 [420–437] | 517 [515–538] | 0 | 0.0078 [0.0078–0.0078] | 421 [420–437] |

---

## 4. Résultats du Jeu 2 (`docs/mesures/v0/lighthouse-html/`, 1 run par page, 33 pages)

> **Limite :** chaque valeur ci-dessous provient d'un **run unique** (`LH_RUNS=1`) avec `disableStorageReset=true` et après injection préalable d'`axe-core` sur la page.

### 4.1 Récapitulatif global par rôle (Jeu 2)

| Rôle | Application | Pages | Perf. moy. (méd. [min–max]) | A11y moy. (méd. [min–max]) | BP moy. (méd. [min–max]) | SEO moy. (méd. [min–max]) | FCP moy. / méd. (ms) | LCP moy. / méd. (ms) | TBT moy. / méd. (ms) | CLS moy. / méd. | SI moy. / méd. (ms) |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| public | frontend-public (React 19 + Vite) | 4 | 99.75 (100 [99–100]) | 93.25 (93.5 [92–94]) | 100 (100 [100–100]) | 82 (82 [82–82]) | 484.25 / 458.5 | 560 / 458.5 | 0 / 0 | 0 / 0 | 484.25 / 458.5 |
| candidat | frontend-public (React 19 + Vite) | 9 | 96.56 (100 [72–100]) | 91.22 (90 [88–95]) | 100 (100 [100–100]) | 82 (82 [82–82]) | 750.78 / 459 | 871.22 / 641 | 0 / 0 | 0.01 / 0.0014 | 763.56 / 459 |
| entreprise | frontend-public (React 19 + Vite) | 11 | 99.91 (100 [99–100]) | 88.91 (89 [78–95]) | 96 (96 [96–96]) | 82 (82 [82–82]) | 490.64 / 460 | 509.36 / 460 | 0 / 0 | 0 / 0.0007 | 491.55 / 460 |
| admin | backoffice-admin (Angular 17) | 9 | 99.78 (100 [98–100]) | 91 (91 [86–94]) | 96.44 (96 [96–100]) | 82 (82 [82–82]) | 306.89 / 302 | 503.67 / 503 | 13.89 / 11 | 0.02 / 0.013 | 317.22 / 320 |

### 4.2 Détail par rôle et par page (Jeu 2, 33 pages)

#### Rôle `public` (4 pages — frontend-public (React 19 + Vite))

| Page | URL demandée | URL finale | Perf. | A11y | BP | SEO | FCP (ms) | LCP (ms) | TBT (ms) | CLS | SI (ms) |
|---|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `public-accueil` | `http://localhost:5173/` | `http://localhost:5173/` | 99 | 92 | 100 | 82 | 563 | 866 | 0 | 0.002 | 563 |
| `public-connexion` | `http://localhost:5173/auth/login` | `http://localhost:5173/auth/login` | 100 | 94 | 100 | 82 | 457 | 457 | 0 | 0 | 457 |
| `public-inscription` | `http://localhost:5173/auth/register` | `http://localhost:5173/auth/register` | 100 | 94 | 100 | 82 | 459 | 459 | 0 | 0 | 459 |
| `public-mot-de-passe-oublie` | `http://localhost:5173/auth/forgot-password` | `http://localhost:5173/auth/forgot-password` | 100 | 93 | 100 | 82 | 458 | 458 | 0 | 0 | 458 |

#### Rôle `candidat` (9 pages — frontend-public (React 19 + Vite))

| Page | URL demandée | URL finale | Perf. | A11y | BP | SEO | FCP (ms) | LCP (ms) | TBT (ms) | CLS | SI (ms) |
|---|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `candidat-candidatures` | `http://localhost:5173/candidate/applications` | `http://localhost:5173/candidate/applications` | 97 | 88 | 100 | 82 | 1021 | 1021 | 0 | 0.0014 | 1021 |
| `candidat-dashboard` | `http://localhost:5173/candidate/dashboard` | `http://localhost:5173/candidate/dashboard` | 72 | 92 | 100 | 82 | 2524 | 2524 | 0 | 0.0014 | 2635 |
| `candidat-ia` | `http://localhost:5173/candidate/ai-assistant` | `http://localhost:5173/candidate/ai-assistant` | 100 | 95 | 100 | 82 | 457 | 673 | 0 | 0.0012 | 457 |
| `candidat-notifications` | `http://localhost:5173/candidate/notifications` | `http://localhost:5173/candidate/notifications` | 100 | 95 | 100 | 82 | 450 | 755 | 0 | 0.0302 | 454 |
| `candidat-offre-detail` | `http://localhost:5173/candidate/offers/6b15c0f67b02686e8f25ef5c` | `http://localhost:5173/candidate/offers/6b15c0f67b02686e8f25ef5c` | 100 | 95 | 100 | 82 | 474 | 587 | 0 | 0.0014 | 474 |
| `candidat-offres` | `http://localhost:5173/candidate/offers` | `http://localhost:5173/candidate/offers` | 100 | 88 | 100 | 82 | 457 | 457 | 0 | 0.0014 | 457 |
| `candidat-parametres` | `http://localhost:5173/candidate/settings` | `http://localhost:5173/candidate/settings` | 100 | 89 | 100 | 82 | 456 | 595 | 0 | 0.0069 | 456 |
| `candidat-profil` | `http://localhost:5173/candidate/profile` | `http://localhost:5173/candidate/profile` | 100 | 89 | 100 | 82 | 459 | 641 | 0 | 0.0014 | 459 |
| `candidat-verification` | `http://localhost:5173/candidate/verification` | `http://localhost:5173/candidate/verification` | 100 | 90 | 100 | 82 | 459 | 588 | 0 | 0.0014 | 459 |

#### Rôle `entreprise` (11 pages — frontend-public (React 19 + Vite))

| Page | URL demandée | URL finale | Perf. | A11y | BP | SEO | FCP (ms) | LCP (ms) | TBT (ms) | CLS | SI (ms) |
|---|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `entreprise-candidatures` | `http://localhost:5173/company/applications` | `http://localhost:5173/company/applications` | 100 | 88 | 96 | 82 | 456 | 456 | 0 | 0.0001 | 456 |
| `entreprise-dashboard` | `http://localhost:5173/company/dashboard` | `http://localhost:5173/company/dashboard` | 100 | 92 | 96 | 82 | 533 | 596 | 0 | 0.0243 | 533 |
| `entreprise-dossiers` | `http://localhost:5173/company/dossiers` | `http://localhost:5173/company/dossiers` | 100 | 90 | 96 | 82 | 457 | 526 | 0 | 0.0007 | 457 |
| `entreprise-ia` | `http://localhost:5173/company/ai-assistant` | `http://localhost:5173/company/ai-assistant` | 100 | 90 | 96 | 82 | 460 | 460 | 0 | 0.0096 | 460 |
| `entreprise-notifications` | `http://localhost:5173/company/notifications` | `http://localhost:5173/company/notifications` | 100 | 92 | 96 | 82 | 459 | 459 | 0 | 0.0041 | 459 |
| `entreprise-nouvelle-offre` | `http://localhost:5173/company/offers/new` | `http://localhost:5173/company/offers/new` | 100 | 78 | 96 | 82 | 459 | 459 | 0 | 0 | 459 |
| `entreprise-offres` | `http://localhost:5173/company/offers` | `http://localhost:5173/company/offers` | 100 | 88 | 96 | 82 | 468 | 468 | 0 | 0.0014 | 468 |
| `entreprise-parametres` | `http://localhost:5173/company/settings` | `http://localhost:5173/company/settings` | 100 | 89 | 96 | 82 | 460 | 460 | 0 | 0.0007 | 460 |
| `entreprise-profil` | `http://localhost:5173/company/profile` | `http://localhost:5173/company/profile` | 99 | 88 | 96 | 82 | 707 | 707 | 0 | 0 | 707 |
| `entreprise-stats` | `http://localhost:5173/company/stats` | `http://localhost:5173/company/stats` | 100 | 95 | 96 | 82 | 482 | 556 | 0 | 0.0007 | 482 |
| `entreprise-verification` | `http://localhost:5173/company/verification` | `http://localhost:5173/company/profile?tab=verification` | 100 | 88 | 96 | 82 | 456 | 456 | 0 | 0.0007 | 466 |

#### Rôle `admin` (9 pages — backoffice-admin (Angular 17))

| Page | URL demandée | URL finale | Perf. | A11y | BP | SEO | FCP (ms) | LCP (ms) | TBT (ms) | CLS | SI (ms) |
|---|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `admin-applications` | `http://localhost:4200/applications` | `http://localhost:4200/applications` | 100 | 92 | 96 | 82 | 301 | 455 | 20 | 0.013 | 325 |
| `admin-dashboard` | `http://localhost:4200/dashboard` | `http://localhost:4200/dashboard` | 100 | 93 | 96 | 82 | 302 | 531 | 22 | 0.0179 | 322 |
| `admin-login` | `http://localhost:4200/login` | `http://localhost:4200/login` | 100 | 94 | 100 | 82 | 320 | 344 | 0 | 0.0003 | 320 |
| `admin-notifications` | `http://localhost:4200/notifications` | `http://localhost:4200/notifications` | 100 | 93 | 96 | 82 | 315 | 493 | 7 | 0.0013 | 315 |
| `admin-offers` | `http://localhost:4200/offers` | `http://localhost:4200/offers` | 100 | 91 | 96 | 82 | 299 | 495 | 1 | 0.0189 | 299 |
| `admin-reporting` | `http://localhost:4200/reporting` | `http://localhost:4200/reporting` | 100 | 86 | 96 | 82 | 311 | 554 | 17 | 0.0002 | 330 |
| `admin-settings` | `http://localhost:4200/settings` | `http://localhost:4200/settings` | 98 | 88 | 96 | 82 | 302 | 503 | 11 | 0.0981 | 302 |
| `admin-users` | `http://localhost:4200/users` | `http://localhost:4200/users` | 100 | 91 | 96 | 82 | 298 | 545 | 9 | 0.014 | 298 |
| `admin-verifications` | `http://localhost:4200/verifications` | `http://localhost:4200/verifications` | 100 | 91 | 96 | 82 | 314 | 613 | 38 | 0.0001 | 344 |

---

## 5. Comparaison des deux jeux sur les 4 pages communes

| Page (Jeu 1 / Jeu 2) | Perf. J1 (méd. [min–max]) | Perf. J2 (1 run) | A11y J1 / J2 | BP J1 / J2 | SEO J1 / J2 | FCP J1 / J2 (ms) | LCP J1 / J2 (ms) | SI J1 / J2 (ms) |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| `public-accueil` / `public-accueil` | 83 [73–92] | 99 | 92 / 92 | 100 / 100 | 82 / 82 | 1816 / 563 | 1816 / 866 | 1931 / 563 |
| `public-connexion` / `public-connexion` | 93 [92–95] | 100 | 94 / 94 | 100 / 100 | 82 / 82 | 1236 / 457 | 1236 / 457 | 1298 / 457 |
| `public-inscription` / `public-inscription` | 100 [96–100] | 100 | 94 / 94 | 100 / 100 | 82 / 82 | 681 / 459 | 681 / 459 | 681 / 459 |
| `admin-connexion` / `admin-login` | 100 [100–100] | 100 | 94 / 94 | 100 / 100 | 82 / 82 | 421 / 320 | 517 / 344 | 421 / 320 |

**Analyse des écarts entre Jeu 1 et Jeu 2 :**
- **Scores qualitatifs identiques (`A11y`, `BP`, `SEO`) :** les scores d'accessibilité (`92` sur accueil, `94` sur connexion/inscription/admin-login), bonnes pratiques (`100`) et SEO (`82`) sont rigoureusement identiques entre les deux jeux, ce qui confirme la stabilité structurelle du code `v0-baseline`.
- **Écart de performance (`public-accueil` : 83 vs 99 ; `public-connexion` : 93 vs 100) :** dans le Jeu 1 (`disableStorageReset: false`, sans visite préalable), le premier chargement à froid du bundle Vite (693 kB non compressé sur `vite preview` + polices/ressources externes) pénalise FCP/LCP (`1816 ms` et `1236 ms` en médiane, avec un pic SI à `12 040 ms` au run 1 de `public-accueil`). Dans le Jeu 2 (`disableStorageReset: true` après passage `axe-core` sur la même session Chrome), le cache HTTP et les connexions sont déjà chauds (`FCP=563 ms`, `LCP=866 ms` sur `public-accueil`), ramenant la performance à `99–100`.
- **Écart matériel et binaire :** `HeadlessChrome/156` (benchmarkIndex `3138`, conteneur Docker Linux) vs `HeadlessChrome/158` (benchmarkIndex `2294`, WSL2 Ubuntu).

---

## 6. Top des audits les plus échoués par rôle

### 6.1 Jeu 2 (`lighthouse-html/`, 33 pages — couverture des 4 rôles)

#### Rôle `public` (4 pages)

| Catégorie | Audit ID | Intitulé | Pages concernées |
|---|---|---|---:|
| Performance | `first-contentful-paint` | First Contentful Paint | 1/4 |
| Performance | `largest-contentful-paint` | Largest Contentful Paint | 1/4 |
| Accessibilité | `color-contrast` | Background and foreground colors do not have a sufficient contrast ratio. | 4/4 |
| Accessibilité | `heading-order` | Heading elements are not in a sequentially-descending order | 4/4 |
| Bonnes pratiques | `valid-source-maps` | Missing source maps for large first-party JavaScript | 4/4 |
| SEO | `meta-description` | Document does not have a meta description | 4/4 |
| SEO | `robots-txt` | robots.txt is not valid | 4/4 |

#### Rôle `candidat` (9 pages)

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

#### Rôle `entreprise` (11 pages)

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

#### Rôle `admin` (9 pages)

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

### 6.2 Jeu 1 (`lighthouse/`, 4 pages publiques × 3 runs)

- **Performance :** `unused-css-rules` et `unused-javascript` sur 4/4 pages ; `first-contentful-paint`, `largest-contentful-paint`, `speed-index` et `uses-rel-preconnect` sur 3/4 pages (`frontend-public`) ; `uses-long-cache-ttl` sur 1/4 (`admin-connexion`).
- **Accessibilité :** `color-contrast` sur 4/4 pages ; `heading-order` sur 3/4 pages (`frontend-public`).
- **Bonnes pratiques :** `valid-source-maps` (poids `0`, sans impact sur le score `100`) sur 3/4 pages (`frontend-public`).
- **SEO :** `meta-description` et `robots-txt` (`16 errors found`, fallback HTML servi pour `/robots.txt`) sur 4/4 pages.

---

## 7. Tableau normé des métriques (Famille, Valeur, Outil, Commande, Interprétation)

| Famille (ISO/IEC 25010 / Web) | Métrique & périmètre | Valeur exacte | Outil (version) | Commande / config exacte | Interprétation |
|---|---|---|---|---|---|
| Efficacité de performance (Web) | Performance (Jeu 1, 4 pages publiques) | Méd. par page : `83` (`public-accueil`), `93` (`public-connexion`), `100` (`public-inscription`, `admin-connexion`) | Lighthouse `12.2.1` (`HeadlessChrome/156`) | `lighthouse "$url" --preset=desktop --output=json --output=html` (`disableStorageReset=false`, 3 runs) | Chargement à froid pénalisé sur `frontend-public` (bundle JS non découpé, `FCP=LCP=1816 ms` sur accueil) ; `backoffice-admin` à `100`. |
| Efficacité de performance (Web) | Performance (Jeu 2, 33 pages par rôle) | Moy. (méd. [min–max]) : `public` `99,75` (`100` [99–100]), `candidat` `96,56` (`100` [72–100]), `entreprise` `99,91` (`100` [99–100]), `admin` `99,78` (`100` [98–100]) | Lighthouse `12.2.1` (`Chrome/158.0.8127.107`) | `node measure-web.mjs all` (`desktopConfig`, `disableStorageReset=true`, `LH_RUNS=1`) | Cache chaud favorable sur 31/33 pages, mais chute nette sur `candidat-dashboard` (`72`, `FCP=LCP=2524 ms`, `SI=2635 ms`) et léger retard sur `candidat-candidatures` (`97`, `FCP=LCP=1021 ms`). |
| Efficacité de performance (Web Vitals) | FCP / LCP / TBT / CLS / SI (Jeu 2) | Méd. rôle : `public` `458,5 ms` / `458,5 ms` / `0 ms` / `0` / `458,5 ms` ; `candidat` `459 ms` / `641 ms` / `0 ms` / `0,0014` / `459 ms` ; `entreprise` `460 ms` / `460 ms` / `0 ms` / `0,0007` / `460 ms` ; `admin` `302 ms` / `503 ms` / `11 ms` / `0,013` / `320 ms` | Lighthouse `12.2.1` | Idem Jeu 2 (`simulate` rtt=40ms, 10240 kbps) | Stabilité visuelle globale bonne (`CLS ≤ 0,0302` sauf `admin-settings` à `0,0981`, juste sous le seuil `0,1`). `TBT` nul sur React, faible sur Angular (`max 38 ms`). |
| Capacité d'interaction — Accessibilité | Score Accessibilité (Jeu 1 & Jeu 2) | Jeu 1 : `92` (`public-accueil`), `94` (3 pages auth) ; Jeu 2 moy. (méd. [min–max]) : `public` `93,25` (`93,5` [92–94]), `candidat` `91,22` (`90` [88–95]), `entreprise` `88,91` (`89` [78–95]), `admin` `91` (`91` [86–94]) | Lighthouse `12.2.1` (+ `axe-core@4.14.1`) | Jeu 1 & Jeu 2 (`desktop`) | Aucune page n'atteint 100 : `color-contrast` échoue sur **33/33 pages** (268 nœuds `axe-core`), `select-name` sur 15/33, `heading-order` sur 15/33, `label-content-name-mismatch` sur 9/9 candidat, `aria-allowed-role` sur 8/9 admin. Point bas critique : `entreprise-nouvelle-offre` (`78`). |
| Qualité technique web | Bonnes pratiques (Jeu 1 & Jeu 2) | Jeu 1 : `100` (4/4) ; Jeu 2 : `public` `100`, `candidat` `100`, `entreprise` `96` (11/11), `admin` `96` sur 8/9 (`100` sur `admin-login`) | Lighthouse `12.2.1` | Jeu 1 & Jeu 2 (`desktop`) | Perte systématique de 4 points (`96`) sur les vues authentifiées `entreprise` (erreur HTTP 500 sur `/api/company/contacts` dans `errors-in-console`) et `admin` (erreurs console de récupération des notifications). |
| Qualité technique web / Découvrabilité | SEO (Jeu 1 & Jeu 2) | **`82` / 100** uniforme sur 4/4 (Jeu 1) et **33/33 pages** (Jeu 2) | Lighthouse `12.2.1` | Jeu 1 & Jeu 2 (`desktop`) | Plafonnement uniforme dû aux deux mêmes audits échoués sur les deux frontends : absence de `<meta name="description">` (`meta-description`) et absence de fichier `robots.txt` valide (`robots-txt` : le routeur SPA renvoie `index.html`). |
