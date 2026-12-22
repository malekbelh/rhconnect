# Déclaration d'usage de l'IA

Ce fichier répond à la charte d'usage de l'IA du sujet (section XI). Chaque membre
y ajoute une entrée pour chaque tâche où il a utilisé un assistant, au moment où
il le fait, et non à la fin du projet.

Pour chaque entrée : l'outil, la tâche précise, ce qui a été conservé, modifié ou
rejeté, et pourquoi. L'analyse critique est complétée au fil du projet.

## Outils utilisés

| Membre | Outil | Usage principal |
|--------|-------|-----------------|
| Yosr | Claude Code (modèle Claude Opus 5.5), dans VS Code | Pipeline CI, configuration Maven |
| Malek | Claude Code (modèle Claude Opus 5.5), dans VS Code | Sécurité, tests d'accès, Docker, contrôles DevSecOps |
| Chaima | Antigravity (Gemini) | Build, erreurs console, accessibilité, SEO, performance |

## Journal

### Yosr : Y1, pipeline de base (plan, ligne 12), branche `ci/pipeline`

- **Tâche demandée** : écrire `.github/workflows/ci.yml` (build, tests unitaires,
  tests d'intégration, publication du jar), à partir de la fiche Y1 du guide de la
  phase 4.
- **Produit par l'IA** : le workflow complet, et l'ajout de Surefire et Failsafe
  dans `backend/pom.xml` avec la propriété `skipUTs`, pour que le job
  d'intégration ne relance pas les tests unitaires.
- **Vérifié avant le commit** : `mvn test` (12 tests verts) et
  `mvn verify -DskipUTs=true` (Failsafe ne trouve encore aucun `*IT`), en local.
  L'IA a d'abord obtenu des erreurs de compilation ; la cause était des classes
  périmées dans `backend/target/`, réglée par `mvn clean`, et non un problème du
  code.
- **Conservé** : la structure en quatre jobs reliés par `needs`, et la
  publication du jar seulement après les tests.
- **Point à surveiller** : le job « Tests d'intégration » passe aujourd'hui sans
  rien tester, car il n'existe encore aucune classe `*IT`. Il ne doit pas être
  présenté comme un contrôle tant que Y2 et les tests S1 et S2 de Ghaya ne l'ont
  pas rempli.
- **Preuve que le pipeline bloque** : un test cassé volontairement sur une
  branche jetable rend le pipeline rouge (lien du run dans la PR de `ci/pipeline`).

### Malek : M1 à M5 (plan, lignes 1 à 4 et 13), PR #22 à #25

- **Outil** : Claude Code (modèle Claude Opus 5.5), dans VS Code. L'IA a écrit le
  code, lancé les commandes de vérification et ouvert les PR ; Malek a fixé les
  tâches à partir du guide de la phase 4 et autorisé chaque envoi sur GitHub.
- **Produit par l'IA** :
  - M1 (#22) : retrait du mot de passe de démonstration (`SEED_PASSWORD`, sans
    valeur par défaut) et `DatabaseSeederTest` ;
  - M2 (#23) : `ApplicationStatusRoutesSecurityTest` et des tests de service (propriété, transitions) ;
  - M3 (#24) : Dockerfile multi-étapes, `compose.yaml`, `.env.example`, README ;
  - M4 (#25) : montée de Spring Boot 3.2.5 → 3.5.16 et des paquets npm,
    workflow `securite.yml`, `.gitleaks.toml`, `.trivyignore.yaml` ;
  - M5 : protection de `main` (7 contrôles obligatoires) par l'API GitHub.
- **Vérifié avant chaque PR** : `mvn test` (27 tests verts une fois les branches
  fusionnées), démarrage réel de l'API sur MongoDB, `docker compose up` avec
  login et redémarrage sans perte de données, build des deux sites.
- **Preuves que les contrôles bloquent** :
  - M2 : en redonnant l'accès au candidat sur `PUT`, le test passe au rouge ;
  - M4 : un faux secret et l'ancien `pom.xml` (13 CVE) sont refusés.
- **Relecture humaine** : Chaima (#22), Ghaya (#23), Yosr (#24, #25).
- **Erreurs de l'IA, et comment elles ont été rattrapées** :
  - Elle a affirmé que Redis était nécessaire, en se fiant au `pom.xml`. Le code
    montre que Redis est désactivé. Le guide de la phase 4 a été corrigé.
  - Elle a additionné 13 CVE (Trivy) et 4 paquets (`npm audit`) en « 17 CVE ».
    Ces unités ne s'additionnent pas ; la fiche de la phase 3 a été corrigée.
  - En modifiant la fiche sécurité, elle a recopié le mot de passe en clair. Il a
    été masqué (`RhC***`) avant le commit.
  - Elle a demandé une version de Vite (8.2.5) qui n'existe pas. L'installation
    a échoué, puis elle a été refaite en 8.2.6.
  - Elle a d'abord écrit un test qui attendait un seul enregistrement en base.
    Il y en a deux : `toResponse()` écrit le score de matching pendant une simple
    conversion. Le test a été adapté, et cet effet de bord est à signaler.
  - Un login en 401 a d'abord semblé être une régression. La vraie cause : le
    test arrivait avant la fin de la création des comptes.
- **Découvert grâce aux vérifications** :
  - Trivy seul est bloqué par Maven Central (erreur 429). Le workflow
    télécharge donc les dépendances avec Maven avant l'analyse.
  - Les règles par défaut de Gitleaks ne voient pas le mot de passe du projet.
    Deux règles propres au projet ont été ajoutées, puis testées sur de faux
    secrets.
  - Trois nouvelles failles critiques npm (Vite, `websocket-driver`) ont été
    publiées depuis la phase 2. Elles ont été corrigées dans la même PR.
- **Décision humaine à surveiller** : trois CVE critiques sont acceptées dans
  `.trivyignore.yaml`, car leur correctif exige Spring Boot 4. La justification
  repose sur une recherche dans le code (aucune `XsltView`, aucun flux SSE,
  aucune route WebFlux fonctionnelle). Elle devient fausse si le code commence
  à utiliser l'une de ces fonctions : relire ce fichier à chaque montée de version.
- **Ce que l'IA n'a pas fait** :
  - Elle n'a pas pu retirer d'elle-même l'ancien mot de passe des 7 fichiers de
    `docs/` : l'outil a refusé cette réécriture en masse comme action risquée.
    Elle a été faite ensuite, à la demande explicite de Malek (PR #32). Le mot
    de passe reste dans l'historique Git : il ne doit plus être utilisé.
  - Le parcours complet de Docker dans le navigateur n'a pas été fait sur le
    port 8080 (occupé sur la machine) : l'API a été testée sur le port 18080.

### Chaima : C3, performance de chargement (plan, ligne 16), branche `perf/chargement`

- **Outil** : Antigravity (assistant de développement).
- **Tâche demandée** : découper toutes les routes à la demande (`React.lazy` / `Suspense` dans `App.tsx`), supprimer le blocage CSS de Google Fonts (`index.css` / `index.html`) et alléger `DashboardCandidat.tsx`, puis re-mesurer sur au moins 3 runs (médiane).
- **Conservé** :
  - `frontend-public/src/App.tsx` : conversion des 17 pages restantes et de `AppLayout` en imports dynamiques `React.lazy`, avec un `PageLoader` accessible (`role="status"`). Le chunk principal `index-*.js` passe de `698,40 kB` (`183,10 kB` gzip) à `278,25 kB` (`87,64 kB` gzip), soit `-60,2 %`.
  - `frontend-public/src/index.css` et `frontend-public/index.html` : suppression de `@import url(...)` bloquant ; ajout de `preconnect` (`fonts.googleapis.com`, `fonts.gstatic.com`) et chargement asynchrone (`media="print"` + `onload="this.media='all'"` + `<noscript>`) avec `display=swap`.
  - `frontend-public/src/pages/candidate/DashboardCandidat.tsx` et `frontend-public/src/components/candidate/AIConseilsModal.tsx` : réutilisation de `ctxProfile` sans appel redondant à `refreshProfile()`, rendu immédiat de l'en-tête et des cartes pendant le chargement (suppression du spinner plein écran bloquant LCP), `useMemo` sur `counts`/`completionItems`/`missingItems`/`alerts`, extraction paresseuse de `AIConseilsModal`, suppression du code mort (`_getNotifIcon`, `_formatTimeAgo`) et attributs `width`/`height`/`loading="lazy"`/`decoding="async"` sur l'avatar.
- **Rejeté / hors périmètre** :
  - Auto-hébergement npm (`@fontsource`) écarté pour éviter de modifier `package-lock.json` ; le chargement asynchrone `preconnect` + `display=swap` supprime déjà le blocage sans nouvelle dépendance.
  - Aucune modification sur `LandingPage.tsx` (animations hero conservées en l'état) ni sur les fichiers de configuration locale (`api-base.ts`, `tsconfig.tsbuildinfo`).
- **Vérifié avant le commit** :
  - `cd frontend-public && npx tsc --noEmit && npm run build` vert (chunk principal `278,25 kB`, `DashboardCandidat` `27,33 kB`, `AIConseilsModal` `2,30 kB`).
  - `cd backoffice-admin && npx tsc --noEmit && npm run build` vert.
  - `cd backend && mvn -B -ntp test` : `27/27` tests verts.
  - `public-accueil` à froid (`lighthouse`, `disableStorageReset=false`, 3 runs) : `Perf = 99 / 99 / 99` (médiane **`99`**, `FCP = 472 ms`, `LCP = 836 ms`, `SI = 717 ms`, vs médiane `83` et `FCP = LCP = 1 816 ms` en `v0`).
  - `measure-web.mjs public` et `candidat` (`LH_RUNS=3`, médiane) : `Perf = 100` sur `4/4` pages publiques et `9/9` pages candidat (`candidat-dashboard` : **`100`**, `FCP = 367 ms`, `LCP = 534 ms`, `SI = 493 ms`, `TBT = 0 ms`, `CLS = 0,0352`, vs `72` et `FCP = LCP = 2 524 ms` en `v0`).

## Analyse critique

*À compléter par chaque membre au fil du projet.*

- Situations où l'IA a réellement aidé :
  - (Malek) Exécuter les vérifications longues (tests, Docker, Trivy) et prouver que chaque contrôle bloque vraiment.
- Situations où elle a induit en erreur ou fait perdre du temps :
  - (Malek) Affirmations non vérifiées (Redis, « 17 CVE »), version de Vite inventée.
- Erreurs de l'IA rattrapées par le pipeline :
  - (Malek) Aucune : elles ont été rattrapées par les tests locaux, avant la CI.
- Ce que nous avons appris en évaluant ses réponses :
  - (Malek) Toujours vérifier une affirmation dans le code, pas dans la configuration. Une exception de sécurité acceptée doit avoir une justification que l'on peut revérifier.
