# Phase 2 (Measure) — Périmètre Sécurité : Confidentialité & Intégrité (`v0-baseline`)

**Responsable :** Malek Belhouchet  
**Référence mesurée :** tag `v0-baseline` (commit `2106a2643b73131429f26b3bb826d80cd95fee56`)  
**Branche de travail :** `feature/mesure-v0`

---

## 1. Confidentialité — Secrets et identifiants versionnés

- **Famille de métriques (section 2.2) :** Mesure complémentaire de sécurité du dépôt/code source (détection de secrets, hors des 3 familles normalisées : ISO 5055, orientées objet, applications web)
- **Caractéristique / sous-caractéristique ISO/IEC 25010 :** Sécurité — Confidentialité (contrat qualité, tâche 1.2)
- **Outil :** Gitleaks `8.21.2` + vérification statique ciblée sur le tag `v0-baseline`
- **Commandes exactes :**
  ```bash
  gitleaks detect --source /repo --log-opts="v0-baseline" --redact \
    --report-format json --report-path docs/mesures/v0/securite/gitleaks-historique.json --exit-code 0

  gitleaks detect --no-git --source /work/src --redact \
    --report-format json --report-path docs/mesures/v0/securite/gitleaks-arborescence.json --exit-code 0

  git grep -n "RhConnect2026" v0-baseline
  ```
- **Fichiers de preuve :**
  - `docs/mesures/v0/securite/gitleaks-historique.json`
  - `docs/mesures/v0/securite/gitleaks-arborescence.json`
- **Valeurs obtenues sur `v0-baseline` :**
  - **Gitleaks (historique et arborescence) :** `0` secret détecté (`[]`).
  - **Relevé ciblé des identifiants en dur :** **5 emplacements principaux** contenant le mot de passe de démonstration `RhConnect2026!` (plus les scripts de `test-automation/`), et **aucun fichier `.env.example` à la racine** à l'état `v0-baseline` (`backend/.env.example` existait déjà, mais sans variable `SEED_PASSWORD`) :
    1. `backend/src/main/java/com/rhconnect/seeder/DatabaseSeeder.java` (l. 65 et l. 667) : `String rawPassword = "RhConnect2026!";` codé en dur (sans variable d'environnement à `v0-baseline`).
    2. `backend/scripts/seed-test-accounts.js` (l. 14, 183–191) : mot de passe en clair pour candidats, entreprises et `admin@rhconnect.tn`.
    3. `QUICK_START.txt` (7 occurrences : l. 22, 27, 32, 38, 44, 58, 83) : `Password: RhConnect2026!`.
    4. `frontend-public/src/pages/candidate/ProfilePage.tsx` (l. 410) : `Identifiants : yassine.trabelsi@rhconnect.tn / RhConnect2026!` affiché côté interface.
    5. `test-api.ps1` (l. 85) et `test-automation/` (`config.example.json`, `e2e-*.js`, `README.md`, `QUICKSTART.md` avec `Password123!`, `Admin123!`, `Test123!@#`).
  - *Point positif sur `v0-baseline` :* `backend/src/main/resources/application.properties` lit déjà `${JWT_SECRET}` et `${MAIL_PASSWORD:}` par variables d'environnement sans secret JWT codé en dur.

- **Interprétation :**
  Un résultat Gitleaks à `0` avec les règles par défaut ne signifie pas que `v0-baseline` est exempt d'identifiants en clair. Les règles génériques de Gitleaks détectent les formats standardisés de clés API, tokens et chaînes à forte entropie, mais ignorent les mots de passe littéraux de démonstration comme `RhConnect2026!`. Le contrat qualité impose donc à la fois :
  1. Un seuil **FERME** de **0 nouveau secret** détecté par Gitleaks sur chaque commit postérieur à `v0-baseline` ;
  2. Le retrait des mots de passe codés en dur dans `DatabaseSeeder.java` et le frontend, l'externalisation par variables d'environnement (`.env.example`), et la révocation/rotation de tout mot de passe de démonstration avant mise en *staging*.

---

## 2. Intégrité — Contrôle d'accès sur les 3 routes de changement de statut

- **Famille de métriques (section 2.2) :** Mesure complémentaire de sécurité par tests automatisés (JUnit / MockMvc, hors des 3 familles listées en 2.2 : ISO 5055, orientées objet, applications web)
- **Caractéristique / sous-caractéristique ISO/IEC 25010 :** Sécurité — Intégrité (contrat qualité, tâche 1.2)
- **Outil :** JUnit 5 + Mockito + `spring-security-test` (inspection Maven/test sur `v0-baseline`)
- **Commandes exactes :**
  ```bash
  git ls-tree -r --name-only v0-baseline -- backend/src/test
  git show v0-baseline:backend/pom.xml
  git show v0-baseline:backend/src/main/java/com/rhconnect/controller/ApplicationController.java
  mvn -B -ntp org.jacoco:jacoco-maven-plugin:0.8.12:prepare-agent verify
  ```
- **Fichiers de preuve :**
  - `docs/mesures/v0/jacoco/ABSENT.txt`
  - `backend/pom.xml` (l. 166 : `<skip>true</skip>`), `backend/src/test/java/` et `ApplicationController.java` sur `v0-baseline`
- **Valeurs obtenues sur `v0-baseline` :**
  - **Taux de couverture par test négatif d'autorisation :** **`0 / 3` (0 %)** sur les 3 routes de changement de statut.
  - **Tests présents sur `v0-baseline` :** `1` seule classe de test (`backend/src/test/java/com/rhconnect/ai/provider/OllamaAIProviderPromptTest.java`), aucun test sur `ApplicationController` ni `ApplicationService`, et `maven-surefire-plugin` configuré avec `<skip>true</skip>` à la ligne 166 de `backend/pom.xml`.
  - **État des 3 routes de changement de statut dans `ApplicationController.java` (`v0-baseline`) :**
    1. `PATCH /api/applications/{id}/status` (l. 90–98) : `@PreAuthorize("hasAnyRole('COMPANY','ADMIN','RECRUITER')")` — **0 test HTTP négatif, 0 test service**.
    2. `PUT /api/applications/{id}` (l. 100–118) : `@PreAuthorize("hasAnyRole('COMPANY','ADMIN','RECRUITER','CANDIDATE')")` — **faille critique + 0 test négatif**.
    3. `PATCH /api/applications/admin/{id}/force-status` (l. 127–139) : `@PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")` — **0 test HTTP négatif, 0 test service**.

- **Interprétation :**
  La mesure de référence (`0 / 3`, 0 %) met en évidence un défaut critique d'intégrité sur `v0-baseline` : la route `PUT /api/applications/{id}` autorise explicitement le rôle `CANDIDATE` à appeler `applicationService.updateApplicationStatus(id, request)`. De plus, dans `ApplicationService.updateApplicationStatus` (l. 262–274), les vérifications de propriété de l'offre et de transition valide ne s'appliquent que si `hasRole(Role.COMPANY)` : un candidat authentifié peut donc modifier le statut de n'importe quelle candidature (y compris s'auto-attribuer `ACCEPTE`). L'absence totale de tests négatifs HTTP (`MockMvc`) et service couplée à `<skip>true</skip>` dans `pom.xml` explique que cette vulnérabilité (OWASP A01:2021 *Broken Access Control*) soit passée inaperçue. En Phase 4, la cible **FERME** de **100 % (3/3 routes)** impose de verrouiller `PUT /api/applications/{id}` et de couvrir les 3 routes par des tests négatifs HTTP et service.

---

## 3. Contexte complémentaire sécurité (`SonarQube ISO 5055`, `Trivy` et `npm audit` sur `v0-baseline`)

Bien que les CVE ne fassent pas partie des seuils initiaux de la section 1.2, les scans déjà exportés dans `docs/mesures/v0/sonarqube/` et `docs/mesures/v0/securite/` complètent le diagnostic sécurité (et préparent les contrôles DevSecOps de la Phase 4) :

| Outil | Famille (section 2.2) | Périmètre | Résultat sur `v0-baseline` | Fichier de preuve |
|---|---|---|---|---|
| **SonarQube 10.7** | **ISO 5055 — qualité du code source** | Code backend + frontends | **5 vulnérabilités** (note **E**), **20 security hotspots** (note **E**) | `docs/mesures/v0/sonarqube/mesures.json` |
| **Trivy 0.75.0** | Mesure complémentaire (DevSecOps) | Dépendances (`backend/pom.xml`, lockfiles) | **13 CRITICAL**, **76 HIGH**, 79 MEDIUM, 18 LOW | `docs/mesures/v0/securite/trivy-fs.txt` |
| **npm audit** | Mesure complémentaire (DevSecOps) | `backend` | 0 CRITICAL, 0 HIGH | `docs/mesures/v0/securite/npm-audit-backend.json` |
| **npm audit** | Mesure complémentaire (DevSecOps) | `frontend-public` | 0 CRITICAL, 4 HIGH, 1 MEDIUM | `docs/mesures/v0/securite/npm-audit-frontend-public.json` |
| **npm audit** | Mesure complémentaire (DevSecOps) | `backoffice-admin` | **4 CRITICAL**, **24 HIGH**, 36 MEDIUM, 4 LOW | `docs/mesures/v0/securite/npm-audit-backoffice-admin.json` |

---

## Récapitulatif (état zéro `v0-baseline` — périmètre Malek)

| Sous-caractéristique | Mesure | Valeur `v0-baseline` | Cible contrat | Écart |
|---|---|---|---|---|
| **Confidentialité** | Secrets détectés par Gitleaks / identifiants démo en dur | `0` alerte Gitleaks ; **5 emplacements** `RhConnect2026!` en dur | `0` nouveau secret (**FERME**) | Retrait/rotation des secrets démo + `.env.example` + blocage Gitleaks CI |
| **Intégrité** | Routes de changement de statut couvertes par test négatif | **`0 / 3` (0 %)** ; faille `CANDIDATE` sur `PUT /api/applications/{id}` | **`3 / 3` (100 %, FERME)** | Verrouillage rôle + tests négatifs HTTP & service sur les 3 routes |
