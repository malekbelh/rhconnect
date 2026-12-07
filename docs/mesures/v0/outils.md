# Outils et versions des mesures (v0-baseline, commit 2106a26)

Source : docs/mesures/v0/meta.json (conteneur d'analyse, 23/11/2026) et mesures locales (06/12/2026).

| Outil | Version | Utilisé pour | Exécuté par |
|---|---|---|---|
| SonarQube Community | 10.7.0 | ISO 5055 (dette, duplication, complexité) | conteneur infra/analyse |
| SonarScanner CLI | 6.2.1.4610 | analyse Sonar | conteneur infra/analyse |
| CK | 0.7.0 | métriques orientées objet | conteneur infra/analyse |
| Gitleaks | 8.21.2 | secrets | conteneur infra/analyse |
| Trivy | 0.75.0 | vulnérabilités (système de fichiers) | conteneur infra/analyse |
| Lighthouse | 12.2.1 | applications web | conteneur infra/analyse |
| Java (conteneur) | OpenJDK 17.0.21.1 | build et analyse | conteneur infra/analyse |
| Node | 22.14.0 | frontends | conteneur infra/analyse |
| Maven | 3.9.12 | build backend, JaCoCo | poste local |
| Java (poste) | Oracle JDK 21.0.7 (cible 17) | build backend, JaCoCo | poste local |
| JaCoCo Maven plugin | 0.8.14 | couverture de lignes | poste local |
| Docker Desktop | 29.9.3 | conteneur d'analyse | poste local |
| CKJM Extended | 2.11 | métriques CBO / métriques orientées objet | conteneur d'analyse |
| ArchUnit | 1.4.1 | détection des cycles entre packages | conteneur d'analyse |
| axe-core | 4.14.1 | accessibilité automatisée | environnement Node |
| MongoDB | 7.0.14 | base de données utilisée par RHConnect | environnement de développement |