# Qualité à l'utilisation — État initial descriptif (`v0-baseline`)

- **Périmètre :** Profils publics de `frontend-public` (Candidat : tâches A1–A4 ; Entreprise : tâches B1–B4). Le back-office interne (`backoffice-admin`) est hors périmètre questionnaire.
- **Auteure :** Chaima Hizaoui
- **Date de collecte :** 4 décembre 2026
- **Sources :**
  - Synthèse de dépouillement : [`docs/questionnaire/tableau-depouillement.md`](../../questionnaire/tableau-depouillement.md)
  - Données brutes : [`docs/questionnaire/reponses.xlsx`](../../questionnaire/reponses.xlsx)
  - Contrat qualité (référentiel des seuils) : [`docs/contrat-qualite.md`](../../contrat-qualite.md#L70-L112)
  - Export CSV associé : [`docs/mesures/v0/usage-v0.csv`](./usage-v0.csv)

> **Avertissement méthodologique (échantillon exploratoire) :** Cette collecte porte sur **`n = 5` répondants** (3 candidats, 2 entreprises, aucun administrateur) testant l'application en local. Il s'agit d'un **état initial descriptif** qui ne permet aucun test statistique concluant et **ne doit pas être confondu ni agrégé** avec la campagne formelle de **15 participants** (60 passages d'étapes) prévue en **Phase 4 sur *staging***.

---

## 1. Vérification des calculs et incohérences relevées

Un recalcul systématique à partir des 86 colonnes de `docs/questionnaire/reponses.xlsx` (lignes `R1` à `R5`) a été croisé avec `docs/questionnaire/tableau-depouillement.md`. Conformément à la règle méthodologique, **les écarts sont signalés ci-dessous sans modification silencieuse** :

1. **Score SUS (`77/100` dans le dépouillement vs `75,5/100` strict sans imputation sur `reponses.xlsx`) :**
   - Formule de Brooke (1996) : $\text{SUS} = 2{,}5 \times \left[\sum_{i \in \{1,3,5,7,9\}} (q_i - 1) + \sum_{i \in \{2,4,6,8,10\}} (5 - q_i)\right]$.
   - Pour **`R2`, `R3`, `R4`, `R5`** : les 10 items valent `[4, 2, 4, 2, 4, 2, 4, 2, 4, 2]` → impairs `5 × (4−1) = 15`, pairs `5 × (5−2) = 15`, somme `= 30`, soit **`75,0 / 100`** chacun (conforme au dépouillement).
   - Pour **`R1`** : l'item 1 (`[BM]`, *« Je voudrais utiliser ce système fréquemment »*) est **vide** dans `reponses.xlsx` (`[null, 1, 4, 1, 4, 1, 4, 1, 3, 1]`).
     - Calcul strict sur les 9 items renseignés (contribution `0` pour l'item manquant) : `(4−1)×3 + (3−1)×1 + (5−1)×5 = 31` → `31 × 2,5 =` **`77,5 / 100`** → moyenne globale = **`75,5 / 100`** (≠ `77`).
     - Le dépouillement retient **`85 / 100`** pour `R1` (ce qui suppose l'imputation implicite de l'item 1 à `4`, donnant `31 + 3 = 34`, `34 × 2,5 = 85`, d'où la moyenne **`77,0 / 100`**).
2. **Réussites des tâches (`11/20 = 55 %` dans le dépouillement vs `8/20 = 40 %` explicites dans `reponses.xlsx`) :**
   - Dans `reponses.xlsx`, le répondant **`R1`** (candidat) présente des cellules **vides** pour la réussite des étapes `A2` (`[AI]`), `A3` (`[AM]`) et `A4` (`[AQ]`), ainsi que pour le rôle (`[AA]`) et le premier critère d'importance (`[N]`), et des codes numériques (`96`, `100`, `104`, `4.0`) dans plusieurs champs textuels.
   - `reponses.xlsx` contient donc exactement **`8` `"Oui, seul(e)"`**, **`9` `"Non"`** et **`3` cellules vides (`R1` sur A2, A3, A4)** sur 20 passages.
   - `tableau-depouillement.md` comptabilise ces 3 cellules vides de `R1` comme des réussites (`3/3` A1, `3/3` A2, `1/3` A3, `2/3` A4, `2/2` B1, `0/2` B2–B4 → **`11/20 = 55 %`**), ce qui est cohérent avec les notes d'aisance élevées de `R1` (`7`, `7`, `6` sur 7) et son absence d'erreur signalée (`Non`), mais constitue un écart formel par rapport aux cellules brutes.
3. **Moyennes vs médianes des durées :** `tableau-depouillement.md` rapporte la **moyenne** des durées par étape, tandis que le critère de seuil du projet porte sur la **médiane**. Les deux valeurs sont fournies ci-dessous.
4. **Effectif du critère d'importance 1 :** `tableau-depouillement.md` indique « Chaque moyenne repose sur 5 réponses », alors que le critère 1 (*« Je peux faire tout ce que je suis venu faire »*) n'a que **4** réponses (`R1` est vide ; moyenne `5,00/5` sur `n=4`).

---

## 2. Résultats détaillés par tâche (Efficacité & Efficience)

| Tâche | Profil (`n`) | Réussite (`tableau-depouillement`) | Réussite brute (`reponses.xlsx`) | Taux blocage (dépouill.) | Durée moy. (min) | Durée méd. (min) | Aisance moy. / méd. (1–7) | Statut vs seuils (réussite ≥ 70 %, durée méd. ≤ 3 min [≤ 2 min pour A1 ; plafond d'alerte 5 min], blocage ≤ 20 %) |
|---|---:|---:|---:|---:|---:|---:|---:|---|
| **A1** — Créer un compte | Candidat (`3`) | `3/3` (**100 %**) | `3/3` | `0 %` | `2,33` | `2,0` | `6,00` / `6,0` | Conforme (médiane `2,0 min` à la limite du seuil `≤ 2 min`) |
| **A2** — Compléter le profil | Candidat (`3`) | `3/3` (**100 %**) | `2/3` (`1` vide) | `0 %` | `2,67` | `3,0` | `5,33` / `5,0` | Conforme (dépouill. ; médiane `3,0 min` à la limite du seuil `≤ 3 min`) |
| **A3** — Trouver l'offre PFE | Candidat (`3`) | `1/3` (**33 %**) | `0/3` (`1` vide, `2` Non) | **66,7 %** | `2,00` | `2,0` | `3,67` / `2,0` | **Non conforme** (échec/blocage ; durée méd. conforme `≤ 3 min`) |
| **A4** — Postuler et retrouver | Candidat (`3`) | `2/3` (**67 %**) | `1/3` (`1` vide, `1` Non) | **33,3 %** | `3,33` | `3,0` | `4,33` / `5,0` | **Non conforme** (`< 70 %`, blocage `> 20 %` ; durée méd. `3,0 min` ≤ `3 min`, 1 passage au plafond `5 min`) |
| **B1** — Connexion & vérif. RNE | Entreprise (`2`) | `2/2` (**100 %**) | `2/2` | `0 %` | `2,50` | `2,5` | `5,50` / `5,5` | Conforme |
| **B2** — Créer une offre | Entreprise (`2`) | `0/2` (**0 %**) | `0/2` (`2` Non) | **100 %** | `2,00` | `2,0` | `2,00` / `2,0` | **Non conforme** (verrou RNE ; durée méd. `≤ 3 min`) |
| **B3** — Modifier une offre | Entreprise (`2`) | `0/2` (**0 %**) | `0/2` (`2` Non) | **100 %** | `1,50` | `1,5` | `2,00` / `2,0` | **Non conforme** (aucune offre ; durée méd. `≤ 3 min`) |
| **B4** — Traiter une candidature | Entreprise (`2`) | `0/2` (**0 %**) | `0/2` (`2` Non) | **100 %** | `1,50` | `1,5` | `2,00` / `2,0` | **Non conforme** (0 candidature ; durée méd. `≤ 3 min`) |
| **Global (tous passages)** | **5 répondants (`20`)** | **`11/20` (55 %)** | `8/20` (`40 %`, `3` vides) | **`9/20` (45 %)** | `2,17` | `2,0` | `3,85` / `3,5` | **Non conforme** (seuil global ≥ 60 %, blocage ≤ 20 % ; durée méd. `≤ 3 min`) |

- **Sous-totaux par profil (dépouillement) :** Candidats `9/12` (**75 %**), Entreprises `2/8` (**25 %**, dont `0/6` sur B2–B4).
- **Durées :** toutes les étapes respectent le seuil de médiane `≤ 3 min` (`≤ 2 min` pour `A1`), sans dépassement du plafond d'alerte de `5 min` (`médianes` de `1,5` à `3,0 min` ; `A1 = 2,0 min`, `A2 = 3,0 min`, `A4 = 3,0 min` avec un passage individuel atteignant `5 min`). Toutefois, les durées faibles de `B2–B4` (`1,5` à `2,0 min`) reflètent des **abandons rapides sur blocage** plutôt qu'une exécution réussie.
- **Erreurs déclarées :** **`4/5` répondants (80 %)** (`R2, R3, R4, R5`) ont signalé un blocage ou comportement inattendu (absence d'offre PFE active, publication verrouillée par la vérification RNE, absence d'offre à modifier et absence de candidature reçue).

---

## 3. Score SUS et grille satisfaction vs importance (Satisfaction)

### 3.1 Score SUS (Brooke 1996)
- **Valeurs individuelles (dépouillement) :** `85, 75, 75, 75, 75` → moyenne **`77,0 / 100`** (médiane `75,0`).
- **Valeurs brutes strictes (`reponses.xlsx`) :** `77,5* (item 1 manquant), 75, 75, 75, 75` → moyenne **`75,5 / 100`** (médiane `75,0`).
- **Comparaison au seuil (`SUS ≥ 68`) :** **conforme** dans les deux cas (`77,0 ≥ 68` et `75,5 ≥ 68`). Toutefois, ce score élevé contraste avec les `45 %` de blocages et les `3,40/5` de satisfaction fonctionnelle : les répondants ont évalué positivement l'ergonomie visuelle générale (`R2..R5` donnent `4` aux items positifs et `2` aux items négatifs) malgré l'impossibilité de terminer le scénario métier.

### 3.2 Importance pré-essai et satisfaction post-essai

> Note : selon `docs/questionnaire/tableau-depouillement.md` et `docs/contrat-qualite.md`, l'importance pré-essai et la satisfaction post-essai mesurent deux notions distinctes et ne sont pas soustraites. Les moyennes d'importance (`1–5`) servent à prioriser les attentes, et les moyennes de satisfaction post-essai sont évaluées par rapport au seuil cible `≥ 4,0/5`.

| Critère | Importance moy. (1–5) | Satisfaction moy. (1–5) | Seuil contrat qualité (`Sat. ≥ 4,0/5`) | Statut |
|---|---:|---:|---:|---|
| Je peux faire tout ce que je suis venu faire | `5,00` (`n=4`) | `3,40` (`n=5`) | ≥ 4,0 | **Non conforme** (blocages A3, B2–B4) |
| Les pages s'affichent vite | `5,00` | `4,20` | ≥ 4,0 | **Conforme** |
| Les textes et les boutons sont clairs | `4,80` | `4,20` | ≥ 4,0 | **Conforme** |
| L'affichage est lisible sur mon appareil | `4,80` | `4,20` | ≥ 4,0 | **Conforme** |
| L'application fonctionne sans erreur ni blocage | `5,00` | `3,40` | ≥ 4,0 | **Non conforme** (`4/5` en erreur) |
| Ce que j'ai saisi ou envoyé est conservé | `5,00` | `4,20` | ≥ 4,0 | **Conforme** |
| Mes données personnelles sont protégées | `5,00` | `3,60` | ≥ 4,0 | **Non conforme** (`R1` note `2/5`) |
| Les comptes et les offres sont vérifiés | `5,00` | `3,20` | ≥ 4,0 | **Non conforme** (critère le plus bas) |

---

## 4. Tableau normé des métriques (Qualité à l'utilisation)

| Famille (ISO/IEC 25010 / 25019) | Métrique | Valeur exacte | Outil (version) | Commande / source exacte | Interprétation |
|---|---|---|---|---|---|
| Qualité à l'utilisation — Efficacité | Réussite globale sans aide | `11/20` (**55 %**) selon dépouillement ; `8/20` (`40 %`, `3` vides) en brut `reponses.xlsx` | Google Forms + Excel (`reponses.xlsx`) | Dépouillement manuel (`tableau-depouillement.md`) + script d'extraction XML Node `v24.21.0` | En dessous du seuil plancher (`≥ 60 %`). L'échec vient du jeu de données initial (aucune offre PFE active côté candidat, blocage RNE et absence de données côté entreprise). |
| Qualité à l'utilisation — Efficacité | Réussite par tâche | `A1` `100 %`, `A2` `100 %`, `A3` `33 %`, `A4` `67 %`, `B1` `100 %`, `B2–B4` `0 %` | Google Forms + Excel (`reponses.xlsx`) | Idem (`n=3` candidats, `n=2` entreprises) | Seules `A1`, `A2` et `B1` atteignent le seuil `≥ 70 %` ; `A3`, `A4` et `B2–B4` échouent principalement par manque de préconditions métier. |
| Qualité à l'utilisation — Efficacité | Taux de blocage & erreurs | Blocage : `9/20` (**45 %**) ; Erreurs déclarées : `4/5` (**80 %**) | Google Forms (`reponses.xlsx`) | Comptage des échecs/blocages sur 20 passages et colonne `[CE]` | Dépasse fortement le seuil `≤ 20 %` de blocages. La majorité des utilisateurs (`80 %`) perçoivent ces blocages comme des anomalies fonctionnelles. |
| Qualité à l'utilisation — Efficience | Durée par étape (médiane / moyenne) | Médianes : `1,5` à `3,0 min` (global `2,0 min` ; `A1 = 2,0 min`) ; Moyennes : `1,50` à `3,33 min` | Chronomètre observateur + Google Forms | Colonnes `[AF,AJ,AN,AR,AX,BB,BF,BJ]` de `reponses.xlsx` | Toutes les médianes respectent le seuil `≤ 3 min` (`≤ 2 min` pour `A1`), sans dépasser le plafond d'alerte de `5 min` (`A1`, `A2` et `A4` atteignent la borne exacte du seuil). Non probant pour `B2–B4` où les testeurs abandonnent vite face au verrou RNE / données vides. |
| Qualité à l'utilisation — Satisfaction (Utilité) | Score SUS (Brooke 1996) | **`77,0 / 100`** (`85, 75, 75, 75, 75` dans dépouillement) ; **`75,5 / 100`** sans imputation de l'item 1 manquant de `R1` | Questionnaire SUS 10 items (`reponses.xlsx`) | Formule Brooke (1996) sur colonnes `[BM..BV]` | Au-dessus du seuil `≥ 68`, traduisant une prise en main jugée intuitive malgré les blocages de données. |
| Qualité à l'utilisation — Satisfaction (Confiance & Confort) | Satisfaction post-essai (`1–5`) et importance (`1–5`) | Satisfaction : `4,20` (vitesse, clarté, lisibilité, conservation), `3,60` (données), `3,40` (accomplissement, sans erreur), `3,20` (vérification) ; Importance : `4,80–5,00` | Google Forms (`reponses.xlsx`) | Colonnes `[N..U]` et `[BW..CD]` | Confort perçu conforme (`4,20/5 ≥ 4,0`), mais déficit marqué sur la confiance (`3,20` vérification comptes/offres, `3,60` données) et l'accomplissement (`3,40`), tous jugés indispensables (`5,00/5`). |

---

## 5. Limites et distinction Phase 2 vs Phase 4

1. **Effectif exploratoire (`n = 5`) :** aucune inférence statistique n'est possible ; `4` répondants (`R2..R5`) ont des profils de réponses très homogènes et `R1` comporte des champs manquants/artefacts.
2. **Biais d'environnement et de jeu de données :** les tests ont été menés en local sans amorçage spécifique des scénarios (pas d'offre PFE active pour `A3/A4`, entreprise non validée RNE pour `B2`, aucune offre/candidature pour `B3/B4`).
3. **Séparation stricte avec la Phase 4 :** la mesure formelle sur *staging* auprès de **15 participants** (`60` passages) sera réalisée en Phase 4 avec un script de *seed* dédié et restera séparée de cet état initial descriptif.
