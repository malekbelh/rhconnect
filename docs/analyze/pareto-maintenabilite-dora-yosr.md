# Phase 3 (Analyze) : Pareto global, Maintenabilité & DORA

Auteure : Yosr Ben Abroug · Branche : `feature/analyze-yosr` · Base : `feature/phase3-analyze`
Fichier : `docs/analyze/pareto-maintenabilite-dora-yosr.md`

## 3.1 Pareto des défauts (global)

Source : `docs/mesures/v0/sonarqube/pareto.csv` : 748 violations réparties sur 82 règles. **21 règles concentrent 80,2 %** des violations (seuil de 80 % = 599 violations).

| Rang | Règle | Type / Sévérité | Nb | % | Cumul |
|---|---|---|---|---|---|
| 1 | typescript:S6747 | Code smell / MAJOR | 123 | 16,4 % | 16,4 % |
| 2 | java:S1192 | Code smell / CRITICAL | 98 | 13,1 % | 29,5 % |
| 3 | typescript:S6606 | Code smell / MINOR | 63 | 8,4 % | 38,0 % |
| 4 | typescript:S3358 | Code smell / MAJOR | 59 | 7,9 % | 45,9 % |
| 5 | typescript:S6853 | Code smell / MINOR | 59 | 7,9 % | 53,7 % |
| 6 | typescript:S3776 | Code smell / CRITICAL | 18 | 2,4 % | 56,1 % |
| 7 | typescript:S6479 | Code smell / MAJOR | 17 | 2,3 % | 58,4 % |
| 8 | java:S1854 | Code smell / MAJOR | 16 | 2,1 % | 60,6 % |
| 9 | java:S1481 | Code smell / MINOR | 16 | 2,1 % | 62,7 % |
| 10 | java:S3776 | Code smell / CRITICAL | 15 | 2,0 % | 64,7 % |
| 11 | typescript:S6582 | Code smell / MINOR | 15 | 2,0 % | 66,7 % |
| 12 | java:S6204 | Code smell / MAJOR | 14 | 1,9 % | 68,6 % |
| 13 | typescript:S6848 | Code smell / MINOR | 14 | 1,9 % | 70,5 % |
| 14 | typescript:S1082 | Bug / MINOR | 14 | 1,9 % | 72,3 % |
| 15 | java:S1128 | Code smell / MINOR | 12 | 1,6 % | 73,9 % |
| 16 | typescript:S2933 | Code smell / MAJOR | 10 | 1,3 % | 75,3 % |
| 17 | typescript:S4325 | Code smell / MINOR | 9 | 1,2 % | 76,5 % |
| 18 | typescript:S1128 | Code smell / MINOR | 7 | 0,9 % | 77,4 % |
| 19 | typescript:S6671 | Code smell / MINOR | 7 | 0,9 % | 78,3 % |
| 20 | typescript:S3735 | Code smell / CRITICAL | 7 | 0,9 % | 79,3 % |
| 21 | typescript:S6481 | Code smell / MAJOR | 7 | 0,9 % | 80,2 % |

**Lecture.**
- Le top 5 pèse 53,7 % du total. Le frontend TypeScript domine (S6747, S6606, S3358, S6853) et `java:S1192` (littéraux dupliqués) est la première règle backend.
- La règle S3776 (complexité cognitive > 15) est répartie en deux lignes mais pèse **33 au total** (18 TypeScript + 15 Java) : c'est la métrique du contrat qualité à ramener à ≤ 16.
- La règle S1128 (imports inutilisés) pèse 19 au total (12 Java + 7 TypeScript) : correction quasi automatique.

**Fréquence et gravité.** La fréquence ne reflète pas la gravité. Les règles les plus fréquentes sont surtout MAJOR ou MINOR. Les défauts graves sont rares et se situent presque tous hors du top 21 : `java:S6437` (vulnérabilité BLOCKER, 5), `css:S4654` (bug BLOCKER, 1), `typescript:S2871` (bug CRITICAL, 2). Au total, le jeu de données contient 5 vulnérabilités et 29 bugs ; les 714 autres violations sont des code smells. S'y ajoutent les défauts critiques hors SonarQube (faille `PUT /api/applications/{id}`, secrets en dur, CVE Trivy et npm audit, blocages d'usage, axe-core), traités par Malek, Ghaya et Chaima.

**Arbitrage.** Nous traitons en priorité (1) les défauts BLOCKER/CRITICAL de sécurité, (2) les règles qui pilotent une métrique du contrat qualité (S3776, duplication `S1192`), et (3) par lot, les règles fréquentes mais bénignes lorsqu'elles se trouvent dans des fichiers déjà refactorés.

### Pareto global multi-outils

`pareto.csv` ne couvre que les violations détectées par SonarQube. Les défauts de responsabilité (script M1, test M2b), de modularité (ArchUnit, CKJM), de sécurité (Trivy, `npm audit`, tests d'autorisation) et d'usage (axe-core, Lighthouse, tests exploratoires) sont mesurés par d'autres outils, avec des unités différentes (violations, endpoints, classes, CVE, parcours). Ils ne peuvent pas être additionnés en un seul pourcentage cumulé : nous les classons par gravité décroissante, puis par fréquence.

| Priorité | Défaut | Outil / source | Mesure v0 | Gravité |
|---|---|---|---|---|
| 1 | Faille d'autorisation sur `PUT /api/applications/{id}` (CANDIDATE autorisé) | Revue de code, tests d'autorisation | 1 faille ; tests négatifs 0/3 | Critique |
| 2 | Mauvaise attribution sous impersonation (M2b) : le journal d'audit enregistre le compte impersonné au lieu de l'administrateur réel | Test M2b (JUnit/MockMvc) | 0/2 : scénarios S1 et S2 en échec (S3, sans impersonation, réussit) | Critique |
| 3 | Vulnérabilités de dépendances | Trivy (`pom.xml`), `npm audit` (backoffice-admin) | 13 CRITICAL / 76 HIGH ; 4 CRITICAL / 24 HIGH | Critique |
| 4 | Mots de passe démo en dur (`RhConnect2026!`) | Revue de code | 5 emplacements, pas de `.env.example` racine | Élevée |
| 5 | Endpoints sensibles non audités (M1) | Script M1 | 36 sur 62 (M1 = 41,9 %), dont `PUT /api/applications/{id}`, `DELETE /api/offers/{id}`, `PUT /api/auth/me/password` | Élevée |
| 6 | Blocages d'usage et accessibilité | Tests exploratoires, axe-core | 45 % de blocages (11/20 de réussite) ; 92 violations sur 359 nœuds | Élevée |
| 7 | Échec du build `tsc` sur `v0-baseline` | `tsc` | 2 imports inutilisés dans `CreateOfferPage.tsx` | Élevée |
| 8 | Vulnérabilités et hotspots SonarQube | SonarQube | 5 vulnérabilités, 20 hotspots (note E) | Élevée |
| 9 | Couplage excessif (CBO > 9) | CKJM | 45 classes sur 184 ; 75,5 % de classes conformes | Moyenne |
| 10 | Cycle de dépendances `audit` ↔ `service` | ArchUnit | 1 cycle | Moyenne |
| 11 | Dette de maintenabilité | SonarQube | 748 violations (21 règles = 80,2 %) ; 33 méthodes S3776 > 15 ; 3,8 % de duplication | Faible à moyenne (unitairement) |

Les défauts de gravité critique ou élevée sont peu nombreux mais prioritaires. La dette de maintenabilité est la plus volumineuse mais la moins grave unitairement : elle est traitée par lots, sur les fichiers retenus en 3.3.

## 3.2 Ishikawa #1 : Maintenabilité faible et absence de livraison (DORA nul)

**Effet (problème analysé).** Le code est peu testable et difficile à maintenir, et le projet ne peut pas être livré de façon fiable :
- 0 % de couverture JaCoCo ;
- 33 méthodes avec complexité cognitive (S3776) > 15 ;
- 3,8 % de duplication ;
- 0 déploiement, lead time et MTTR non mesurables.

| Catégorie | Causes | Lien avec la mesure |
|---|---|---|
| **Méthodes / Processus** | Pas de Git à l'origine : partage par zip, import unique `v0-baseline` | Aucun historique, DORA non mesurable |
| | Pas de revue de code | Complexité et duplication non détectées avant livraison |
| **Outils** | `<skip>true</skip>` : tests désactivés dans Maven | JaCoCo à 0 % |
| | Pas de CI/CD | 0 déploiement, aucun contrôle automatique |
| | Pas de conteneurisation | Déploiement non reproductible, lead time non mesurable |
| | Pas de Quality Gate | Les défauts ne sont pas bloqués |
| **Code** | 1 seule classe de test | 0 % de couverture |
| | Méthodes longues, conditions imbriquées | 33 S3776 > 15 |
| | Littéraux et blocs dupliqués | 3,8 % de duplication, `java:S1192` (98) |
| **Équipe** | Travail en solo, sans relecture croisée | Pas de validation des changements |
| **Mesure** | Aucun historique avant v0 | `git log` inutilisable, DORA non calculable |

**Chaîne causale.** Pas de Git, de revue ni de CI → aucun filet de sécurité → tests désactivés (`skip=true`) et refactoring risqué donc évité → la complexité et la duplication s'accumulent → la livraison ne peut pas être fiabilisée → DORA nul.

**Causes racines retenues** (une cause racine, une fois corrigée, fait disparaître plusieurs symptômes) :
1. **L'absence de workflow d'ingénierie** (pas de Git, de revue de code ni de CI) : à l'origine de la complexité non maîtrisée, de la duplication non détectée et de l'absence de livraison.
2. **Les tests désactivés** (`skip=true`, 1 seule classe de test) : cause directe des 0 % de couverture, et obstacle à tout refactoring sans risque.

Ces deux causes racines sont communes aux autres diagrammes d'Ishikawa de l'équipe : l'absence de Git, de revue de code, de tests et de CI explique aussi qu'aucun contrôle n'ait détecté les endpoints non audités (M1), la mauvaise attribution sous impersonation (M2b), le cycle `audit` ↔ `service` ou la faille d'autorisation.

## 3.3 Points chauds et arbitrages

**Précision méthodologique (git log).** Le projet d'origine n'utilisait pas Git (import unique `v0-baseline` le 20/11/2026). `git log --name-only` avant v0 ne donne donc aucune fréquence de modification historique. Nous croisons à la place : dette et complexité mesurées par SonarQube, criticité métier, et fréquence d'évolution prévue en Phase 4.

**Top 10 dette technique (SonarQube v0, 222 fichiers analysés)**

| Rang | Fichier | Dette (min) | Complexité cognitive | Code smells | Duplication | Décision |
|---|---|---|---|---|---|---|
| 1 | `AppLayout.tsx` | 740 | 75 | 143 | 0 % | Traiter (avec Chaima) |
| 2 | `DatabaseSeeder.java` | 276 | 63 | 42 | 0 % | Laisser (hors retrait du mot de passe démo) |
| 3 | `ApplicationService.java` | 183 | 182 | 19 | 3,4 % | Traiter, fichier partagé (Malek, Ghaya, puis Yosr) |
| 4 | `ProfilePage.tsx` | 146 | 104 | 26 | 0 % | Traiter (avec Chaima et Malek) |
| 5 | `OllamaAIProvider.java` | 146 | 80 | 16 | 4,9 % | Traiter (duplication > 3 %) |
| 6 | `AuthService.java` | 145 | 67 | 20 | 1,8 % | Traiter, fichier partagé |
| 7 | `StatsService.java` | 142 | 65 | 15 | 6,3 % | Traiter (duplication > 3 %) |
| 8 | `VerificationService.java` | 136 | 199 | 9 | 12,5 % | Traiter en priorité |
| 9 | `OfferService.java` | 133 | 142 | 16 | 0 % | Traiter |
| 10 | `ApplicationRepositoryImpl.java` | 123 | 0 | 10 | 0 % | Laisser |

**Poids du top 10.** Les 10 fichiers les plus endettés totalisent 2 170 minutes sur 4 652, soit 46,6 % de la dette technique mesurée ; `AppLayout.tsx` pèse à lui seul 15,9 %. Huit fichiers sont traités en Phase 4 (1 771 min, 38,1 % de la dette totale) et deux sont laissés en l'état (399 min, 8,6 %). Les 212 autres fichiers totalisent 2 482 min (53,4 %), avec au plus 123 min de dette chacun.

**Ce que nous traitons, et pourquoi.**
- Les services backend (`ApplicationService`, `VerificationService`, `OfferService`, `AuthService`) cumulent les plus fortes complexités cognitives (182, 199, 142, 67) et portent la logique métier. Ils sont aussi ciblés par le CBO, la sécurité et les tests : une seule intervention agit sur plusieurs métriques.
- `VerificationService` a peu de smells (9) mais une complexité de 199 et 12,5 % de duplication : c'est le plus gros contributeur à la duplication globale (3,8 %).
- `AppLayout.tsx` concentre 740 minutes, plus que les deux fichiers suivants réunis : meilleur retour sur effort côté frontend.
- `StatsService` (6,3 %) et `OllamaAIProvider` (4,9 %) sont retenus pour leur duplication, supérieure à la cible globale de 3 %.

**Ce que nous laissons volontairement en l'état.**
- `DatabaseSeeder.java` (276 min) : code de peuplement de données de démonstration, sans logique métier, à faible fréquence d'évolution. Nous n'y touchons que pour retirer le mot de passe démo en dur (action de Malek).
- `ApplicationRepositoryImpl.java` (123 min) : complexité cognitive de 0 ; sa dette vient de 10 code smells mineurs sans effet sur les métriques cibles (S3776, CBO, duplication).
- Les 212 autres fichiers : chacun sous 123 min de dette, sans influence significative sur les cibles du contrat qualité.

**Critère d'arbitrage.** Un fichier est traité s'il influence une métrique du contrat qualité (S3776, duplication, CBO, couverture) ou s'il a une criticité métier élevée. Sinon, il est laissé en l'état.

## 3.4 Lignes du plan d'action (Phase 4)

Chaque ligne indique la manoeuvre obligatoire de la Phase 4 qu'elle couvre (4.1 à 4.7) et le défaut mesuré en Phase 2 auquel elle répond.

| # | Manoeuvre | Action | Défaut mesuré (v0) | Cible (FERME) |
|---|---|---|---|---|
| 1 | 4.2 Tests | Activer Surefire/JaCoCo (`<skip>false</skip>`) ; écrire ≥ 5 tests unitaires sur les points chauds de 3.3 + ≥ 2 tests d'intégration ; publier la couverture dans la CI | JaCoCo 0 %, 1 seule classe de test | ≥ 30 % global (services/contrôleurs critiques) et ≥ 80 % sur le nouveau code |
| 2 | 4.2 / refactoring | Refactorer les méthodes S3776 critiques (ordre 3 sur `ApplicationService` et `AuthService`), à l'abri des tests de la ligne 1 | 33 méthodes S3776 > 15 | ≤ 16 sur l'existant (au moins −50 %) ; 0 sur le nouveau code |
| 3 | 4.2 / refactoring | Réduire la duplication, en priorité `VerificationService` (12,5 %), `StatsService` (6,3 %), `OllamaAIProvider` (4,9 %), `ApplicationService` (3,4 %) | 3,8 % de duplication ; `java:S1192` (98) | Duplication globale ≤ 3 % ; note A (dette ≤ 5 %) |
| 4 | 4.3 CI | Pipeline structuré en stages, déclenché sur push `develop`/`main` et sur PR : Build, Tests (unitaires puis intégration), Analyse statique (métriques de Phase 2 automatisées), Publication de l'artefact | 0 pipeline ; aucun contrôle automatique des 748 violations | Pipeline vert sur chaque PR ; un test en échec fait échouer le pipeline |
| 5 | 4.4 Conteneurisation | Dockerfile multi-stage (build puis exécution sur image minimale) ; `compose.yaml` application + MongoDB avec volume ; configuration externalisée (`.env.example`, avec Malek) | Pas de conteneurisation ; environnement non reproductible | `docker compose up` démarre l'application complète sur un poste vierge ; taille d'image avant/après optimisation relevée dans le tableau de bord |
| 6 | 4.5 CD | Sur fusion vers `main` : build, image taguée avec version, publication dans un registre, puis déploiement staging via `scripts/deploy.sh` ; smoke test `/api/public/health` | 0 déploiement ; lead time et MTTR non mesurables (DORA nul) | ≥ 1 déploiement staging automatisé par le pipeline ; DORA mesurable |
| 7 | 4.6 IaC | Environnement d'exécution et de mesure décrits en code, versionnés (`compose.yaml` paramétré par environnement, script d'approvisionnement documenté) | Environnement non reproductible ; partage par zip | Un tiers reconstruit l'environnement sans question |
| 8 | 4.3 / 4.5 | Quality Gate bloquant dans le pipeline | Aucun gate ; défauts non bloqués | Pipeline bloqué si les seuils du contrat qualité ne sont pas respectés |