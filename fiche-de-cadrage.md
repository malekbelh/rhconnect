# Fiche de cadrage : RHConnect

*DevOps & Qualité du Logiciel, ISAMM, 3ème INLOG, 2026-2027. Mesures sur `v0-baseline` (`2106a26`).*

## 1. Application
- **Nom :** RHConnect, plateforme de recrutement (candidats, entreprises, administration).
- **Origine :** stage d'été d'un mois en entreprise, réalisé en binôme. Entreprise : confidentielle
- **Auteurs initiaux :** Malek Belhouchet et Yosr Ben Abroug (binôme).
- **Stack :** Java 17, Spring Boot 3.2.5, MongoDB (GridFS), JWT, Maven ; React 19, TypeScript 6, Vite 8 ; Angular 17 ; IA locale Ollama.

## 2. Taille
| Élément | Valeur |
|---|---|
| Classes | 105 classes Java (128 types), 13 composants Angular, 52 fichiers TSX |
| Fichiers source | 247, dont 223 applicatifs |
| Lignes (hors vides et commentaires) | Java 10 067 ; TS/TSX 24 764 ; HTML/CSS 3 124 ; tests unitaires 33 |
| Couches backend (fichiers) | 16 contrôleurs (125 routes), 21 services, 24 modèles (dont 14 `@Document`), 14 repositories, 25 DTO |

## 3. État DevOps initial
- **Versions :** Git, dépôt GitHub, état initial figé par le tag `v0-baseline`.
- **Tests :** un test unitaire, ignoré par Maven (`skip=true`) et en échec ; couverture 0 % ; scripts E2E manuels.
- **Conteneurisation :** aucune.
- **CI/CD :** aucune.
- **Documentation :** un README par module et `docs/architecture.md`, mais pas de README racine et un guide qui renvoie à 4 fichiers absents.

## 4. Caractéristiques ISO/IEC 25010:2023 retenues
| Caractéristique | Pourquoi | Métrique et outil |
|---|---|---|
| **Sécurité** (confidentialité, intégrité) | Risque de secret de seed s'il est configuré sans gestion externe ; contrôle d'accès aux changements de statut ; vulnérabilités et CVE à mesurer sur le tag baseline | Vulnérabilités et CVE critiques : SonarQube, Trivy, Gitleaks |
| **Maintenabilité** (testabilité, modifiabilité) | `ApplicationService` WMC 180 ; `AuthService` CBO 43 ; fichiers jusqu'à 1 714 lignes ; 152 violations critiques, malgré une note Sonar A | WMC, CBO, complexité cognitive : CK, SonarQube |

## 5. Équipe
- **Membres :** Malek Belhouchet, Yosr Ben Abroug, Chaima Hizaoui, Ghaya Ammari
- **Chef de projet :** Yosr Ben Abroug

## 6. Verdict : ÉLIGIBLE
| # | Critère | Verdict | Preuve |
|---|---|---|---|
| 1 | Être la nôtre | ✅ | Développée par le binôme Malek Belhouchet et Yosr Ben Abroug (stage d'été) |
| 2 | Taille | ✅ | 105 classes Java, 10 067 lignes Java |
| 3 | Persistance et présentation | ✅ | MongoDB, API REST, deux applications web |
| 4 | Constructible | ✅ | Maven et npm reconnus ; build React à corriger |
| 5 | Non industrialisée | ✅ | Ni CI, ni Dockerfile, ni vraie suite de tests |
| 6 | Partageable | ✅ | Droit de réutilisation confirmé par l'équipe ; LICENSE à ajouter et mention « Propriétaire » (`OpenApiConfig:28`) à corriger après la baseline |
