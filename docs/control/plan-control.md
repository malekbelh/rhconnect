# Plan du chapitre Control (phase 5)

Chacune écrit sa partie dans `docs/control/<prenom>-control.tex`, avec le même préambule que
`docs/improve/malek-improve.tex` (remplacer « Phase 4 : Improve » par « Phase 5 : Control »).

## Chapitre complet

| Section | Titre | Rédaction |
|---|---|---|
| 5.1 | Protocole de re-mesure : même version, même jour, mêmes outils | Yosr |
| 5.2 | Sécurité : Confidentialité et Intégrité (S1, S2) | Malek |
| 5.3 | Responsabilité et Modularité (S3, S4, M2, M3) | Ghaya + Malek |
| 5.4 | Testabilité et Analysabilité (M1, M4 à M7) | Yosr |
| 5.5 | Applications web et qualité à l'utilisation (U1 à U5, W1, W2) | Chaima |
| 5.6 | Livraison : indicateurs DORA | Yosr |
| 5.7 | Verrous : ce qui empêche le retour en arrière | Yosr, avec les verrous de chacune |
| 5.8 | Bilan : seuils atteints, seuils manqués et suite | Toutes |

## Structure de chaque partie (5.2 à 5.6)

Numéroter les sous-sections avec l'initiale : 5.M.1 (Malek), 5.G.1 (Ghaya + Malek), 5.Y.1 (Yosr), etc.

1. **Avant et après** : tableau à cinq colonnes, Indicateur | Avant (`v0`) | Seuil | Après (`v1`) | Statut.
2. **Re-mesure** : outil, version, commande, date, et chemin du rapport dans `docs/mesures/v1/`.
3. **Analyse des écarts** : quelle action de la phase 4 explique le résultat ; si le seuil est manqué, pourquoi.
4. **Verrou** : quel contrôle bloque le retour en arrière, et la preuve qu'il bloque (run rouge).
5. **Limites et reste à faire**.

## Règles communes

- Les valeurs sont celles de `docs/tableau-de-bord.md`, avec les mêmes identifiants (S1, M1, U1, W1).
- Chaque valeur « après » vient d'un rapport de `docs/mesures/v1/`. Pas encore mesurée : écrire « à mesurer ».
- Les seuils sont ceux de `docs/contrat-qualite.md` ; on ne les modifie pas pour les atteindre.
- Statuts : atteint, amélioré mais seuil non atteint, non atteint ou en recul.
- L'usage de l'IA est déclaré dans `docs/IA.md`.
