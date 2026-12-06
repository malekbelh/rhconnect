# Dépouillement du questionnaire RHConnect

## Périmètre

- **Réponses collectées :** 5
- **Candidats :** 3
- **Entreprises :** 2
- **Date de collecte :** 4 décembre 2026
- **Source brute :** `docs/questionnaire/reponses.xlsx`
- **Rôle retenu :** choix libre du testeur

Les répondants sont des étudiants placés en situation. Chaque testeur a réalisé le parcours correspondant au rôle qu'il a choisi.
Cette collecte exploratoire sur l'application locale ne comprend aucun administrateur ; elle ne constitue pas la mesure finale prévue sur staging auprès de 15 participants. Les résultats des deux campagnes ne doivent pas être regroupés.
Les gênes déclarées concernent les plateformes de recrutement en général ; les blocages listés dans les scénarios concernent RHConnect. Les durées ci-dessous sont des moyennes exploratoires, pas les médianes par étape du protocole final.

## Score SUS exploratoire

Les cinq scores SUS individuels sont : 85, 75, 75, 75 et 75.

- **Score SUS moyen :** 77/100

## Réussite des étapes

| Étape                                      | Réussite sans aide | Durée moyenne | Blocage principal                                   |
| ------------------------------------------ | -----------------: | ------------: | --------------------------------------------------- |
| A1 — créer un compte                       |        3/3 — 100 % |      2,33 min | Aucun blocage majeur                                |
| A2 — compléter le profil                   |        3/3 — 100 % |      2,67 min | CV restant à ajouter                                |
| A3 — trouver l'offre PFE                   |         1/3 — 33 % |      2,00 min | Aucune offre PFE active disponible                  |
| A4 — postuler et retrouver la candidature  |         2/3 — 67 % |      3,33 min | Recherche ou candidature impossible sans offre      |
| B1 — se connecter et vérifier l'entreprise |        2/2 — 100 % |      2,50 min | Vérification RNE comprise                           |
| B2 — créer une offre                       |          0/2 — 0 % |      2,00 min | Publication verrouillée pendant la vérification RNE |
| B3 — modifier une offre                    |          0/2 — 0 % |      1,50 min | Aucune offre existante à modifier                   |
| B4 — traiter une candidature               |          0/2 — 0 % |      1,50 min | Aucune candidature reçue                            |

## Importance avant l'essai et satisfaction après

| Critère                                         | Importance moyenne avant (1–5) | Satisfaction moyenne après (1–5) |
| ----------------------------------------------- | -----------------------------: | -------------------------------: |
| Je peux faire tout ce que je suis venu faire    |                           5,00 |                             3,40 |
| Les pages s'affichent vite                      |                           5,00 |                             4,20 |
| Les textes et les boutons sont clairs           |                           4,80 |                             4,20 |
| L'affichage est lisible sur mon appareil        |                           4,80 |                             4,20 |
| L'application fonctionne sans erreur ni blocage |                           5,00 |                             3,40 |
| Ce que j'ai saisi ou envoyé est conservé        |                           5,00 |                             4,20 |
| Mes données personnelles sont protégées         |                           5,00 |                             3,60 |
| Les comptes et les offres sont vérifiés         |                           5,00 |                             3,20 |

Chaque moyenne repose sur 5 réponses. L'importance pré-test et la satisfaction post-test sont deux notions différentes : leur soustraction n'est pas interprétée comme un écart attente/constat. La campagne finale sur staging utilisera la même échelle d'aisance par étape (1–7) et les mêmes grilles de satisfaction (1–5) et SUS (0–100).

## Gênes les plus signalées

- absence de retour après candidature ;
- offres peu pertinentes ;
- formulaires trop longs ;
- candidatures peu pertinentes ;
- lenteur ;
- inscription trop longue ;
- textes ou boutons peu clairs ;
- difficulté sur téléphone ;
- offres douteuses ou fausses.

## Actions prioritaires

1. Préparer une offre PFE active pour les scénarios candidats.
2. Préparer une entreprise validée et une offre active pour les scénarios recruteurs.
3. Ajouter au moins une candidature reçue dans le jeu de données entreprise.
4. Permettre la modification des offres existantes dans le scénario de test.
5. Documenter clairement l'état de vérification RNE.
6. Améliorer le suivi du statut des candidatures.
7. Renforcer les indications relatives à la confidentialité et à la vérification des utilisateurs/offres.

## Erreurs observées

- **4 testeurs sur 5** ont signalé une erreur ou un comportement inattendu.
- Les principales erreurs sont l'absence d'offres PFE actives, l'impossibilité de créer/modifier une offre avant validation RNE et l'absence de candidatures reçues.
