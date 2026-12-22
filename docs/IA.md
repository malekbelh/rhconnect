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
| Chaima | Antigravity (Gemini) | Build, erreurs console, accessibilité (WCAG AA / axe-core), SEO |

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

### Chaima : C2, accessibilité et SEO (plan, ligne 15), branche `fix/accessibilite`

- **Outil** : Antigravity (assistant de développement).
- **Tâche demandée** : corriger dans l'ordre les contrastes WCAG AA (à la source dans les thèmes et layouts), les noms accessibles (`select`, boutons/interrupteurs, champs `label`), l'ordre des titres (`h1–h3`, titre vide), ainsi que `meta description` et `robots.txt` sur `frontend-public` et `backoffice-admin`.
- **Conservé** :
  - Contrastes centralisés (`tailwind.config.js`, `index.css`, `styles.css`, `admin-tailwind-compat.css`, `shared-admin.css`, `theme-system.css`) avec ratios calculés ≥ 4,5:1 (`#475569`, `#526273`, `#047857`, `#15803d`, `#92400E`, `#B45309`, `#B91C1C`, `#FBBF24` sur `#172A3A`, texte blanc à `74–75 %` sur fond sombre) et correction de `MatchingBadge.tsx` (`#172A3A` sur `#D4A72C`, `6,55:1`).
  - Noms accessibles (`aria-label` / `htmlFor`+`id`) sur les `<select>`, interrupteurs `role="switch"` et champs de formulaires (dont 3 labels sur `ProfilePage.tsx` en partant de la version nettoyée par Malek), suppression de `role="navigation"` sur `<aside>` et de `role="button"` sur `<tr>` imbriqué, `aria-label` uniques sur les `<nav>` secondaires, et nom accessible natif via `sr-only` sur la cloche de notifications (`label-content-name-mismatch`).
  - Hiérarchie des titres corrigée sans saut de niveau (`Footer`, `OfferFilters`, dashboards, listes, notifications, `CompanyProfilePage`) et fallback `'Candidat'` pour éviter le `empty-heading`.
  - SEO : `<meta name="description">` et `robots.txt` sur les deux sites (`Disallow: /candidate/`, `/company/` côté public ; `Disallow: /` côté admin pour empêcher l'indexation du back-office).
- **Modifié / rattrapé grâce à la re-mesure** :
  - La première règle CSS globale `html:not(.dark) .text-amber-500` assombrissait aussi les avatars texte ambre sur fond bleu nuit `#172A3A` (`2,07:1`) : elle a été restreinte avec `:not([class*="bg-[#172A3A]"])` et complétée par `#FBBF24` (`8,80:1`).
  - `aria-label="Notifications (5 non lues)"` déclenchait encore `label-content-name-mismatch` dans `axe-core` : remplacé par un nom accessible natif (`<span class="sr-only">`).
  - Un `<select>` oublié dans `CompanyAIAssistantPage.tsx` (onglet *Analyser*) a été repéré au premier passage `axe-core` et corrigé.
- **Rejeté / hors périmètre** :
  - Aucune modification de comportement métier, aucun mot de passe en clair, aucun fichier de configuration locale stagé (`application.properties`, `api-base.ts`, `package-lock.json`, `tsconfig.tsbuildinfo`).
  - Les `9` erreurs HTTP `404` sur `GET /api/candidates/{id}/photo` dans `admin-applications` (`BP = 96`) restent hors périmètre C2.
  - Ne pas retirer `Disallow: /` du `robots.txt` admin ni `Disallow: /candidate/`, `/company/` uniquement pour monter le score Lighthouse `is-crawlable` de `63` à `100` : protéger les espaces privés et le back-office prime sur leur indexation.
- **Vérifié avant le commit** :
  - `tsc --noEmit` + `npm run build` verts sur `frontend-public` et `backoffice-admin`.
  - `mvn -B -ntp test` : `27/27` tests verts (Spring Boot `3.5.16`).
  - `measure-web.mjs all` (`LH_RUNS=1`, 33 pages, `:8081` local) : `A11y = 100` et `0` violation `axe-core` (`0` nœud) sur `33/33` pages ; `meta-description` et `robots-txt` verts sur `33/33` pages ; `SEO = 100` sur `4/4` pages publiques (`63` sur les `29` routes en `Disallow`).
  - `measure-web.mjs public` (`LH_RUNS=3`, médiane) : `Perf = 100`, `A11y = 100`, `BP = 100`, `SEO = 100`, `0` violation `axe-core` sur `4/4` pages publiques.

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
