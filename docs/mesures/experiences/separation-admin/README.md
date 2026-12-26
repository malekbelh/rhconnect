# Expérience : séparer l'administration des 4 gros services (CBO)

**Contexte.** Le plan Improve de Ghaya prévoyait, pour le couplage (CBO CKJM ≤ 9, cible 85 % des classes), de sortir la partie admin des 4 plus gros services. Les autres lignes de ce plan sont atteintes (cycle 1 → 0, M2b 0/2 → 2/2, M1 26/62 → 62/62). Avant de fusionner cette dernière ligne, nous l'avons réalisée puis mesurée.

**Ce qui a été essayé** (commit `49f2053`, branche `refactor/services-admin`, non fusionnée). Chaque service a été coupé en trois classes : le service d'origine, un service `Admin*` et un `*ResponseMapper`. Les endpoints admin ont été déplacés dans 4 contrôleurs `Admin*`, avec les mêmes routes, les mêmes droits et le même audit. Les 101 tests unitaires et les 17 tests d'intégration passaient, et M1 restait à 62/62.

**Mesure.** Script `scripts/mesures/modularite/cbo/ckjm-audit.ps1 -Ref <commit>` (CKJM Extended 2.11), lancé sur `cf05ee0` (avant) et sur `49f2053` (après). Les valeurs classe par classe sont dans [cbo-avant.csv](cbo-avant.csv) et [cbo-apres.csv](cbo-apres.csv).

| Mesure | Avant (`cf05ee0`) | Après (`49f2053`) |
|---|---:|---:|
| `AuthService` | 54 | 46 |
| `OfferService` | 48 | 38 |
| `ApplicationService` | 43 | 41 |
| `VerificationService` | 36 | 27 |
| CBO maximum du projet | 54 | 46 |
| Classes avec CBO ≤ 9 | 134/183 = **73,2 %** | 135/196 = **68,9 %** |
| CBO moyen | 8,17 | 9,04 |

**Lecture.**
- **Ce qui s'améliore.** Les 4 gros services sont plus petits, et le CBO maximum du projet baisse.
- **Pourquoi l'indicateur choisi baisse quand même.** CKJM compte le couplage dans les deux sens : une classe est couplée aux classes qu'elle utilise, mais aussi aux classes qui l'utilisent.
  - Chaque nouvelle classe de service utilise les modèles, les dépôts et les DTO. Les 4 services admin et 4 des mappers dépassent donc le seuil. La 13e nouvelle classe, `ApplicationResponseMapper$1`, est une petite classe interne générée par le compilateur (CBO 2).
  - Pour la même raison, 4 classes qui étaient conformes dépassent maintenant le seuil sans avoir été modifiées : `OfferResponse` (8 → 11), `UserResponse` (8 → 11), `Application` (9 → 11) et `ApplicationRepository` (9 → 13).
- **Seuls gagnants côté indicateur.** Les 4 nouveaux contrôleurs (CBO 4 à 9).

**Décision.** Ne pas fusionner. Le changement fait reculer l'indicateur suivi par le projet, sous sa valeur v0 (139/184 = 75,5 %), pour un gain limité à quelques classes. C'est aussi un gros déplacement de code en fin de projet.

**Enseignement pour le contrôle.** Avec CKJM, le pourcentage de classes à CBO ≤ 9 pénalise le découpage, puisque chaque nouvelle classe ajoute du couplage aux classes qu'elle utilise. Pour une prochaine itération, il faudrait suivre plutôt le CBO maximum, ou le couplage sortant seul, par exemple le *fan-out* de l'outil CK (déjà mesuré en v0 dans `docs/mesures/v0/ck/`).

*Travail de Ghaya (phase Improve), réalisé et mesuré par Malek avec l'accord de Ghaya et de Yosr.*
