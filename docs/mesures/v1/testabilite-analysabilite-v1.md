# Mesures v1 — Maintenabilité : Testabilité et Analysabilité

**Révision :** tag `v1-final` (commit `a1442b4`) · **Mesuré le :** 26/12/2026 · **Responsable :** Yosr Ben Abroug
**Avant :** [`../v0/testabilite-analysabilite-v0.md`](../v0/testabilite-analysabilite-v0.md) ·
**Seuils :** [`../../contrat-qualite.md`](../../contrat-qualite.md)

## 1. Méthode

- **Commande :** `scripts/analyse.sh`, avec `NOUVEAU_CODE_DEPUIS=v0-baseline`, lancé sur GitHub Actions
  à partir du tag (`gh workflow run analyse.yml --ref v1-final`, run `51950098577`).
- **Outils :** les mêmes versions qu'à v0 pour SonarQube (10.7.0-community, profil « Sonar way »), SonarScanner
  (6.2.1.4610) et CK (0.7.0). Versions complètes dans `meta.json`.
- **Nouveau code :** toute ligne ajoutée ou modifiée depuis `v0-baseline`.
- **Rapports bruts :** `sonarqube/`, `jacoco/`, `ck/`.

## 2. Résultats

| # | Indicateur | Avant (`v0`) | Seuil | Après (`v1`) | Statut |
|---|---|---:|---|---:|---|
| M1 | Couverture de lignes Java, globale | 0 % | ≥ 30 % | **48,6 %** | atteint |
| M1 | Couverture du nouveau code | sans objet | ≥ 80 % | **89,0 %** | atteint |
| M4 | Note de maintenabilité du nouveau code | sans objet | A | **A** | atteint |
| M5 | Duplication du nouveau code | sans objet | ≤ 3 % | **0,3 %** | atteint |
| M6 | Méthodes de complexité cognitive > 15, total | 33 | ≤ 16 | **16** | atteint, sans marge |
| M6 | dont apparues ou aggravées depuis v0 | sans objet | 0 | **2** | **non atteint** |
| M7 | Dette technique (ratio, note) | 0,4 %, A | A | **0,3 %, A** | atteint |
| M7 | Duplication globale | 3,8 % | ≤ 3 % | **2,9 %** | atteint |

Quality Gate du contrat : **OK** sur ses six conditions. Il ne contrôle pas M6, car le nombre de méthodes S3776
n'est pas une métrique de SonarQube : il est compté à part, dans la synthèse.

SonarQube affiche aussi une couverture de 45,7 % : elle combine lignes et branches. Le contrat porte sur les lignes,
donc sur 48,6 %. Pour le nouveau code, 89,0 % est la valeur de SonarQube (lignes et branches).

## 3. Écart sur M6 : 2 méthodes dans le nouveau code

| Méthode (`ApplicationService`) | Avant | Après | Cause |
|---|---:|---:|---|
| `submitApplication` | sous le seuil | 16 | deux contrôles ajoutés : offre publiée et offre non expirée |
| `toResponse` | 36 | 38 | méthode déjà trop complexe à v0, modifiée depuis |

SonarQube date ces deux problèmes du 01/12/2026, avant le début de la réduction de complexité (Y4). Les deux
contrôles ajoutés à `submitApplication` corrigent un défaut et doivent rester. L'écart n'a pas été vu avant la
mesure finale parce que le pipeline affiche le nombre total de méthodes, pas celles qui viennent du nouveau code.

**Action proposée :** découper ces deux méthodes dans la version suivante, et faire échouer la CI si une PR ajoute
une méthode au-dessus de 15. Le total passerait à 14.

## 4. Évolution complémentaire

| Mesure SonarQube | `v0` | `v1` |
|---|---:|---:|
| Code smells | 714 | 527 |
| Violations (toutes) | 748 | 553 |
| dont bloquantes / critiques | 6 / 152 | 1 / 120 |
| Dette technique | 4 652 min | 3 781 min |
| Complexité cognitive totale | 3 450 | 3 269 |
| Lignes dupliquées | 1 688 | 1 270 |
| Lignes de code | 39 177 | 39 252 |

La baisse ne vient pas d'une suppression de code : le nombre de lignes est stable.

## 5. Limites

- La couverture ne concerne que le backend Java. Les frontends n'ont pas de tests automatiques mesurés.
- 51,4 % des lignes du backend ne sont toujours pas couvertes : c'est surtout du code antérieur à v0.
- M6 est exactement au seuil : une seule méthode complexe de plus le ferait dépasser.
- `NavbarAuth.tsx` compte parmi les 16 méthodes alors que ce fichier n'est utilisé nulle part.
- Hors contrat : SonarQube signale encore 26 bugs (29 à v0) et garde la note de fiabilité E, comme à v0.
