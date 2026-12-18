# Phase 3 (Analyze) — Périmètre Sécurité & DevSecOps

**Responsable :** Malek Belhouchet  
**Références :** tag `v0-baseline` (`2106a26`), mesures [`mesure-confidentialite-integrite-v0.md`](../mesures/v0/securite/mesure-confidentialite-integrite-v0.md), contrat qualité calibré ([`contrat-qualite.md`](../contrat-qualite.md))

> **État du code au moment de l'analyse :** toutes les mesures portent sur `v0-baseline`. Le commit `9c53b5c` (`Fixversion0`, 01/12/2026) a modifié le code sur `develop` avant la Phase 4 : il retire `CANDIDATE` de `PUT /api/applications/{id}`, refuse tout rôle non autorisé dans `updateApplicationStatus`, supprime `<skip>true</skip>`, introduit `SEED_PASSWORD` et ajoute un test service du refus `CANDIDATE`. Ce correctif anticipé ne change pas l'état zéro ; la feuille de route (section 4) ne retient donc que ce qui **reste à faire**.

---

## 1. Priorisation par gravité — Complément Sécurité au Pareto

Le Pareto fréquentiel issu de SonarQube (`docs/mesures/v0/sonarqube/pareto.csv`, `748` violations sur `82` règles dont `21` règles = `80 %`) doit être complété par la **gravité** : plusieurs défauts critiques de sécurité ne comptent que quelques occurrences, mais exposent directement l'application.

| Priorité | Défaut constaté | Mesure `v0-baseline` & preuve | Gravité / Norme |
|---|---|---|---|
| **P1 (Critique)** | Route `PUT /api/applications/{id}` ouverte au rôle `CANDIDATE` sans contrôle de propriété/transition et sans test négatif | **`0 / 3` (0 %)** routes de statut couvertes ; `ApplicationController.java` (l. 100–118), `ApplicationService.java` (l. 262–274), `backend/pom.xml` (l. 166 `<skip>true</skip>`) | **CRITIQUE** — OWASP A01:2021 (*Broken Access Control*) |
| **P1 (Blocker)** | Mot de passe de démonstration `RhC***` codé en dur et absence de `.env.example` racine / `SEED_PASSWORD` | **`5` vulnérabilités `java:S6437` BLOCKER** (`DatabaseSeeder.java` l. `66, 673, 679, 690, 714`) ; **`5` emplacements** avec `RhC***` (`DatabaseSeeder.java` l. 65/667, `seed-test-accounts.js`, `QUICK_START.txt`, `ProfilePage.tsx` l. 410, `test-api.ps1` + `test-automation/`) ; `0` alerte Gitleaks `8.21.2` (règles génériques) | **BLOCKER** — CWE-798/259, OWASP A07:2021 |
| **P2 (Élevée)** | Dépendances backend et frontend vulnérables non contrôlées | **Trivy `0.75.0`** (`trivy-fs.txt`) : **`13` CRITICAL, `76` HIGH**, `79` MEDIUM, `18` LOW sur tout le projet, dont `13` CRITICAL et `56` HIGH pour le seul `backend/pom.xml` (ex. : `tomcat-embed-core` `10.1.20` CVE-2025-24813, `netty-handler` CVE-2026-75595, `spring-security-web` CVE-2024-38821, `spring-webflux`/`webmvc`) ; **`npm audit`** (compte des paquets, pas des CVE) : **`4` paquets CRITICAL** (`piscina`, `proxy-addr`, `shell-quote`, `tar`) et **`24` HIGH** sur `backoffice-admin`, `4` HIGH sur `frontend-public` | **CRITICAL / HIGH** — OWASP A06:2021 |
| **P3 (Revue)** | Security hotspots et configuration à vérifier | **SonarQube `10.7.0`** (`hotspots.json`, note **E**) : `20` hotspots (`14` `auth`, `3` `dos`, `1` `csrf`, `1` `weak-cryptography`, `1` `insecure-conf`) | **À trier** (vrais risques vs faux positifs) |

---

## 2. Diagramme d'Ishikawa — Failles de sécurité, secrets exposés et CVE critiques

**Effet observé en Phase 2 :** faille critique d'autorisation sur `PUT /api/applications/{id}` (`0/3` tests négatifs), identifiants littéraux `RhC***` en dur et dépendances critiques non interceptées : **`13` CVE CRITICAL** (Trivy, backend) et **`4` paquets CRITICAL** (`npm audit`, `backoffice-admin`). Ces deux nombres ne s'additionnent pas : Trivy compte des CVE, `npm audit` des paquets.

### Diagramme causes-effet

```mermaid
flowchart LR
    subgraph P["Méthode et processus"]
        p1["Code partagé par zip, sans Git"]
        p2["Aucune revue de code"]
        p3["Pas de Definition of Done sécurité"]
    end
    subgraph T["Tests et vérification"]
        t1["Surefire désactivé (skip=true)"]
        t2["0 test négatif sur les 3 routes de statut"]
    end
    subgraph C["Code source"]
        c1["CANDIDATE autorisé sur PUT"]
        c2["Propriété et transitions vérifiées pour COMPANY seulement"]
        c3["Mot de passe démo écrit en littéral"]
    end
    subgraph O["Outillage DevOps"]
        o1["Aucun pipeline CI"]
        o2["Aucun contrôle Gitleaks, Trivy ou npm audit"]
    end
    subgraph G["Configuration"]
        g1["Pas de .env.example à la racine"]
        g2["SEED_PASSWORD non prévu"]
    end
    E["EFFET : faille d'accès sur PUT, secrets en dur, 13 CVE et 4 paquets npm critiques"]
    P --> E
    T --> E
    C --> E
    O --> E
    G --> E
```

### Détail des causes

| Axe Ishikawa | Causes identifiées sur `v0-baseline` |
|---|---|
| **Méthode & processus** | Développement initial hors Git (échanges par archives zip), **aucune revue de code / pull request** pour relire `@PreAuthorize`, absence de *Definition of Done* sécurité, pression fonctionnelle avant industrialisation. |
| **Tests & vérification** | `<skip>true</skip>` configuré dans `maven-surefire-plugin` (`backend/pom.xml` l. 166), aucune suite négative `MockMvc` sur les 3 routes de changement de statut (`0/3`), `1` seule classe de test sans contrôle d'accès. |
| **Code source** | `ApplicationController.java` (l. 100–118) inclut `CANDIDATE` sur `PUT /api/applications/{id}`, et `ApplicationService.updateApplicationStatus` (l. 262–274) n'exécute les contrôles de propriété et de transition que si `hasRole(Role.COMPANY)` ; mots de passe démo écrits en littéral dans le seeder et l'interface candidat. |
| **Outillage & DevOps** | Aucun pipeline CI et aucun contrôle automatisé **DevSecOps** (**Gitleaks**, **Trivy**, `npm audit`) pour bloquer les secrets ou signaler la dérive des dépendances (`Spring Boot 3.2.5`, `Tomcat 10.1.20`, `Angular 17.3.0`). |
| **Configuration** | Absence de `.env.example` à la racine du dépôt et absence de `SEED_PASSWORD` dans `backend/.env.example`, incitant à coder des identifiants en dur pour initialiser la base locale. |

**Causes racines retenues pour la Phase 4 :**
1. Absence de workflow Git protégé avec revue de code obligatoire (PR).
2. Désactivation des tests (`<skip>true</skip>`) et absence de tests négatifs HTTP/service.
3. Absence de contrôles DevSecOps automatisés en CI (`Gitleaks` + `Trivy`/`npm audit`) et de documentation complète des variables d'environnement.

---

## 3. Points chauds sécurité et arbitrages d'ingénierie

> **Précision sur `git log` :** le projet d'origine n'utilisait pas Git avant l'import initial du 20/11/2026 (`v0-baseline`, commit unique `2106a26`). L'historique pré-`v0` ne fournit donc pas de fréquence de modification ; la localisation des points chauds croise les constats mesurés en Phase 2 avec la **criticité d'exposition** et les **modifications prévues en Phase 4**.

| Fichier / zone | Constats Phase 2 | Décision | Justification d'ingénierie |
|---|---|---|---|
| `ApplicationController.java` & `ApplicationService.java` | Faille `CANDIDATE` sur `PUT /api/applications/{id}`, `0/3` tests, `183 min` dette, `CBO = 28` (CK ; `42` avec CKJM), `WMC = 180` | **Traiter en priorité 1** | Cœur métier exposé (OWASP A01:2021) et fichier le plus touché en Phase 4 (ordre convenu : Malek → Ghaya → Yosr). |
| `DatabaseSeeder.java`, `seed-test-accounts.js`, `ProfilePage.tsx` (l. 410), `.env.example` | `5` vulnérabilités `java:S6437` (`BLOCKER`), `RhC***` en dur, pas de `.env.example` racine | **Corriger secrets uniquement** | Externaliser via `SEED_PASSWORD`, créer `.env.example` racine, supprimer le mot de passe affiché côté front et révoquer/changer les comptes démo ; ne pas refactorer le reste du seeder. |
| `backend/pom.xml` & `backoffice-admin/package-lock.json` | `backend/pom.xml` : `13` CVE CRITICAL + `56` HIGH (Trivy) ; `backoffice-admin` : `4` paquets CRITICAL + `24` HIGH (`npm audit`) | **Traiter via CI + mises à jour ciblées** | Mettre à jour les dépendances critiques compatibles sans casser la pile Spring/Angular et verrouiller la dérive en CI (Trivy + `npm audit`). |
| `StatsService.java` (l. 117), `settings.component.ts` (l. 538), `CandidateSettingsPage.tsx` (l. 167), `CompanySettingsPage.tsx` (l. 115) | `4` hotspots SonarQube (`1` `insecure-conf`, `3` `dos` sur regex) | **Revue & correction ciblée** | `StatsService` : remplacer `System.err` / `printStackTrace()` par un logger (pas de mode debug activé) ; regex d'e-mail : vérifier le risque de *backtracking* et borner la longueur de l'entrée. |
| `frontend-public/src/i18n/translations.ts` (`12` hotspots `auth`) & `SecurityConfig.java` l. 65 (`1` `csrf`) | `12` faux positifs sur des libellés i18n contenant « password » ; `csrf.disable()` sur API stateless | **Laisser en l'état (documenté)** | Aucun secret réel dans les traductions ; désactivation CSRF normale pour une API REST stateless authentifiée par jeton JWT `Bearer`. |
| CVE `LOW` (`18`) / `MEDIUM` (`79`), `QUICK_START.txt` et `dashboard.component.ts` l. 431 (`Math.random()`) | Risque faible ou hors exécution runtime | **Différer / doc seule** | Aucun vecteur critique une fois les comptes démo changés et les CVE `CRITICAL`/`HIGH` traitées ; priorité donnée aux vrais risques exploitables. |

---

## 4. Feuille de route Phase 4 — Lignes de Malek pour le plan d'action

| Défaut | Métrique témoin | Cause racine | Action (Phase 4) | Cible | Responsable |
|---|---|---|---|---|---|
| Faille d'accès `CANDIDATE` sur `PUT /api/applications/{id}` et absence de tests négatifs | Couverture négative des 3 routes de statut = **`0/3` (`0 %`)** | Contrôle limité à `COMPANY` dans `updateApplicationStatus` + `<skip>true</skip>` + absence de revue PR | Restriction de rôle **déjà appliquée** par `Fixversion0` : la **prouver** par des tests HTTP négatifs (`MockMvc`) sur les 3 routes et compléter les tests service (propriété, transitions) *(manœuvre 4.2, ordre 1 sur `ApplicationService`)* | **`100 %` (`3/3`)** des routes couvertes (**FERME**) | **Malek Belhouchet** |
| Mot de passe démo en dur (`RhC***`) et absence de `.env.example` racine | **`5` emplacements** en clair ; **`5` vuln. `java:S6437`** ; `0` `.env.example` racine | Secret initial non externalisé et aucun blocage en CI | `SEED_PASSWORD` existe depuis `Fixversion0` mais garde `RhC***` **par défaut** : supprimer cette valeur par défaut (`DatabaseSeeder.java`, `application.properties`, `backend/.env.example`), la retirer de `ProfilePage.tsx` l. 410, `seed-test-accounts.js`, `test-api.ps1`, `QUICK_START.txt`, `backend/README.md` et `measure-web.mjs`, créer `.env.example` racine sans valeur réelle et changer les comptes démo *(manœuvre 4.4)* | **`0` nouveau secret** (**FERME**) et `0` occurrence dans le code et la configuration | **Malek Belhouchet** |
| Dépendances critiques non contrôlées et aucun blocage CI des secrets | Trivy : **`13` CVE CRITICAL, `76` HIGH** ; `npm audit` (`backoffice-admin`) : **`4` paquets CRITICAL, `24` HIGH** ; `20` hotspots (note **E**) | Absence de contrôles DevSecOps automatisés dans un pipeline CI | Mettre à jour les dépendances `CRITICAL` compatibles, traiter les hotspots réels et brancher **Gitleaks** (avec une **règle personnalisée**, les règles par défaut ne détectant pas `RhC***`) + **Trivy / `npm audit`** en mode bloquant *(manœuvre 4.7)* | **2 contrôles DevSecOps** bloquants en CI, `0` CVE critique non justifiée | **Malek Belhouchet** |
| Travail historique sans revue, ni traçabilité, ni protection de `main` | DORA nul et `100 %` des échanges initiaux sans revue de PR | Absence de workflow Git multi-branches et de règles de fusion | Branches `main`/`develop`/`feature/*` et protection de `main` **déjà en place** : exiger en plus un pipeline vert, appliquer les conventions de commit et faire relire **et commenter** chaque PR par un autre membre *(manœuvre 4.1)* | **`0` push direct** sur `main`, `≥ 4` PR vers `develop` relues et commentées | **Malek Belhouchet** *(avec l'équipe)* |

> **Point de vigilance (seuil FERME Confidentialité) :** le mot de passe `RhC***` a été réintroduit **après** `v0-baseline` dans `application.properties`, `backend/.env.example`, `DatabaseSeeder.java`, `QUICK_START.txt`, `backend/README.md` et `measure-web.mjs`. Le seuil « `0` nouveau secret » n'est donc pas respecté en l'état, même si Gitleaks avec ses règles par défaut risque de ne pas le signaler. Les lignes 2 et 3 de la feuille de route traitent cet écart.
