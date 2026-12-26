# Indicateurs DORA : version 1 (phase 5)

**Révision :** tag `v1-final` (commit `a1442b4`) · **Relevé du :** 26/12/2026 · **Responsable :** Yosr Ben Abroug
**Avant :** [`../v0/dora-v0.md`](../v0/dora-v0.md) · Heures en UTC.

## 1. Définitions (les mêmes qu'à v0)

- **Déploiement :** mise en service dans un environnement accessible à des utilisateurs autres que l'équipe.
- **État livrable :** image Docker taguée et publiée sur `ghcr.io`.
- **Déploiement problématique :** déploiement ayant exigé un correctif immédiat.
- **Rétablissement :** de la détection par le pipeline à la correction vérifiée.

Une notion est ajoutée, car elle n'existait pas à v0 :

- **Livraison automatique :** version publiée puis démarrée et vérifiée sur le staging par le pipeline,
  après une fusion vers `main`, sans commande manuelle.

## 2. Synthèse

| Indicateur | Avant (`v0`) | Après (`v1`) |
|---|---|---|
| Fréquence de déploiement, définition de v0 | 0 | **0** |
| Fréquence de livraison automatique depuis `main` | 0 (aucun mécanisme) | **1** (version 1.0.2, le 26/12/2026) |
| Délai de mise en production (du commit à l'image publiée) | non mesurable | médiane de **4,6 jours** (114 commits) |
| dont chaîne technique (de la fusion dans `main` à l'image publiée) | non mesurable | **9 min 03 s** |
| Taux de déploiements problématiques | non applicable (0 sur 0) | non applicable au sens strict ; livraisons automatiques : **0 sur 1** |
| Temps de rétablissement | non mesurable | aucun incident de production ; pipeline : médiane de **3 h 24** (3 incidents) |

**Pourquoi deux chiffres pour la fréquence.** Le staging est créé sur la machine de GitHub, puis supprimé à la
fin du run : aucun utilisateur extérieur à l'équipe n'y a accès. Avec la définition de v0, il n'y a donc toujours
aucun déploiement. Écrire « 1 déploiement » changerait la définition entre l'avant et l'après et rendrait la
comparaison fausse. Mais écrire seulement « 0 » cacherait le vrai changement : à v0, aucun mécanisme de livraison
n'existait ; à v1, une fusion vers `main` publie et démarre une version vérifiée.

## 3. Détail

### 3.1 Livraisons

| Date | Origine | Version | Résultat | Preuve |
|---|---|---|---|---|
| 23/12 13:19 | essai depuis `feature/deploiement` (commit `b3309eb`) | `feature-deploiement-1` | réussi, **non compté** (essai) | run `51341458773`, déploiement GitHub `8791954531` |
| 26/12 12:46 | fusion de la PR #54 dans `main` (commit `a1442b4`) | `1.0.2` | réussi | run `51949349693`, déploiement GitHub `8862138011` |

Le déploiement GitHub `8862138011` affiche le commit `ec48970` (tête de `develop`) : pour un déclenchement après la
CI, GitHub enregistre la branche par défaut. Le journal du run montre que la version construite est bien `a1442b4`.
Les deux commits ont le même contenu.

### 3.2 Délai de mise en production

| Étape de la livraison 1.0.2 | Heure | Depuis la fusion |
|---|---|---|
| Fusion de la PR #54 dans `main` | 12:36:19 | 0 |
| CI verte sur `main` | 12:42:50 | 6 min 31 s |
| Trois images publiées (état livrable) | 12:45:22 | 9 min 03 s |
| Staging démarré et vérifié | 12:46:12 | 9 min 53 s |

Pour les 114 commits entre `v0-baseline` et `v1-final` (fusions exclues), le délai va de 1 h à 32,8 jours, avec une
médiane de 4,6 jours. Il est long parce que tout a été livré en une seule fois : `main` n'avait rien reçu entre le
01/12 et le 26/12. Le frein est le rythme des fusions vers `main`, pas le pipeline.

### 3.3 Incidents détectés par le pipeline sur `develop`

Ce ne sont pas des incidents de production ; ils mesurent le temps de réaction de l'équipe.

| Incident | Détection | Correction vérifiée | Durée |
|---|---|---|---|
| Trivy rouge : CVE-2026-59414 (Spring Boot) | 23/12 10:28 (run `51309448378`) | 23/12 13:35 (PR #39, run `51345236756`) | 3 h 07 |
| Build de `frontend-public` cassé (`DashboardCandidat.tsx`) | 23/12 14:14 (run `51350856356`) | 24/12 16:19 (PR #40, run `51621707049`) | 26 h 05 |
| Trivy rouge : CVE-2026-59313 | 24/12 16:10 (run `51621706865`) | 24/12 19:33 (PR #43, run `51653615104`) | 3 h 24 |

**Médiane : 3 h 24.** Non comptés :

- l'échec Trivy du 20/12 (run `50690289649`) : des téléchargements depuis Maven Central ont échoué, et aucune
  correction du code n'a été faite avant son retour au vert ;
- le blocage de la PR #54 par Gitleaks le 26/12 : le contrôle a arrêté une PR avant la fusion, `develop` et `main`
  sont restés verts.

## 4. Limites

- Une seule livraison depuis `main` : le taux de 0 sur 1 ne permet aucune conclusion statistique.
- Les trois incidents viennent du pipeline, pas d'une production avec de vrais utilisateurs.
- Aucun déploiement n'a été fait sur le PC du test utilisateurs au 26/12/2026 (déclaré par l'équipe). Un
  déploiement fait avec `scripts/deploy.sh` sur ce PC compterait au sens de v0.

## 5. Suite proposée

Fusionner vers `main` plus souvent, par petits lots, pour réduire le délai de mise en production, et installer le
staging sur une machine accessible aux utilisateurs du test pour obtenir un déploiement au sens de v0.

## 6. Commandes

```bash
gh run list --workflow deploiement.yml
gh api repos/malekbelh/rhconnect/deployments
git log --no-merges --format='%ct %h' v0-baseline..v1-final   # délai = publication des images - date du commit
```
