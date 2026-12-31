# Tableau de bord qualité — avant / après (phase 5, Control)

| | Avant (phase 2) | `v0` rejoué le jour de `v1` | Après |
|---|---|---|---|
| **Révision** | tag `v0-baseline` (commit `2106a26`) | tag `v0-baseline` | tag `v1-final` (commit `a1442b4`, posé le 26/12/2026) |
| **Rapports** | [`docs/mesures/v0/`](mesures/v0/resume.md) | [`docs/mesures/v0-rejoue/`](mesures/v0-rejoue/resume.md) (sécurité) | [`docs/mesures/v1/`](mesures/v1/resume.md) : [M1, M4 à M7](mesures/v1/testabilite-analysabilite-v1.md), [DORA](mesures/v1/dora-v1.md), sécurité, responsabilité et modularité, [web](mesures/v1/lighthouse-v1.csv) ; usage : [`usage-staging/`](usage-staging/tableau-depouillement-staging.md) |
| **Commande** | déjà faite, **ne pas relancer** | `ETAPES=securite scripts/analyse.sh v0-baseline docs/mesures/v0-rejoue` | `NOUVEAU_CODE_DEPUIS=v0-baseline scripts/analyse.sh v1-final docs/mesures/v1` |

**Captures du pipeline (Quality Gate bloquant)** :
- [pipeline vert](captures/pipeline-vert.png) : run `52123096145`, fusion de la PR #74 vers `main`, les 6 étapes réussies ;
- [pipeline rouge](captures/pipeline-rouge.png) : run `51779216384`, PR #50 (code sans test), l'étape « Analyse (SonarQube et Quality Gate) » échoue et la publication est sautée ; PR fermée sans fusion.

⚠️ **Ne jamais relancer une mesure dans `docs/mesures/v0/`** : ce dossier contient les rapports de la phase 2,
dont plusieurs rédigés à la main ; une nouvelle exécution les remplacerait. Pour rejouer `v0`, utiliser
`docs/mesures/v0-rejoue/`. `NOUVEAU_CODE_DEPUIS=v0-baseline` est indispensable pour `v1` : sans lui,
SonarQube ne mesure pas le nouveau code, et M4, M5 et la partie « nouveau code » de M1 et M6 resteraient vides.
`v0` n'est rejoué que pour l'étape `securite` : seules les bases de CVE (Trivy, npm) changent avec le temps.

**Règle :** chaque valeur « après » vient de la re-mesure de `v1-final`, avec **les mêmes outils et les mêmes
commandes** qu'en phase 2, par la personne qui avait fait la mesure « avant ». Aucune valeur n'est recopiée
à la main d'une autre source. Les seuils sont ceux de [`contrat-qualite.md`](contrat-qualite.md).

Statut : ✅ seuil atteint · ⚠️ amélioré mais seuil non atteint · ❌ non atteint ou en recul · — à mesurer

## 1. Sécurité

| # | Sous-caract. | Indicateur | Resp. | Avant (`v0`) | Seuil | Après (`v1`) | Statut |
|---|---|---|---|---|---|---|---|
| S1 | Confidentialité | Secrets ajoutés après `v0-baseline` (Gitleaks, règles du projet) | Malek | 0 alerte Gitleaks (règles par défaut), mais mot de passe de démo en dur dans **5 emplacements** (non détecté par les règles par défaut) | **0** (FERME) | **4** dans l'historique (187 commits), toutes antérieures au contrôle bloquant ; **0** fichier du code actuel avec le mot de passe en clair (5 à `v0` rejoué) | ❌ (écart expliqué) |
| S2 | Intégrité | Routes de statut couvertes par un test HTTP négatif + tests service | Malek | **0/3** (faille : `CANDIDATE` autorisé sur `PUT /api/applications/{id}`) | **3/3** (FERME) | **3/3** | ✅ |
| S3 | Responsabilité | M1 : endpoints sensibles audités | Ghaya | **26/62** (41,9 %) | **62/62** (FERME) | **62/62** | ✅ |
| S4 | Responsabilité | M2b : scénarios d'impersonation S1 et S2 réussis | Ghaya | **0/2** | **2/2** (FERME) | **2/2** | ✅ |

Rapports : [`v1/securite/securite-contrat-v1.md`](mesures/v1/securite/securite-contrat-v1.md),
[`v0-rejoue/securite/securite-contrat-v0-rejoue.md`](mesures/v0-rejoue/securite/securite-contrat-v0-rejoue.md),
[`v1/responsabilite/`](mesures/v1/responsabilite/) (M1, M2b). Mesurés le 26/12/2026, le même jour.

Complément (hors contrat, contrôles DevSecOps de la phase 4) — Malek :

| Indicateur | Avant (`v0`, mesuré le 23/11) | Avant (`v0` rejoué le jour de `v1`, dans `docs/mesures/v0-rejoue/`) | Après (`v1`) |
|---|---|---|---|
| CVE CRITICAL Trivy (dépendances) | **13** (69 HIGH) | **16** (75 HIGH), dont 0 acceptée | **5** (23 HIGH), **toutes acceptées** et justifiées dans `.trivyignore.yaml` ; 0 non justifiée |
| npm audit `backoffice-admin` | **4** CRITICAL, 24 HIGH | **7** CRITICAL, 34 HIGH | **0** CRITICAL, 25 HIGH |
| npm audit `frontend-public` | 0 CRITICAL, 4 HIGH | **1** CRITICAL, 5 HIGH | **0** CRITICAL, 0 HIGH |
| npm audit `backend` (script de seed) | 0 CRITICAL | **1** CRITICAL | **0** CRITICAL |

**Pourquoi rejouer `v0` le même jour :** les bases de CVE de Trivy et de npm grossissent chaque jour.
Le même code `v0-baseline` donne 13 CVE critiques le 23/11, **15** le 23/12 et **16** le 26/12. Comparer `v0` du 23/11
avec `v1` d'un autre jour mélangerait l'effet de nos corrections et l'effet des nouvelles CVE publiées.
Les colonnes « rejoué » et « après » sont donc mesurées le même jour, avec la même base.

**S1, lecture de la valeur :** la mesure compte toute valeur secrète ajoutée dans un commit après
`v0-baseline`, même si elle a été retirée ensuite, car l'historique Git la garde. Les faux positifs
vérifiés (identifiants SonarQube, sélecteurs CSS, valeurs de test jetables) sont déclarés dans
`.gitleaks.toml` et `.gitleaksignore`, avec leur raison. Le mot de passe de démonstration n'y est jamais exclu.
Seule exception, pour la CI uniquement : `.github/gitleaks-historique-ci.ignore` contient les 2 empreintes
exactes des copies historiques qui bloquaient la première PR `develop` → `main` (#54). La mesure S1 ne lit
pas ce fichier : ces copies restent comptées.

**S1, ce que veut dire « 0 en clair » :** il s'agit du **code actuel** (fichiers suivis à `v1-final`, même
`git grep` qu'en phase 2), **pas de l'historique**. L'historique garde les 4 copies comptées par S1, comme
`v0-baseline` et les anciennes branches. Le mot de passe doit donc être considéré comme connu et changé partout
où il a servi : sur les postes de l'équipe (vérifiés par les quatre membres le 26/12). Le *staging* n'est pas concerné : il est temporaire et
n'a pas de compte de démonstration. **Limite de la mesure :** `git grep` et les règles du projet ne cherchent que la valeur connue.
Une seconde variante, signalée par Chaima dans les premiers scripts de seed, n'est comptée ni dans S1 ni dans
le « 0 en clair » : elle date de l'import initial (`2106a26`, déjà dans `v0-baseline`), donc ce n'est pas un ajout. Elle était
en empreintes bcrypt, mais aussi en clair dans trois scripts (`02-seed-tunisia-data.js`, `seed-db.js`, `generate-bcrypt-hash.js`) ;
`git grep` ne cherchait que la première valeur. Il n'en reste aucune à `v1-final` : elle a été retirée du code (PR #22, `d5c54b2`)
et changée sur les postes. L'analyse de l'arborescence de `v1-final` signale par ailleurs
4 faux positifs, vérifiés un par un : une valeur d'exemple commentée, un libellé d'interface, le compte
`admin:admin` du SonarQube jetable de la chaîne d'analyse et une valeur générique d'un script de test.

## 2. Maintenabilité

| # | Sous-caract. | Indicateur | Resp. | Avant (`v0`) | Seuil | Après (`v1`) | Statut |
|---|---|---|---|---|---|---|---|
| M1 | Testabilité | Couverture de lignes Java du backend (JaCoCo) | Yosr | **0 %** (tests désactivés, `<skip>true</skip>`) | global **≥ 30 %** ; nouveau code **≥ 80 %** (FERME) | global **48,6 %** ; nouveau code **89,0 %** | ✅ |
| M2 | Modularité | Classes avec CBO ≤ 9 (CKJM Extended) | Ghaya | **75,5 %** (139/184) | **≥ 85 %**, 0 nouvelle classe > 9 (FERME) | **73,2 %** (134/183) ; 2 classes au nom nouveau > 9 : `AccountDataService` (16, ajoutée par `Fixversion0`) et `CurrentUserService` (21, déplacée de `service.util`, 17 à `v0`) | ❌ (écart expliqué) |
| M3 | Modularité | Cycles entre packages (ArchUnit) | Ghaya | **1** (`audit` ↔ `service`) | **0** (FERME) | **0** | ✅ |
| M4 | Analysabilité | Maintainability Rating du nouveau code (SonarQube) | Yosr | sans objet (pas de nouveau code) | **A** (FERME) | **A** | ✅ |
| M5 | Analysabilité | Duplication sur le nouveau code | Yosr | sans objet | **≤ 3 %** (FERME) | **0,3 %** | ✅ |
| M6 | Analysabilité | Méthodes avec complexité cognitive > 15 (S3776) | Yosr | **33** | **≤ 16** sur l'existant, 0 sur le nouveau code (FERME) | **16** au total, dont **2** dans le nouveau code (`ApplicationService`) | ⚠️ total atteint, nouveau code non atteint |
| M7 | Analysabilité | Dette technique / duplication globales | Yosr | **0,4 %** (note A) / **3,8 %** | A / **≤ 3 %** (FERME) | **0,3 %** (note A) / **2,9 %** | ✅ |

Rapports : [`v1/modularite/`](mesures/v1/modularite/) (CBO, cycles). M2 : la séparation des services
d'administration a été essayée puis écartée, car elle fait reculer cet indicateur (CKJM compte le couplage
dans les deux sens) ; voir [`experiences/separation-admin/`](mesures/experiences/separation-admin/README.md).

## 3. Qualité à l'utilisation et applications web — Chaima

Avant : essai exploratoire `n = 5` (04/12/2026). Après : campagne en local sur `v1-final` (protocole dans
[`usage-staging/protocole.md`](usage-staging/protocole.md)).

| # | Indicateur | Avant | Seuil (PROVISOIRE) | Après (`n = 5`) | Statut |
|---|---|---|---|---|---|
| U1 | Réussite globale sans aide (A1–A4, B1–B4) | **55 %** (11/20) | **≥ 60 %** (cible 75 %) | **95 %** (19/20) | échantillon incomplet (5/15) |
| U2 | Passages bloqués ou aidés | **45 %** | **≤ 20 %** | **5 %** (1/20 : 1 aidé, 0 bloqué) | échantillon incomplet (5/15) |
| U3 | Durée médiane par étape | 1,5 – 3,0 min | **≤ 3 min** (A1 ≤ 2 min) | **60 s** (1 min) globale (médiane des 11 chronométrées : **40 s**) | échantillon incomplet (5/15) |
| U4 | Score SUS | **77/100** | **≥ 68** (cible 75) | **94,5/100** (médiane **95**) | échantillon incomplet (5/15) |
| U5 | Confiance : données protégées / comptes vérifiés / saisies conservées | 3,60 / **3,20** / 4,20 | **≥ 4,0/5** chacun | **3,6 / 4,8 / 5,0** | échantillon incomplet (5/15) |
| W1 | Lighthouse Performance, page la plus basse (`public-accueil`) | **83** | **≥ 90** | **100** (médiane Jeu 1, 3 runs ; min. **93** sur Jeu 2, `candidat-dashboard` **95** vs 72) | ✅ |
| W2 | Violations axe-core (Jeu 2, 33 pages) | **92** violations / 359 nœuds | en baisse | **0** violation / **0** nœud (33/33 pages) | ✅ |

Rapports web (`v1-final`, `a1442b4`, 26/12/2026) : [`v1/lighthouse/`](mesures/v1/lighthouse/), [`v1/lighthouse-v1.csv`](mesures/v1/lighthouse-v1.csv), [`v1/axe-v1.json`](mesures/v1/axe-v1.json). U1–U5 : la campagne a été réduite à 5 participants réels et complétée par une inspection assistée par IA ; les indicateurs sont présentés avec leur nature et sans verdict sur les seuils à n = 15. Rapport d'inspection : [`usage-staging/inspection-ia.md`](usage-staging/inspection-ia.md). `n = 5` — **échantillon incomplet (5/15)** ([`usage-staging/reponses-staging.csv`](usage-staging/reponses-staging.csv), [`usage-staging/tableau-depouillement-staging.md`](usage-staging/tableau-depouillement-staging.md)). Durées : 9/20 estimées à 60 s (`P01`, `P02`, `P05` A2), 7/20 chronométrées au 1er passage (`P04`, `P05` A1/A3/A4), 4/20 chronométrées au 2e passage (`P03`) ; médiane globale **60 s**, médiane des 11 chronométrées **40 s** (2e passage de `P03` compris). Constats `P03` : en A1, essais précédents interrompus par « Validation échouée » (symbole du mot de passe refusé, temps non compté) ; en A2, compétences perdues, sans avertissement, quand on quitte la page Profil sans enregistrer. Précision de l'observatrice : la réussite et le blocage de A2 à A4 viennent de la 1re session (même résultat au 2e passage) ; en A1, la personne a été aidée pour le symbole du mot de passe, d'où réussi = NON (aisance 5). Cette aide est un **écart au protocole**, qui prévoit qu'aucune aide n'est donnée pendant les tâches. U2 = 5 % compte ce passage aidé ; le script `calc-usage-staging.mjs` n'affiche que les blocages (0 %). Les durées de P03 viennent toutes du 2e passage.

## 4. Livraison (DORA) — Yosr

| Indicateur | Avant (`v0`) | Après (*staging*) |
|---|---|---|
| Fréquence de déploiement | 0 déploiement | **0** au sens de v0 (staging temporaire, sans utilisateur extérieur) ; **1** livraison automatique depuis `main` (version 1.0.2) |
| Délai de mise en production (lead time) | non mesurable | médiane **4,6 jours** (114 commits) ; de la fusion dans `main` à l'image publiée : **9 min 03 s** |
| Taux d'échec des changements | sans objet | sans objet au sens de v0 ; livraisons automatiques : **0 sur 1** |
| Temps de restauration (MTTR) | non mesurable | aucun incident de production ; incidents du pipeline : médiane **3 h 24** (3 incidents) |

Détail, preuves et limites : [`mesures/v1/dora-v1.md`](mesures/v1/dora-v1.md).

## 5. Verrous en place (ce qui empêche le retour en arrière)

| Verrou | Où | Indicateurs protégés |
|---|---|---|
| Branche `main` protégée : 10 contrôles obligatoires, 1 approbation, administrateurs inclus | réglages GitHub | tous |
| Branche `develop` protégée (26/12) : 10 contrôles obligatoires, administrateurs inclus, ni *force push* ni suppression | réglages GitHub | tous |
| Gitleaks (règles du projet) sur chaque PR, bloquant | `.github/workflows/securite.yml` | S1 |
| Tests négatifs des 3 routes, dans « Tests unitaires » obligatoire | `ApplicationStatusRoutesSecurityTest` | S2 |
| Trivy CRITICAL + vérification des exceptions, npm audit critical, bloquants | `.github/workflows/securite.yml` | complément sécurité |
| Quality Gate SonarQube du contrat | `.github/workflows/ci.yml` (Yosr) : bloquant sur chaque PR, code global et code ajouté par la PR | M1, M4–M7 |
| `ArchitectureTest` (aucun cycle) dans « Tests unitaires », obligatoire | `backend/src/test/.../architecture/` (Ghaya) | M3 |
| `ImpersonationAuditIT` et `AuditJournalIT` dans « Tests d'intégration », obligatoire | `backend/src/test/.../it/` (Ghaya) | S3, S4 |
| « Audit des endpoints (M1) » : refuse un endpoint sensible sans audit, obligatoire | `.github/workflows/ci.yml` (Ghaya) | S3 |

## 6. Pré-mesure Sécurité (23/12/2026) — essai de la chaîne avant `v1-final`

Essai de `ETAPES=securite scripts/analyse.sh <révision> <dossier>` pour vérifier la chaîne. **Ce ne sont pas
les valeurs finales**, et ces rapports ne sont pas versionnés : les valeurs « après » viendront de `v1-final`.

| Indicateur | `v0-baseline` rejoué (contrôle) | Branche `feat/control-securite-malek` (`develop` + corrections) |
|---|---|---|
| S1 : secrets ajoutés après `v0-baseline` | 0 (aucun commit) | **4** |
| Mot de passe de démo en clair (même `git grep` qu'en phase 2), hors tests | **5** fichiers (= phase 2 ✓) | **0** |
| S2 : routes de statut couvertes | **0/3** (= phase 2 ✓) | **3/3** |
| CVE critiques Trivy (même jour) | 15, dont 0 acceptée | 5 alertes / 4 CVE, **toutes acceptées** et justifiées |
| npm audit critiques (`backend` / `frontend-public` / `backoffice-admin`) | 1 / 1 / 7 | **0 / 0 / 0** |

Le contrôle sur `v0-baseline` redonne les valeurs de la phase 2 : la chaîne mesure de la même façon.

**Les 4 secrets de S1** sont des copies du **même** mot de passe de démonstration que celui déjà présent à
`v0-baseline` (pas une nouvelle valeur) : valeur par défaut dans `application.properties` et `DatabaseSeeder`
(01/12), citation dans le rapport de phase 2 (06/12), script `run-chaima.sh` (07/12). Toutes sont **antérieures**
au contrôle Gitleaks bloquant de la CI et **retirées** du code depuis (PR #22, #32 ; C2 = 0). Elles restent dans
l'historique : d'où le changement du mot de passe de démonstration sur les postes de l'équipe (le *staging*, temporaire, n'a pas de compte de démonstration).
Depuis la mise en place du contrôle bloquant, **0** secret ajouté.

**La re-mesure a trouvé et corrigé 2 dérives** (rôle de la phase Control) : une CVE critique publiée après
la phase 4 dans le pilote `mongodb` du script de seed, que le contrôle npm de la CI ne couvrait pas
(corrigée, `backend` ajouté au contrôle), et l'utilisateur non-root des images frontend, invisible pour Trivy
(`USER 101` explicite).
