# Modèle de fiche de résultats — Campagne staging (C5)

> Dupliquer ce modèle pour chaque participant réel (`P01` à `P15`).
> **Aucune réponse vide autorisée.** Ce modèle ne contient aucune donnée fictive.

## 1. Identification de la session

- **Identifiant anonymisé** : `P__` (ex. `P01`)
- **Date** : `____-__-__`
- **Environnement testé** : `Staging`
- **Rôle attribué** : `☐ CANDIDAT (A1–A4)` / `☐ ENTREPRISE (B1–B4)`
- **Appareil** : `☐ Ordinateur` / `☐ Mobile` / `☐ Tablette`
- **Navigateur** : `________________`
- **Observateur** : `________________`

## 2. Observation chronométrée des 4 étapes

> Remplir **A1–A4** pour un candidat **ou** **B1–B4** pour une entreprise.
> Échelle d'aisance : `1` (très difficile) à `7` (très facile).

| Étape | Réussi sans aide (`OUI`/`NON`) | Bloqué (`OUI`/`NON`) | Durée (secondes) | Aisance (1–7) | Observation / blocage constaté |
| --- | :---: | :---: | :---: | :---: | --- |
| **A1** (ou **B1**) | | | | | |
| **A2** (ou **B2**) | | | | | |
| **A3** (ou **B3**) | | | | | |
| **A4** (ou **B4**) | | | | | |

## 3. Questionnaire SUS (10 items obligatoires)

> Échelle : `1` = Pas du tout d'accord · `5` = Tout à fait d'accord.

| Item | Question | Score (1–5) |
| --- | --- | :---: |
| **Q1** | Je pense que j'aimerais utiliser cette plateforme fréquemment. | |
| **Q2** | J'ai trouvé cette plateforme inutilement complexe. | |
| **Q3** | J'ai trouvé cette plateforme facile à utiliser. | |
| **Q4** | Je pense que j'aurais besoin de l'aide d'un technicien pour utiliser cette plateforme. | |
| **Q5** | J'ai trouvé que les différentes fonctions de la plateforme étaient bien intégrées. | |
| **Q6** | J'ai trouvé qu'il y avait trop d'incohérences dans cette plateforme. | |
| **Q7** | J'imagine que la plupart des gens apprendraient très vite à utiliser cette plateforme. | |
| **Q8** | J'ai trouvé cette plateforme très lourde à utiliser. | |
| **Q9** | Je me suis senti très en confiance en utilisant cette plateforme. | |
| **Q10** | J'ai dû apprendre beaucoup de choses avant de pouvoir utiliser cette plateforme. | |

## 4. Questions de confiance post-essai (U5, 3 items obligatoires)

> Échelle : `1` = Pas du tout d'accord · `5` = Tout à fait d'accord.

| Code CSV | Affirmation | Score (1–5) |
| --- | --- | :---: |
| `confiance_donnees_1_5` | Mes données personnelles sont protégées | |
| `confiance_verif_1_5` | Les comptes et les offres sont vérifiés | |
| `confiance_saisies_1_5` | Ce que j'ai saisi ou envoyé est conservé | |

## 5. Commentaire libre post-test

- **Ce qui a bien fonctionné** :
- **Difficulté principale rencontrée** :
- **Suggestion d'amélioration** :

## 6. Contrôle de complétude avant saisie CSV

- [ ] Consentement éclairé confirmé ([consentement.md](consentement.md))
- [ ] Identifiant, date, rôle et appareil renseignés
- [ ] Les 4 étapes du rôle ont `reussi`, `bloque`, `duree_sec > 0` et `aisance_1_7`
- [ ] Les 10 items SUS (`Q1` à `Q10`) sont tous renseignés entre `1` et `5`
- [ ] Les 3 items de confiance U5 sont tous renseignés entre `1` et `5`
- [ ] Aucun mot de passe ni donnée personnelle réelle n'apparaît dans la fiche
