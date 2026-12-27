# Inspection assistée par IA — RHConnect `v1-final` (27/12/2026)

> **Ce document ne contient pas de résultats de participants** : pas de SUS, pas de confiance, pas de durée humaine.
> Il complète la campagne réelle (`n = 5`, [`tableau-depouillement-staging.md`](tableau-depouillement-staging.md)).
> Les gravités ont été proposées par l'inspection, puis **validées par deux membres de l'équipe** (section 6).

## 1. Méthode

- **Parcours cognitif** (Wharton et al., 1994) : un agent IA parcourt les 8 tâches du protocole (A1–A4, B1–B4) dans le navigateur et répond, à chaque action, aux quatre questions de Wharton (l'utilisateur veut-il faire cette action ? la voit-il ? fait-il le lien avec son but ? comprend-il le retour du site ?). Une réponse « Non » est un point de rupture.
- **KLM** (Card, Moran et Newell, 1983) : temps d'un expert sans erreur sur le chemin le plus court, calculé à partir des actions élémentaires.
- **Environnement** : sources `v1-final` (`a1442b4`), base MongoDB locale séparée, données de `seed-staging.mjs` (version `f595887` de `feature/donnees-staging`), consignes du [protocole](protocole.md).

Les indicateurs sont notés U1ʹ à U3ʹ pour ne pas être confondus avec U1 à U3 mesurés sur les participants.

**Échelle de gravité** :

| Gravité | Définition |
| :---: | --- |
| 1 | Mineur : gêne légère, sans effet sur la réussite de la tâche. |
| 2 | Friction sans blocage : l'utilisateur hésite ou fait un détour, mais termine la tâche. |
| 3 | Majeur : bloque la tâche, ou fait croire à tort qu'une saisie est refusée ou perdue. |

## 2. U1ʹ — Achèvement des tâches par l'agent

8 tâches sur 8 achevées (A1–A4, B1–B4).

## 3. U2ʹ — Points de rupture

| Gravité | Tâche | Problème | Vérification |
| :---: | --- | --- | --- |
| 3 | A1 | Mot de passe refusé (« Validation échouée ») alors que l'indicateur affiche « Excellente » et tous les critères cochés : le serveur n'accepte que `@ $ ! % * ? &`, l'indicateur accepte tout symbole (`#`, `-`, `_`…). | Code : `RegisterRequest.java` (regex) et `PasswordStrength.tsx` (`/[^A-Za-z0-9]/`). **Confirmé par un participant réel** (`P03`, aidé pour le symbole). |
| 3 | A2 | Taux de complétion contradictoire : le tableau de bord signale comme manquantes des données déjà enregistrées (compétences, CV) et les pourcentages ne concordent pas entre les pages. | Captures de l'agent : tableau de bord à 25 %, page Profil à 35 %, puis 50 % après reconnexion. **Revérifié par une membre de l'équipe** : tableau de bord figé à 13 %, avec des valeurs différentes de celles de l'agent ; les pourcentages varient donc selon les données et la session, mais l'incohérence est la même. |
| 3 | A2 | Perte des compétences sélectionnées, sans avertissement, quand l'utilisateur quitte la page Profil sans avoir enregistré. | **Constaté par un participant réel** (`P03`, campagne du 27/12) ; ce problème ne vient pas de l'inspection. Gravité 3 proposée lors de la validation (la saisie est réellement perdue). *Code* : les compétences sont gardées dans l'état de la page (`ProfilePage.tsx` l.173), donc changer d'onglet ne les perd pas ; mais rien ne prévient l'utilisateur quand il quitte la page (aucun `beforeunload`). |

### Autres problèmes (gravité 2)

« Reproduit » : revu dans le navigateur par une membre de l'équipe, avec captures. « Code » : cause trouvée dans les sources `v1-final`.

- **B1** : compteurs du tableau de bord à 0 alors qu'une candidature existe. *Code* : `DashboardCompany.tsx` l.173 additionne `applicationCount`, que le backend n'envoie jamais.
- **B2** : « 3 offres publiées » et « Publié le … » affichés pour une offre en attente de modération. *Code* : `DashboardCompany.tsx` l.171 affiche `offers.length` (toutes les offres) sous le libellé « Publiées ».
- **B4** : « Planifier entretien » change le statut sans demander de date, sans confirmation ni message ; le CV du candidat n'est pas consultable. *Code* : `CompanyApplicationsPage.tsx` l.117–133 et l.454 (changement de statut direct, seul un message d'erreur est prévu ; aucun lien vers le CV).
- **A1** : la session ouverte n'est pas signalée en revenant sur le site public. *Reproduit*.
- **A2** : deux boutons d'enregistrement concurrents ; le bouton de retrait du fichier n'a pas de nom accessible. *Reproduit*. (La perte des compétences, liée à l'enregistrement, est classée à part en gravité 3.)
- **A3** : une recherche à plusieurs mots (« PFE fullstack ») ne trouve aucune offre ; « PFE » seul en trouve deux. *Reproduit* ; *code* : `OfferService.java` l.77–80 cherche la phrase exacte (`Pattern.quote`).
- **A4** : « CANDIDATURE CERTIFIÉE » / « profil certifié » affichés alors que le profil est en cours de vérification. *Reproduit*.

### Gravité 1

Exemples gris qui ressemblent à des valeurs saisies, codes bruts affichés (« DEBUTANT », « STAGE »), titre tronqué, formulaires de création et de modification d'offre différents, badge « 0% » sans explication, boutons sans libellé.

## 4. U3ʹ — Temps expert prédit (KLM)

| Tâche | Actions | Temps prédit | Seuil U3 |
| --- | ---: | ---: | ---: |
| A1 | 7 | 42,4 s | 120 s |
| A2 | 12 | 40,7 s | 180 s |
| A3 | 4 | 13,9 s | 180 s |
| A4 | 4 | 9,0 s | 180 s |
| B1 | 4 | 27,6 s | 180 s |
| B2 | 9 | 79,5 s | 180 s |
| B3 | 5 | 13,5 s | 180 s |
| B4 | 3 | 8,0 s | 180 s |

Hypothèses : K = 0,28 s, P = 1,1 s, BB = 0,2 s, H = 0,4 s, M = 1,35 s ; un M par action ; défilement 1,0 s ; temps de réponse du système exclus. C'est une **borne basse** (expert sans erreur), pas le temps d'un utilisateur qui découvre le site.

## 5. Corrections faites avant la campagne

L'inspection a aussi relevé des textes qui révélaient le test. Ils ont été corrigés dans `seed-staging.mjs` avant les sessions réelles :

- textes du profil, des offres et de la lettre de motivation rendus neutres (PR #65) ;
- nom de l'entreprise remplacé par « Nexora Solutions » et site web retiré (PR #66) ;
- CV fourni renommé en `cv.pdf` (PR #67).

« (Staging) » reste dans le titre de l'offre Java et dans l'email du compte entreprise, car les consignes B1 et B3 les citent.

## 6. Validation des gravités

| Problèmes | Validation | Date |
| --- | --- | --- |
| Gravité 3 : A1 mot de passe, A2 taux de complétion | **Validée** par Yosr Ben Abroug et Chaima Hizaoui | 27/12/2026 |
| Gravité 3 : A2 perte des compétences (constat de `P03`) | **Validée** par Yosr Ben Abroug et Chaima Hizaoui | 27/12/2026 |
| Gravité 2 : B1, B2, B4, A1 session, A2 boutons, A3, A4 | **Validée** par Yosr Ben Abroug et Chaima Hizaoui | 27/12/2026 |
| Gravité 1 : divers | **Validée** par Yosr Ben Abroug et Chaima Hizaoui | 27/12/2026 |

## 7. Limites

- Un agent IA n'est pas un utilisateur : il ne donne ni score SUS, ni confiance, ni durée humaine. Ces résultats ne remplacent pas U1 à U5.
- Les temps KLM supposent un expert qui connaît déjà le chemin.
