# Chapitre Measure — État zéro (`v0-baseline`) : Applications web & Qualité à l'utilisation

- **Responsable du périmètre :** Chaima Hizaoui
- **Révision mesurée :** tag `v0-baseline` — commit `2106a26` (`2106a2643b73131429f26b3bb826d80cd95fee56`, prouvé dans [`docs/mesures/v0/commit-v0.txt`](../docs/mesures/v0/commit-v0.txt))
- **Date d'exécution des mesures web :** 7 décembre 2026 (`2026-12-07T13:33:33.634Z`)
- **Rapports bruts et synthèse associés :**
  - [`docs/mesures/v0/commit-v0.txt`](../docs/mesures/v0/commit-v0.txt) (`2106a26`)
  - [`docs/mesures/v0/build-frontend-public-v0.txt`](../docs/mesures/v0/build-frontend-public-v0.txt) (sortie brute `npm run build`)
  - [`docs/mesures/v0/lighthouse-v0.json`](../docs/mesures/v0/lighthouse-v0.json)
  - [`docs/mesures/v0/lighthouse-v0.csv`](../docs/mesures/v0/lighthouse-v0.csv)
  - [`docs/mesures/v0/axe-v0.json`](../docs/mesures/v0/axe-v0.json)
  - [`docs/mesures/v0/lighthouse-html/`](../docs/mesures/v0/lighthouse-html/) (34 rapports HTML individuels)
  - [`docs/mesures/v0/rapport-phase2-chaima-v0.pdf`](../docs/mesures/v0/rapport-phase2-chaima-v0.pdf)
  - [`docs/mesures/v0/archive-infra-lighthouse/`](../docs/mesures/v0/archive-infra-lighthouse/) (archive de l'ancien jeu partiel à 4 pages)
  - [`docs/questionnaire/tableau-depouillement.md`](../docs/questionnaire/tableau-depouillement.md)

---

## 1. Conditions de mesure et constructibilité

### 1.1 Environnement système, matériel et versions exactes des outils

Conformément aux règles absolues de la Phase 2, **aucune modification n'a été apportée au code applicatif** (`backend`, `frontend-public`, `backoffice-admin`). Le tag `v0-baseline` (`2106a26`) a été vérifié dans un worktree Windows (`../rhconnect-v0`, `git status` et `git diff --stat` vides) et cloné proprement dans WSL2 Ubuntu (`/tmp/rhconnect-v0`, `git clone --no-hardlinks --branch v0-baseline`, `git rev-parse --short HEAD` → `2106a26`, `diff -rq --strip-trailing-cr` = 0 différence sur les sources). L'exécution s'est déroulée dans **WSL2 sans Docker** afin d'isoler les ports `8080`, `5173`, `4200` et `27017` des processus hôtes Windows (`PEMHTTPD-x64` sur `:8080` et instance `develop` sur `:5173`/`:4200`/`:8081`).

| Paramètre / Outil | Valeur / Version exacte mesurée | Rôle |
|---|---|---|
| Machine hôte | `11th Gen Intel(R) Core(TM) i5-11400H @ 2.70GHz`, `12` vCPU, `7,71 GiB` RAM hôte (`3,68 GiB` alloués à WSL2) | Poste de mesure |
| Système d'exécution | `Linux 6.18.58.1-microsoft-standard-WSL2 (x64)` — Ubuntu `24.04.2 LTS` (sans Docker) | Environnement isolé des serveurs et du navigateur |
| Java / Maven (backend) | OpenJDK `17.0.21.1` / Apache Maven `3.8.7` | Backend Spring Boot (`:8080`) + `DatabaseSeeder` |
| MongoDB | `mongod` `v8.0.38` (`mongodb://localhost:27017/rhconnect`) | Base vierge peuplée au démarrage par `DatabaseSeeder` |
| Node.js / Puppeteer | Node `v22.23.5` / Puppeteer `24.43.1` | Build frontends + script `measure-web.mjs` |
| Navigateur headless | `Chrome/158.0.8127.107` (`/usr/bin/google-chrome`) | Exécution Lighthouse & axe-core |
| Lighthouse | `12.2.1` | Performance, Accessibilité, Bonnes pratiques, SEO |
| Preset & Throttling Lighthouse | `desktop` (`1350×940`, DPR `1`, `mobile=false`, `disableStorageReset=true`), throttling simulé `desktopDense4G` (`rttMs=40`, `throughputKbps=10240`, `cpuSlowdownMultiplier=1`) | Protocole de simulation réseau/CPU |
| axe-core | `4.14.1` (`window.axe.run(document)` en viewport `1350×940`) | Conformité WCAG 2.0/2.1 A & AA |
| Date de génération | `2026-12-07T13:33:33.634Z` (7 décembre 2026) | Horodatage des exports JSON/CSV |

### 1.2 Constat de constructibilité sur `v0-baseline` (échec de `npm run build`)

1. **Backend Spring Boot (`:8080`) :** démarré via `mvn -B spring-boot:run` avec `MONGO_URI` local et un `JWT_SECRET` éphémère généré depuis `/dev/urandom`.
2. **Frontend public React 19 + Vite (`:5173`) — constat de qualité sur le code d'origine :**
   - `npm run build` (`tsc && vite build`) **échoue sur `v0-baseline`** (code de sortie `2`) en raison de **2 erreurs TypeScript `TS6133`** dans [`CreateOfferPage.tsx`](../frontend-public/src/pages/company/CreateOfferPage.tsx) (`ShieldAlert` et `ShieldCheck` importés à la ligne 3 mais jamais utilisés). La sortie brute est conservée dans [`docs/mesures/v0/build-frontend-public-v0.txt`](../docs/mesures/v0/build-frontend-public-v0.txt).
   - Le projet d'origine ne se construit donc pas tel quel avec `npm run build` : pour auditer l'application sans altérer son code, le bundle a été généré via **`npx vite build`** (sans vérification TypeScript, produisant un chunk principal `index-*.js` de `693,36 kB` brut / `180,89 kB` gzip avec avertissement Vite `> 500 kB`) puis servi via `npx vite preview --port 5173 --strictPort --host 127.0.0.1`.
3. **Backoffice Admin Angular 17 (`:4200`) :** compilé sans erreur via `npx ng build` (`Initial total: 374,74 kB` / `94,97 kB` transférés) et servi via `npx serve -s dist/backoffice-admin/browser -l 4200`.

### 1.3 Protocole de passages (`LH_RUNS=hybrid`) et résolution du doublon de mesures

- **Protocole hybride documenté (`LH_RUNS=hybrid`) :** en raison du coût d'exécution (~25 s par passage Lighthouse sur 34 routes, soit ~42 min pour 102 passages complets), **13 pages représentatives** couvrant les 4 espaces (`public-accueil`, `public-connexion`, `public-inscription` ; `candidat-dashboard`, `candidat-profil`, `candidat-offres` ; `entreprise-dashboard`, `entreprise-offres`, `entreprise-nouvelle-offre`, `entreprise-modifier-offre` ; `admin-login`, `admin-dashboard`, `admin-verifications`) ont été mesurées avec **3 passages (médiane)**, et les **21 autres routes** avec **1 passage**. La colonne `Pass.` (`runs`) distingue explicitement chaque route dans le tableau ci-dessous et dans `lighthouse-v0.csv`.
- **Route dynamique `/company/offers/:id/edit` :** résolue dynamiquement après connexion `entreprise` via `GET /api/offers/my` (`entreprise-modifier-offre`), portant le total mesuré à **34 routes** (`0` redirection vers `/login` ou `/auth/login`, `0` erreur).
- **Doublon résolu avec `docs/mesures/v0/lighthouse/` :** le dépôt `origin/feature/mesure-v0` contenait déjà 4 pages publiques non authentifiées (3 passages chacune, générées le 23/11/2026 via `infra/analyse`, sans `axe-core` ni pages authentifiées). Cet ancien jeu partiel a été archivé dans [`docs/mesures/v0/archive-infra-lighthouse/`](../docs/mesures/v0/archive-infra-lighthouse/). Le jeu unifié faisant foi pour la Phase 2 est exclusivement **`lighthouse-v0.json`**, **`lighthouse-v0.csv`**, **`axe-v0.json`** et **`lighthouse-html/`** (`34` routes).

---

## 2. Applications web — Lighthouse `12.2.1` et axe-core `4.14.1` (`v0-baseline`)

### 2.1 Moyennes par interface et par rôle

- **Famille ISO/IEC 25010 :** Efficacité de performance (`Performance`, `FCP`, `LCP`, `TBT`, `CLS`), Capacité d'interaction / Accessibilité (`Accessibility`, violations `axe-core`), Qualité technique web (`Best Practices`, `SEO`).
- **Outils & commande exacte :** `lighthouse@12.2.1` (`desktop`, `desktopDense4G`, `disableStorageReset=true`) + `axe-core@4.14.1` via `LH_RUNS=hybrid bash chaima-phase2/scripts/run-chaima.sh all` (et `cd chaima-phase2/scripts && npm install && node measure-web.mjs all`).

| Interface / Périmètre | Pages | Perf. moy. | Accessibilité moy. | Bonnes pratiques moy. | SEO moy. | FCP moy. (ms) | LCP moy. (ms) | TBT moy. (ms) | CLS moy. |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `frontend-public` (global) | **25** | **100,00** | **89,92** | **98,08** | **82,00** | **384,44** | **520,16** | **0,00** | **0,000** |
| — dont Public (non auth.) | 4 | 100,00 | 93,25 | 100,00 | 82,00 | 315,25 | 387,00 | 0,00 | 0,000 |
| — dont Candidat (auth.) | 9 | 100,00 | 91,22 | 100,00 | 82,00 | 399,67 | 605,56 | 0,00 | 0,010 |
| — dont Entreprise (auth.) | 12 | 100,00 | **87,83** | 96,00 | 82,00 | 396,08 | 500,50 | 0,00 | 0,000 |
| `backoffice-admin` (global) | **9** | **99,56** | **91,00** | **96,44** | **82,00** | **325,78** | **568,11** | **39,56** | **0,020** |
| — dont Login (non auth.) | 1 | 100,00 | 94,00 | 100,00 | 82,00 | 354,00 | 412,00 | 0,00 | 0,000 |
| — dont Admin (auth.) | 8 | 99,50 | 90,63 | 96,00 | 82,00 | 322,25 | 587,63 | 44,50 | 0,020 |

### 2.2 Tableau complet Lighthouse et axe-core par page (34 pages)

Source exacte : [`docs/mesures/v0/lighthouse-v0.csv`](../docs/mesures/v0/lighthouse-v0.csv) et [`docs/mesures/v0/axe-v0.json`](../docs/mesures/v0/axe-v0.json).

| ID page | Interface / Rôle | Pass. | Perf. | A11y | BP | SEO | FCP (ms) | LCP (ms) | TBT (ms) | CLS | Poids (Ko) | Viol. axe (nœuds) |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `public-accueil` | `frontend-public` / public | **3** | 100 | 92 | 100 | 82 | 262 | 549 | 0 | 0.0032 | 2.2 | 2 (9) |
| `public-connexion` | `frontend-public` / public | **3** | 100 | 94 | 100 | 82 | 256 | 256 | 0 | 0 | 0.8 | 2 (4) |
| `public-inscription` | `frontend-public` / public | **3** | 100 | 94 | 100 | 82 | 260 | 260 | 0 | 0 | 0.8 | 2 (4) |
| `public-mot-de-passe-oublie` | `frontend-public` / public | 1 | 100 | 93 | 100 | 82 | 483 | 483 | 0 | 0 | 1.8 | 2 (4) |
| `candidat-dashboard` | `frontend-public` / candidat | **3** | 100 | 92 | 100 | 82 | 292 | 612 | 0 | 0.0014 | 43.2 | 3 (17) |
| `candidat-profil` | `frontend-public` / candidat | **3** | 100 | 89 | 100 | 82 | 312 | 592 | 0 | 0.0014 | 27.3 | 3 (9) |
| `candidat-offres` | `frontend-public` / candidat | **3** | 100 | 88 | 100 | 82 | 259 | 386 | 0 | 0.0014 | 31.4 | 4 (27) |
| `candidat-candidatures` | `frontend-public` / candidat | 1 | 100 | 88 | 100 | 82 | 455 | 455 | 0 | 0.0014 | 28.7 | 4 (15) |
| `candidat-verification` | `frontend-public` / candidat | 1 | 100 | 90 | 100 | 82 | 455 | 586 | 0 | 0.0014 | 26.0 | 3 (11) |
| `candidat-ia` | `frontend-public` / candidat | 1 | 100 | 95 | 100 | 82 | 454 | 708 | 0 | 0.0012 | 32.7 | 2 (8) |
| `candidat-parametres` | `frontend-public` / candidat | 1 | 100 | 89 | 100 | 82 | 455 | 681 | 0 | 0.0068 | 25.7 | 4 (11) |
| `candidat-notifications` | `frontend-public` / candidat | 1 | 100 | 95 | 100 | 82 | 458 | 791 | 0 | 0.0349 | 43.9 | 2 (14) |
| `candidat-offre-detail` | `frontend-public` / candidat | 1 | 100 | 95 | 100 | 82 | 457 | 639 | 0 | 0.0014 | 33.4 | 2 (10) |
| `entreprise-dashboard` | `frontend-public` / entreprise | **3** | 100 | 92 | 96 | 82 | 278 | 587 | 0 | 0.0243 | 14.4 | 3 (11) |
| `entreprise-offres` | `frontend-public` / entreprise | **3** | 100 | 88 | 96 | 82 | 262 | 409 | 0 | 0 | 8.9 | 3 (14) |
| `entreprise-nouvelle-offre` | `frontend-public` / entreprise | **3** | 100 | **78** | 96 | 82 | 258 | 417 | 0 | 0 | 5.2 | 4 (10) |
| `entreprise-profil` | `frontend-public` / entreprise | 1 | 100 | 88 | 96 | 82 | 453 | 466 | 0 | 0 | 8.1 | 3 (11) |
| `entreprise-candidatures` | `frontend-public` / entreprise | 1 | 100 | 88 | 96 | 82 | 454 | 454 | 0 | 0.0001 | 12.3 | 3 (13) |
| `entreprise-dossiers` | `frontend-public` / entreprise | 1 | 100 | 90 | 96 | 82 | 454 | 697 | 0 | 0.0007 | 12.5 | 2 (8) |
| `entreprise-stats` | `frontend-public` / entreprise | 1 | 100 | 95 | 96 | 82 | 457 | 578 | 0 | 0.0007 | 12.5 | 1 (6) |
| `entreprise-ia` | `frontend-public` / entreprise | 1 | 100 | 90 | 96 | 82 | 457 | 472 | 0 | 0.0096 | 8.4 | 2 (7) |
| `entreprise-parametres` | `frontend-public` / entreprise | 1 | 100 | 89 | 96 | 82 | 511 | 511 | 0 | 0.0007 | 6.2 | 3 (8) |
| `entreprise-verification` | `frontend-public` / entreprise | 1 | 100 | 88 | 96 | 82 | 452 | 541 | 0 | 0.0007 | 8.4 | 3 (9) |
| `entreprise-notifications` | `frontend-public` / entreprise | 1 | 100 | 92 | 96 | 82 | 458 | 458 | 0 | 0.0041 | 4.9 | 2 (7) |
| `entreprise-modifier-offre` | `frontend-public` / entreprise | **3** | 100 | **76** | 96 | 82 | 259 | 416 | 0 | 0 | 4.8 | **5 (12)** |
| `admin-login` | `backoffice-admin` / admin-public | **3** | 100 | 94 | 100 | 82 | 354 | 412 | 0 | 0.0003 | 1.4 | 1 (1) |
| `admin-dashboard` | `backoffice-admin` / admin | **3** | 100 | 93 | 96 | 82 | 320 | 600 | 26 | 0.0365 | 11.0 | 3 (12) |
| `admin-users` | `backoffice-admin` / admin | 1 | 100 | 91 | 96 | 82 | 318 | 607 | 27 | 0.014 | 11.8 | 3 (20) |
| `admin-offers` | `backoffice-admin` / admin | 1 | 99 | 91 | 96 | 82 | 345 | 712 | 108 | 0.0189 | 11.8 | 3 (13) |
| `admin-applications` | `backoffice-admin` / admin | 1 | 100 | 92 | 96 | 82 | 319 | 494 | 30 | 0.013 | 29.4 | 4 (21) |
| `admin-verifications` | `backoffice-admin` / admin | **3** | 100 | 91 | 96 | 82 | 317 | 611 | 16 | 0.0001 | 10.2 | 3 (19) |
| `admin-reporting` | `backoffice-admin` / admin | 1 | 100 | 86 | 96 | 82 | 322 | 581 | 36 | 0.0002 | 9.8 | 4 (14) |
| `admin-settings` | `backoffice-admin` / admin | 1 | 98 | 88 | 96 | 82 | 319 | 544 | 6 | **0.0981** | 4.0 | 4 (9) |
| `admin-notifications` | `backoffice-admin` / admin | 1 | 99 | 93 | 96 | 82 | 318 | 552 | 107 | 0.0013 | 2.1 | 3 (5) |

### 2.3 Violations `axe-core` les plus fréquentes (`docs/mesures/v0/axe-v0.json`)

- **Famille :** Accessibilité (WCAG 2.0/2.1 A & AA).
- **Outil & commande :** `axe-core@4.14.1` via `node measure-web.mjs all` (`window.axe.run(document)` sur les **34 pages**, `0` erreur).
- **Volume global :** **97 occurrences de règles** et **373 nœuds DOM impactés**.

| Rang | Règle axe-core | Impact | Pages touchées | Nœuds impactés | Exemples de pages et composants source (`v0-baseline`) |
|---:|---|---|---:|---:|---|
| 1 | `color-contrast` | `serious` | **34 / 34** | **276** | `public-accueil`, `entreprise-modifier-offre`, `admin-users` : `Footer.tsx` (`text-white/45`, l. 85–88), `AppLayout.tsx` (`text-white/50`, l. 302, 381), `admin-layout.component.ts` (`text-white/50` l. 69, `text-white/30` l. 88). |
| 2 | `select-name` | `critical` | **16 / 34** | **31** | `candidat-offres`, `entreprise-nouvelle-offre`, `entreprise-modifier-offre` : `<select>` sans `<label htmlFor>` dans `OfferFilters.tsx` (l. 123), `CreateOfferPage.tsx` (l. 225, 246), `EditOfferPage.tsx` (l. 269, 291), `ApplicationsPage.tsx` (l. 255, 269). |
| 3 | `heading-order` | `moderate` | **16 / 34** | **18** | `public-accueil`, `public-connexion`, `entreprise-modifier-offre` : `<h4>` dans `Footer.tsx` (l. 40, 50, 60) sans `<h3>` préalable. |
| 4 | `label-content-name-mismatch` | `serious` | **9 / 34** | **9** | `candidat-dashboard`, `candidat-offres`, `candidat-profil` : `button[title="Notifications"]` dans `AppLayout.tsx` (l. 443). |
| 5 | `aria-allowed-role` | `minor` | **8 / 34** | **8** | `admin-dashboard`, `admin-users`, `admin-verifications` : `<aside role="navigation" aria-label="Navigation principale">` dans `admin-layout.component.ts` (l. 46–47). |
| 6 | `button-name` | `critical` | **5 / 34** | **12** | `candidat-parametres`, `entreprise-nouvelle-offre`, `entreprise-modifier-offre`, `admin-settings` : boutons icônes/toggles sans `aria-label` (`CandidateSettingsPage.tsx`, `CreateOfferPage.tsx`, `EditOfferPage.tsx`, `settings.component.ts`). |
| 7 | `label` | `critical` | **4 / 34** | **6** | `candidat-profil`, `entreprise-nouvelle-offre`, `entreprise-modifier-offre`, `admin-reporting` : `<input>` (ex. `input[type="date"]`) sans `<label>` lié (`ProfilePage.tsx`, `CreateOfferPage.tsx`, `EditOfferPage.tsx`, `reporting.component.ts`). |
| 8 | `landmark-unique` | `moderate` | **3 / 34** | **3** | `candidat-parametres`, `entreprise-parametres`, `admin-settings` : plusieurs `<nav>` sans `aria-label` distinct (`AppLayout.tsx`, `admin-layout.component.ts` l. 84). |
| 9 | `nested-interactive` | `serious` | **1 / 34** | **9** | `admin-applications` : lignes `<tr role="button" tabindex="0">` contenant des contrôles interactifs (`applications.component.ts`). |
| 10 | `empty-heading` | `minor` | **1 / 34** | **1** | `entreprise-dashboard` : balise `<h4>` vide dans `DashboardCompany.tsx`. |

---

## 3. Interprétation par catégorie et causes probables dans le code (`v0-baseline`)

### 3.1 Limite de la mesure Performance locale (`100,00` React / `99,56` Angular)

Les scores Lighthouse Performance élevés (`98–100`, FCP médian ~`260–480 ms`) sont obtenus **sur un serveur local (`127.0.0.1`) sans latence réseau ni charge concurrente** (le seul passage froid isolé avant médiane avait d'ailleurs fait chuter `candidat-dashboard` à `72/100`, LCP `2524 ms`). **Ces scores locaux ne doivent pas être présentés comme un point fort démontré du produit.** L'inspection des artefacts montre au contraire des dettes de performance réelles sur `v0-baseline` :
1. **Bundle JS principal monolithique (`693,36 kB` brut / `180,89 kB` gzip) :** dans [`App.tsx`](../frontend-public/src/App.tsx), seules 9 routes secondaires sont chargées via `React.lazy(...)` ; les 12 pages principales (`DashboardCandidat`, `OffersPage`, `ProfilePage`, `CreateOfferPage`, `EditOfferPage`, etc.) sont importées de manière synchrone, dépassant le seuil d'alerte Vite (`500 kB`).
2. **Logos encodés en Base64 et stockés en `localStorage` :** `AuthContext.tsx` (l. 48–59), `AppLayout.tsx` (l. 77), `CompanyProfilePage.tsx` et `DashboardCompany.tsx` manipulent `logoBase64Data` directement dans `<img src={...}>`.
3. **Absence de compression HTTP et de cache statique :** `uses-text-compression` et `uses-long-cache-ttl` échouent respectivement sur `vite preview` et `serve` (à traiter via Nginx en Phase 4).

### 3.2 Accessibilité : déficit principal (`89,92` moy. React, min `76` et `78` ; `91,00` moy. Angular)

Contrairement à la Performance locale, l'Accessibilité révèle de vrais défauts structurels dans le code source :
1. **Contrastes insuffisants (`color-contrast`, `34/34` pages, `276` nœuds) :** utilisation généralisée de textes gris/blancs translucides à faible contraste sur fond sombre (`text-white/45` et `text-white/50` dans `Footer.tsx` l. 85–88, `AppLayout.tsx` l. 302 et 381 ; `text-white/30` et `text-white/50` dans `admin-layout.component.ts` l. 69 et 88).
2. **Champs de formulaire et sélecteurs non étiquetés (`select-name` `31` nœuds critiques, `label` `6` nœuds critiques, `button-name` `12` nœuds critiques) :** une recherche statique relève **76 balises `<label>` sans `htmlFor`** dans `frontend-public/src` (cohérent avec les `59` violations SonarQube `typescript:S6853`). Ce défaut affecte directement les formulaires critiques mesurés à `76/100` (`entreprise-modifier-offre` dans `EditOfferPage.tsx`) et `78/100` (`entreprise-nouvelle-offre` dans `CreateOfferPage.tsx`), ainsi que les filtres de recherche d'offres (`OfferFilters.tsx` sur `candidat-offres`, `A11y=88`).
   - *Lien avec les tâches échouées du test exploratoire :* les pages les moins accessibles correspondent précisément aux parcours où les utilisateurs ont rencontré des frictions ou échecs : recherche filtrée d'offres (`A3/A4`, `OfferFilters.tsx`), création d'offre (`B2`, `CreateOfferPage.tsx`, `A11y=78`) et édition d'offre (`B3`, `EditOfferPage.tsx`, `A11y=76`).
3. **Structure sémantique et ARIA (`heading-order` `16` pages, `aria-allowed-role` `8` pages, `nested-interactive` `9` nœuds) :** sauts vers `<h4>` dans `Footer.tsx`, `<aside role="navigation">` invalide dans `admin-layout.component.ts` (l. 46–47), et lignes `<tr role="button">` contenant des boutons dans `applications.component.ts`.

### 3.3 Bonnes pratiques (`96`–`100`) et SEO (`82` uniforme)

- **Bonnes pratiques (`96` sur les 12 pages entreprise et 8 pages admin auth.) :** des erreurs console dégradent le score de `100` à `96` (`errors-in-console` : `[API Error] [object Object]` dans `client.ts` l. 58–63 côté React ; erreur de récupération des notifications côté Angular), auxquelles s'ajoute l'absence de source maps en build Vite (`valid-source-maps` sur les 25 pages React).
- **SEO (`82/100` sur les `34/34` pages) :** aucune des deux applications ne déclare `<meta name="description">` (`frontend-public/index.html` l. 1–13 et `backoffice-admin/src/index.html` l. 1–40) et aucune ne fournit de fichier `robots.txt` (le routeur SPA renvoie `index.html`, faisant échouer l'audit `robots-txt`).

---

## 4. Qualité à l'utilisation — État initial exploratoire (strictement descriptif)

> **Périmètre et séparation stricte des campagnes :** cette collecte exploratoire du **4 décembre 2026** ([`docs/questionnaire/tableau-depouillement.md`](../docs/questionnaire/tableau-depouillement.md)) a été réalisée **sur l'instance locale de la branche `develop` (`API :8081`)** — et **non sur `v0-baseline` (`:8080`)**. Elle ne constitue qu'un état initial **descriptif** sans verdict et ne doit **en aucun cas être mélangée** avec la campagne formelle prévue sur *staging* en Phase 4.

### 4.1 Métriques descriptives, IC de Wilson et IC de Student (`t = 2,776`, `4 ddl`)

- **Échantillon :** `5` répondants étudiants (`3` candidats, `2` entreprises, `0` administrateur).
- **Efficacité — Taux de réussite global :** **`11 / 20` (`55,0 %`)**, **IC Wilson 95 % (`z = 1,96`) : `[34,2 % ; 74,2 %]`** (recalcul exact : `34,21 % – 74,18 %`).
- **Satisfaction — Score SUS moyen :** **`77,0 / 100`** à partir des 5 scores individuels (`85, 75, 75, 75, 75`) :
  - Écart-type corrigé ($n - 1 = 4$) : $s = \sqrt{20} \approx \mathbf{4,47}$ ; erreur standard : $SE = s / \sqrt{5} = \mathbf{2,00}$.
  - Marge d'erreur ($t_{0,975;\,4} = 2,776$) : $ME = 2,776 \times 2,00 = \mathbf{5,552}$.
  - **Intervalle de confiance de Student à 95 % :** **`[71,45 ; 82,55]`**.
- **Erreurs signalées :** **`4 / 5` testeurs** ont signalé une erreur ou un comportement inattendu.

### 4.2 Tâches échouées (`tableau-depouillement.md`)

| Étape | Profil | Réussite sans aide | Durée moy. | Blocage principal |
|---|---|---:|---:|---|
| `A1` — Créer un compte | Candidat | 3/3 (100 %) | 2,33 min | Aucun blocage majeur |
| `A2` — Compléter le profil | Candidat | 3/3 (100 %) | 2,67 min | CV restant à ajouter |
| **`A3` — Trouver l'offre PFE** | Candidat | **1/3 (33 %)** | 2,00 min | Aucune offre PFE active disponible |
| **`A4` — Postuler et retrouver la candidature** | Candidat | **2/3 (67 %)** | 3,33 min | Recherche ou candidature impossible sans offre |
| `B1` — Se connecter et vérifier l'entreprise | Entreprise | 2/2 (100 %) | 2,50 min | Vérification RNE comprise |
| **`B2` — Créer une offre** | Entreprise | **0/2 (0 %)** | 2,00 min | Publication verrouillée pendant la vérification RNE |
| **`B3` — Modifier une offre** | Entreprise | **0/2 (0 %)** | 1,50 min | Aucune offre existante à modifier |
| **`B4` — Traiter une candidature** | Entreprise | **0/2 (0 %)** | 1,50 min | Aucune candidature reçue |

**Liste des tâches échouées (`9 / 20` passages en échec sur 5 étapes) :** `A3` (`2` échecs / 3), `A4` (`1` échec / 3), `B2` (`2` échecs / 2), `B3` (`2` échecs / 2) et `B4` (`2` échecs / 2).

---

## 5. Points à trancher en équipe

### 5.1 Effectif cible de la campagne Phase 4 (`15` vs `24` participants)

Les documents du projet présentent deux périmètres divergents pour la mesure formelle sur *staging* (la décision finale revient à l'équipe, sans arbitrage unilatéral ici) :

- **Sources indiquant `15` participants** (2 profils publics : Candidats + Entreprises, `60` passages, back-office admin exclu du questionnaire) :
  - `docs/questionnaire/tableau-depouillement.md`, ligne 13 (*« ...ne constitue pas la mesure finale prévue sur staging auprès de 15 participants »*).
  - `docs/contrat-qualite.md` (sur `origin/develop` `18b6d2e`, section 2.1 : *« campagne formelle sur staging (15 participants, 60 passages d'étapes) »* et section 2.3).
  - `docs/chapitre-define.tex` (sur `origin/develop` `18b6d2e` : *« auprès de 15 participants (60 passages) »*).
  - `phase2-plan-equipe.pdf`, page 1 (*« campagne 15 participants prévue sur staging en Phase 4 »*).
- **Sources indiquant `24` participants** (3 profils : `8` Candidats, `8` Entreprises, `8` Admins, `96` passages) :
  - Message du commit `9b539d0` (`origin/docs/phase1-define` : *« usage 24 participants »*).
  - `Plan_Evaluation_Qualite_Utilisation_RHConnect_v0.pdf`, page 2 §1.2 (*« Total : 3 groupes indépendants — 24 participants »*) et page 8 §7–8.
  - `Resultats_Evaluation_Qualite_Utilisation_RHConnect_v0.pdf`, pages 1, 2 (§2 `N = 24`) et 4 (§5 `0 / 24`).

### 5.2 Décalage de référence entre pilote technique (`develop` `:8081`) et baseline (`v0-baseline` `:8080`)

Le pilote technique et l'enquête exploratoire ont été menés sur `develop` (modifiée avec port `:8081` et contenant PR #3 `Fixversion0` `9c53b5c`/`64da4db`), tandis que toutes les mesures techniques Phase 2 portent sur `v0-baseline` (`2106a26`).

---

## 6. Rejouer la mesure

### 6.1 Commandes exactes depuis un poste vierge (WSL2 ou Linux)

Prérequis système : `git`, `openjdk-17-jdk-headless`, `maven`, `nodejs` (v22), `mongodb-org-server` (`mongod` actif sur `:27017`), `google-chrome` (ou `chromium`).

```bash
# 1. Extraire le tag figé v0-baseline (commit 2106a26) sans modifier develop
git worktree add ../rhconnect-v0 v0-baseline
git -C ../rhconnect-v0 rev-parse --short HEAD   # doit afficher 2106a26

# 2. Exécuter le build, le démarrage des 3 services et les mesures Lighthouse + axe-core
export LH_RUNS=hybrid   # ou LH_RUNS=3 pour 3 passages sur toutes les pages
bash chaima-phase2/scripts/run-chaima.sh all

# 3. Régénérer le rapport PDF de synthèse (nécessite python3-reportlab et python3-matplotlib)
python3 chaima-phase2/scripts/build-report.py
```

### 6.2 Bloc prêt à intégrer dans le `docker compose run analyse` de Yosr (`infra/analyse/compose.yaml`)

Ce bloc décrit le service dédié aux audits web sans modifier `infra/analyse/compose.yaml` à la place de Yosr :

```yaml
  web-audit:
    image: node:22.14.0-bookworm
    depends_on:
      mongo:
        condition: service_healthy
    environment:
      MONGO_URI: mongodb://mongo:27017/rhconnect
      SEED_PASSWORD: ${SEED_PASSWORD:?definir le mot de passe de test du seeder}
      LH_RUNS: "3"
      CHROME_PATH: /usr/bin/chromium
      PUPPETEER_EXECUTABLE_PATH: /usr/bin/chromium
      PUPPETEER_SKIP_DOWNLOAD: "true"
    volumes:
      - ../..:/repo
      - m2-cache:/root/.m2
    shm_size: 1gb
    command: bash /repo/chaima-phase2/scripts/run-chaima.sh all
```
