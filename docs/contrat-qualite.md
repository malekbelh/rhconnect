# Contrat de qualité : RHConnect

*DevOps & Qualité du Logiciel — ISAMM, 3ème INLOG — 2026-2027*

- **Équipe :** Malek Belhouchet, Yosr Ben Abroug, Chaima Hizaoui, Ghaya Ammari (chef de projet : Yosr Ben Abroug)
- **Règle de versionnement des seuils :** toute modification de seuil apparaît dans l'historique Git sous la forme `docs(qualite): [seuil] [ancienne] -> [nouvelle] - [motif]`. Un seuil **FERME** ne peut être que resserré ; un seuil **PROVISOIRE** est révisable après la mesure v0 (ou collecte *staging*).
- **Périmètre produit :** deux caractéristiques retenues pour la tâche 1.2 : **Sécurité** et **Maintenabilité**. Les mesures de performance et d'accessibilité du cadrage sont traitées séparément dans les phases prévues.

---

## 1. Modèle de qualité du produit (tâche 1.2)

Les mesures de référence pour la Sécurité et la Modularité portent sur le tag `v0-baseline` (`2106a26`) ; les valeurs initiales de M1, M2b, CBO et des cycles sont provisoires jusqu'à exécution des outils en phase 2 dans `docs/mesures/v0/`.

| Caractéristique | Statut | Justification |
|---|---|---|
| **Sécurité** | Retenue (C1) | La plateforme manipule des CV, des pièces justificatives et des jetons JWT. L'état de référence contient des identifiants de démonstration versionnés, un seul test de refus d'accès au niveau service et une couverture de piste d'audit partielle. Les correctifs doivent être verrouillés par des tests. |
| **Maintenabilité** | Retenue (C2) | Services volumineux (`ApplicationService` 829 l., `OfferService` 809 l., `AuthService` 672 l., `VerificationService` 649 l.), couplage élevé signalé au cadrage (CBO 43 sur `AuthService`, à re-mesurer en phase 2) et très peu de tests automatisés. |

### 1.1 Sécurité

**Sous-caractéristiques retenues :**
- **Confidentialité :** identifiants de démonstration codés en dur dans `DatabaseSeeder.java`, `QUICK_START.txt`, `test-api.ps1` et `test-automation/` ; `application.properties` utilise des variables d'environnement sans `.env.example` racine. Tout secret actif doit être révoqué.
- **Intégrité :** `PATCH /status` et `PUT /{id}` restreints à `COMPANY`/`ADMIN`/`RECRUITER` et délégués à `updateApplicationStatus` (propriété et transitions vérifiées pour `COMPANY`). Un seul test vérifie actuellement le refus de `CANDIDATE` ; les cas de propriété, transition invalide et contrôles HTTP restent à couvrir.
- **Responsabilité (M1 et M2b) :** remplace « Non-répudiation » dans ISO/IEC 25010:2023. M1 mesure la couverture d'audit des 62 endpoints sensibles (49 écritures, 13 lectures de tiers ; estimation initiale 26/62 = 41,9 %) via `@Audit` ou `auditService.logAsUser(...)`. M2b vérifie l'attribution à l'administrateur réel en impersonation (0/2 scénario attendu à l'état initial).

| Sous-caract. | Mesure(s) | Outil | Seuil visé |
|---|---|---|---|
| **Confidentialité** | Nombre de secrets ajoutés dans les fichiers versionnés après `v0-baseline` | Gitleaks (`gitleaks`), scan de référence puis comparaison sur commits suivants | 0 nouveau secret après `v0-baseline` (**FERME**) |
| **Intégrité** | Taux des 3 routes de statut couvertes par un test HTTP négatif + tests service (propriété, transitions) | JUnit 5 + Mockito et tests HTTP Spring Security (`ApplicationServiceTest`) | 100 % des 3 endpoints de statut (**FERME**) |
| **Responsabilité (M1)** | Ratio des 62 endpoints sensibles audités (49 écritures, 13 lectures) ; initial estimé : 26/62 (41,9 %) | [Runner M1](../scripts/mesures/responsabilite/m1-endpoints-sensibles/m1-audit.js) ; rapport dans `docs/mesures/v0/responsabilite/m1-endpoints-sensibles/` | 100 % des 62 endpoints sensibles (**FERME**) |
| **Responsabilité (M2b)** | Réussite des scénarios S1 et S2 (journal identifiant l'admin réel, l'action, la cible, la date ; S3 hors calcul) ; initial : 0/2 | [Runner M2b](../scripts/mesures/responsabilite/m2b-impersonation/m2b-audit.ps1) et tests JUnit (`@SpringBootTest` + MockMvc) vérifiant `audit_logs` | 100 % des scénarios S1 et S2 (**FERME**) |

**Justification des seuils — Sécurité :**
- *Confidentialité (0, FERME) :* CWE-798/259 (OWASP A07:2021) ; seuil binaire à 0 sur les nouveaux commits (n'efface pas l'historique antérieur).
- *Intégrité (100 %, FERME) :* OWASP A01:2021 (*Broken Access Control*) ; tolérance zéro sur les 3 routes de statut via `spring-security-test`.
- *Responsabilité M1 (100 %, FERME) :* formule `X = A/B` d'ISO/IEC 25023 et analogie PCI DSS v4.0.1 (10.2.1.2), OWASP Logging Cheat Sheet, NIST SP 800-53 AU-2 (vérifie la présence de trace, non son infalsifiabilité).
- *Responsabilité M2b (100 %, FERME) :* ISO/IEC 25010:2023 exige une attribution *unique* à l'entité qui agit (PCI DSS 10.2.1.2, NIST AU-2).

### 1.2 Maintenabilité

**Sous-caractéristiques retenues (Testabilité, Modularité, Analysabilité) :** services backend volumineux jusqu'à 829 lignes (CBO 43 signalé sur `AuthService`), seulement 3 classes de test backend sans JaCoCo, 52 fichiers TSX (17 335 lignes TS) sans test dans `frontend-public`, et retours du questionnaire (blocages et améliorations).

| Sous-caract. | Mesure(s) | Outil | Seuil visé |
|---|---|---|---|
| **Testabilité** | Couverture de lignes Java du backend (frontends hors périmètre) | JaCoCo (plugin Maven), rapports dans `docs/mesures/v0/` | Global ≥ 30 % (ciblé sur services critiques et points chauds) ; nouveau code ≥ 80 % (**FERME**, calibré après `v0` = 0 %) |
| **Modularité (Couplage)** | CBO par classe de `com.rhconnect.*` (hors tests/bibliothèques) | [Runner CBO](../scripts/mesures/modularite/cbo/ckjm-audit.ps1) avec CKJM Extended sur `target/classes` | ≥ 85 % des classes avec CBO ≤ 9, réduction des services critiques et 0 nouvelle classe > 9 (**FERME**, calibré après `v0` = 75,5 %) |
| **Modularité (Cycles)** | Cycles dans le graphe de dépendances entre packages directs de `com.rhconnect` | [Runner cycles](../scripts/mesures/modularite/cycles/cycles-audit.ps1) avec ArchUnit (`beFreeOfCycles()`) | 0 cycle inter-packages (**FERME**, confirmé après `v0` = 1 cycle) |
| **Analysabilité (Dette nouveau code)** | Maintainability Rating du nouveau code post-`v0-baseline` | SonarQube (Quality Gate « Sonar way ») | Note A (ratio de dette ≤ 5 %) (**FERME**) |
| **Analysabilité (Duplication)** | Pourcentage de lignes dupliquées sur le nouveau code | SonarQube (Quality Gate « Sonar way ») | ≤ 3 % sur le nouveau code (**FERME**) |
| **Analysabilité (Complexité cognitive)** | Nombre de méthodes dépassant 15 (règle S3776) | SonarQube (règle S3776) | 0 méthode > 15 sur nouveau code ; ≤ 16 sur l'existant (**FERME**, −50 % après `v0` = 33) |
| **Analysabilité (Global)** | Ratio de dette technique et duplication globales | SonarQube | Note A (dette ≤ 5 %) ; duplication globale ≤ 3 % (**FERME**, calibré après `v0` : 0,4 % et 3,8 %) |

**Justification des seuils — Maintenabilité :**
- *Testabilité :* repères Google Testing Blog (60 % acceptable) et « Sonar way » (≥ 80 % nouveau code) ; compte tenu de l'état initial à 0 % (`<skip>true</skip>`) et du principe du sujet (« une couverture faible mais honnête sur du code critique vaut mieux qu'un chiffre gonflé par des tests vides »), le seuil global est calibré après `v0` à ≥ 30 % ciblé sur les services et contrôleurs critiques (`ApplicationController`, `ApplicationService`, `AuthService`, `OfferService`, `VerificationService`), tout en maintenant ≥ 80 % sur le nouveau code. Limite : mesure l'exécution, non la qualité des assertions (M. Fowler).
- *Modularité :* Shatnawi (2010, *IEEE TSE*, CBO = 9) et *Acyclic Dependencies Principle* (R. C. Martin / SEI) ; `v0` mesure 139/184 classes conformes (75,5 %, 45 classes > 9) et 1 cycle `audit <-> service` : la cible `≥ 85 %` à CBO ≤ 9 (avec découplage des services critiques et aucune nouvelle classe > 9) reste exigeante sans réécriture intégrale, et le cycle unique est ramené à 0.
- *Analysabilité :* valeurs du Quality Gate « Sonar way » sur le nouveau code ; après `v0` (3,8 % de duplication globale, 33 méthodes S3776 > 15, dette 0,4 %), les cibles globales sont fixées à ≤ 3 % de duplication, note A (dette ≤ 5 %) et ≤ 16 fonctions S3776 > 15 (réduction d'au moins 50 %).

### 1.3 Autres caractéristiques écartées du modèle produit

| Caractéristique ISO/IEC 25010:2023 | Raison de l'exclusion |
|---|---|
| Efficacité de performance | Aucune mesure de charge sans déploiement ; mesurée sur *staging* en phase 4 par Lighthouse Performance (≥ 90) et tests de charge optionnels. |
| Compatibilité | Un seul backend Spring Boot et deux frontends reliés par CORS : risque faible. |
| Portabilité / Flexibilité | Traitée par la conteneurisation en phase 4 ; pas de métrique de code pertinente. |
| Capacité d'interaction | Couverte par le modèle de qualité à l'utilisation (tâche 1.3) et Lighthouse. |

---

## 2. Modèle de qualité à l'utilisation (tâche 1.3)

### 2.1 Caractéristiques, profils et justification

Selon ISO/IEC 25010 (volet usage) / ISO/IEC 25019:2023 et ISO 9241-11:2018, le contrat retient **Efficacité**, **Efficience** et **Satisfaction** (**Utilité**, **Confiance**, **Confort**) sur les deux profils publics de `frontend-public` (`questionnaire-rhconnect.gs`) :

| Profil | Tâches observées (parcours du questionnaire) |
|---|---|
| **Candidat** | **A1** : créer un compte ; **A2** : compléter le profil et déposer le CV ; **A3** : trouver l'offre de stage PFE ; **A4** : postuler et retrouver la candidature. |
| **Entreprise** | **B1** : se connecter et vérifier le profil ; **B2** : créer une offre ; **B3** : modifier une offre ; **B4** : consulter une candidature et changer son état. |

Le back-office interne (`backoffice-admin`) est vérifié par tests d'intégration (dont M2b) et reste hors questionnaire. La collecte du 4 décembre 2026 (5 répondants : 3 candidats, 2 entreprises, `docs/questionnaire/tableau-depouillement.md`) est **exploratoire** ; elle ne sera ni présentée comme mesure du *staging*, ni fusionnée avec la campagne formelle sur *staging* (15 participants, 60 passages d'étapes).

| Caract. / Sous-caract. | Justification (nature de RHConnect + questionnaire 1.1) |
|---|---|
| **Efficacité** | L'essai exploratoire montre **11/20 réussites sans aide** (9/12 candidats, 2/8 entreprises dont **0/6** sur B2–B4), **4/5** testeurs ayant signalé une erreur et **3,40/5** sur « faire tout ce que je suis venu faire » et « sans erreur ni blocage ». Causes dans le code : offre PFE absente ou score `MatchingService < 50` (A3/A4), création d'offre bloquée par `OfferService` (`403 COMPANY_NOT_VERIFIED`) hors RNE `VALIDE` (B2), aucune offre/candidature ≥ `VERIFIE` dans `ApplicationService` (B3/B4). |
| **Efficience** | Les gênes déclarées au Bloc 2 citent l'inscription trop longue, les formulaires longs et la lenteur ; en exploration, les parcours durent en moyenne 10,33 min côté candidat et 7,50 min côté entreprise. |
| **Satisfaction : Utilité** | Score SUS exploratoire de **77/100** (85, 75, 75, 75, 75), en contraste avec l'accomplissement perçu (3,40/5) et les gênes « absence de retour après candidature » et « offres peu pertinentes ». |
| **Satisfaction : Confiance** | RHConnect manipule CV, pièces et dossiers RNE. Les items les plus bas du questionnaire portent sur « Les comptes et les offres sont vérifiés » (**3,20/5**) et « Mes données personnelles sont protégées » (**3,60/5**), pour une importance maximale (**5,00/5**). |
| **Satisfaction : Confort** | Clarté des boutons, lisibilité et rapidité à **4,20/5**, mais le Bloc 2 signale « textes ou boutons peu clairs » et « difficulté sur téléphone » ; l'aisance par étape (1–7) cible ces écrans. |

### 2.2 Mesures, outils et seuils visés

| Caract. / Sous-caract. | Mesure(s) et calcul | Outil | Seuil visé (*staging*) |
|---|---|---|---|
| **Efficacité — Réussite par tâche** | `réussites « Oui, seul(e) » / N_profil` sur A1–A4 et B1–B4 (exploratoire : A1 100 %, A2 100 %, A3 33 %, A4 67 %, B1 100 %, B2–B4 0 %) | Google Forms et fiche d'observation | ≥ 70 % par tâche (repère Sauro 78 %) (**PROVISOIRE**) |
| **Efficacité — Réussite globale** | `total réussites sans aide / (4 × N_total)` sur les 8 tâches (exploratoire : 11/20 = 55 %) | Google Forms et tableur (`docs/questionnaire/`) | ≥ 60 % plancher (cible ≥ 75 %) (**PROVISOIRE**) |
| **Efficacité — Blocages et erreurs** | Part de passages bloqués/aidés et part de répondants signalant une erreur (exploratoire : 45 % et 80 %) | Google Forms, console/réseau navigateur, gravité Nielsen (1–4) | ≤ 20 % blocages ; 0 erreur gravité 4 (**PROVISOIRE**) |
| **Efficience — Temps d'exécution** | Durée médiane par étape en minutes (`code. Durée en minutes`), suivi de A1 (exploratoire : 1,50 à 3,33 min) | Chronomètre observateur saisi dans Google Forms | ≤ 3 min médiane/étape (≤ 2 min pour A1 ; plafond 5 min) (**PROVISOIRE**) |
| **Satisfaction : Utilité** | Score SUS moyen (0–100) et satisfaction (1–5) sur l'accomplissement (exploratoire : 77/100 et 3,40/5) | Google Forms (Bloc 4 : grille SUS + grille post-essai) | SUS ≥ 68 (cible ≥ 75) ; accomplissement ≥ 4,0/5 (**PROVISOIRE**) |
| **Satisfaction : Confiance** | Moyenne post-essai (1–5) sur protection des données, vérification comptes/offres et conservation des saisies (exploratoire : 3,60 ; 3,20 ; 4,20/5) | Google Forms (Bloc 4 : grille post-essai) | ≥ 4,0/5 sur chacun des trois critères (**PROVISOIRE**) |
| **Satisfaction : Confort** | Aisance médiane par étape (1–7) et satisfaction (1–5) clarté, lisibilité, vitesse (exploratoire : 4,20/5) | Google Forms (1–7/étape + Bloc 4) et Lighthouse Performance (≥ 90) sur *staging* | Aisance ≥ 5,0/7 ; critères 1–5 ≥ 4,0/5 (**PROVISOIRE**) |

**Formule SUS :** `SUS = 2,5 × [ Σ_{impairs} (q_i − 1) + Σ_{pairs} (5 − q_i) ]` (sur 10 items `q_1..q_10` notés de 1 à 5).

**Justification des seuils :**
- *Réussite et blocages :* J. Sauro (MeasuringU) indique 78 % de réussite moyenne sur 1 200 tâches ; 70 % par tâche (plancher global 60 %, au-dessus des 55 % exploratoires) et ≤ 20 % de blocages ciblent la suppression des échecs A3 et B2–B4.
- *Durée :* ≤ 2 min pour A1 correspond à la borne inférieure du questionnaire Bloc 2 ; la médiane (≤ 3 min, plafond 5 min) limite l'effet des valeurs extrêmes.
- *SUS et satisfaction :* moyenne SUS de référence à 68 (cible 75 au 73e percentile, J. Sauro) ; seuil ≥ 4,0/5 (et ≥ 5,0/7 en aisance) pour corriger les notes < 4 de confiance et d'accomplissement ; l'importance pré-test et la satisfaction post-test ne sont pas soustraites.

### 2.3 Environnement de staging (phase 4)

La mesure formelle requiert une application stable, déployée en phase 4 via `Dockerfile` multi-stage, `compose.yaml` et `scripts/deploy.sh` (avec contrôle `/api/public/health`). Pour exécuter les 8 scénarios dans des conditions identiques pour les 15 participants, le script de *seed* du *staging* initialise avant les sessions : (1) une offre de **Stage PFE** `ACTIVE` compatible avec le profil candidat de test (`MatchingService ≥ 50` et `isDossierComplet()`), (2) un compte entreprise au statut RNE `VALIDE` (évitant le refus 403 `COMPANY_NOT_VERIFIED`), et (3) une offre existante et une candidature au statut `≥ VERIFIE`. Les retours exploratoires guident en parallèle les correctifs UX de phase 4 (visibilité du statut RNE, suivi des candidatures et mentions de vérification).
