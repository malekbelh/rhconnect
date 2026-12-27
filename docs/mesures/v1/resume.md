# Synthèse des mesures — `v1-final`

Commit `a1442b433f86e4075f2400d99bf99ea0eb3f6777` — généré le 2026-12-26T13:25:18Z.

Fichier généré automatiquement par `infra/analyse/summarize.js`. Les rapports bruts sont dans les sous-dossiers.

## 1. ISO 5055 — SonarQube 10.7 Community (profil « Sonar way »)

| Caractéristique ISO 5055 | Métrique | Valeur |
|---|---|---|
| Taille | Lignes de code (ncloc) / fichiers / classes | 39252 / 231 / 154 |
| Fiabilité | Bugs / note | 26 / E |
| Sécurité | Vulnérabilités / note | 0 / A |
| Sécurité | Security hotspots / note de revue | 19 / E |
| Maintenabilité | Code smells / note | 527 / A |
| Maintenabilité | Dette technique | 3781 min (≈ 7.88 j) — ratio 0.3 % |
| Maintenabilité | Duplication | 2.9 % (46 blocs) |
| Maintenabilité | Complexité cyclomatique / cognitive | 5373 / 3269 |
| Fiabilité | Couverture de tests | 45.7 % |
| Toutes | Violations (bloq./crit./maj./min./info) | 553 (1/120/199/230/3) |

### Quality Gate du contrat qualité : **OK**

Seuils de `docs/contrat-qualite.md` (section 1.2). Bloquant sur les PR depuis la phase 5.

| Métrique | Condition d'échec | Valeur | Statut |
|---|---|---|---|
| `new_maintainability_rating` | > 1 | 1 | OK |
| `sqale_rating` | > 1 | 1 | OK |
| `new_coverage` | < 80 | 89.0 | OK |
| `coverage` | < 30 | 45.7 | OK |
| `new_duplicated_lines_density` | > 3 | 0.32797 | OK |
| `duplicated_lines_density` | > 3 | 2.9 | OK |

Méthodes de complexité cognitive > 15 (règle S3776) : **16** (contrat : 16 au maximum ; v0 : 33).

## 2. Pareto des violations (top 15 règles)

| # | Règle | Type | Sévérité | Nb | % cumulé | Exemple de message |
|---|---|---|---|---|---|---|
| 1 | `java:S1192` | CODE_SMELL | CRITICAL | 85 | 15.37 % | Define a constant instead of duplicating this literal "statut" 3 times. |
| 2 | `typescript:S6606` | CODE_SMELL | MINOR | 66 | 27.31 % | Prefer using nullish coalescing operator (`??`) instead of a logical or (`//`), as it is a |
| 3 | `typescript:S6853` | CODE_SMELL | MINOR | 48 | 35.99 % | A form label must be associated with a control. |
| 4 | `java:S5738` | CODE_SMELL | MAJOR | 33 | 41.95 % | Remove this call to a deprecated method, it has been marked for removal. |
| 5 | `typescript:S3358` | CODE_SMELL | MAJOR | 32 | 47.74 % | Extract this nested ternary operation into an independent statement. |
| 6 | `typescript:S6479` | CODE_SMELL | MAJOR | 17 | 50.81 % | Do not use Array index in keys |
| 7 | `java:S3776` | CODE_SMELL | CRITICAL | 15 | 53.53 % | Refactor this method to reduce its Cognitive Complexity from 16 to the 15 allowed. |
| 8 | `java:S1854` | CODE_SMELL | MAJOR | 15 | 56.24 % | Remove this useless assignment to local variable "base64Cv". |
| 9 | `java:S1481` | CODE_SMELL | MINOR | 15 | 58.95 % | Remove this unused "base64Cv" local variable. |
| 10 | `typescript:S1082` | BUG | MINOR | 14 | 61.48 % | Visible, non-interactive elements with click handlers must have at least one keyboard list |
| 11 | `typescript:S6848` | CODE_SMELL | MINOR | 14 | 64.01 % | Avoid non-native interactive elements. If using native HTML is not possible, add an approp |
| 12 | `typescript:S6582` | CODE_SMELL | MINOR | 14 | 66.55 % | Prefer using an optional chain expression instead, as it's more concise and easier to read |
| 13 | `typescript:S2933` | CODE_SMELL | MAJOR | 11 | 68.54 % | Member 'http: HttpClient' is never reassigned; mark it as `readonly`. |
| 14 | `typescript:S4325` | CODE_SMELL | MINOR | 10 | 70.34 % | This assertion is unnecessary since it does not change the type of the expression. |
| 15 | `java:S6204` | CODE_SMELL | MAJOR | 8 | 71.79 % | Replace this usage of 'Stream.collect(Collectors.toList())' with 'Stream.toList()' and ens |

Total : 553 violations, 75 règles distinctes. **23 règles (30.67 %) produisent 80 % des violations.**

## 3. Fichiers les plus endettés (candidats « points chauds »)

| Fichier | Dette (min) | Code smells | Complexité | Lignes |
|---|---|---|---|---|
| `backend/src/main/java/com/rhconnect/config/MongoIndexConfig.java` | 518 | 37 | 9 | 128 |
| `backend/src/main/java/com/rhconnect/service/ApplicationService.java` | 203 | 21 | 220 | 708 |
| `backend/src/main/java/com/rhconnect/seeder/DatabaseSeeder.java` | 158 | 32 | 19 | 634 |
| `backend/src/main/java/com/rhconnect/ai/provider/OllamaAIProvider.java` | 146 | 16 | 68 | 232 |
| `backend/src/main/java/com/rhconnect/service/AuthService.java` | 145 | 18 | 113 | 563 |
| `backend/src/main/java/com/rhconnect/service/OfferService.java` | 136 | 15 | 204 | 679 |
| `backend/src/main/java/com/rhconnect/service/StatsService.java` | 136 | 13 | 71 | 285 |
| `backend/src/main/java/com/rhconnect/service/VerificationService.java` | 136 | 9 | 160 | 580 |
| `frontend-public/src/pages/candidate/ProfilePage.tsx` | 96 | 20 | 195 | 1205 |
| `backoffice-admin/src/app/pages/offers/offers.component.ts` | 95 | 19 | 173 | 1654 |

## 4. Métriques orientées objet — CK 0.7.0 (backend Java)

131 types analysés.

| Métrique | Signification | Moyenne | Médiane | Max |
|---|---|---|---|---|
| CBO | Couplage entre objets | 8.85 | 7 | 44 |
| DIT | Profondeur d'héritage | 1.07 | 1 | 4 |
| NOC | Nombre d'enfants | 0 | 0 | 0 |
| WMC | Complexité pondérée des méthodes | 13.31 | 3 | 185 |
| RFC | Réponse pour une classe | 16.78 | 1 | 195 |
| LCOM | Manque de cohésion (CK) | 8.47 | 0 | 321 |
| LCOM* | Manque de cohésion normalisé (0-1) | 0.27 | 0 | 0.8830645 |
| LOC | Lignes par classe | 44.69 | 17 | 490 |

Classes les plus complexes (WMC) :

| Classe | WMC | CBO | LCOM | LOC |
|---|---|---|---|---|
| `com.rhconnect.service.OfferService` | 185 | 34 | 321 | 403 |
| `com.rhconnect.service.ApplicationService` | 185 | 28 | 20 | 490 |
| `com.rhconnect.service.VerificationService` | 143 | 27 | 0 | 415 |
| `com.rhconnect.service.AuthService` | 94 | 44 | 46 | 380 |
| `com.rhconnect.ai.provider.OllamaAIProvider` | 70 | 15 | 60 | 194 |
| `com.rhconnect.service.StatsService` | 62 | 17 | 0 | 204 |
| `com.rhconnect.service.CandidateService` | 52 | 16 | 25 | 150 |
| `com.rhconnect.ai.provider.FallbackAIProvider` | 47 | 8 | 10 | 82 |

## 5. Couverture — JaCoCo 0.8.12

Couverture des lignes : **48.61 %**.

## 6. Sécurité

| Outil | Portée | Résultat |
|---|---|---|
| Gitleaks 8.21.2 | Historique Git jusqu'à v1-final | 10 secret(s) |
| Gitleaks 8.21.2 | Arborescence à v1-final | 4 secret(s) potentiel(s) (rhconnect-valeur-par-defaut, rhconnect-mot-de-passe-litteral, curl-auth-user) |
| Trivy 0.75.0 | Dépendances (pom, package-lock) | 6 critiques, 26 hautes, 24 moyennes, 0 faibles |
| Trivy 0.75.0 | Secrets / mauvaises configurations | 0 / 4 |
| npm audit | backend | 0 critiques, 0 hautes, 0 moyennes, 0 faibles |
| npm audit | frontend-public | 0 critiques, 0 hautes, 1 moyennes, 0 faibles |
| npm audit | backoffice-admin | 0 critiques, 25 hautes, 34 moyennes, 4 faibles |

## Interprétation

_À compléter par l'équipe : lecture de chaque métrique et conséquences pour le plan d'action._
