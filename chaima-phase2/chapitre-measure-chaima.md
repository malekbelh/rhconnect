# Chapitre Measure — État zéro (`v0-baseline`) : Applications web & Qualité à l'utilisation

- **Responsable du périmètre :** Chaima Hizaoui
- **Révision mesurée :** tag `v0-baseline` — commit `2106a26` (`2106a2643b73131429f26b3bb826d80cd95fee56`)
- **Date d'exécution des mesures web :** 6 décembre 2026 (`2026-12-06T20:20:42Z`)
- **Rapports bruts associés :**
  - [`docs/mesures/v0/lighthouse-v0.json`](../docs/mesures/v0/lighthouse-v0.json)
  - [`docs/mesures/v0/lighthouse-v0.csv`](../docs/mesures/v0/lighthouse-v0.csv)
  - [`docs/mesures/v0/axe-v0.json`](../docs/mesures/v0/axe-v0.json)
  - [`docs/mesures/v0/lighthouse-html/`](../docs/mesures/v0/lighthouse-html/) (33 rapports HTML individuels)
  - [`docs/questionnaire/tableau-depouillement.md`](../docs/questionnaire/tableau-depouillement.md)

---

## 1. Conditions de mesure et reproductibilité

### 1.1 Environnement système et versions exactes des outils

Conformément à la règle d'isolation de la Phase 2, le code applicatif n'a subi **aucune modification**. Le tag `v0-baseline` (`2106a26`) a été extrait dans un worktree dédié (`git worktree add ../rhconnect-v0 v0-baseline`, vérifié par `git rev-parse --short HEAD` → `2106a26`) et exécuté dans un environnement Linux isolé (WSL2 Ubuntu 24.04.2 LTS) afin d'éviter toute collision avec les services locaux de l'hôte Windows (port `8080` occupé par `PEMHTTPD-x64` et ports `5173`/`4200`/`8081` occupés par l'instance `develop`).

| Composant / Outil | Version exacte mesurée | Rôle |
|---|---|---|
| Système d'exploitation (exécution) | Linux `6.18.58.1-microsoft-standard-WSL2` (`x64`, Ubuntu 24.04.2 LTS) | Exécution des serveurs et du navigateur headless |
| Node.js | `v22.23.5` | Build frontends + script `measure-web.mjs` |
| Java / Maven (backend) | OpenJDK `17.0.21.1` / Apache Maven `3.8.7` | Exécution backend Spring Boot (`:8080`) + `DatabaseSeeder` |
| MongoDB | `mongod` `v8.0.38` (`mongodb://localhost:27017/rhconnect`) | Base vierge initialisée automatiquement par `DatabaseSeeder` |
| Google Chrome | `Chrome/158.0.8127.107` (`/usr/bin/google-chrome`, headless) | Moteur d'audit Lighthouse & axe-core |
| Lighthouse | `12.2.1` | Audits Performance, Accessibilité, Bonnes pratiques, SEO |
| axe-core | `4.14.1` | Audit programmatique d'accessibilité WCAG 2.0/2.1 A/AA |
| Puppeteer | `24.43.1` | Automatisation de connexion et navigation authentifiée |

### 1.2 Build des applications et commandes exactes

1. **Backend Spring Boot (`:8080`) :** démarré depuis `../rhconnect-v0/backend` via `mvn -B spring-boot:run` avec `MONGO_URI=mongodb://localhost:27017/rhconnect` et un secret `JWT_SECRET` éphémère. Le seeder (`DatabaseSeeder.java`) a peuplé la base vierge avec les comptes de démonstration (`mariem.gharbi@rhconnect.tn`, `contact@instadeep.tn`, `admin@rhconnect.tn`, mot de passe `RhConnect2026!`).
2. **Frontend public React 19 + Vite (`:5173`) :**
   - `npm ci --no-audit --no-fund`
   - `npm run build` (`tsc && vite build`) **a échoué** sur `v0-baseline` à cause de 2 erreurs TypeScript préexistantes dans `src/pages/company/CreateOfferPage.tsx` :
     - ligne `3,36` : `error TS6133: 'ShieldAlert' is declared but its value is never read.`
     - ligne `3,49` : `error TS6133: 'ShieldCheck' is declared but its value is never read.`
   - Repli sans modification de code sur `npx vite build` (produisant le chunk principal `dist/assets/index-jJe_oPyO.js` de `693.36 kB` / `180.89 kB` gzip + warning Vite `> 500 kB`), servi via `npx vite preview --port 5173 --strictPort --host 127.0.0.1`.
3. **Backoffice Admin Angular 17 (`:4200`) :**
   - `npm ci --no-audit --no-fund && npx ng build` (`Initial total: 374.74 kB` / `94.97 kB` transférés), servi via `npx serve -s dist/backoffice-admin/browser -l 4200`.
4. **Commande d'audit exécutée :**
   ```bash
   cd chaima-phase2/scripts && npm install && node measure-web.mjs all
   ```
   - **Configuration Lighthouse :** preset `desktop` (`1350×940`), `disableStorageReset: true` (afin de conserver le jeton JWT en `localStorage` après connexion réelle via les formulaires `#login-email`/`#login-password` sur `:5173/auth/login` et `#email`/`#password` sur `:4200/login`), `LH_RUNS=1` passage par route sur les **33 routes** (4 publiques, 9 candidat dont 1 offre dynamique, 11 entreprise, 9 admin dont `/login`).
   - **Vérification anti-redirection :** aucune des 28 routes authentifiées n'a été redirigée vers `/login` ou `/auth/login` (`redirected_to_login = false` sur les 33 pages).

---

## 2. Applications web — Lighthouse `12.2.1` et axe-core `4.14.1` (`v0-baseline`)

### 2.1 Moyennes par interface et par rôle

- **Famille ISO/IEC 25010 :** Efficacité de performance (`Performance`, `FCP`, `LCP`, `TBT`, `CLS`), Capacité d'interaction / Accessibilité (`Accessibility`, violations `axe-core`), Qualité technique web (`Best Practices`, `SEO`).
- **Outils & configuration :** `lighthouse@12.2.1` (preset `desktop`, `disableStorageReset=true`, `LH_RUNS=1`) + `axe-core@4.14.1` via `node measure-web.mjs all`.

| Interface / Périmètre | Pages | Perf. moy. | Accessibilité moy. | Bonnes pratiques moy. | SEO moy. | FCP moy. (ms) | LCP moy. (ms) | TBT moy. (ms) | CLS moy. |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `frontend-public` (global) | **24** | **98,63** | **90,50** | **98,17** | **82,00** | **587,13** | **653,50** | **0,00** | **0,000** |
| — dont Public (non auth.) | 4 | 99,75 | 93,25 | 100,00 | 82,00 | 484,25 | 560,00 | 0,00 | 0,001 |
| — dont Candidat (auth.) | 9 | 96,56 | 91,22 | 100,00 | 82,00 | 750,78 | 871,22 | 0,00 | 0,005 |
| — dont Entreprise (auth.) | 11 | 99,91 | 88,91 | 96,00 | 82,00 | 490,64 | 509,36 | 0,00 | 0,004 |
| `backoffice-admin` (global) | **9** | **99,78** | **91,00** | **96,44** | **82,00** | **306,89** | **503,67** | **13,89** | **0,020** |
| — dont Login (non auth.) | 1 | 100,00 | 94,00 | 100,00 | 82,00 | 320,00 | 344,00 | 0,00 | 0,000 |
| — dont Admin (auth.) | 8 | 99,75 | 90,63 | 96,00 | 82,00 | 305,25 | 523,63 | 15,63 | 0,018 |

> **Remarque comparative :** les mesures déjà présentes dans `docs/mesures/v0/lighthouse/` (exécutées le 23/11/2026 via `infra/analyse`) ne couvraient que 4 pages publiques non authentifiées (`admin-connexion`, `public-accueil`, `public-connexion`, `public-inscription`) sans `axe-core`. Les mesures ci-dessus couvrent l'ensemble des **33 routes** réelles de `v0-baseline` (publiques et authentifiées) avec **Lighthouse** et **axe-core**.

### 2.2 Tableau complet Lighthouse et axe-core par page (33 pages)

Source exacte : [`docs/mesures/v0/lighthouse-v0.csv`](../docs/mesures/v0/lighthouse-v0.csv) et [`docs/mesures/v0/axe-v0.json`](../docs/mesures/v0/axe-v0.json).

| ID page | Interface / Rôle | Perf. | A11y | BP | SEO | FCP (ms) | LCP (ms) | TBT (ms) | CLS | Poids (Ko) | Viol. axe (nœuds) |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `public-accueil` | `frontend-public` / public | 99 | 92 | 100 | 82 | 563 | 866 | 0 | 0.002 | 66.3 | 2 (9) |
| `public-connexion` | `frontend-public` / public | 100 | 94 | 100 | 82 | 457 | 457 | 0 | 0 | 1.8 | 2 (4) |
| `public-inscription` | `frontend-public` / public | 100 | 94 | 100 | 82 | 459 | 459 | 0 | 0 | 1.8 | 2 (4) |
| `public-mot-de-passe-oublie` | `frontend-public` / public | 100 | 93 | 100 | 82 | 458 | 458 | 0 | 0 | 1.8 | 2 (4) |
| `candidat-dashboard` | `frontend-public` / candidat | **72** | 92 | 100 | 82 | **2524** | **2524** | 0 | 0.0014 | 43.7 | 3 (17) |
| `candidat-profil` | `frontend-public` / candidat | 100 | 89 | 100 | 82 | 459 | 641 | 0 | 0.0014 | 27.9 | 3 (9) |
| `candidat-offres` | `frontend-public` / candidat | 100 | 88 | 100 | 82 | 457 | 457 | 0 | 0.0014 | 32.0 | 4 (27) |
| `candidat-candidatures` | `frontend-public` / candidat | 97 | 88 | 100 | 82 | 1021 | 1021 | 0 | 0.0014 | 28.3 | 4 (15) |
| `candidat-verification` | `frontend-public` / candidat | 100 | 90 | 100 | 82 | 459 | 588 | 0 | 0.0014 | 25.6 | 3 (11) |
| `candidat-ia` | `frontend-public` / candidat | 100 | 95 | 100 | 82 | 457 | 673 | 0 | 0.0012 | 32.4 | 2 (8) |
| `candidat-parametres` | `frontend-public` / candidat | 100 | 89 | 100 | 82 | 456 | 595 | 0 | 0.0069 | 25.4 | 4 (11) |
| `candidat-notifications` | `frontend-public` / candidat | 100 | 95 | 100 | 82 | 450 | 755 | 0 | 0.0302 | 100.4 | 2 (13) |
| `candidat-offre-detail` | `frontend-public` / candidat | 100 | 95 | 100 | 82 | 474 | 587 | 0 | 0.0014 | 33.1 | 2 (10) |
| `entreprise-dashboard` | `frontend-public` / entreprise | 100 | 92 | 96 | 82 | 533 | 596 | 0 | 0.0243 | 15.3 | 3 (11) |
| `entreprise-offres` | `frontend-public` / entreprise | 100 | 88 | 96 | 82 | 468 | 468 | 0 | 0.0014 | 9.8 | 3 (14) |
| `entreprise-nouvelle-offre` | `frontend-public` / entreprise | 100 | **78** | 96 | 82 | 459 | 459 | 0 | 0 | 6.2 | 4 (10) |
| `entreprise-profil` | `frontend-public` / entreprise | 99 | 88 | 96 | 82 | 707 | 707 | 0 | 0 | 8.1 | 3 (11) |
| `entreprise-candidatures` | `frontend-public` / entreprise | 100 | 88 | 96 | 82 | 456 | 456 | 0 | 0.0001 | 12.4 | 3 (13) |
| `entreprise-dossiers` | `frontend-public` / entreprise | 100 | 90 | 96 | 82 | 457 | 526 | 0 | 0.0007 | 12.5 | 2 (8) |
| `entreprise-stats` | `frontend-public` / entreprise | 100 | 95 | 96 | 82 | 482 | 556 | 0 | 0.0007 | 12.5 | 1 (6) |
| `entreprise-ia` | `frontend-public` / entreprise | 100 | 90 | 96 | 82 | 460 | 460 | 0 | 0.0096 | 8.4 | 2 (7) |
| `entreprise-parametres` | `frontend-public` / entreprise | 100 | 89 | 96 | 82 | 460 | 460 | 0 | 0.0007 | 6.2 | 3 (8) |
| `entreprise-verification` | `frontend-public` / entreprise | 100 | 88 | 96 | 82 | 456 | 456 | 0 | 0.0007 | 8.3 | 3 (9) |
| `entreprise-notifications` | `frontend-public` / entreprise | 100 | 92 | 96 | 82 | 459 | 459 | 0 | 0.0041 | 4.9 | 2 (7) |
| `admin-login` | `backoffice-admin` / public | 100 | 94 | 100 | 82 | 320 | 344 | 0 | 0.0003 | 1.4 | 1 (1) |
| `admin-dashboard` | `backoffice-admin` / admin | 100 | 93 | 96 | 82 | 302 | 531 | 22 | 0.0179 | 9.9 | 3 (12) |
| `admin-users` | `backoffice-admin` / admin | 100 | 91 | 96 | 82 | 298 | 545 | 9 | 0.014 | 11.8 | 3 (20) |
| `admin-offers` | `backoffice-admin` / admin | 100 | 91 | 96 | 82 | 299 | 495 | 1 | 0.0189 | 11.8 | 3 (13) |
| `admin-applications` | `backoffice-admin` / admin | 100 | 92 | 96 | 82 | 301 | 455 | 20 | 0.013 | 29.4 | 4 (21) |
| `admin-verifications` | `backoffice-admin` / admin | 100 | 91 | 96 | 82 | 314 | 613 | 38 | 0.0001 | 9.1 | 3 (18) |
| `admin-reporting` | `backoffice-admin` / admin | 100 | 86 | 96 | 82 | 311 | 554 | 17 | 0.0002 | 9.8 | 4 (14) |
| `admin-settings` | `backoffice-admin` / admin | 98 | 88 | 96 | 82 | 302 | 503 | 11 | **0.0981** | 4.0 | 4 (9) |
| `admin-notifications` | `backoffice-admin` / admin | 100 | 93 | 96 | 82 | 315 | 493 | 7 | 0.0013 | 2.1 | 3 (5) |

### 2.3 Violations `axe-core` les plus fréquentes (`docs/mesures/v0/axe-v0.json`)

- **Famille :** Accessibilité (conformité WCAG 2.0/2.1 A & AA).
- **Outil & commande :** `axe-core@4.14.1` via `node measure-web.mjs all` (`window.axe.run(document)` sur chaque route en viewport `1350×940`).
- **Volume global :** **92 occurrences de règles** et **359 nœuds DOM impactés** sur l'ensemble des **33 pages** (`0` erreur d'exécution).

| Rang | Règle axe-core | Impact | Pages touchées | Nœuds impactés | Exemples concrets observés dans le DOM |
|---:|---|---|---:|---:|---|
| 1 | `color-contrast` | `serious` | **33 / 33** | **268** | Textes `text-white/45` et `text-white/50` (`Footer.tsx`, `LandingPage.tsx`), en-têtes de section des barres latérales (`AppLayout.tsx`, `admin-layout.component.ts`). |
| 2 | `select-name` | `critical` | **15 / 33** | **28** | Listes `<select>` sans `<label htmlFor>` ni `aria-label` (`OffersPage.tsx`, `ApplicationsPage.tsx`, `VerificationPage.tsx`, `CreateOfferPage.tsx`, `CompanyProfilePage.tsx`, pages admin). |
| 3 | `heading-order` | `moderate` | **15 / 33** | **17** | Saut hiérarchique de titres vers `<h4>` dans `Footer.tsx` (`Explorer`, `Compte`, `Nous contacter`) sans `<h3>` préalable. |
| 4 | `label-content-name-mismatch` | `serious` | **9 / 33** | **9** | Bouton `button[title="Notifications"]` (`AppLayout.tsx`) dont le `title` diffère du texte rendu (compteur de notifications). |
| 5 | `aria-allowed-role` | `minor` | **8 / 33** | **8** | `<aside role="navigation" aria-label="Navigation principale">` dans `backoffice-admin` (`admin-layout.component.ts`) : un `<aside>` ne doit pas recevoir `role="navigation"` (utiliser `<nav>`). |
| 6 | `button-name` | `critical` | **4 / 33** | **11** | Interrupteurs toggle et boutons icônes sans nom accessible (`CandidateSettingsPage.tsx`, `CompanySettingsPage.tsx`, `CreateOfferPage.tsx`, `settings.component.ts`). |
| 7 | `label` | `critical` | **3 / 33** | **5** | Champs `<input>` sans `<label>` associé (`ProfilePage.tsx`, `CreateOfferPage.tsx`, `reporting.component.ts`). |
| 8 | `landmark-unique` | `moderate` | **3 / 33** | **3** | Plusieurs landmarks `<nav>` sans `aria-label` distinct (`candidat-parametres`, `entreprise-parametres`, `admin-settings`). |
| 9 | `nested-interactive` | `serious` | **1 / 33** | **9** | `admin-applications` : lignes `<tr role="button" tabindex="0">` contenant des contrôles interactifs imbriqués. |
| 10 | `empty-heading` | `minor` | **1 / 33** | **1** | `entreprise-dashboard` : balise `<h4>` vide dans `.min-w-0 > h4`. |

---

## 3. Interprétation par catégorie et causes probables dans le code (`v0-baseline`)

### 3.1 Performance (`frontend-public` : moy. `98,63`, min `72` ; `backoffice-admin` : moy. `99,78`)

- **Observation :** en environnement local (`vite preview` / `serve`), la majorité des pages obtiennent `98–100` (FCP ~`300–560 ms`, TBT ≤ `38 ms`), mais **`candidat-dashboard` chute à `72/100`** (`FCP = 2524 ms`, `LCP = 2524 ms`, `Speed Index = 2635 ms`) et `candidat-candidatures` atteint `97/100` (`LCP = 1021 ms`). Sur `admin-settings`, `CLS = 0.0981` déclenche l'audit `cumulative-layout-shift`.
- **Causes probables dans le code :**
  1. **Bundle JS principal monolithique (`693,36 kB` brut / `180,89 kB` gzip) :** dans `frontend-public/src/App.tsx`, seules 9 routes secondaires utilisent `React.lazy(...)`, tandis que les 12 pages cœur (`DashboardCandidat`, `ProfilePage`, `OffersPage`, `OfferDetailPage`, `ApplicationsPage`, `VerificationPage`, `DashboardCompany`, `CompanyOffersPage`, `CreateOfferPage`, `EditOfferPage`, `CompanyProfilePage`, `CompanyApplicationsPage`) sont importées de manière synchrone. Vite émet d'ailleurs un avertissement explicite (`Some chunks are larger than 500 kB after minification`). Le premier chargement authentifié sur `/candidate/dashboard` paie donc le téléchargement/parsing complet avant rendu (`FCP/LCP = 2524 ms`).
  2. **Images encodées en Base64 et stockées en `localStorage` :** `AuthContext.tsx` (l. 48–59), `AppLayout.tsx` (l. 77), `CompanyProfilePage.tsx` et `DashboardCompany.tsx` stockent et injectent `logoBase64Data` (`companyLogo` en `localStorage`) directement dans `<img src={...}>`, alourdissant les réponses API JSON et le rendu initial sans cache HTTP image.
  3. **Absence de compression HTTP et d'en-têtes de cache :** `uses-text-compression` échoue sur 19 pages `frontend-public` (jusqu'à `14 KiB` économisables) et `uses-long-cache-ttl` échoue sur les 9 pages `backoffice-admin` car `vite preview` et `serve -s` ne servent ni gzip/brotli ni `Cache-Control: immutable` (à configurer via Nginx en Phase 4).

### 3.2 Accessibilité (Lighthouse moy. `90,50` React / `91,00` Angular ; min `78` sur `entreprise-nouvelle-offre`)

- **Observation :** aucune interface n'atteint la cible WCAG sans défaut (`100` / `0` violation critique) : **33/33 pages** échouent sur `color-contrast` (268 nœuds), **15/33 pages** échouent sur `select-name` (28 nœuds critiques) et `heading-order` (17 nœuds), et 4 pages ont des boutons sans nom accessible (`button-name`, critique). La page la plus dégradée est `entreprise-nouvelle-offre` (`78/100`).
- **Causes probables dans le code :**
  1. **Labels non associés (`<label>` sans `htmlFor`) :** une recherche statique dans `frontend-public/src` relève **76 balises `<label>` sans attribut `htmlFor`** (également remontées par la règle SonarQube `typescript:S6853` : 59 occurrences dans `docs/mesures/v0/resume.md`). Les `<select>` de filtres (`OffersPage.tsx`, `ApplicationsPage.tsx`) et champs de formulaires (`CreateOfferPage.tsx`, `ProfilePage.tsx`, `reporting.component.ts`) ne disposent ni d'un `htmlFor`/`id` lié ni d'un `aria-label`.
  2. **Contrastes insuffisants :** utilisation systématique de classes Tailwind à faible opacité (`text-white/45`, `text-white/50` dans `Footer.tsx` l. 85–88 et `LandingPage.tsx`, et étiquettes `div.px-3` dans les barres latérales sombres de `AppLayout.tsx` et `admin-layout.component.ts`).
  3. **Sémantique HTML / ARIA :** saut vers `<h4>` dans `Footer.tsx` (`heading-order`), `role="navigation"` placé sur `<aside>` dans `admin-layout.component.ts` (`aria-allowed-role` sur 8 pages admin), lignes de tableau cliquables `<tr role="button">` contenant des boutons (`nested-interactive` sur `admin-applications`), et interrupteurs sans `aria-label` dans les pages Paramètres.

### 3.3 Bonnes pratiques (`100` sur pages publiques/candidat, `96` sur les 11 pages entreprise et 8 pages admin auth.)

- **Observation :** `best-practices` passe de `100` à **`96`** dès qu'une page authentifiée `entreprise` (11/11) ou `admin` (8/8) est visitée, et Lighthouse signale `valid-source-maps` sur les 24 pages React.
- **Causes probables dans le code :**
  1. **Erreurs console (`errors-in-console`) sur 19 pages :**
     - Côté `frontend-public` (`entreprise-*`) : `src/api/client.ts` (l. 58–63) exécute `console.error('[API Error]', { ... })` lors d'erreurs réseau/API (journalisé comme `[API Error] [object Object]` par la console navigateur), dégradant le score Best Practices à `96`.
     - Côté `backoffice-admin` (`admin-*`) : `Erreur lors de la récupération des notifications: [object k]` journalisée en console lors du chargement des pages admin.
  2. **Source maps absentes (`valid-source-maps`) :** la configuration Vite par défaut n'émet pas de `.map` en build de production pour le bundle de `693,36 kB`.

### 3.4 SEO (`82` uniforme sur les 33 pages)

- **Observation :** chaque page des deux applications obtient exactement **`82/100`** en SEO.
- **Causes probables dans le code :**
  1. **Absence de `<meta name="description">`** (`meta-description` en échec sur **33/33 pages**) : vérifiée directement dans `frontend-public/index.html` (l. 1–13) et `backoffice-admin/src/index.html` (l. 1–40).
  2. **Fichier `robots.txt` invalide/absent** (`robots-txt` en échec sur **33/33 pages**, `16 errors found`) : aucun fichier `robots.txt` n'existe dans `frontend-public/public/` ni `backoffice-admin/public/` ; le routeur SPA (`vite preview` / `serve -s`) renvoie donc `index.html` (`<!doctype html>`) lors de la requête `/robots.txt`, provoquant une erreur de syntaxe Lighthouse.

---

## 4. Qualité à l'utilisation — État initial exploratoire (descriptif uniquement)

> **Avertissement méthodologique :** les données ci-dessous proviennent de l'enquête exploratoire locale du **4 décembre 2026** ([`docs/questionnaire/tableau-depouillement.md`](../docs/questionnaire/tableau-depouillement.md), source brute `docs/questionnaire/reponses.xlsx`). Elles constituent un **état initial strictement descriptif** (sans verdict de conformité) et **ne doivent en aucun cas être fusionnées** avec la campagne formelle prévue sur *staging* en Phase 4.

### 4.1 Périmètre et métriques globales

- **Famille ISO/IEC 25010 (qualité à l'utilisation) :** Efficacité, Efficience, Satisfaction (`Utilité`, `Confiance`, `Confort`).
- **Outil & source :** questionnaire exploratoire sur instance locale (`docs/questionnaire/tableau-depouillement.md` / `reponses.xlsx`), **5 répondants** étudiants en situation (**3 candidats**, **2 entreprises**, **0 administrateur**).

| Métrique | Famille (ISO 25010 usage) | Valeur mesurée (état zéro descriptif) | Intervalle de confiance 95 % | Outil / Source |
|---|---|---|---|---|
| **Taux de réussite global des étapes** | Efficacité | **11 / 20 réussites (55,0 %)** | **IC Wilson 95 % : [34,2 % ; 74,2 %]** | `tableau-depouillement.md` (`5` répondants × `4` étapes) |
| **Score SUS moyen** | Satisfaction (Utilité) | **77 / 100** (scores individuels : `85, 75, 75, 75, 75`) | **IC Student 95 % : [71,45 ; 82,55]** | `tableau-depouillement.md` (`t = 2,776`, `4 ddl`) |
| **Testeurs signalant une erreur / blocage** | Efficacité / Confort | **4 / 5 testeurs (80 %)** | — | `tableau-depouillement.md` |

### 4.2 Calcul détaillé de l'intervalle de confiance de Student du score SUS (`4 ddl`)

Les 5 scores SUS individuels étant disponibles dans `tableau-depouillement.md` (**`85, 75, 75, 75, 75`**) :
- Effectif : $n = 5$ (degrés de liberté $\text{ddl} = n - 1 = 4$, valeur critique bilatérale $t_{0{,}975;\,4} = 2{,}776$).
- Moyenne : $\bar{x} = \dfrac{85 + 75 + 75 + 75 + 75}{5} = \dfrac{385}{5} = 77{,}00$.
- Variance corrigée : $s^2 = \dfrac{(85-77)^2 + 4 \times (75-77)^2}{4} = \dfrac{64 + 16}{4} = 20{,}00$.
- Écart-type corrigé : $s = \sqrt{20} \approx 4{,}4721$.
- Erreur standard : $SE = \dfrac{s}{\sqrt{5}} = \sqrt{\dfrac{20}{5}} = \sqrt{4} = 2{,}00$.
- Marge d'erreur : $ME = t \times SE = 2{,}776 \times 2{,}00 = 5{,}552$.
- **Intervalle de confiance de Student à 95 % :** $[77 - 5{,}552 \,;\, 77 + 5{,}552] = \mathbf{[71{,}45 \,;\, 82{,}55]}$ (soit `[71,4 ; 82,6]`).

### 4.3 Détail des réussites et liste des tâches échouées

| Étape | Profil | Réussite sans aide | Échecs | Durée moyenne | Blocage principal observé |
|---|---|---:|---:|---:|---|
| `A1` — Créer un compte | Candidat | 3 / 3 (100 %) | 0 | 2,33 min | Aucun blocage majeur |
| `A2` — Compléter le profil | Candidat | 3 / 3 (100 %) | 0 | 2,67 min | CV restant à ajouter |
| **`A3` — Trouver l'offre PFE** | Candidat | **1 / 3 (33 %)** | **2** | 2,00 min | Aucune offre PFE active disponible |
| **`A4` — Postuler et retrouver la candidature** | Candidat | **2 / 3 (67 %)** | **1** | 3,33 min | Recherche ou candidature impossible sans offre |
| `B1` — Se connecter et vérifier l'entreprise | Entreprise | 2 / 2 (100 %) | 0 | 2,50 min | Vérification RNE comprise |
| **`B2` — Créer une offre** | Entreprise | **0 / 2 (0 %)** | **2** | 2,00 min | Publication verrouillée pendant la vérification RNE |
| **`B3` — Modifier une offre** | Entreprise | **0 / 2 (0 %)** | **2** | 1,50 min | Aucune offre existante à modifier |
| **`B4` — Traiter une candidature** | Entreprise | **0 / 2 (0 %)** | **2** | 1,50 min | Aucune candidature reçue |
| **Total** | **5 répondants** | **11 / 20 (55 %)** | **9** | — | **5 tâches sur 8 présentent au moins un échec** |

**Liste synthétique des tâches échouées (`9 / 20` passages en échec) :**
1. **`A3` — Trouver l'offre PFE (2 échecs / 3)** : absence d'offre PFE active dans le jeu de données initial testé.
2. **`A4` — Postuler et retrouver la candidature (1 échec / 3)** : candidature bloquée en cascade par l'absence d'offre PFE.
3. **`B2` — Créer une offre (2 échecs / 2 — 0 % de réussite)** : création/publication verrouillée tant que le dossier RNE n'est pas validé.
4. **`B3` — Modifier une offre (2 échecs / 2 — 0 % de réussite)** : aucune offre existante rattachée au compte entreprise testé.
5. **`B4` — Traiter une candidature (2 échecs / 2 — 0 % de réussite)** : aucune candidature reçue sur les offres de l'entreprise testée.

### 4.4 Satisfaction post-essai (`1–5`) et gênes signalées (état descriptif)

Sur les 5 répondants, les critères d'importance pré-test sont tous compris entre `4,80` et `5,00 / 5`, tandis que la satisfaction post-test met en évidence les points bas suivants :
- **Items les plus faibles (`< 4,00 / 5`) :** *« Les comptes et les offres sont vérifiés »* (**`3,20 / 5`**), *« Je peux faire tout ce que je suis venu faire »* (**`3,40 / 5`**), *« L'application fonctionne sans erreur ni blocage »* (**`3,40 / 5`**), *« Mes données personnelles sont protégées »* (**`3,60 / 5`**).
- **Items à `4,20 / 5` :** vitesse d'affichage, clarté des textes/boutons, lisibilité sur appareil, conservation des saisies.
- **Interprétation :** le décalage entre un SUS exploratoire relativement favorable (`77/100`) et un taux de réussite modeste (`55 %`, `0 %` sur `B2`–`B4`) montre que l'ergonomie perçue des écrans simples est jugée correcte mais que les **préconditions métier** (vérification RNE bloquante, absence d'offre PFE et de candidatures initiales) empêchent l'accomplissement complet des parcours critiques et pèsent sur la confiance (`3,20 / 5`).

---

## 5. Incohérences et points de vigilance relevés

1. **Référence Git mesurée (`v0-baseline` `2106a26`) vs branche locale `develop` (`ee56a20`) :**
   - La branche locale `develop` (`ee56a20`, en retard de 3 commits sur `origin/develop` `18b6d2e`) intègre déjà des correctifs ultérieurs (`Fixversion0` `9c53b5c` / `64da4db`) ainsi que des modifications locales non commitées (port `8081` dans `api-base.ts`, `SERVER_PORT` dans `application.properties`).
   - Les livrables du pilote technique (`pilote_checkpoint.json`, `Resultats_Evaluation_Qualite_Utilisation_RHConnect_v0.pdf`) documentent des passages effectués sur `develop` (`API :8081`, `npm run dev`), alors que toutes les mesures de référence de ce chapitre portent exclusivement sur le tag figé **`v0-baseline` (`2106a26`)**.
2. **Effectif cible en Phase 4 (`15` vs `24` participants) :**
   - `docs/questionnaire/tableau-depouillement.md` (l. 13) et `docs/contrat-qualite.md` (sur `feature/mesure-v0` comme sur `origin/develop` `18b6d2e`) prévoient **15 participants** (`60` passages d'étapes sur 2 profils : Candidat et Entreprise, hors back-office admin).
   - À l'inverse, le message de commit `9b539d0`, le plan/rapport du pilote (`Resultats_Evaluation_Qualite_Utilisation_RHConnect_v0.pdf`, `N = 24`, `96` passages incluant 8 participants Admin) et l'intitulé de phase 4 mentionnent **24 participants**. Cette divergence de protocole doit être tranchée avant la campagne *staging* de Phase 4 sans jamais fusionner les 5 répondants exploratoires avec la cohorte finale.
3. **Constructibilité de `frontend-public` sur `v0-baseline` :** `npm run build` (`tsc && vite build`) échoue sur `CreateOfferPage.tsx` (`TS6133`), obligeant à utiliser `vite build` seul pour auditer l'application en production.
