# Mesures v0 — Maintenabilité : Testabilité et Analysabilité

**Référence :** tag `v0-baseline` (commit `2106a26`) · **Modèle :** ISO/IEC 25010:2023, caractéristique Maintenabilité · **Responsable :** Yosr Ben Abroug

## 1. Testabilité

| Élément | Précision |
|---|---|
| Métrique | Couverture de lignes, backend Java |
| Famille | Couverture de tests (indicateur indirect de la Testabilité) |
| Valeur | **0 %** (aucune donnée d'exécution) |
| Outil | JaCoCo 0.8.14, Maven 3.9.12, JDK 21 (cible de compilation Java 17) |
| Commande | `mvn -B org.jacoco:jacoco-maven-plugin:0.8.14:prepare-agent verify org.jacoco:jacoco-maven-plugin:0.8.14:report`, lancée dans `backend/` du tag. Preuve : `docs/mesures/v0/jacoco/maven-jacoco-v0.txt` |
| Interprétation | Les tests sont désactivés par `<skip>true</skip>` dans le plugin Surefire du pom, et un seul fichier de test existe. Le message « Skipping JaCoCo execution due to missing execution data file » confirme l'absence de données. Ce 0 % n'indique pas un code défectueux : il établit l'absence de filet de sécurité avant toute modification, et justifie l'action « activer et écrire des tests » (phase 3). |

**Lecture du 0 % de SonarQube :** SonarQube ne mesure pas la couverture lui-même, il importe un rapport JaCoCo. Le rapport attendu (`backend/target/site/jacoco/jacoco.xml`) n'existe pas à v0, et l'analyse Sonar de la baseline affiche `coverage` = 0,0 % et `line_coverage` = 0,0 %. Ce 0 % n'est donc pas une seconde mesure indépendante, mais la conséquence de la même absence de données. Périmètre : JaCoCo ne couvre que le backend Java, alors que Sonar a analysé aussi le TypeScript des frontends (222 fichiers, 39 177 lignes de code), où aucun outil de couverture n'est configuré.

## 2. Analysabilité

**Outil :** SonarQube 10.7.0-community, profil « Sonar way », SonarScanner CLI 6.2.1.4610, exécuté dans l'environnement conteneurisé de `infra/analyse/` le 23/11/2026. **Commande :** script `infra/analyse/run-analysis.sh`, qui lance `sonar-scanner` sur le code du tag avec les paramètres suivants : `-Dsonar.projectKey=rhconnect -Dsonar.projectVersion=v0-baseline -Dsonar.sources=backend/src/main/java,frontend-public/src,backoffice-admin/src -Dsonar.tests=backend/src/test/java -Dsonar.java.source=17 -Dsonar.java.binaries=backend/target/classes -Dsonar.coverage.jacoco.xmlReportPaths=backend/target/site/jacoco/jacoco.xml -Dsonar.exclusions="**/node_modules/**,**/dist/**,**/*.spec.ts"`. Les résultats sont ensuite exportés par l'API SonarQube (`measures/component`, `issues/search`, `hotspots/search`). Rapports bruts : `docs/mesures/v0/sonarqube/`.

**Périmètre analysé :** backend Java (`backend/src/main/java`) et frontends TypeScript (`frontend-public/src`, `backoffice-admin/src`) ; fichiers `*.spec.ts`, `node_modules` et `dist` exclus.

| Métrique | Famille | Valeur v0 | Interprétation |
|---|---|---:|---|
| Méthodes de complexité cognitive > 15 (règle S3776) | ISO 5055, maintenabilité | **33** (15 Java, 18 TypeScript) | Mesure la plus parlante pour l'Analysabilité : ces fonctions sont difficiles à lire et à diagnostiquer. La moyenne (3 450 de complexité cognitive pour 1 891 fonctions, soit environ 1,8 par fonction) est faible et masquerait ces 33 valeurs extrêmes. |
| Duplication | ISO 5055, maintenabilité | **3,8 %** (1 688 lignes, 59 blocs) | La valeur v0 constitue la baseline de duplication globale. Le seuil contractuel de 3 % concerne le nouveau code ; la cible globale reste à préciser après la mesure v0. |
| Ratio de dette technique / Maintainability Rating | ISO 5055, maintenabilité | **0,4 %** (4 652 min, environ 9,7 jours), note **A** | Très faible : un fort volume de petits défauts (714 code smells) mais peu de dette en temps de correction. Le Rating A est conforme au seuil contractuel. |
| Code smells | ISO 5055, maintenabilité | 714 | Concentrés sur quelques règles (voir `pareto.csv`) : base du diagramme de Pareto de la phase 3. |
| Complexité cyclomatique / cognitive (totaux) | ISO 5055, maintenabilité | 5 374 / 3 450 | Totaux sur l'ensemble du code ; utiles pour la comparaison v0/v1, pas comme seuil. |

## 3. Conséquences pour le contrat qualité

Les mesures réalisées sur la baseline v0 permettent de comparer l'état initial du projet aux seuils définis dans le contrat qualité. Les valeurs v0 constituent la baseline pour le suivi des versions suivantes.

| Métrique | v0 | Seuil du contrat qualité | Statut / remarque |
|---|---:|---|---|
| Maintainability Rating | A (0,4 %) | A, ratio ≤ 5 % sur le nouveau code | **FERME** |
| Testabilité — couverture globale | 0 % | ≥ 60 % | **PROVISOIRE**, à confirmer en v0 |
| Testabilité — nouveau code | 0 % | ≥ 80 % | **PROVISOIRE**, à confirmer en v0 |
| Duplication globale | 3,8 % | Cible à fixer après v0 | **À définir** |
| Duplication nouveau code | — | ≤ 3 % | **FERME** |
| Méthodes S3776 > 15 — nouveau code | — | 0 méthode > 15 | **PROVISOIRE** |
| Méthodes S3776 > 15 — existant | 33 au total en v0 | Cible à fixer après v0 | **À définir** |

Les valeurs **3,8 % de duplication globale** et **33 méthodes S3776 > 15** sont donc conservées comme résultats de la baseline v0. Elles ne sont pas transformées dans ce document en seuils contractuels globaux qui ne figurent pas encore dans le contrat qualité.

Les seuils contractuels serviront de référence pour les phases suivantes et permettront d'évaluer l'évolution de la qualité entre l'état initial et les versions ultérieures.

## 4. Limites

- Les mesures Sonar couvrent le backend et les frontends ; JaCoCo couvre uniquement le backend Java.
- La mesure Sonar a été exécutée par un autre membre de l'équipe dans un conteneur (Java 17) ; la mesure JaCoCo a été exécutée localement (JDK 21).
- Les versions et environnements utilisés sont consignés dans `docs/mesures/v0/meta.json` et `outils.md`.
- La couverture de test des frontends n'est pas mesurée par JaCoCo ; la valeur de 0 % concerne la couverture JaCoCo du backend Java.