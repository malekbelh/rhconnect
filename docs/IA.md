
- Relecture de la PR #22 : vérification de DatabaseSeeder.java et du test DatabaseSeederTest avec Antigravity. Les fichiers ont ensuite été relus par Chaima, qui a rédigé son commentaire.
# Traçabilité de l'usage de l'IA — Phase 4 (Improve)

Ce fichier recense chaque intervention assistée par IA sur le dépôt RHConnect conformément aux exigences du module DevOps & Qualité du logiciel.

---

## C1 — Build et erreurs console (ligne 15, branche `fix/build-console`)

- **Outil utilisé** : Antigravity (assistant de développement).
- **Date** : 2026-12-19.
- **Périmètre** : diagnostic et vérification du build (`tsc` / `npm run build`), cause racine de `GET /api/company/contacts` (HTTP 500), erreurs console des notifications admin.
- **Constat vérifié sur `develop` (`496901a`)** :
  - Une partie des correctifs avait déjà été intégrée par la PR #2 (`9c53b5c Fixversion0`) : suppression de `ShieldAlert` / `ShieldCheck` dans `CreateOfferPage.tsx`, retrait de l'appel à `/company/contacts` dans `frontend-public/src/api/notifications.api.ts`, ajout de `@ExceptionHandler(NoResourceFoundException.class)` dans `GlobalExceptionHandler.java` (renvoie HTTP 404 au lieu de 500), et utilisation de `API_BASE` dans `AdminNotificationService`.
- **Ce qui a été gardé** :
  - `backend/src/test/java/com/rhconnect/exception/GlobalExceptionHandlerTest.java` : 3 tests JUnit 5 / MockMvc standalone vérifiant que `NoResourceFoundException` (ex. `GET /api/company/contacts`) renvoie HTTP `404` JSON (`"Ressource introuvable"`) et qu'une `Exception` inattendue renvoie HTTP `500` sans divulguer le détail interne.
  - `backoffice-admin/src/app/core/services/admin-notification.service.ts` : injection de `AuthService` pour éviter les appels `/api/admin/notifications` et `/api/admin/notifications/count` sans session authentifiée (et filtrage du polling), plus gardes défensives `Array.isArray(...)` et `typeof response?.unreadCount === 'number'`.
- **Ce qui a été modifié** :
  - Ajout de commentaires explicatifs sur les tests et les gardes RxJS / TypeScript pour pouvoir expliquer chaque ligne en soutenance.
  - Les modifications locales non commitées présentes avant `git pull` (`backend/src/main/resources/application.properties`, `backoffice-admin/src/app/core/api-base.ts`, fichiers `package-lock.json`) ont été placées dans `git stash` (`local-modifs-avant-c1`) pour préserver l'historique sans perte de données.
- **Ce qui a été rejeté / non fait** :
  - Aucune réécriture de `CreateOfferPage.tsx` ni de `notifications.api.ts` (déjà corrigés sur `develop`).
  - Aucune suppression arbitraire de `console.error` dans les autres composants (hors périmètre notifications admin de C1).
  - La re-mesure Lighthouse (`LH_RUNS=3`) a été exécutée sur pile locale (`:8081` backend, `:5173` `frontend-public`, `:4200` `backoffice-admin`, car le port `8080` était occupé par le service Windows `PEMHTTPD-x64` ; `scripts/mesures/web` installé via `npm install --no-package-lock` faute de `package-lock.json` ; résultats enregistrés hors dépôt pour ne pas écraser `docs/mesures/v0/`). Résultats réels : `entreprise` `11/11` pages à `BP = 100` (`0` erreur console) ; `admin` `8/9` pages à `BP = 100` (`0` erreur de notifications sur `9/9`) ; `admin-applications` reste à `BP = 96` à cause de `9` requêtes `GET /api/candidates/{id}/photo` retournant HTTP `404` (candidats sans photo en base locale).
# Déclaration d'usage de l'IA

Ce fichier répond à la charte d'usage de l'IA du sujet (section XI). Chaque membre
y ajoute une entrée pour chaque tâche où il a utilisé un assistant, au moment où
il le fait, et non à la fin du projet.

Pour chaque entrée : l'outil, la tâche précise, ce qui a été conservé, modifié ou
rejeté, et pourquoi. L'analyse critique est complétée au fil du projet.

## Outils utilisés

| Membre | Outil | Usage principal |
|--------|-------|-----------------|
| Yosr | Claude Code (modèle Claude Opus 5.5), dans VS Code | Pipeline CI, configuration Maven, tests unitaires et d'intégration, analyse de qualité dans la CI, déploiement vers le staging |
| Malek | Claude Code (modèle Claude Opus 5.5), dans VS Code | Sécurité, tests d'accès, Docker, contrôles DevSecOps |
| Chaima | Antigravity (Gemini) | Build, erreurs console, accessibilité (WCAG AA / axe-core), SEO |
| Chaima | Antigravity | Qualité frontend/UX, accessibilité, performance, données de staging et protocole d'usage |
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
- **Point à surveiller** : le job « Tests d'intégration » passait sans rien
  tester, faute de classe `*IT`. Réglé par Y2 (entrée suivante) ; les tests S1 et
  S2 de Ghaya s'y ajouteront.
- **Preuve que le pipeline bloque** : un test cassé volontairement sur une
  branche jetable rend le pipeline rouge (lien du run dans la PR de `ci/pipeline`).

### Yosr : Y2, tests et couverture (plan, ligne 9), branche `test/y2-integration`

- **Tâche demandée** : ajouter JaCoCo, écrire au moins 5 tests unitaires utiles
  sur `VerificationService`, `OfferService`, `AuthService` et
  `ApplicationService`, au moins 2 tests d'intégration (`*IT`) pour que le job
  Failsafe teste réellement l'application, et publier la couverture dans la CI.
  Cible : au moins 30 % de couverture au total (v0 : 0 %).
- **Première partie, tests d'intégration (produits par l'IA)** : `AbstractIT` (application complète sur port aléatoire,
  MongoDB `7.0.14` lancé par Testcontainers), `AuthFlowIT` (5 tests : health,
  inscription puis connexion puis `/api/auth/me`, mauvais mot de passe en 401,
  accès sans token en 401, inscription en ADMIN refusée) et `ApplicationStatusIT`
  (4 tests sur `PUT /api/applications/{id}`, le point chaud OWASP A01 de la
  Phase 2 : candidat 403, autre entreprise 403, sans token 401, entreprise
  propriétaire 200). Ajout de JaCoCo dans `backend/pom.xml` (couverture des tests
  unitaires et d'intégration fusionnée) et, dans `ci.yml`, publication du rapport
  et du taux dans le résumé du run.
- **Vérifié (première partie)** : `mvn clean verify` en local : 12 tests unitaires
  et 9 tests d'intégration verts. Couverture des lignes : 5,2 % avec les seuls
  tests unitaires, 20,9 % avec les deux (0 % en v0).
- **Erreur de l'IA corrigée** : la première version déclarait le conteneur avec
  `@Container`, qui l'arrête à la fin de la première classe de test, alors que
  Spring réutilise le même contexte pour la classe suivante : les 5 tests
  d'`AuthFlowIT` échouaient (connexion refusée à MongoDB). Remplacé par un
  conteneur unique démarré une fois pour toute l'exécution.
- **Erreur de l'IA rattrapée par le pipeline** : la clé JWT de test était écrite
  dans `application-it.properties` ; Gitleaks (job « Secrets » de Malek) l'a
  signalée comme `generic-api-key` et a fait échouer la PR. Plutôt que d'élargir
  la configuration Gitleaks, la clé est maintenant tirée au hasard à chaque
  exécution (`@DynamicPropertySource` dans `AbstractIT`), et le commit fautif a
  été réécrit pour que la clé ne reste pas dans l'historique de la branche.
- **Preuve que les tests détectent une régression** : en désactivant
  temporairement le contrôle « pas votre offre » dans
  `ApplicationService.updateApplicationStatus`, le test « une autre entreprise ne
  peut pas changer le statut » échoue (200 au lieu de 403). Modification annulée,
  non commitée. Retirer seulement le `@PreAuthorize` du contrôleur n'aurait rien
  prouvé : le service refuse aussi le candidat.
- **Deuxième partie, tests unitaires (produits par l'IA)** : 70 tests Mockito en
  quatre classes. `VerificationServiceTest` (16) : validation et rejet des
  dossiers candidat et entreprise, verrou de modération de 15 minutes, accès aux
  pièces, dépôt. `OfferServiceTest` (21) : entreprise non vérifiée refusée,
  brouillon imposé, salaires et dates invalides, droits sur l'offre d'une autre
  entreprise, modération, visibilité des offres fermées, mot-clé de recherche
  échappé. `AuthServiceTest` (20) : rôles interdits à l'inscription, email
  normalisé, compte désactivé révélé seulement avec le bon mot de passe, actions
  réservées à l'ADMIN, mot de passe oublié. `ApplicationServiceSuiviTest` (13) :
  ce que `ApplicationServiceTest` (M2, Malek) ne couvre pas, c'est-à-dire la
  propagation après vérification, les actions d'administration et les listes.
  Le code de production n'a pas été modifié.
- **Vérifié** : `mvn clean verify` : 97 tests unitaires et 9 tests d'intégration
  verts. Couverture des lignes : **40,8 %** au total (31,6 % avec les seuls tests
  unitaires), 30,7 % des branches ; sur les quatre services : Verification 65 %,
  Offer 81 %, Auth 74 %, Application 82 %. En désactivant temporairement le refus
  d'une entreprise non vérifiée dans `OfferService.createOffer`, le test
  correspondant échoue ; modification annulée. Scan Gitleaks local des tests :
  aucune fuite.
- **Erreur de l'IA corrigée** : un test vérifiait le filtre de recherche en
  convertissant la requête MongoDB en JSON, ce qui échoue sur une énumération ;
  la vérification passe par la représentation texte de la requête.
- **Choix** : la clé JWT des tests unitaires d'`AuthService` est aussi tirée au
  hasard (`@BeforeAll`), pour ne pas répéter l'erreur relevée par Gitleaks.
  `impersonateUser` n'est pas testé ici, car Ghaya le modifie (G2).
- **Conservé** : aucun seuil bloquant sur la couverture. Le Quality Gate est
  préparé dans Y3 (ligne 12) et ne devient bloquant qu'en phase 5.
- **Point à surveiller** : les tests d'intégration demandent Docker en local
  (Docker Desktop démarré).

### Yosr : Y2 (suite), couverture du nouveau code (plan, ligne 9), branche `test/couverture-nouveau-code`

- **Tâche demandée** : couvrir à 80 % au moins le code du backend ajouté depuis v0
  (56,9 % avant cette branche).
- **Produit par l'IA** : 10 classes de tests unitaires sur la modération des offres, la
  suppression des données d'un compte, l'accès aux CV, les analyses IA, le filtre JWT,
  la limitation de débit, le nettoyage des saisies, les codes d'erreur et les emails.
  Le code de l'application n'est pas modifié.
- **Vérifié** : 197 tests unitaires passent. Couverture du code ajouté : 85,5 %
  (lignes et branches, comme SonarQube), calculée en local à partir du rapport JaCoCo.
  Neuf règles ont été cassées volontairement dans une copie du projet : les tests ont
  détecté les neuf.
- **Point à surveiller** : `AuditService` n'est couvert que par les tests
  d'intégration, qui demandent Docker et tournent dans la CI.

### Yosr : Y3, analyse de qualité dans la CI (plan, ligne 12), branche `ci/analyse`

- **Tâche demandée** : rejouer dans la CI les mesures de la phase 2
  (`scripts/analyse.sh`, `infra/analyse/`, mêmes outils et mêmes versions),
  relever la durée, garder un contrôle léger sur les PR si c'est trop long, et
  préparer le Quality Gate avec les seuils de `contrat-qualite.md`, non bloquant
  avant la phase 5. Terminé quand les mesures sortent du pipeline sans action
  manuelle.
- **Produit par l'IA** :
  - `analyse.yml` : analyse complète sur `develop` (SonarQube, CK, Gitleaks,
    Trivy, npm audit, Lighthouse), rapports en artefact (30 jours) et synthèse
    dans le résumé du run ;
  - `ci.yml` : étape **Analyse** entre les tests d'intégration et la
    publication, version légère (`ETAPES=build,sonar`) ;
  - `run-analysis.sh` : variable `ETAPES` pour choisir les étapes (toutes par
    défaut), Quality Gate « RHConnect - contrat qualite » créé dans l'instance
    SonarQube éphémère avec les six seuils du contrat (couverture, note de
    maintenabilité, duplication, sur le code global et le nouveau code),
    `QUALITY_GATE_BLOQUANT=true` pour la phase 5 ; S3776 compté dans la synthèse ;
  - image des outils construite depuis le cache GitHub Actions.
- **Durée mesurée** (GitHub Actions) : analyse complète ~10 min, contre ~4 min
  pour le pipeline existant. Choix, comme le propose le guide : contrôle léger
  sur les PR (étape Analyse, ~4 à 5 min) et analyse complète sur `develop`.
- **Premiers résultats** (gate non bloquant, en échec) : couverture globale
  37,6 % (OK), note A (OK), duplication 3,8 % (échec, cible de Y4), nouveau code
  depuis `v0-baseline` : couverture 48,3 % (échec, cible 80 %), duplication
  0,1 % et note A (OK). 34 méthodes S3776 (cible 16, v0 : 33).
- **Erreurs et problèmes rattrapés en vérifiant** :
  - L'analyse ajoutait l'agent JaCoCo 0.8.12 en ligne de commande alors que le
    pom en a un depuis Y2 : deux agents auraient écrit le même fichier. L'agent
    en ligne de commande n'est plus ajouté que si le pom n'a pas JaCoCo (cas de
    `v0-baseline`, dont la mesure ne change pas).
  - Les tests d'intégration de Y2 n'avaient pas de Docker dans le conteneur
    d'analyse : le Docker de l'hôte y est monté.
  - SonarQube affichait 24,3 % de couverture : il comptait les fichiers
    TypeScript des frontends à 0 %. Le contrat ne mesure que le Java du backend :
    les frontends sont exclus du calcul de couverture (pas du reste de l'analyse).
  - Erreur de l'IA : le premier script de gate recréait des conditions qui
    existent déjà dans un gate neuf de SonarQube 10.7 (« Clean as You Code »),
    d'où une erreur 400 et une analyse SonarQube vide. Reproduit sur un SonarQube
    10.7 local, puis corrigé : les conditions par défaut sont retirées, dont deux
    absentes du contrat (0 nouvelle issue, 100 % des hotspots revus).
  - Erreur de l'IA : elle supposait qu'une seule analyse suffisait pour mesurer
    le nouveau code. Testé en local : il faut une première analyse datée du
    commit `v0-baseline`, à l'heure près (avec la seule date, tout le code
    comptait comme nouveau), et l'historique Git dans le dossier analysé.
  - Erreur de l'IA rattrapée par le pipeline : Gitleaks (règle `curl-auth-user`)
    a signalé l'option `-u` de curl avec la variable du jeton, ajoutée pour créer le gate. C'est une
    variable et non un secret, mais le jeton passe maintenant par `curl -K` (il
    n'apparaît plus dans la liste des processus). Le commit d'origine reste dans
    l'historique : ce faux positif précis est déclaré dans `.gitleaksignore`,
    sans élargir la configuration Gitleaks de Malek ni réécrire l'historique.
- **Choix humains** : contrôle léger sur les PR plutôt que l'analyse complète ;
  nouveau code mesuré seulement sur `develop` (+2 à 3 min), pas sur chaque PR.
- **Point à surveiller** : le Quality Gate n'est pas bloquant. En phase 5,
  passer `QUALITY_GATE_BLOQUANT` à `"true"` dans `ci.yml` et `analyse.yml`, une
  fois la duplication (Y4) et la couverture du nouveau code corrigées.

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
### Chaima : C5, protocole d'usage staging (plan, ligne 18), branche `docs/usage-staging`

- **Tâche demandée** : préparer les documents et le script de calcul pour la
  campagne finale de 15 participants sur staging (dépend du déploiement de Yosr),
  sans fabriquer aucun résultat de participant.
- **Produit par l'IA** :
  - `docs/usage-staging/protocole.md` (8 scénarios A1–A4 et B1–B4, chronomètre,
    questionnaire SUS 10 items standard Brooke 1996, règle zéro réponse vide).
  - `docs/usage-staging/fiche-resultats-modele.md` (modèle vierge pour 1 participant).
  - `docs/usage-staging/tableau-depouillement-staging.md` (tableau vierge séparé
    des 5 premiers répondants de `docs/questionnaire/`).
  - `docs/usage-staging/reponses-staging-modele.csv` (en-tête CSV seul).
  - `scripts/calc-usage-staging.mjs` (Node natif, zéro dépendance, validation des
    cellules vides et plages, calcul réussite / blocage / durée médiane / SUS).
- **Gardé** : séparation stricte dans `docs/usage-staging/` pour ne jamais mélanger
  la collecte exploratoire (`n = 5`) et la campagne finale (`n = 15`) ; contrôle
  strict des réponses vides et de la cohérence SUS par participant.
- **Modifié / rejeté** : aucune donnée fictive incluse dans le dépôt ; le fichier
  CSV utilisé pour tester la formule du script a été créé dans le dossier temporaire
  hors dépôt puis supprimé immédiatement.
- **Vérifications** : tests sur le modèle vide (`exit 1`), cellule SUS vide (`exit 1`)
  et jeu de test temporaire hors dépôt (SUS exacts `100` et `50`, moyenne `75`,
  réussite `7/8 = 87.5 %`, blocage `1/8 = 12.5 %`, médiane `120 s`).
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

### Yosr : Y5, déploiement vers le staging (plan, ligne 14), branche `feature/deploiement`

- **Tâche demandée** : à chaque fusion vers `main`, construire l'image, lui donner
  un numéro de version et la publier sur `ghcr.io` ; écrire `scripts/deploy.sh`,
  qui lance cette version avec Compose et vérifie `/api/public/health`, et qui
  sert aussi sur le PC du test utilisateurs. Terminé quand une fusion vers `main`
  déclenche tout sans commande manuelle.
- **Produit par l'IA** :
  - `deploiement.yml` : déclenché quand le pipeline CI est vert sur `main`
    (`workflow_run`), il publie les trois images (`1.0.<n>`, `sha-<commit>`,
    `latest`) puis déploie cette version dans l'environnement GitHub `staging` ;
    relance à la main possible (`workflow_dispatch`) ;
  - `deploy/compose.staging.yaml` : surcharge du `compose.yaml` de Malek (M3),
    images du registre au lieu d'être construites, ports réglables ;
  - `scripts/deploy.sh <version>` : télécharge les images, démarre les services,
    vérifie l'API (`health`), la base (`stats`, car `health` ne lit pas MongoDB)
    et les deux sites ; en cas d'échec, affiche l'état des services et leurs
    journaux, et renvoie une erreur.
- **Vérifié** :
  - en local, avec des images construites sur le poste : déploiement réussi ;
    avec une clé JWT invalide, le script échoue et affiche la cause
    (`Illegal base64 character`) ; redéploiement réussi après correction ;
  - sur GitHub, depuis la branche (déclencheur temporaire, retiré ensuite) :
    publication des trois images puis déploiement à partir du registre, en
    ~3 min ; les images se téléchargent sans connexion (paquets publics comme le
    dépôt). La version d'essai porte le nom de la branche, sans `latest` ni `1.0.x`.
- **Erreurs et problèmes rattrapés en vérifiant** :
  - Erreur de l'IA : la première version du script s'arrêtait sur l'échec de
    `docker compose up` (les sites attendent un backend sain) sans rien
    afficher. Le diagnostic est maintenant affiché dans ce cas aussi.
  - Le port 8080 était déjà pris sur le poste de test (comme sur celui de Malek) :
    les ports du staging sont réglables (`PORT_API`, `PORT_SITE`, `PORT_ADMIN`).
- **Choix** : le déploiement attend le pipeline CI vert sur le même commit, pour
  ne jamais publier une version non testée. Pas de comptes de démonstration sur
  le staging du pipeline (`SEED_PASSWORD` vide) : les données de test sont le
  travail de Chaima (C4).
- **Point à surveiller** : le déploiement ne part qu'après une fusion vers
  `main`, protégée par une relecture. Le site public appelle l'API sur le port
  8080, fixé à la construction de l'image.

### Yosr : chapitre Improve, partie de Yosr (Y1 à Y5), branche `docs/improve-yosr`

- **Tâche demandée** : rédiger la partie de Yosr du chapitre Improve (plan, lignes 9 à 12 et 14).
- **Produit par l'IA** : `docs/improve/yosr-improve.tex`, avec le modèle de la partie de Malek.
- **Vérifié** : valeurs « après » reprises des rapports de `docs/mesures/v1/` ; actions relues dans les
  PR citées ; document compilé en PDF.
- **Écarts avec le plan, déclarés dans le texte** : la duplication a été réduite dans les pages de
  notifications et la complexité dans les frontends, alors que le plan visait des classes Java.

### Yosr : Y4, duplication des pages de notifications (plan, ligne 11), branche `refactor/complexite`

- **Tâche demandée** : réduire la duplication globale (3,7 %, seuil du contrat
  ≤ 3 %) en commençant par les deux pages de notifications, presque identiques.
- **Produit par l'IA** : module partagé `frontend-public/src/components/notifications/`
  (styles, filtres, liste, actions) ; les pages candidat et entreprise ne gardent
  que leurs différences (icônes, filtres, source des données, « Supprimer tout »,
  liens cliquables).
- **Vérifié** : anciennes et nouvelles pages comparées par un test temporaire (non
  versionné), listes remplies et vides, avec filtres, recherche, lecture et
  suppression : même rendu hors différences ci-dessous, mêmes appels à l'API, même
  stockage local. Types et build corrects avec le correctif de la PR #40.
- **Différences visuelles volontaires** : la page entreprise reprend les ombres,
  l'espacement et le message vide de la page candidat ; le titre du message vide de
  la page candidat passe de `h3` à `h2`.
- **Point à surveiller** : pages non ouvertes dans un vrai navigateur. La duplication
  après correction est à lire dans le rapport SonarQube de la PR. La complexité
  (33 méthodes S3776, cible 16) reste à traiter.

### Yosr : phase 5, Quality Gate bloquant, branche `ci/quality-gate-bloquant`

- **Tâche demandée** : faire échouer le pipeline quand le nouveau code ne respecte
  pas le contrat (note A, duplication ≤ 3 %, couverture ≥ 80 %).
- **Produit par l'IA** : `QUALITY_GATE_BLOQUANT: "true"` dans `ci.yml` ; mesure du
  code ajouté par chaque PR vers `develop` (`NOUVEAU_CODE_MODE=diff`) ; journal qui
  liste les conditions non respectées.
- **Problème évité** : SonarQube classe une ligne d'après la date de son commit. Une
  PR commencée avant la dernière fusion dans `develop` aurait échappé au contrôle. La
  copie analysée reçoit un historique de deux commits (base, puis PR).
- **Vérifié en local** : détection des lignes ajoutées sur un clone partiel, avec une
  PR plus ancienne que la base ; message d'échec sur un rapport réel. L'analyse
  SonarQube est vérifiée par la CI de la PR et par une PR de démonstration.
- **Choix humains** : juger le code ajouté par chaque PR, pas tout le code depuis
  `v0-baseline`. Vers `main`, seuls les seuils globaux bloquent ; la couverture du
  code écrit depuis `v0-baseline` reste mesurée par `analyse.yml`.
- **Point à surveiller** : un pipeline rouge n'empêche la fusion que si le contrôle
  « Analyse (SonarQube et Quality Gate) » est obligatoire dans les réglages GitHub.

### Yosr : Y4, complexité du frontend (plan, ligne 10), branche `refactor/complexite-frontend`

- **Tâche demandée** : réduire le nombre de fonctions trop complexes (règle S3776,
  complexité cognitive > 15 ; 33 à v0, cible ≤ 16) en commençant par le frontend.
- **Produit par l'IA** : découpage de 15 fonctions du site public et du backoffice en
  petites fonctions et petits composants nommés, sans changement de comportement.
  Deux éléments partagés : `BusyIcon` (icône de bouton pendant un traitement) et
  `countActiveFilters` (nombre de filtres actifs des offres).
- **Vérifié** : ancien et nouveau code comparés par des tests temporaires (non
  versionnés), avec les mêmes données : mêmes résultats, mêmes appels à l'API, même
  stockage local. Types et builds corrects. Complexité mesurée en local avec
  `eslint-plugin-sonarjs` 1.0.4, qui donne les mêmes valeurs que SonarQube.
- **Erreur de l'IA rattrapée** : après le premier découpage, `AppLayout` restait à 16.
  La mesure relancée après chaque étape l'a montré.
- **Point à surveiller** : 16 fonctions attendues, soit exactement la cible, sans
  marge. La valeur réelle est dans le rapport SonarQube de la PR. `NavbarAuth.tsx`
  compte parmi elles et n'est utilisé nulle part.

### Yosr : phase 5, mesures finales sur `v1-final` (M1, M4 à M7, DORA), branche `docs/mesures-yosr-v1`

- **Tâche demandée** : lancer la mesure finale sur le tag, calculer les indicateurs DORA et
  remplir les lignes de Yosr dans le tableau de bord.
- **Produit par l'IA** : lancement de l'analyse sur GitHub Actions, calcul des délais et des
  temps de rétablissement, rédaction de `dora-v1.md` et `testabilite-analysabilite-v1.md`.
- **Vérifié** : les valeurs viennent des rapports bruts de `docs/mesures/v1/` ; les 16 méthodes
  trop complexes ont été comparées une à une avec celles de v0.
- **Erreur de l'IA rattrapée** : elle suivait seulement le total de M6 (16, seuil atteint). La
  comparaison avec v0 a montré 2 méthodes dans le nouveau code, alors que le contrat en demande 0.
- **Décision humaine** : garder `v1-final` et déclarer cet écart, au lieu de corriger puis de
  refaire le tag ; donner deux chiffres pour la fréquence de déploiement, avec l'explication.

### Yosr : phase 5, chapitre Control, branche `docs/control-yosr`

- **Tâche demandée** : rédiger la partie de Yosr du chapitre Control (M1, M4 à M7, DORA, verrous).
- **Produit par l'IA** : `docs/control/yosr-control.tex`, plan du chapitre et liste des verrous du
  tableau de bord.
- **Vérifié** : valeurs reprises des rapports de `docs/mesures/v1/` ; chaque preuve de blocage relue
  dans le journal du run cité ; document compilé en PDF.
- **Erreur de l'IA rattrapée** : la synthèse automatique affiche JaCoCo 0.8.12, alors que le
  `pom.xml` utilise la version 0.8.13. Corrigé dans le chapitre.
- **Décision humaine** : les parties de Ghaya reprises par Malek sont signées « Ghaya + Malek ».

### Yosr : phase 5, bilan commun du chapitre Control (5.8), branche `docs/control-bilan`

- **Tâche demandée** : préparer le brouillon du bilan commun à partir des quatre parties Control.
- **Produit par l'IA** : `docs/control/bilan-control.tex` (seuils atteints, seuils manqués, verrous, suite).
- **Vérifié** : valeurs reprises du tableau de bord et des quatre parties ; document compilé en PDF.
- **Complété ensuite** : U1 à U5, avec les résultats de la campagne (PR #69 et #70).
- **Reste à faire** : relecture par toute l'équipe.

### Malek, pour Ghaya : plan Improve de Ghaya (cycle, M2b, M1, couplage), PR #45 à #48

- **Contexte** : les tâches de phase 4 de Ghaya ont été faites par Malek, avec
  l'accord de Ghaya et de Yosr.
- **Outil** : Claude Code (modèle Claude Opus 5.5), dans VS Code. L'IA a écrit le
  code et les tests, lancé les vérifications et ouvert les PR ; Malek a choisi
  les options et autorisé chaque envoi sur GitHub.
- **Produit par l'IA** :
  - #45 : déplacement de `CurrentUserService` dans `security/` (cycle 1 → 0) et test ArchUnit ;
  - #46 : jeton d'impersonation qui garde l'admin réel, attribution dans le
    journal d'audit, refus de l'impersonation imbriquée, `ImpersonationAuditIT` (M2b 0/2 → 2/2) ;
  - #47 : `@Audit` sur les 36 endpoints qui manquaient (M1 26/62 → 62/62),
    masquage dans `AuditAspect`, job CI « Audit des endpoints (M1) », `AuditJournalIT` ;
  - #48 : scripts de Ghaya utilisables sur toute révision, et l'expérience de
    séparation admin des 4 services (branche `refactor/services-admin`, non fusionnée).
- **Vérifié** : `mvn clean verify` (101 tests unitaires, 18 d'intégration) ;
  chaque correction a sa contre-épreuve (sans elle, le test échoue) ; les scripts
  redonnent les valeurs v0 de Ghaya (CBO 139/184, M1 26/62).
- **Relecture humaine** : Yosr (#45 à #48).
- **Erreurs de l'IA, et comment elles ont été rattrapées** :
  - Dans #47, le premier masquage ne visait que les mots de passe. L'aspect
    écrivait encore tout le contenu des formulaires (téléphone, adresse, bio,
    lettre de motivation) dans `audit_logs`. Yosr l'a vu en relecture ; le journal
    ne garde plus que l'action, l'auteur et les identifiants, et un test le prouve.
  - La note de l'expérience citait un commit resté sur le poste de Malek. Yosr
    l'a relevé ; la branche a été poussée.
  - Un test d'intégration plaçait un identifiant de test sur la même ligne qu'une
    variable `...Token` : Gitleaks l'a pris pour une clé. Identifiants passés en
    constantes, et les 3 faux positifs sont déclarés dans `.gitleaksignore`.
  - Un remplacement de texte en JavaScript (`$'` dans la chaîne de remplacement)
    a corrompu `ckjm-audit.ps1`. Le fichier a été restauré avec Git, puis modifié autrement.
  - L'IA avait estimé que la séparation admin ferait baisser le pourcentage de
    CBO ≤ 9 à environ 71,7 %. La mesure réelle donne 68,9 %, car 4 classes non
    modifiées dépassent aussi le seuil.
- **Découvert grâce aux vérifications** :
  - Le masquage des mots de passe ne regardait que la valeur, pas le nom du
    paramètre : `resetUserPassword` écrivait le nouveau mot de passe en clair
    depuis la v0 (CWE-532).
  - L'impersonation imbriquée donnait les vrais jetons d'un autre compte, sans trace.
  - Sous PowerShell 5.1, CKJM perdait une classe sur 184 (BOM ajouté au premier chemin).
- **Décision humaine** : ne pas fusionner la séparation admin. Elle améliore les
  4 services, mais fait reculer l'indicateur suivi (73,2 % → 68,9 %, sous v0).
  Les mesures sont dans `docs/mesures/experiences/separation-admin/`.

### Malek : phase 5, mesures finales sur `v1-final` (sécurité, et partie de Ghaya), branche `docs/mesures-v1-malek-ghaya`

- **Tâche demandée** : mesurer la sécurité sur `v1-final` et rejouer `v0` le même jour, mesurer
  la partie de Ghaya (M1, M2b, CBO, cycles), puis remplir le tableau de bord et les deux chapitres Control.
- **Outil** : Claude Code (modèle Claude Opus 5.5), dans VS Code. L'IA a lancé la chaîne
  d'analyse (`ETAPES=securite`, puis `ETAPES=ghaya`) et rédigé les textes ; Malek a validé chaque étape.
- **Vérifié** : `v0` rejoué redonne les valeurs de la phase 2 (5 fichiers, 0/3) ; le `meta.json`
  pointe sur `a1442b4` ; aucun rapport ne contient le mot de passe en clair (toutes les valeurs de
  Gitleaks sont `REDACTED`, et une recherche par empreinte ne trouve aucune valeur) ; les 4
  trouvailles de l'arborescence de `v1` ont été comparées au mot de passe par empreinte, sans les afficher.
- **Erreurs rattrapées** :
  - Le premier rapport M2b de `v1` disait « seuil non atteint » et « S1 et S2 échouent » avec un
    résultat de 2/2 : les textes des scripts M2b, CBO et cycles étaient écrits pour `v0`. Les
    scripts ont été corrigés, sans changer leur texte pour `v0`, et la mesure a été relancée.
  - Une première vérification rapide du mot de passe dans les arborescences donnait 0 même pour
    `v0-baseline` : elle ne marchait pas et n'a pas été utilisée. Les valeurs viennent du script de mesure.
  - La première mesure a échoué sans le signaler clairement, car Docker Desktop était arrêté.
- **Relevé par l'équipe** : Chaima a signalé une seconde variante du mot de passe, que la mesure
  ne cherche pas, et demandé de préciser que « 0 en clair » concerne le code actuel. Les deux points
  sont écrits dans le tableau de bord et dans le chapitre Control.

## Analyse critique

*À compléter par chaque membre au fil du projet.*

- Situations où l'IA a réellement aidé :
  - (Malek) Exécuter les vérifications longues (tests, Docker, Trivy) et prouver que chaque contrôle bloque vraiment.
  - (Malek, pour Ghaya) Mesurer une refonte avant de la fusionner : la séparation admin a été écartée sur des chiffres, pas sur une impression.
- Situations où elle a induit en erreur ou fait perdre du temps :
  - (Malek) Affirmations non vérifiées (Redis, « 17 CVE »), version de Vite inventée.
- Erreurs de l'IA rattrapées par le pipeline :
  - (Malek) Aucune : elles ont été rattrapées par les tests locaux, avant la CI.
  - (Malek, pour Ghaya) Gitleaks a signalé 3 faux positifs dans un test ; la relecture humaine (Yosr) a trouvé les données personnelles dans le journal, que ni les tests ni la CI ne voyaient.
- Ce que nous avons appris en évaluant ses réponses :
  - (Malek) Toujours vérifier une affirmation dans le code, pas dans la configuration. Une exception de sécurité acceptée doit avoir une justification que l'on peut revérifier.
