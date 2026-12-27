# Protocole d'évaluation d'usage — Campagne finale (n = 15 participants) — Tâche C5

> **Séparation des campagnes** : ce protocole concerne uniquement la campagne finale de **15 participants** (ligne 18 du plan d'action), exécutée en local depuis les sources `v1-final` (`a1442b4`) sans Docker.
> Ses résultats doivent **rester strictement séparés** de la collecte exploratoire initiale de 5 répondants ([tableau-depouillement.md](../questionnaire/tableau-depouillement.md) et `docs/questionnaire/reponses.xlsx`).

## 1. Objectifs et seuils cibles

| Indicateur | Valeur v0 (exploratoire, n = 5) | Cible C5 (campagne finale, n = 15) |
| --- | ---: | ---: |
| Taux de réussite global (étapes réalisées sans aide) | 11/20 (55 %) | **≥ 60 %** |
| Taux de blocage global | 9/20 (45 %) | **≤ 20 %** |
| Score SUS moyen | 77,0 / 100 | **≥ 68 / 100** |
| Confiance (U5) : données protégées / comptes vérifiés / saisies conservées | 3,60 / 3,20 / 4,20 (/ 5) | **≥ 4,0 / 5 chacun** |
| Durée médiane par étape | 2,0–3,0 min (moy. exploratoire : 1,5–3,33 min) | **≤ 3 min (180 s) par étape** (A1–A4 et B1–B4) |
| Effectif minimal pour verdict | n = 5 (exploratoire) | **n = 15 participants distincts** (sinon `échantillon incomplet (n/15)`) |
| Réponses vides | 3 cellules vides (R1, A2–A4) | **0 réponse vide** |

## 2. Prérequis avant chaque session

1. L'application est lancée **en local sans Docker** sur le poste de test, depuis les sources **`v1-final` (commit `a1442b4`)** sans modification de code :
   - interface web : `http://localhost:5173` ;
   - API REST : `http://localhost:8080/api` ;
   - base de données MongoDB locale : `rhconnect_campagne`.
2. Le script `scripts/seed-staging.mjs` (branche `feature/donnees-staging`, non fusionnée dans `develop` ni dans `v1-final`) se lance depuis une copie séparée (`git worktree`), **sans changer la branche de l'application**. La version de référence utilisée pour la campagne correspond au commit `f595887` (`f595887e40ec3fa687ae434a33facabc8fb5feb7`) :
   ```bash
   git worktree add ../seed-staging feature/donnees-staging
   cd ../seed-staging
   SEED_PASSWORD="<mot-de-passe>" API_URL="http://localhost:8080/api" SEED_ADMIN_EMAIL="<email-admin>" node scripts/seed-staging.mjs
   ```
   Variables utilisées (aucune valeur secrète n'est stockée dans le dépôt) :
   - `SEED_PASSWORD` *(obligatoire)* : mot de passe utilisé pour les comptes de test du script ;
   - `API_URL` *(optionnelle, défaut `http://localhost:8080/api`)* : URL de l'API locale ;
   - `SEED_ADMIN_EMAIL` *(optionnelle, défaut `admin@rhconnect.tn`)* : compte administrateur utilisé pour valider l'entreprise et réinitialiser les statuts.

   Il garantit :
   - 1 entreprise validée (`staging-entreprise@rhconnect.tn`, `verifiedStatus = VALIDE`) ;
   - 1 offre PFE active (`Stage PFE - Développeur Fullstack (React / Spring Boot)`) ;
   - 1 offre existante active (`Ingénieur Backend Java / Spring Boot (Staging)`) ;
   - 1 candidature vérifiée (`VERIFIE`) visible côté entreprise.
3. Un chronomètre est prêt (déclenché à la lecture de la consigne, arrêté dès que la tâche est terminée ou abandonnée).
4. L'observateur dispose de la fiche de consentement ([consentement.md](consentement.md)) et de la fiche [fiche-resultats-modele.md](fiche-resultats-modele.md) (une copie par participant, anonymisée `P01` à `P15`).
5. Le fichier `cv.pdf` (hors dépôt, sans données réelles) est disponible sur le poste du participant avant la session.

### Remise en état entre deux participants

1. Déconnecter le compte précédent du navigateur (ou ouvrir une nouvelle fenêtre de navigation privée) afin qu'aucune session ne reste active.
2. Après chaque session **B** (et **avant** de relancer `seed-staging.mjs`), restaurer le titre et la description d'origine de l'offre « Ingénieur Backend Java / Spring Boot (Staging) », puis relancer `seed-staging.mjs`. En pratique, cette étape est exécutée via le script local **`reset-entre-sessions.mjs` (hors dépôt)**, qui ne supprime aucune donnée :
   - lit `SEED_PASSWORD` depuis le fichier local `.env.staging-campagne` (hors dépôt, jamais affiché) ;
   - se connecte à `http://localhost:8080/api` avec le compte entreprise de référence (`staging-entreprise@rhconnect.tn`) ;
   - envoie une mise à jour (`PUT /offers/{id}`) sur l'identifiant de l'offre dans `rhconnect_campagne` (qui dépend de la base et est surchargeable par `EXISTING_OFFER_ID`) pour restaurer son titre, sa description et ses champs d'origine (`competencesRequises`, `niveauExperience`, `typeContrat`, `localisation`, `salaireMin`, `salaireMax`, `matchingTags`, `dateExpiration` à +90 jours) ;
   - relance ensuite `seed-staging.mjs` (copie locale identique au commit `f595887`) sur `http://localhost:8080/api`, qui vérifie que l'entreprise reste validée (`VALIDE`), que les deux offres de référence sont actives (`ACTIVE`) et remet la candidature de référence sur cette offre au statut `VERIFIE` (notamment après le scénario B4).
3. Pour le parcours candidat, chaque participant utilise une adresse email de test distincte lors de l'inscription (A1). Les offres créées en B2 et les comptes créés en A1 ne sont pas supprimés et restent dans la base `rhconnect_campagne` (voir section 7).

## 3. Règles d'animation et de collecte

- **Aucune donnée personnelle sensible** : utiliser uniquement des identifiants anonymisés (`P01` à `P15`). Ne pas enregistrer de mots de passe ni de vraies données bancaires/personnelles.
- **Échantillon cible** : 15 participants (ex. 8 candidats et 7 entreprises, ou répartition équilibrée documentée dans le tableau de dépouillement).
- **Observation neutre** : l'observateur **n'aide pas** et ne guide pas vers les boutons. Il intervient uniquement si le participant est totalement bloqué et décide d'abandonner (l'étape est alors notée `reussi = NON`, `bloque = OUI`).
- **Chronomètre** : la durée est mesurée en **secondes entières** (`duree_sec > 0`) du début de la consigne jusqu'à l'aboutissement ou l'abandon.
- **Aucune réponse vide** : chaque participant doit renseigner :
  - les **4 étapes** de son rôle (`reussi`, `bloque`, `duree_sec`, `aisance_1_7`) ;
  - les **10 items** du questionnaire SUS (`1` à `5`) ;
  - les **3 questions de confiance U5** (`1` à `5`).
  Le script [calc-usage-staging.mjs](../../scripts/calc-usage-staging.mjs) rejette tout fichier contenant une cellule vide obligatoire ou hors plage.

## 4. Scénarios de test

### Parcours Candidat (A1 à A4)

| Code | Scénario | Consigne lue au participant | Critère de réussite |
| --- | --- | --- | --- |
| **A1** | Créer un compte | « Créez un nouveau compte candidat sur RHConnect avec un email de test et connectez-vous. » | Compte créé et accès à l'espace candidat confirmé |
| **A2** | Compléter le profil | « Renseignez vos informations personnelles (téléphone : +216 20 000 100), ajoutez au moins trois compétences et téléversez le CV PDF fourni afin que votre profil soit complet pour postuler. » | Profil sauvegardé avec prénom, nom, téléphone fictif fourni, au moins trois compétences et CV PDF fourni |
| **A3** | Trouver l'offre PFE | « Recherchez l'offre de stage PFE active correspondant à un profil développeur fullstack. » | L'offre `Stage PFE - Développeur Fullstack (React / Spring Boot)` est ouverte à l'écran |
| **A4** | Postuler et retrouver la candidature | « Postulez à cette offre de stage PFE, puis vérifiez que votre candidature apparaît bien dans votre liste de candidatures. » | Candidature soumise avec succès et visible dans « Mes candidatures » |

### Parcours Entreprise (B1 à B4)

| Code | Scénario | Consigne lue au participant | Critère de réussite |
| --- | --- | --- | --- |
| **B1** | Se connecter et vérifier l'entreprise | « Connectez-vous avec le compte entreprise fourni (`staging-entreprise@rhconnect.tn`) et vérifiez le statut de validation de votre entreprise. » | Connexion réussie et statut validé (RNE) repéré dans le profil |
| **B2** | Créer une offre | « Publiez une nouvelle offre de stage ou d'emploi depuis votre espace entreprise. » | Nouvelle offre créée et visible dans « Mes offres » |
| **B3** | Modifier une offre | « Modifiez une offre existante (`Ingénieur Backend Java / Spring Boot (Staging)`) et enregistrez les changements. » | Modification enregistrée et visible après rechargement |
| **B4** | Traiter une candidature | « Consultez la candidature vérifiée reçue et changez son statut (par exemple vers Entretien). » | Candidature consultée et transition de statut confirmée |

## 5. Questionnaire SUS (System Usability Scale)

Répondre à **toutes** les affirmations de **1 (Pas du tout d'accord)** à **5 (Tout à fait d'accord)**.
*Source standard : John Brooke (1996), « SUS: A quick and dirty usability scale ».*

| # | Affirmation | 1 | 2 | 3 | 4 | 5 |
| --- | --- | :-: | :-: | :-: | :-: | :-: |
| Q1 | Je pense que j'aimerais utiliser cette plateforme fréquemment. | ☐ | ☐ | ☐ | ☐ | ☐ |
| Q2 | J'ai trouvé cette plateforme inutilement complexe. | ☐ | ☐ | ☐ | ☐ | ☐ |
| Q3 | J'ai trouvé cette plateforme facile à utiliser. | ☐ | ☐ | ☐ | ☐ | ☐ |
| Q4 | Je pense que j'aurais besoin de l'aide d'un technicien pour utiliser cette plateforme. | ☐ | ☐ | ☐ | ☐ | ☐ |
| Q5 | J'ai trouvé que les différentes fonctions de la plateforme étaient bien intégrées. | ☐ | ☐ | ☐ | ☐ | ☐ |
| Q6 | J'ai trouvé qu'il y avait trop d'incohérences dans cette plateforme. | ☐ | ☐ | ☐ | ☐ | ☐ |
| Q7 | J'imagine que la plupart des gens apprendraient très vite à utiliser cette plateforme. | ☐ | ☐ | ☐ | ☐ | ☐ |
| Q8 | J'ai trouvé cette plateforme très lourde à utiliser. | ☐ | ☐ | ☐ | ☐ | ☐ |
| Q9 | Je me suis senti très en confiance en utilisant cette plateforme. | ☐ | ☐ | ☐ | ☐ | ☐ |
| Q10 | J'ai dû apprendre beaucoup de choses avant de pouvoir utiliser cette plateforme. | ☐ | ☐ | ☐ | ☐ | ☐ |

## 5b. Questions de confiance post-essai (U5)

Répondre à **toutes** les affirmations de **1 (Pas du tout d'accord)** à **5 (Tout à fait d'accord)** — intitulés exacts issus du questionnaire de phase 2 ([tableau-depouillement.md](../questionnaire/tableau-depouillement.md)).

| Code CSV | Affirmation exacte | 1 | 2 | 3 | 4 | 5 |
| --- | --- | :-: | :-: | :-: | :-: | :-: |
| `confiance_donnees_1_5` | Mes données personnelles sont protégées | ☐ | ☐ | ☐ | ☐ | ☐ |
| `confiance_verif_1_5` | Les comptes et les offres sont vérifiés | ☐ | ☐ | ☐ | ☐ | ☐ |
| `confiance_saisies_1_5` | Ce que j'ai saisi ou envoyé est conservé | ☐ | ☐ | ☐ | ☐ | ☐ |

## 6. Dépouillement après collecte

1. Saisir les 15 fiches complètes dans un fichier CSV respectant l'en-tête de [reponses-staging-modele.csv](reponses-staging-modele.csv) (ex. `docs/usage-staging/reponses-staging.csv`).
2. Exécuter le script de calcul :
   ```bash
   node scripts/calc-usage-staging.mjs docs/usage-staging/reponses-staging.csv
   ```
3. Reporter les résultats réels dans [tableau-depouillement-staging.md](tableau-depouillement-staging.md) sans regrouper avec les 5 premiers répondants.

## 7. Limites

- La consigne A2 a été précisée (trois compétences et un CV) et elle est la même pour tous les participants de la campagne. Si U1 augmente par rapport à l'état initial, cette hausse ne pourra pas être attribuée uniquement aux améliorations de l'application.
- La remise en état entre deux participants ne supprime aucune donnée : les offres créées en B2 et les comptes créés en A1 restent présents dans la base MongoDB locale `rhconnect_campagne` tout au long de la campagne. Les offres créées en B2 s'accumulant, la recherche A3 peut donc afficher davantage d'offres aux derniers participants.
- Le script local `reset-entre-sessions.mjs` utilisé entre deux sessions (et le fichier `.env.staging-campagne` contenant `SEED_PASSWORD`) sont rangés hors du dossier du dépôt ; cette remise en état automatisée n'est donc pas directement rejouable par une autre personne depuis le seul dépôt.
