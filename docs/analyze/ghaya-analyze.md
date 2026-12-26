# Phase 3 (Analyze) : contribution de Ghaya Ammari

**Thème :** traçabilité d'audit (M1, M2b) et modularité orientée objet (cycles, CBO).
**Référence :** `v0-baseline` (commit `2106a26`). Outils : script M1, JUnit/MockMvc (M2b), ArchUnit 1.4.1, CKJM Extended 2.11.

---

## 1. Ishikawa (section 3.2)

### 1.1 Couverture d'audit insuffisante : M1 = 26/62 (41,9 %), 36 endpoints non audités

| Catégorie | Causes racines |
| --- | --- |
| Méthode | Pas de convention systématique pour poser `@Audit`. Le mécanisme existe (`audit/Audit.java`, `AuditAspect.java`) mais son usage est hétérogène : `@Audit`, `auditService.logAsUser(...)` ou rien selon l'endpoint. |
| Méthode | Pas de liste des endpoints sensibles avant la phase Define. |
| Processus | Projet partagé par archive zip, sans Git : aucune revue de code pour repérer un endpoint non audité. |
| Outils | Aucun test ni contrôle automatique de la présence d'audit ; pas de CI. |

Répartition des 36 endpoints non audités : Application 9, Verification 6, Auth 5, Candidate 5, Offer 3, OfferModeration 3, SystemSettings 3, Company 2. Parmi eux figurent des opérations critiques : `PUT /api/applications/{id}`, `PATCH /api/applications/{id}/status`, `DELETE /api/offers/{id}`, `PATCH /api/admin/settings`, `PUT /api/auth/me/password`.

### 1.2 Mauvaise attribution sous impersonation : M2b = 0/2

Constat : S1 enregistre `m2b-recruiter` et S2 `m2b-admin-target` au lieu de l'administrateur réel. Le garde-fou S3 (admin sans impersonation) réussit : le défaut est propre à l'impersonation. L'action d'impersoner elle-même est bien auditée (`@Audit USER_IMPERSONATE`) ; seules les actions faites ensuite sont mal attribuées.

Chaîne causale relevée dans le code :

1. `AuthService.impersonateUser` génère le jeton avec `JwtService.generateAccessToken(target.getId(), roles, target.getEmail())` : il ne contient que la cible.
2. `generateAccessToken` ne place dans les claims que `roles`, `email` et `type`. Aucun claim ne désigne l'administrateur.
3. `JwtAuthFilter` place ces claims dans le contexte de sécurité ; `CurrentUserService.getCurrentUserId()` et `getCurrentUserEmail()` renvoient donc la cible.
4. `AuditService.log` utilise ces deux méthodes pour `actorId` et `actorEmail` : le journal enregistre le compte impersonné.

| Catégorie | Causes racines |
| --- | --- |
| Conception | L'impersonation donne à l'admin les droits de la cible : le jeton ne transporte que l'identité de la cible (`generateAccessToken` n'a aucun paramètre pour l'administrateur) et `AuditLog` n'a pas de champ pour l'impersonateur. L'attribution des actions suivantes à l'admin n'a pas été prévue. |
| Tests | Aucun test sur l'impersonation : rien ne comparait l'acteur enregistré à l'administrateur réel. |
| Processus | Pas de revue de code (projet sans Git) : personne n'a relu ce mécanisme sous l'angle de la traçabilité. |

### 1.3 Cycle entre packages : 1 cycle ArchUnit (`audit → service → audit`)

Le cycle existe parce que `audit` dépend de `service` alors que `service` dépend d'`audit`. Le sens `service → audit` est normal (`AuthService` utilise `AuditService`). Le sens fautif est `audit → service` : `AuditService` (l. 31, 32 et 76) et `AuditAspect` (l. 40) appellent `service.util.CurrentUserService`.

| Catégorie | Causes racines |
| --- | --- |
| Conception | `CurrentUserService` est rangé dans `service.util` alors que c'est un utilitaire de sécurité qui ne dépend d'aucune classe du projet : `audit` dépend donc de la couche service pour savoir qui est connecté. |
| Outils | Aucune règle d'architecture automatisée (ArchUnit absent du projet d'origine). |
| Processus | Pas de revue de code ni de CI : rien ne signalait la dépendance circulaire quand elle est apparue. |

### 1.4 Couplage excessif : 45 classes à CBO > 9 sur 184

Les 45 classes se répartissent entre 15 services, 9 classes du modèle (dont 6 énumérations), 7 contrôleurs, 5 classes de sécurité et 9 autres. Cinq dépassent 25 : `AuthService` 53, `DatabaseSeeder` 48, `OfferService` 45, `ApplicationService` 42, `VerificationService` 36. Vingt-trois sont entre 10 et 14. Les énumérations (CBO de 11 à 19) n'ont aucune dépendance interne : leur CBO ne se réduit pas par refactoring.

| Catégorie | Causes racines |
| --- | --- |
| Conception | Les services sont organisés par domaine et cumulent des responsabilités distinctes : parcours utilisateur et administration dans la même classe (`AuthService` : 651 lignes, 19 méthodes publiques, 11 dépendances injectées ; `OfferService` 741 lignes, `ApplicationService` 801 lignes, `VerificationService` 649 lignes). Chaque groupe de méthodes apporte ses propres dépendances à la classe. |
| Outils | Aucun contrôle automatique du couplage : Surefire est désactivé (`<skip>true</skip>`), rien n'est exécuté à chaque commit. |
| Processus | Pas de revue de code ni de CI : rien ne limitait le couplage à mesure que les fonctionnalités s'ajoutaient. |

### 1.5 Cause organisationnelle commune

Dans le projet d'origine, trois pratiques DevOps manquaient. Elles expliquent pourquoi aucun des quatre défauts n'a été détecté avant la phase Measure.

| Pratique absente | Défauts qui n'ont pas été détectés | Réponse de la phase 4 |
| --- | --- | --- |
| Git et revue de code | M1, M2b, cycle, couplage : personne ne relisait le code sous l'angle de l'audit ou de l'architecture | Pull requests relues, `main` protégée |
| Tests automatisés | M2b (aucun test sur l'impersonation), M1 (aucun test de présence d'audit) | Tests S1, S2 et S3 exécutés en CI |
| Intégration continue avec contrôles | Cycle, couplage, M1 : rien ne s'exécutait à chaque commit | ArchUnit, script M1 et CKJM dans le pipeline |

---

## 2. Points chauds (section 3.3)

**Limite méthodologique.** Le projet d'origine n'utilisait pas Git (import unique `v0-baseline`) : `git log --name-only` ne donne aucune fréquence de modification. Les points chauds croisent donc la mauvaise note de chaque fichier (CKJM, ArchUnit, M1, M2b), sa criticité métier et le nombre d'actions de Phase 4 qui le touchent.

| Fichier / package | Mesure | Criticité métier | Actions Phase 4 |
| --- | --- | --- | --- |
| `AuthService` | CBO 53 ; 5 endpoints non audités ; impersonation | Authentification, rôles | Malek, Ghaya, Yosr |
| `ApplicationService` | CBO 42 ; 9 endpoints non audités | Statuts de candidature (faille d'autorisation) | Malek, Ghaya, Yosr |
| `OfferService` | CBO 45 ; 3 endpoints non audités | Cœur métier : offres | Ghaya, Yosr |
| `VerificationService` | CBO 36 ; 6 endpoints non audités | Vérification RNE, parcours bloquant (questionnaire) | Ghaya, Yosr |
| `audit/*` et `CurrentUserService` | 1 cycle ; M2b 0/2 | Journal de traçabilité | Ghaya |

Ces cinq points regroupent quatre des cinq plus forts CBO (le cinquième, `DatabaseSeeder`, est traité à part), 23 des 36 endpoints non audités du contrôleur associé (Application 9, Verification 6, Auth 5, Offer 3) et les défauts de cycle et d'attribution.

Neuf autres classes entrent dans le plan d'action parce que leur CBO dépasse 9 et provient en partie de dépendances internes (4 à 9 types du projet) : `UserNotificationService` (19), `CompanyService` (17), `CandidateService` (17), `OfferModerationService` (15), `RefreshTokenService` (10) et les contrôleurs `AuthController` (18), `OfferController` (16), `ApplicationController` (12), `VerificationController` (12).

**Laissé en l'état (décision d'ingénieur) :** les 32 autres classes à CBO > 9.

| Élément | Raison |
| --- | --- |
| Énumérations, entités, exceptions et dépôts à CBO de 11 à 19 (par exemple `ApplicationStatus` : 8 constantes, aucun import, CBO 19) | CBO sans dépendance interne significative : il ne se réduit pas par refactoring. |
| `DatabaseSeeder` (CBO 48) | Données de démonstration, exécutées seulement hors production (`@Profile("!prod")`) ; seule la question des secrets est traitée (Malek). |
| Classes de sécurité et de configuration (`JwtAuthFilter`, `JwtService`, `XssFilter`, `RateLimitingFilter`, `RateLimitingService`, `SecurityConfig`), IA et statistiques (`StatsService`, `AIService`, `OllamaAIProvider`) | Hors de mon périmètre d'actions. |
| `AuditService`, `AuditAspect`, `AuditController`, `CurrentUserService`, `FileStorageService`, `EmailService`, `AiSupervisionService`, `CompanyController`, `CandidateController` | CBO dû surtout à des types externes (framework, JDK) : peu de dépendances internes, aucun gain attendu d'un refactoring. |

Les 139 classes déjà conformes (CBO ≤ 9), dont les DTO, ne sont pas modifiées.

---

## 3. Priorisation de mes défauts (contribution à la section 3.1, Pareto global)

Mes défauts sont mesurés par des outils autres que SonarQube (script M1, test M2b, ArchUnit, CKJM). Ils ne figurent donc pas dans `docs/mesures/v0/sonarqube/pareto.csv` et sont classés ici par fréquence et par gravité, pour être intégrés au Pareto global.

| Priorité | Défaut | Fréquence (v0) | Gravité | Justification |
| --- | --- | --- | --- | --- |
| 1 | Impersonation mal attribuée (M2b) | 2 scénarios sur 2 en échec | Critique | Une action d'administrateur est enregistrée au nom d'un autre compte : la preuve d'audit est fausse. |
| 2 | Endpoints sensibles non audités (M1) | 36 sur 62 (58,1 %) | Élevée | Des écritures sensibles (statut de candidature, mot de passe, paramètres) ne laissent aucune trace. |
| 3 | Couplage excessif (CBO) | 45 classes sur 184 (24,5 %) | Moyenne | Défaut le plus fréquent, mais impact indirect sur la maintenance et les tests. |
| 4 | Cycle audit ↔ service (ArchUnit) | 1 cycle | Moyenne | Une seule occurrence, mais elle bloque la modularité du package d'audit. |

Les gravités sont une appréciation de l'auteure, fondée sur l'impact sur la preuve d'audit (priorités 1 et 2) et sur la maintenance (priorités 3 et 4).

---

## 4. Plan d'action (lignes du tableau 3.4)

| Défaut | Métrique témoin (v0) | Cause racine | Action | Cible |
| --- | --- | --- | --- | --- |
| Cycle audit ↔ service | ArchUnit : 1 cycle | `CurrentUserService` rangé dans `service.util` alors qu'`audit` l'utilise ; aucune règle d'architecture | Déplacer `CurrentUserService` vers `security/` ; ajouter le test ArchUnit à la CI | 0 cycle |
| Attribution sous impersonation | M2b : 0/2 | Jeton sans identité de l'admin ; aucun test | Ajouter l'admin réel dans le jeton d'impersonation ; l'audit enregistre cet admin ; tests S1/S2 en CI | 2/2 |
| Endpoints non audités | M1 : 26/62 = 41,9 % | Aucune convention `@Audit` ; pas de revue de code | Poser `@Audit` sur les contrôleurs des 36 endpoints manquants ; lancer `m1-audit.js` en CI | 62/62 = 100 % |
| Couplage excessif | CKJM : 139/184 = 75,5 % de classes à CBO ≤ 9 | Services qui mélangent parcours utilisateur et administration ; aucun contrôle automatique | Séparer la partie administration de `AuthService`, `OfferService`, `ApplicationService` et `VerificationService` dans des classes dédiées ; réduire aussi le couplage de `UserNotificationService`, `CompanyService`, `CandidateService`, `OfferModerationService`, `RefreshTokenService` et des contrôleurs `AuthController`, `OfferController`, `ApplicationController`, `VerificationController` ; mesurer avec CKJM après chaque PR | ≥ 85 % des classes à CBO ≤ 9 ; 0 nouvelle classe > 9 |

**Note sur la cible CBO.** Atteindre 85 % demande 157 classes conformes sur 184, contre 139 aujourd'hui : il faut ramener 17 à 18 classes sous le seuil. Ce plan en vise 13. Chaque classe extraite est mesurée avec CKJM ; si elle dépasse 9, elle est redécoupée. Si un écart subsiste après la re-mesure `v1-final`, il sera analysé en phase Control.

**Responsable de toutes les lignes :** Ghaya Ammari.
**Ordre :** Malek, puis Ghaya (cycle → impersonation → `@Audit` → couplage), puis Yosr, sur `ApplicationService` et `AuthService`.