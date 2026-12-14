# Phase 3 (Analyze) : Web (Lighthouse / axe-core), Constructibilité & Qualité à l'utilisation

Auteure : Chaima Hizaoui · Branche : `feature/analyze-chaima` · Base : `origin/feature/phase3-analyze`  
Fichier : `docs/analyze/web-usage-chaima.md`  
Référence mesurée : `v0-baseline` (commit `2106a26`) · Sources : [`docs/mesures/v0/`](../mesures/v0/README.md), [`docs/questionnaire/tableau-depouillement.md`](../questionnaire/tableau-depouillement.md), [`docs/contrat-qualite.md`](../contrat-qualite.md)

---

## 3.1 Complément Pareto / gravité (Web, Constructibilité & Qualité à l'utilisation)

Dans [`pareto-maintenabilite-dora-yosr.md`](./pareto-maintenabilite-dora-yosr.md), le Pareto fréquentiel issu de SonarQube (`pareto.csv`, `748` violations sur `82` règles) est complété par un Pareto global multi-outils où notre périmètre apparaît aux priorités **6** (*blocages d'usage et accessibilité*) et **7** (*échec du build `tsc`*). Sans dupliquer ce tableau global, la présente section détaille l'analyse **fréquence × gravité** spécifique aux applications web (`frontend-public` et `backoffice-admin`), à la constructibilité TypeScript et à la qualité à l'utilisation.

### Priorisation par gravité et fréquence (périmètre Web, Constructibilité & Usage)

| Priorité | Défaut constaté | Outil / source (`v0-baseline`) | Fréquence / ampleur | Gravité | Justification d'ingénierie |
|---|---|---|---|---|---|
| **P1** | **Échec de build `tsc`** (`npm run build`) sur `frontend-public` | `tsc`, `frontend-public-build.status`, `sonarqube/issues.json` | **`1` échec bloquant** (`2` erreurs `TS6133` / `S1128` dans `CreateOfferPage.tsx`, l. 3 : imports inutilisés `ShieldAlert`, `ShieldCheck`) | **Critique (bloquante)** | Empêche toute compilation stricte et tout pipeline CI vert ; contourner via `vite build` seul masque les erreurs de typage. |
| **P1** | **Blocages d'usage métier** sur les parcours publics | Collecte exploratoire (`n = 5`, `20` passages, `usage-v0.md`) | **`45 %` de blocages (`9/20`)**, **`11/20` (`55 %`)** de réussite globale ; **`0/6` (`0 %`) sur `B2–B4`**, **`1/3` (`33 %`) sur `A3`**, `2/3` (`67 %`) sur `A4` ; `4/5` (`80 %`) en erreur | **Critique (métier)** | Sous le seuil plancher global (`≥ 60 %`) et par tâche (`≥ 70 %`) ; rend les parcours entreprise (`B2–B4`) et recherche PFE (`A3`) inutilisables en l'état. |
| **P2** | **Violations d'accessibilité WCAG 2.0/2.1 (`axe-core` & Lighthouse)** | `axe-core 4.14.1` (`axe-v0.json`) + Lighthouse `12.2.1` (`Jeu 2`, `33` pages) | **`92` occurrences / `359` nœuds** sur `33/33` pages ; score A11y de **`78`** (`entreprise-nouvelle-offre`) à `95`, aucune page à `100` | **Élevée** | Inclut `44` nœuds d'impact `critical` (`select-name`, `button-name`, `label`) et `286` nœuds `serious` (`color-contrast`, `label-content-name-mismatch`, `nested-interactive`). |
| **P2** | **HTTP 500 entreprise et erreurs console (`console.error`)** (`errors-in-console`) | Lighthouse `12.2.1` (`Jeu 2`, `lighthouse-v0.json` + rapports HTML) | **`11/11` pages `entreprise`** (`GET /api/company/contacts` → **HTTP 500**) et **`8/9` pages `admin` authentifiées** (erreurs console (`console.error`) sur les notifications admin, requêtes `/api/admin/notifications` et `/api/admin/notifications/count` en HTTP 200) | **Élevée** | Abaisse `Bonnes pratiques` de `100` à **`96`** sur `19/33` pages et génère des erreurs silencieuses ou visibles en session authentifiée. |
| **P2** | **Chute de performance sur `candidat-dashboard` et chargement à froid** | Lighthouse `12.2.1` (`Jeu 1` `3` runs & `Jeu 2`) | `candidat-dashboard` : **Perf `72`**, **`FCP = LCP = 2 524 ms`**, `SI = 2 635 ms` ; `public-accueil` (`Jeu 1` à froid) : **Perf méd. `83`** [`73–92`], `SI` jusqu'à `12 040 ms` ; bundle JS **`693 kB`** (`693 369` octets) | **Élevée** | Seules vues sous la cible `Performance ≥ 90` ; la feuille CSS externe Google Fonts (`2 109 ms` sur `candidat-dashboard`) et l'absence de découpage complet bloquent le premier affichage. |
| **P3** | **Déficit de confiance utilisateur perçue** | Questionnaire exploratoire (`tableau-depouillement.md`, `usage-v0.md`) | Satisfaction `< 4,0/5` sur `4/8` critères : vérification comptes/offres **`3,20/5`**, accomplissement **`3,40/5`**, sans erreur **`3,40/5`**, protection des données **`3,60/5`** (pour une importance de `5,00/5`) | **Moyenne à élevée** | Contraste avec le SUS exploratoire (`77,0/100`) : la prise en main est jugée claire (`4,20/5`), mais la fiabilité métier perçue reste insuffisante. |
| **P3** | **Plafonnement uniforme du SEO** | Lighthouse `12.2.1` (`Jeu 1` & `Jeu 2`) | **`82/100`** sur **`33/33` pages** (`meta-description` et `robots-txt` en échec sur les deux applications) | **Faible à moyenne** | N'entrave pas l'usage authentifié mais pénalise l'indexation des pages publiques et résulte d'un oubli de configuration statique facile à corriger. |

> **Note méthodologique (`tableau-depouillement.md` vs `reponses.xlsx`) :** les valeurs retenues dans ce document (`11/20 = 55 %` de réussite, `9/20 = 45 %` de blocages et `SUS = 77,0/100`) proviennent de [`tableau-depouillement.md`](../questionnaire/tableau-depouillement.md) et [`usage-v0.md`](../mesures/v0/usage-v0.md). Le fichier brut [`reponses.xlsx`](../questionnaire/reponses.xlsx) contient `8/20` `"Oui, seul(e)"`, `9/20` `"Non"` et `3` cellules vides pour `R1` ; le dépouillement compte ces `3` cellules comme des réussites. En lecture stricte sans imputation, la réussite serait `8/20 = 40 %` et le score SUS `75,5/100` au lieu de `77,0/100` ; les `9/20 = 45 %` de blocages restent valables dans les deux lectures.

### Concentration Pareto des violations `axe-core` (Jeu 2, 33 pages)

Sur les `92` occurrences (`359` nœuds impactés) mesurées par `axe-core 4.14.1` (`docs/mesures/v0/axe-v0.json`), **3 règles concentrent 68,5 % des occurrences (`63/92`) et 87,2 % des nœuds impactés (`313/359`)** :

| Rang | Règle `axe-core` | Impact WCAG | Pages affectées | Répartition par rôle | Nœuds impactés | % nœuds (cumul) |
|---|---|---|---:|---|---:|---:|
| 1 | `color-contrast` | `serious` | **33/33** | `public` 4/4, `candidat` 9/9, `entreprise` 11/11, `admin` 9/9 | **268** | 74,7 % (74,7 %) |
| 2 | `select-name` | `critical` | **15/33** | `candidat` 3/9, `entreprise` 7/11, `admin` 5/9 | **28** | 7,8 % (82,5 %) |
| 3 | `heading-order` | `moderate` | **15/33** | `public` 4/4, `candidat` 3/9, `entreprise` 6/11, `admin` 2/9 | **17** | 4,7 % (87,2 %) |
| 4 | `button-name` | `critical` | 4/33 | `candidat` 1/9, `entreprise` 2/11, `admin` 1/9 | 11 | 3,1 % (90,3 %) |
| 5 | `label-content-name-mismatch` | `serious` | **9/33** | **`candidat` 9/9** | 9 | 2,5 % (92,8 %) |
| 6 | `nested-interactive` | `serious` | 1/33 | `admin` 1/9 | 9 | 2,5 % (95,3 %) |
| 7 | `aria-allowed-role` | `minor` | **8/33** | **`admin` 8/9** | 8 | 2,2 % (97,5 %) |
| 8 | `label` | `critical` | 3/33 | `candidat` 1/9, `entreprise` 1/11, `admin` 1/9 | 5 | 1,4 % (98,9 %) |
| 9 | `landmark-unique` | `moderate` | 3/33 | `candidat` 1/9, `entreprise` 1/11, `admin` 1/9 | 3 | 0,8 % (99,7 %) |
| 10 | `empty-heading` | `minor` | 1/33 | `entreprise` 1/11 | 1 | 0,3 % (100,0 %) |

**Lecture :** La correction ciblée des contrastes globaux (`color-contrast`, `268` nœuds), des libellés de formulaires (`select-name` + `label` + `typescript:S6853`, `59` occurrences SonarQube), du composant de mise en page candidat (`label-content-name-mismatch`, `9/9` pages `candidat`) et des attributs ARIA admin (`aria-allowed-role`, `8/9` pages `admin`) résout l'essentiel de la dette d'accessibilité sans retoucher chaque page isolément.

---

## 3.2 Ishikawa #3 : Défauts frontend, accessibilité et blocages utilisateurs

**Effet observé sur `v0-baseline` :** échec de constructibilité (`tsc`), dégradation ciblée des performances (`candidat-dashboard` à `72`, `public-accueil` à `83`), `92` violations `axe-core` (`359` nœuds), HTTP 500 sur `GET /api/company/contacts` et erreurs console (`console.error`) sur les notifications admin (`Bonnes pratiques` à `96`), SEO bloqué à `82/100`, **`45 %` de blocages d'usage** (`11/20` de réussite, `0/6` sur `B2–B4`, `33 %` sur `A3`) et notes de satisfaction `< 4,0/5` sur la vérification (`3,20`), l'accomplissement (`3,40`), l'absence d'erreur (`3,40`) et la protection des données (`3,60`).

### Diagramme d'Ishikawa (6M adaptés)

```mermaid
flowchart LR
    subgraph M1["Méthode"]
        m1a["Pas de Git ni de revue de code avant v0"]
        m1b["Aucun critère a11y / SEO ni revue UX des parcours"]
        m1c["Import CSS Google Fonts bloquant + peu de lazy loading"]
    end

    subgraph M2["Machine / Outillage"]
        m2a["Pas de CI : tsc non vérifié sur v0-baseline"]
        m2b["Aucun test e2e ni contrôle axe-core / Lighthouse automatisé"]
        m2c["GET /api/company/contacts en HTTP 500 + erreurs console (console.error) sur les notifications admin"]
    end

    subgraph M3["Main-d'œuvre"]
        m3a["Développement rapide hors workflow PR"]
        m3b["Conventions WCAG / ARIA non systématisées"]
        m3c["Pas de tests utilisateurs préalables avant la Phase 2"]
    end

    subgraph M4["Matière / Données"]
        m4a["Aucun jeu de données PFE / offre / candidature"]
        m4b["Verrou RNE bloquant sur CreateOfferPage sans message clair"]
        m4c["Bundle JS principal monolithique (693 kB) dans frontend-public"]
    end

    subgraph M5["Milieu"]
        m5a["Absence de staging stable avec seed reproductible"]
        m5b["Serveur local sans compression ni cache (vite preview / serve)"]
        m5c["Absence de robots.txt et meta-description sur les deux SPA"]
    end

    subgraph M6["Mesure"]
        m6a["Collecte locale n=5 biaisée par l'absence de données"]
        m6b["Jeu 2 à 1 run et cache chaud (disableStorageReset=true)"]
        m6c["1 route dynamique non auditée (/company/offers/:id/edit)"]
    end

    EFFET["EFFET : Build tsc KO, Perf 72/83, 92 viol. axe-core, 45 % blocages, confiance inférieure à 4/5"]

    M1 --> EFFET
    M2 --> EFFET
    M3 --> EFFET
    M4 --> EFFET
    M5 --> EFFET
    M6 --> EFFET
```

### Version textuelle et détail des causes par axe (6M)

| Catégorie (6M) | Causes identifiées sur `v0-baseline` | Preuve / lien avec les mesures Phase 2 |
|---|---|---|
| **Méthode** | Pas de Git à l'origine (partage par archives `.zip`) ni de revue de code ; aucune *Definition of Done* imposant `tsc`, les contrastes WCAG, les `<label>` associés ou le SEO ; chargement synchrone de 16+ pages dans `frontend-public/src/App.tsx` et `@import url('https://fonts.googleapis.com/...')` bloquant en ligne 1 de `frontend-public/src/index.css`. | `CreateOfferPage.tsx` conserve 2 imports inutilisés (`tsc` KO) ; requête Google Fonts de `2 109 ms` poussant `candidat-dashboard` à `FCP = LCP = 2 524 ms` (Perf `72`) ; `59` smells `typescript:S6853`. |
| **Machine (Outillage & Backend)** | Aucun pipeline CI (donc `npm run build` / `tsc` non exécuté automatiquement) ; aucun test e2e ni contrôle `axe-core` / Lighthouse automatisé dans `package.json` ; défaillance backend sur `GET /api/company/contacts` (HTTP 500) et erreurs console (`console.error`) sur les notifications admin (requêtes `/api/admin/notifications` et `/api/admin/notifications/count` en HTTP 200). | `frontend-public-build.status = ECHEC` ; `errors-in-console` fait chuter `Bonnes pratiques` à `96` sur `11/11` pages `entreprise` et `8/9` pages `admin` ; `0` script `test`, `lint` ou `a11y` dans les `package.json` de `v0-baseline`. |
| **Main-d'œuvre** | Développement en silo sous contrainte de délai fonctionnel, sans relecture croisée ni sensibilisation systématique à l'accessibilité (contraste, hiérarchie `h1–h6`, noms accessibles `select`/`button`, rôles ARIA Angular) ni à l'expérience utilisateur de bout en bout. | `color-contrast` sur `33/33` pages (`268` nœuds), `select-name` sur `15/33`, `heading-order` sur `15/33`, `label-content-name-mismatch` sur `9/9` candidat, `aria-allowed-role` sur `8/9` admin ; `entreprise-nouvelle-offre` à `78/100`. |
| **Matière / Données** | Aucun jeu de données de test métier amorcé (aucune offre Stage PFE `ACTIVE` avec score `MatchingService ≥ 50`, aucune entreprise RNE `VALIDE`, aucune offre existante ni candidature `≥ VERIFIE`) ; verrou RNE sur `CreateOfferPage.tsx` (`!isVerified` + `403 COMPANY_NOT_VERIFIED` côté `OfferService`) bloquant sans message d'action ni guidage clair ; bundle initial non découpé de `693 kB` (`index-jJe_oPyO.js`). | **`45 %` de blocages (`9/20`)** : `A3` à `33 %` (`1/3`), `A4` à `67 %`, **`B2–B4` à `0/6` (`0 %`)** ; `4/5` (`80 %`) signalant une erreur ; satisfaction `< 4,0/5` sur vérification (`3,20`), accomplissement (`3,40`), sans erreur (`3,40`) et protection des données (`3,60`) ; `public-accueil` à `83` en Jeu 1 à froid. |
| **Milieu** | Absence d'environnement *staging* déployé avec script de *seed* dédié ; exécution locale sur `vite preview` / `serve` sans compression texte (`uses-text-compression`) ni politique de cache (`uses-long-cache-ttl`) ; absence de fichier `robots.txt` valide (le routeur SPA renvoie `index.html`) et de `<meta name="description">`. | SEO bloqué à **`82/100` sur `33/33` pages** ; `uses-text-compression` échoué sur `19/33` vues en Jeu 2 ; parcours exploratoire réalisé en local sur une base non préparée. |
| **Mesure** | Collecte exploratoire locale restreinte (`n = 5`, `0` admin) avec `3` cellules vides pour `R1` dans `reponses.xlsx` ; Jeu 2 Lighthouse à `LH_RUNS = 1` et cache chaud (`disableStorageReset = true` après `axe-core`) ; route dynamique `/company/offers/:id/edit` non couverte (`33/34` routes). | Données `reponses.xlsx` présentant `3` cellules vides pour `R1` (cf. note en 3.1) ; écart de Perf sur `public-accueil` entre Jeu 1 (`83`) et Jeu 2 (`99`), justifiant la campagne formelle sur *staging* (`15` participants, `LH_RUNS = 3`). |

### Chaîne causale et causes racines retenues

**Chaîne causale :** Absence de Git, de revue de code, de CI et de tests e2e/a11y → les erreurs `tsc`, les défauts WCAG/SEO, le CSS bloquant, le HTTP 500 sur `GET /api/company/contacts` et les erreurs console (`console.error`) sur les notifications admin passent sans alerte ; en parallèle, l'absence d'environnement *staging* avec jeu de données amorcé et d'explication claire du verrou RNE bloque les utilisateurs en test réel (`0/6` sur `B2–B4`, `33 %` sur `A3`, confiance `3,20–3,60/5`).

**Causes racines retenues (corriger une cause racine supprime plusieurs symptômes) :**
1. **Absence de workflow d'ingénierie et de contrôles automatisés en CI** (pas de Git/PR à l'origine, pas de CI exécutant `tsc`, tests e2e, `axe-core` et Lighthouse) : explique l'échec de build `tsc`, la persistance des erreurs console et la généralisation des défauts a11y/SEO sur `33/33` pages.
2. **Absence de conception orientée parcours réel et données de *staging*** (aucun *seed* PFE/RNE/candidature, verrou RNE non accompagné, manque d'indicateurs de vérification et de suivi) : cause directe des `45 %` de blocages (`A3`, `B2–B4`) et des notes `< 4,0/5` en confiance et accomplissement.
3. **Chargement initial non optimisé dans `frontend-public`** (import CSS Google Fonts bloquant + `16+` routes importées statiquement dans un bundle `693 kB`) : cause directe des scores Performance dégradés sur `candidat-dashboard` (`72`, `LCP = 2 524 ms`) et `public-accueil` à froid (`83`).

---

## 3.3 Points chauds frontend et arbitrages

**Précision méthodologique (`git log`).** Le projet d'origine n'utilisait pas Git avant l'import unique `v0-baseline` du **20/11/2026** (commit `2106a26`). L'historique `git log --name-only` antérieur à `v0` ne fournit donc aucune fréquence de modification historique. Pour localiser nos points chauds frontend, nous croisons : (1) la **dette et complexité SonarQube**, (2) la **criticité métier et les défauts mesurés en Phase 2** (build, Lighthouse, `axe-core`, usage), et (3) la **fréquence d'évolution prévue en Phase 4**.

### Fichiers et zones frontend à traiter (et justification)

| Zone / fichier (`v0-baseline`) | Mesures Phase 2 (SonarQube / Web / Usage) | Criticité & évolution Phase 4 | Arbitrage & coordination |
|---|---|---|---|
| `frontend-public/src/components/layout/AppLayout.tsx` | **740 min** de dette (1er fichier du projet, `15,9 %` de la dette totale), `143` code smells, `2` bugs, `75` complexité cognitive (`1` `S3776`), `558` lignes | **Très élevée** — enveloppe toutes les vues authentifiées `candidat` (`9` pages) et `entreprise` (`11` pages) ; porte `color-contrast`, `heading-order`, `label-content-name-mismatch` (`9/9` candidat) | **À traiter** (Chaima, coordonné avec Yosr pour `S3776` et code smells de structure). |
| `frontend-public/src/pages/company/CreateOfferPage.tsx` | `47` min de dette, **`2` imports inutilisés `S1128` bloquant `tsc`**, `9` `S6853` ; page `entreprise-nouvelle-offre` = **point bas A11y (`78/100`)** (`select-name`, `button-name`, `label`, `color-contrast`) ; blocage **`B2` (`0/2`)** | **Critique** — point d'entrée de la constructibilité (`tsc`), de l'accessibilité la plus dégradée et du parcours `B2` (verrou RNE) | **À traiter en priorité 1** (Chaima : `tsc`, labels/`select-name`, message clair sur l'état RNE). |
| `frontend-public/src/pages/candidate/ProfilePage.tsx` | **146 min** de dette (4e fichier du projet), `104` complexité cognitive (`1` `S3776`), `26` smells dont **`18` `S6853`** (labels non associés), `1 188` lignes ; parcours `A2` et présence de `RhConnect2026!` (l. 410) | **Élevée** — formulaire long cité au questionnaire, dette forte, partagé avec sécurité et maintenabilité | **À traiter** (ordre convenu : **Malek** retrait secret l. 410 → **Chaima** labels `S6853`/contraste/mentions confiance → **Yosr** `S3776`). |
| `frontend-public/src/pages/candidate/DashboardCandidat.tsx` + `App.tsx` + `index.css` | `DashboardCandidat.tsx` : `67` min de dette, `2` bugs, `57` complexité cognitive (`1` `S3776`), `773` lignes ; page `candidat-dashboard` = **point bas Perf (`72`, `FCP = LCP = 2 524 ms`)** ; `App.tsx` importe statiquement `16+` routes (`693 kB`) ; `index.css` importe Google Fonts (`2 109 ms`) | **Élevée** — premier écran post-connexion candidat et principale cible Performance (`≥ 90`) | **À traiter** (Chaima : *code splitting* dans `App.tsx`, suppression du blocage Google Fonts dans `index.css`, allègement du rendu initial de `DashboardCandidat.tsx`). |
| **Composants de formulaires, contraste, mentions confiance & SEO** (`frontend-public` et `index.html` / `public/robots.txt`) | `color-contrast` **`33/33` pages** (`268` nœuds), `select-name` **`15/33`** (`28` nœuds `critical`), `label` `3/33`, `S6853` (`59` occurrences) ; `SEO = 82/100` (`33/33`) ; confiance vérification `3,20/5` et données `3,60/5` | **Transversale** — corrige simultanément l'accessibilité, le SEO et la confiance perçue avant le *staging* | **À traiter par lot** (tokens Tailwind de contraste, composants `select`/`label` accessibles, badges RNE/vérification et suivi candidatures, `<meta name="description">`, `robots.txt`). |
| **Appels console en erreur** (`GET /api/company/contacts` & notifications admin) | `errors-in-console` sur `11/11` pages `entreprise` (`GET /api/company/contacts` en HTTP 500) et `8/9` pages `admin` (erreurs console (`console.error`) sur les notifications admin, avec `/api/admin/notifications` et `/api/admin/notifications/count` en HTTP 200) → `Bonnes pratiques = 96` | **Élevée** — erreurs actives à chaque navigation authentifiée | **À traiter** (Chaima côté front + coordination backend pour `/api/company/contacts` et réponse JSON des notifications admin). |

### Ce que nous laissons volontairement en l'état, avec justification

- **Architecture, routage et performance de `backoffice-admin` (Angular 17) :** Sur les `9` pages admin mesurées, la Performance atteint **`98–100`** (`100` sur `8/9` pages en Jeu 2 et **`100` [100–100]** en Jeu 1 sur `admin-connexion`), avec un `FCP` médian de **`302 ms`**, un `LCP` médian de **`503 ms`**, un `TBT` médian de **`11 ms`** (max `38 ms`) et un `CLS` ≤ `0,0189` sur `8/9` pages (`admin-settings` reste à `0,0981`, sous le seuil `0,10`). Le découpage en *chunks* natif d'Angular fonctionne déjà et l'application ne présente aucune erreur bloquante côté usage (back-office interne exclu du questionnaire). Les pages `offers.component.ts` (`95` min de dette), `applications.component.ts` (`64` min) et `verifications.component.ts` (`57` min) ne font donc l'objet **d'aucune refonte structurelle** ; seules les corrections transversales ciblées (erreurs console (`console.error`) sur les notifications admin, `aria-allowed-role` / `select-name` / `color-contrast`, `meta-description`, `robots.txt`) y sont appliquées.
- **Vues `frontend-public` déjà rapides et bien notées** (ex. `public-inscription` à `100` Perf / `94` A11y, `entreprise-stats` à `100` Perf / `95` A11y, `EditOfferPage.tsx` `50` min de dette sans blocage de build) : laissées en l'état hors héritage automatique des correctifs transversaux (`AppLayout`, contraste, formulaires, SEO).

---

## 3.4 Lignes du plan d'action (Phase 4)

Chaque ligne ci-dessous relie une action de la Phase 4 (avec sa manœuvre obligatoire `4.1`–`4.7`) aux métriques mesurées en Phase 2 sur `v0-baseline` et aux seuils du [`contrat-qualite.md`](../contrat-qualite.md).

| Action (avec manœuvre Phase 4) | Métrique Phase 2 | Valeur v0 | Cible | Statut FERME | Ordre | Responsable |
|---|---|---|---|---|---|---|
| **1.** Corriger `tsc` dans `CreateOfferPage.tsx` (retirer `ShieldAlert`, `ShieldCheck`), corriger `GET /api/company/contacts` (HTTP 500 côté entreprise) et les erreurs console (`console.error`) sur les notifications admin, et corriger les violations `axe-core` / SEO prioritaires (`color-contrast`, `select-name`, `label`, `heading-order`, `label-content-name-mismatch`, `aria-allowed-role`, `meta-description`, `robots.txt`) ; vérifier `tsc && vite build` en CI *(manœuvres 4.1 PR relue, 4.2 Correctifs, 4.3 CI)*. | Constructibilité `tsc` (`frontend-public-build.status`) ; Lighthouse `Bonnes pratiques` (`errors-in-console`) ; `axe-core` + A11y ; Lighthouse `SEO`. | `tsc` : **ECHEC** (`2` erreurs `TS6133`) ; BP : **`96`** (`11/11` entreprise, `8/9` admin) ; `axe-core` : **`92` violations / `359` nœuds** (`color-contrast` `33/33`, `select-name` `15/33`, A11y min `78`) ; SEO : **`82/100`** (`33/33`). | `tsc && vite build` vert (`0` erreur) (proposée) ; `0` erreur console (`BP = 100`) (proposée) ; `0` violation `critical` (`select-name`, `label`, `button-name`) et correction `color-contrast` (`A11y ≥ 90`) (proposée) ; `SEO = 100` (proposée). | **Non inscrit comme FERME dans `contrat-qualite.md`** (en-tête *Périmètre produit* et §1.3 pour Lighthouse/accessibilité ; pas de section dédiée à `tsc`, `axe-core` ni `SEO`) ; contribue à `Note A` (**FERME**, §1.2) et au gate CI (4.3). | **Priorité 1** (immédiate ; sur `ProfilePage.tsx`, coordination **Malek → Chaima → Yosr**). | **Chaima Hizaoui** |
| **2.** Mettre en place le *code splitting* (`React.lazy` / `Suspense` dans `App.tsx`) et supprimer le blocage initial sur `candidat-dashboard` et `public-accueil` (internalisation ou chargement non bloquant des polices Google Fonts de `index.css`, optimisation du rendu initial de `DashboardCandidat.tsx`) ; re-mesurer via `scripts/analyse-chaima.sh` en multi-runs *(manœuvres 4.2 Optimisation frontend, 4.3/4.6 Mesure reproductible)*. | Lighthouse `Performance` (`Jeu 1` à froid & `Jeu 2` vues authentifiées) ; Web Vitals (`FCP`, `LCP`, `SI`) ; taille du bundle JS principal. | `candidat-dashboard` : **Perf `72`**, `FCP = LCP = 2 524 ms`, `SI = 2 635 ms` (CSS Google Fonts `2 109 ms`) ; `public-accueil` (`Jeu 1`) : **Perf méd. `83`** [`73–92`], `SI` max `12 040 ms` ; bundle **`693 kB`** (`693 369` octets). | Lighthouse **Performance ≥ 90** sur `candidat-dashboard`, `public-accueil` et toutes les vues *staging* ; réduction du chunk initial (proposée) et `LCP < 2 500 ms` (proposée). | **Cible `≥ 90` inscrite dans `contrat-qualite.md`** (§1.3 et §2.2 sur *staging*, sans mention `FERME` explicite). | **Priorité 2** (après rétablissement du build `tsc`, sur `App.tsx`, `index.css`, `DashboardCandidat.tsx`). | **Chaima Hizaoui** |
| **3.** Améliorer l'UX sur la visibilité du statut RNE (message clair et guidage sur `CreateOfferPage.tsx`), le suivi du statut des candidatures et les mentions de vérification / protection des données ; créer et versionner le script de *seed staging* initialisant : offre Stage PFE `ACTIVE` (`MatchingService ≥ 50` + `isDossierComplet()`), entreprise RNE `VALIDE`, offre existante et candidature `≥ VERIFIE` *(manœuvres 4.2 UX, 4.4/4.5 Staging, 4.6 IaC seed versionné)*. | Efficacité exploratoire (`A3`, `A4`, `B2–B4`) ; Satisfaction post-essai (`1–5`) Confiance & Utilité (`usage-v0.md`, `tableau-depouillement.md`). | Réussite `B2–B4` : **`0/6` (`0 %`)**, `A3` : **`1/3` (`33 %`)**, `A4` : **`2/3` (`67 %`)** ; Satisfaction : vérification **`3,20/5`**, protection données **`3,60/5`**, accomplissement **`3,40/5`**, sans erreur **`3,40/5`**. | Préconditions métier complètes sur *staging* (`0` blocage dû à l'absence de données ou au verrou RNE non expliqué) (proposée) ; préparation des 8 scénarios identiques pour les 15 participants. | **Prérequis *staging* (§2.3) + seuil satisfaction `≥ 4,0/5` marqué `PROVISOIRE`** dans `contrat-qualite.md` (§2.2). | **Priorité 3** (avant campagne *staging*, coordonné avec Malek pour `SEED_PASSWORD` et Yosr pour `compose.yaml` / `deploy.sh`). | **Chaima Hizaoui** *(avec Malek / Yosr pour intégration staging)* |
| **4.** Exécuter la campagne formelle d'évaluation de la qualité à l'utilisation sur *staging* auprès de **15 participants** (`60` passages d'étapes `A1–A4` et `B1–B4`, strictement séparée de l'exploratoire `n = 5`), avec chronométrage médian, gravité Nielsen (1–4), score SUS et grille satisfaction (`1–5`) *(manœuvres 4.5 CD staging + smoke test `/api/public/health`, 4.6 Protocole reproductible)*. | Réussite par tâche et globale ; Taux de blocages & erreurs ; Durée médiane/étape ; Score SUS ; Satisfaction (`1–5`) et aisance (`1–7`). | Exploratoire (`n = 5`, `20` passages) : réussite **`11/20` (`55 %`)**, blocages **`9/20` (`45 %`)**, erreurs **`4/5` (`80 %`)**, SUS **`77,0/100`**, satisfaction `< 4,0/5` sur `4/8` critères (`3,20–3,60/5`). | Réussite **≥ 70 %** par tâche et **≥ 60 %** global (cible `≥ 75 %`) ; blocages **≤ 20 %** (`0` erreur gravité `4`) ; durée médiane **≤ 3 min**/étape (`A1 ≤ 2 min`) ; SUS **≥ 68** (cible `≥ 75`) ; satisfaction **≥ 4,0/5** et aisance **≥ 5,0/7**. | **`PROVISOIRE`** dans `contrat-qualite.md` (§2.2, révisable après collecte *staging*, non encore passé en `FERME`). | **Priorité 4** (en fin de Phase 4, après déploiement *staging* et validation des lignes 1 à 3). | **Chaima Hizaoui** |

Les cibles marquées `(proposée)` sont des propositions de ce document : elles ne figurent pas dans `docs/contrat-qualite.md` et devront y être ajoutées ou validées par l'équipe.

Les cibles marquées PROVISOIRE dans `docs/contrat-qualite.md` seront figées en FERME après validation collective de l'équipe.
