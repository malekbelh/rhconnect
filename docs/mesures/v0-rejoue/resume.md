# Synthèse des mesures — `v0-baseline`

Commit `2106a2643b73131429f26b3bb826d80cd95fee56` — généré le 2026-12-26T12:56:26Z.

Fichier généré automatiquement par `infra/analyse/summarize.js`. Les rapports bruts sont dans les sous-dossiers.

## 5. Couverture — JaCoCo 0.8.12

**0 %** — aucun test exécuté (voir `maven-build.log`).

## 6. Sécurité

| Outil | Portée | Résultat |
|---|---|---|
| Gitleaks 8.21.2 | Historique Git jusqu'à v0-baseline | 6 secret(s) |
| Gitleaks 8.21.2 | Arborescence à v0-baseline | 0 secret(s) potentiel(s) (—) |
| Trivy 0.75.0 | Dépendances (pom, package-lock) | 16 critiques, 82 hautes, 84 moyennes, 18 faibles |
| Trivy 0.75.0 | Secrets / mauvaises configurations | 0 / 0 |
| npm audit | backend | 1 critiques, 0 hautes, 0 moyennes, 0 faibles |
| npm audit | frontend-public | 1 critiques, 5 hautes, 2 moyennes, 0 faibles |
| npm audit | backoffice-admin | 7 critiques, 34 hautes, 37 moyennes, 4 faibles |

## Interprétation

_À compléter par l'équipe : lecture de chaque métrique et conséquences pour le plan d'action._
