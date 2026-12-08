# Phase 3 (Analyze) : contribution de Ghaya Ammari

**Thème :** traçabilité d'audit (M1, M2b) et modularité orientée objet (cycles, CBO).
**Référence :** `v0-baseline` (commit `2106a26`). Outils : script M1, JUnit/MockMvc (M2b), ArchUnit 1.4.1, CKJM Extended 2.11.

---

## 1. Ishikawa (sections 3.1 et 3.2)

### 1.1 Couverture d'audit insuffisante : M1 = 26/62 (41,9 %), 36 endpoints non audités

| Catégorie | Causes racines |
|---|---|
| Méthode | Pas de convention systématique pour poser `@Audit`. Le mécanisme existe (`audit/Audit.java`, `AuditAspect.java`) mais son usage est hétérogène : `@Audit`, `auditService.logAsUser(...)` ou rien selon l'endpoint. |
| Méthode | Pas de liste des endpoints sensibles avant la Phase 2. |
| Processus | Projet partagé par archive zip, sans Git : aucune revue de code pour repérer un endpoint non audité. |
| Outils | Aucun test ni contrôle automatique de la présence d'audit ; pas de CI. |
| Organisation | Développement rapide sous échéance : l'audit passe après les fonctionnalités. |

Répartition des 36 endpoints non audités : Application 9, Verification 6, Auth 5, Candidate 5, Offer 3, OfferModeration 3, SystemSettings 3, Company 2. Parmi eux figurent des opérations critiques : `PUT /api/applications/{id}`, `PATCH /api/applications/{id}/status`, `DELETE /api/offers/{id}`, `PATCH /api/admin/settings`, `PUT /api/auth/me/password`.

### 1.2 Mauvaise attribution sous impersonation : M2b = 0/2

Chaîne causale relevée dans le code :

1. `AuthService.impersonateUser` génère le jeton avec `JwtService.generateAccessToken(target.getId(), roles, target.getEmail())` : il ne contient que la cible.
2. `generateAccessToken` ne place dans les claims que `roles`, `email` et `type`. Aucun claim ne désigne l'administrateur.
3. `JwtAuthFilter` place ces claims dans le contexte de sécurité ; `CurrentUserService.getCurrentUserId()` et `getCurrentUserEmail()` renvoient donc la cible.
4. `AuditService.log` utilise ces deux méthodes pour `actorId` et `actorEmail` : le journal enregistre le compte impersonné.

| Catégorie | Causes racines |
|---|---|
| Conception | Le jeton ne transporte pas l'identité de l'administrateur ; `AuditLog` n'a pas de champ pour l'impersonateur. |
| Tests | Aucun test d'intégration d'impersonation avant la Phase 2. |
| Processus | Pas de revue de code ni de critère d'acceptation sur la traçabilité en cas d'impersonation. |
| Preuve | S1 : acteur observé `m2b-recruiter` ; S2 : `m2b-admin-target`. Le garde-fou S3 (admin sans impersonation) réussit : le défaut est propre à l'impersonation. |

### 1.3 Modularité dégradée : 1 cycle ArchUnit, 45 classes à CBO > 9 sur 184

Le cycle est `audit → service → audit` :

- `audit → service` : `AuditService` et `AuditAspect` appellent `service.util.CurrentUserService` ;
- `service → audit` : `AuthService` dépend de `AuditService` et porte `@Audit` ; `AuditQueryService` (rangé dans `service`) dépend de `AuditLogRepository` et `AuditLog`.

| Catégorie | Causes racines |
|---|---|
| Conception | `CurrentUserService` est un utilitaire de sécurité rangé dans `service.util` : l'audit dépend donc de la couche service. |
| Conception | `AuditQueryService` est dans `service` alors que les classes qu'il manipule sont dans `audit`. |
| Conception | Services qui cumulent des responsabilités distinctes : `AuthService` (CBO 53, 19 méthodes, 11 dépendances injectées), `OfferService` (45, 11 méthodes, 8 dépendances), `ApplicationService` (42, 15 méthodes, 8 dépendances), `VerificationService` (36, 15 méthodes, 7 dépendances). Ils mélangent parcours utilisateur et administration. |
| Outils | Aucune règle d'architecture automatisée ; Surefire désactivé (`<skip>true</skip>`). |
| Processus | Pas de revue de code ni de CI : le couplage a augmenté à chaque ajout sans contrôle. |

### 1.4 Cause organisationnelle commune

Absence de Git, de revue de code, de tests et de CI. Rien ne pouvait détecter un cycle, un endpoint non audité ou une mauvaise attribution. La Phase 4 y répond par des pull requests relues, des tests automatisés (dont M2b) et des contrôles exécutés en CI (ArchUnit, script M1, CKJM).

---

## 2. Points chauds (section 3.3)

**Limite méthodologique.** Le projet d'origine n'utilisait pas Git (import unique `v0-baseline`) : `git log --name-only` ne donne aucune fréquence de modification. Les points chauds croisent donc la mauvaise note de chaque fichier (CKJM, ArchUnit, M1, M2b), sa criticité métier et le nombre d'actions de Phase 4 qui le touchent.

| Fichier / package | Mesure | Criticité métier | Actions Phase 4 |
|---|---|---|---|
| `AuthService` | CBO 53 ; 5 endpoints non audités ; impersonation | Authentification, rôles | Malek, Ghaya, Yosr |
| `ApplicationService` | CBO 42 ; 9 endpoints non audités | Statuts de candidature (faille d'autorisation) | Malek, Ghaya, Yosr |
| `OfferService` | CBO 45 ; 3 endpoints non audités | Cœur métier : offres | Ghaya, Yosr |
| `VerificationService` | CBO 36 ; 6 endpoints non audités | Vérification RNE, parcours bloquant (questionnaire) | Ghaya, Yosr |
| `audit/*` et `CurrentUserService` | 1 cycle ; M2b 0/2 | Journal de traçabilité | Ghaya |

Ces cinq points concentrent les plus forts CBO, 23 des 36 endpoints non audités (Application 9, Verification 6, Auth 5, Offer 3) et les défauts de cycle et d'attribution.

**Laissé en l'état (décision d'ingénieur) :**

| Élément | Raison |
|---|---|
| DTO et entités à CBO ≤ 9 | Déjà conformes ; aucune métrique témoin à améliorer. |
| `DatabaseSeeder` (CBO 48) | Données de démonstration hors production ; seule la question des secrets est traitée (Malek). |
| Classes à CBO de 10 à 14 (énumérations, dépôts, filtres, contrôleurs) | Traitées seulement en seconde vague, si l'objectif de 85 % n'est pas atteint après la première (voir ligne « Couplage » du plan). |

---

## 3. Plan d'action (lignes du tableau 3.4)

| Défaut | Métrique témoin (v0) | Cause racine | Action | Cible |
|---|---|---|---|---|
| Cycle audit ↔ service | ArchUnit : 1 cycle | `CurrentUserService` et `AuditQueryService` rangés dans le mauvais package ; aucune règle d'architecture | Déplacer `CurrentUserService` vers `security/` et `AuditQueryService` vers `audit/` ; ajouter le test ArchUnit à la CI | 0 cycle |
| Attribution sous impersonation | M2b : 0/2 | Jeton sans identité de l'admin ; aucun test | Ajouter l'admin réel dans le jeton d'impersonation ; l'audit enregistre cet admin ; tests S1/S2 en CI | 2/2 |
| Endpoints non audités | M1 : 26/62 = 41,9 % | Aucune convention `@Audit` ; pas de revue de code | Poser `@Audit` sur les contrôleurs des 36 endpoints manquants ; lancer `m1-audit.js` en CI | 62/62 = 100 % |
| Couplage excessif | CKJM : 139/184 = 75,5 % de classes à CBO ≤ 9 | Services qui mélangent parcours utilisateur et administration | Séparer la partie administration de `AuthService`, `OfferService`, `ApplicationService` et `VerificationService` dans des classes dédiées ; mesurer avec CKJM après chaque PR | ≥ 85 % des classes à CBO ≤ 9 ; 0 nouvelle classe > 9 |

**Responsable de toutes les lignes :** Ghaya Ammari.
**Ordre :** Malek, puis Ghaya (cycle → impersonation → `@Audit` → couplage), puis Yosr, sur `ApplicationService` et `AuthService`.
