# Tableau de dépouillement — Campagne staging (n = 15, tâche C5)

> **Important** : ce tableau est strictement séparé des 5 premiers répondants exploratoires ([docs/questionnaire/tableau-depouillement.md](../questionnaire/tableau-depouillement.md)).
> Calculs produits avec `node scripts/calc-usage-staging.mjs docs/usage-staging/reponses-staging.csv` à partir des 5 sessions réelles (`P01` à `P05`). **Échantillon incomplet (5/15) : aucun verdict n'est prononcé.**

## 1. Périmètre de la campagne

- **Statut** : `échantillon incomplet (5/15)` — **aucun verdict**
- **Participants attendus** : `15` (actuellement : `5`)
- **Candidats** : `3` (`P01`, `P03`, `P05`)
- **Entreprises** : `2` (`P02`, `P04`)
- **Date de collecte** : `2026-12-27`
- **Fichier source CSV** : `docs/usage-staging/reponses-staging.csv` (20 lignes d'étapes, 0 cellule obligatoire vide)

## 2. Synthèse globale vs v0 et cibles

| Indicateur | v0 (exploratoire, n = 5) | Cible C5 | Résultat campagne (`n = 5`) | Statut |
| --- | ---: | ---: | ---: | :---: |
| Taux de réussite global (U1) | 11/20 (55 %) | ≥ 60 % | **19/20 (95 %)** | échantillon incomplet (5/15) |
| Passages bloqués ou aidés (U2) | 9/20 (45 %) | ≤ 20 % | **1/20 (5 %)** : 1 aidé (P03 A1), 0 bloqué | échantillon incomplet (5/15) |
| Durée médiane globale / par étape (U3) | 2,0–3,0 min (moy. : 1,5–3,33 min) | ≤ 3 min (180 s) / étape | **60 s (1 min)** globale (médiane des 11 chronométrées : **40 s**) | échantillon incomplet (5/15) |
| Score SUS moyen (U4) | 77,0 / 100 | ≥ 68 / 100 | **94,5 / 100** | échantillon incomplet (5/15) |
| Score SUS médian | 75,0 / 100 | ≥ 68 / 100 | **95,0 / 100** | échantillon incomplet (5/15) |
| Confiance (U5) : Mes données personnelles sont protégées | 3,60 / 5 | ≥ 4,0 / 5 | **3,6 / 5** | échantillon incomplet (5/15) |
| Confiance (U5) : Les comptes et les offres sont vérifiés | 3,20 / 5 | ≥ 4,0 / 5 | **4,8 / 5** | échantillon incomplet (5/15) |
| Confiance (U5) : Ce que j'ai saisi ou envoyé est conservé | 4,20 / 5 | ≥ 4,0 / 5 | **5,0 / 5** | échantillon incomplet (5/15) |
| Effectif minimal | 5 (exploratoire) | 15 participants distincts | **5/15** | échantillon incomplet (5/15) |
| Cellules obligatoires vides | 3 (R1, A2–A4) | 0 | **0** | échantillon incomplet (5/15) |

## 3. Détail par étape (A1–A4 et B1–B4)

| Étape | n | Réussite sans aide | Blocages | Durée médiane | Verdict durée (≤ 3 min) | Aisance moyenne (1–7) | Blocage / constat principal observé |
| --- | ---: | ---: | ---: | ---: | :---: | ---: | --- |
| **A1** — créer un compte | 3 | 2/3 (67 %) | 0/3 (0 %) | 60 s (1 min) | échantillon incomplet (5/15) | 6,33 / 7 | P03 : mot de passe refusé (« Validation échouée »), aidé par l'observatrice pour le symbole ; essais refusés non comptés dans la durée (2e passage) |
| **A2** — compléter le profil | 3 | 3/3 (100 %) | 0/3 (0 %) | 60 s (1 min) | échantillon incomplet (5/15) | 7 / 7 | P03 : compétences perdues, sans avertissement, en quittant la page Profil sans enregistrer (enregistrées plus tard, juste avant la candidature) |
| **A3** — trouver l'offre PFE | 3 | 3/3 (100 %) | 0/3 (0 %) | 60 s (1 min) | échantillon incomplet (5/15) | 7 / 7 | RAS |
| **A4** — postuler et retrouver la candidature | 3 | 3/3 (100 %) | 0/3 (0 %) | 46 s (0,77 min) | échantillon incomplet (5/15) | 6,67 / 7 | RAS |
| **B1** — se connecter et vérifier l'entreprise | 2 | 2/2 (100 %) | 0/2 (0 %) | 42,5 s (0,71 min) | échantillon incomplet (5/15) | 7 / 7 | RAS |
| **B2** — créer une offre | 2 | 2/2 (100 %) | 0/2 (0 %) | 67,5 s (1,13 min) | échantillon incomplet (5/15) | 7 / 7 | RAS |
| **B3** — modifier une offre | 2 | 2/2 (100 %) | 0/2 (0 %) | 44 s (0,73 min) | échantillon incomplet (5/15) | 7 / 7 | RAS |
| **B4** — traiter une candidature | 2 | 2/2 (100 %) | 0/2 (0 %) | 35 s (0,58 min) | échantillon incomplet (5/15) | 7 / 7 | RAS |

## 4. Scores SUS individuels (P01 à P15)

| Participant | Rôle | Q1–Q10 complets | Score SUS (/100) | Origine des durées |
| --- | :---: | :---: | ---: | --- |
| P01 | CANDIDAT | Oui | 92,5 | Estimées (A1–A4 : 60 s, non chronométrées) |
| P02 | ENTREPRISE | Oui | 97,5 | Estimées (B1–B4 : 60 s, non chronométrées) |
| P03 | CANDIDAT | Oui | 95,0 | Chronométrées au 2e passage (27/12, 12:04–12:09) |
| P04 | ENTREPRISE | Oui | 95,0 | Chronométrées au 1er passage (25 / 75 / 28 / 10 s) |
| P05 | CANDIDAT | Oui | 92,5 | A1 (120 s), A3 (60 s), A4 (40 s) chronométrées ; A2 (60 s) estimée |
| P06–P15 | En attente | — | — | — |

## 5. Qualité des durées et constats qualitatifs

- **Répartition des 20 durées** :
  - **Estimées (9/20)** : `P01` (A1–A4, 60 s = borne haute/estimation), `P02` (B1–B4, 60 s = borne haute/estimation), `P05` A2 (60 s ≈ 1 min).
  - **Chronométrées au 1er passage (7/20)** : `P04` (B1–B4 : 25 s, 75 s, 28 s, 10 s) et `P05` (A1 : 120 s, A3 : 60 s, A4 : 40 s).
  - **Chronométrées au 2e passage (4/20)** : `P03` (A1 : 27 s, A2 : 47 s, A3 : 23 s, A4 : 46 s). Les durées du second passage peuvent être plus courtes qu'à la première utilisation ; l'aisance, le SUS et la confiance de `P03` proviennent de la 1re session.
  - **Médiane** : résultat global conservé à **60 s** (20 durées) ; la médiane des **11 durées chronométrées** (2e passage de `P03` compris : `10, 23, 25, 27, 28, 40, 46, 47, 60, 75, 120`) est de **40 s**.
- **Constats relevés sur `P03`** :
  - Précision de l'observatrice : la réussite et le blocage de A2 à A4 viennent de la 1re session (même résultat au 2e passage) ; en A1, la personne a été aidée pour le symbole du mot de passe, d'où réussi = NON (aisance 5). Cette aide est un **écart au protocole**, qui prévoit qu'aucune aide n'est donnée pendant les tâches. U2 = 5 % compte ce passage aidé ; le script `calc-usage-staging.mjs` n'affiche que les blocages (0 %). Les durées de P03 viennent toutes du 2e passage.
  1. **A1 (mot de passe)** : le message « Validation échouée » refuse le symbole choisi ; la personne a été aidée pour le symbole (passage aidé), et les essais refusés ne sont pas comptés dans la durée du second passage.
  2. **A2 (compétences)** : les compétences sélectionnées sont perdues, sans avertissement, si l'utilisateur quitte la page Profil sans enregistrer (suggestion du participant : enregistrement automatique avant de quitter la page).
- **Suggestions libres** : « plus d'offres » (`P01`), enregistrement automatique des compétences (`P03`).
- **Points forts relevés** : parcours jugé fluide, clair et cohérent (`P01`, `P02`, `P03`, `P04`).
- **Inspection assistée par IA** (complément, sans participant) : voir [`inspection-ia.md`](inspection-ia.md).
- **Décision / verdict** : **aucun verdict** — `échantillon incomplet (5/15)`.
