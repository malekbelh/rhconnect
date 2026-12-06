# Indicateurs DORA — état zéro (v0-baseline)

**Projet :** RHConnect · **Référence :** tag `v0-baseline` (commit `2106a26`) ·

## 1. Contexte et méthode

Le projet d'origine n'utilisait pas Git : le code était partagé entre les membres par fichiers zip. Il n'existe donc aucun historique de commits antérieur au dépôt actuel (import initial du 20/11/2026), et les indicateurs ne peuvent pas être reconstitués depuis `git log`. Chaque valeur ci-dessous est étiquetée :

- **Mesuré** : tiré d'une preuve conservée ;
- **Déclaré** : affirmé par l'équipe, sans preuve écrite ;
- **Non mesurable** / **Non applicable** : aucune donnée exploitable, avec la raison.

**Définition retenue d'un déploiement :** mise en service de l'application dans un environnement accessible à des utilisateurs autres que l'équipe de développement. L'envoi d'un zip entre membres n'est pas un déploiement.

## 2. Synthèse

| Indicateur | Valeur à v0 | Statut |
|---|---|---|
| Fréquence de déploiement | 0 déploiement sur [durée du projet d'origine] | Déclaré |
| Délai de mise en production | Non mesurable | Aucun état livrable défini, aucun commit |
| Taux de déploiements problématiques | Non applicable (0 déploiement : 0 sur 0) | Conséquence de la ligne 1 |
| Temps de rétablissement | Non mesurable | Aucun incident de production, aucune date de détection ni de correction conservée |

## 3. Détail par indicateur

### 3.1 Fréquence de déploiement
- **Valeur :** 0 déploiement. Formule : nombre de mises en service ÷ durée du projet d'origine ([du jj/mm au jj/mm], soit [N] semaines) = 0 par semaine.
- **Source :** déclaration de l'équipe : l'application n'a jamais été déployée.
- **Information complémentaire (mesurée) :** au moins 4 échanges de code par zip retrouvés, aux dates 15/09, 23/09, 25/09 et 25/09 (2026). Écart médian entre envois consécutifs : 2 jours. Ces échanges sont de l'intégration entre membres, pas des déploiements ; ils sont donnés à titre indicatif. Preuves : captures des messages dans `docs/mesures/v0/` (informations privées masquées).
- **Interprétation :** une fréquence nulle est le niveau le plus bas de l'indicateur. C'est un état zéro honnête : aucune mise en service n'a jamais été tentée, donc aucun mécanisme de livraison n'existe. La phase 4 (déploiement continu vers staging) crée la première valeur non nulle.

### 3.2 Délai de mise en production
- **Valeur :** non mesurable.
- **Raison :** l'indicateur compte le temps entre un commit et son arrivée en état livrable. À v0, il n'y a ni commit (pas de Git), ni état livrable défini, ni pipeline.
- **Précaution :** l'écart médian de 2 jours entre échanges de zip n'est pas ce délai et ne doit pas être présenté comme tel.
- **Pour v1 :** l'« état livrable » sera défini comme une image Docker taguée et publiée sur le registre ; le délai se mesurera du commit à cette publication.

### 3.3 Taux de déploiements problématiques
- **Valeur :** non applicable.
- **Raison :** le taux est le nombre de déploiements ayant exigé un correctif immédiat divisé par le nombre de déploiements. Sans déploiement, le rapport est 0 sur 0 : écrire 0 % laisserait croire à des déploiements sans problème.
- **À compléter (facultatif) :** [le second envoi du 25/09 corrigeait-il le premier ? Si oui, le noter comme correctif immédiat après échange de code, hors DORA].

### 3.4 Temps de rétablissement
- **Valeur :** non mesurable.
- **Raison :** sans production, aucun incident de production n'a eu lieu, et aucune date de détection ni de correction d'un défaut bloquant n'a été conservée.
- **Constat qualitatif :** un défaut bloquant existait à la baseline (build du frontend React en échec, d'après le contrat qualité) ; il n'a été corrigé qu'après le tag.
- **Pour v1 :** l'incident sera daté depuis l'historique Git et le pipeline (détection par le Quality Gate ou le smoke test, correction par commit).

## 4. Limites et lien avec la phase 3

- Les valeurs reposent sur des déclarations et sur des échanges de messages, sans historique de commits.
- **Cause racine à porter dans l'Ishikawa (phase 3) :** absence de gestion de versions (partage par zip), aucune traçabilité des modifications, aucune revue de code, aucun mécanisme de livraison.
- **Comparaison avec v1 :** les quatre indicateurs seront recalculés sur le dépôt actuel avec les mêmes définitions (déploiement, état livrable, correctif immédiat), pour que l'écart avant/après soit valide.
