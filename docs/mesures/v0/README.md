# Mesures de Ghaya - Phase 2 (v0)

Reference commune : tag `v0-baseline`, commit `2106a264`.

Chaque runner verifie le tag et son commit attendu dans le clone, puis extrait les fichiers de la baseline dans un dossier temporaire avec `git archive`. Le dossier temporaire est supprime a la fin; il n'est pas necessaire de creer un worktree Git. Si le tag manque dans le clone, le recuperer avec `git fetch --tags`.

Les runners PowerShell partagent [prepare-baseline.ps1](../../../scripts/mesures/prepare-baseline.ps1); M1 implemente la meme preparation dans son script Node.js. Le pipeline principal appelle les quatre runners pour `v0-baseline` dans le conteneur d'analyse.

Pour rejouer toute la chaine v0 sur un poste vierge, le seul prerequis est Docker avec Compose et le tag `v0-baseline` disponible localement. Node.js, PowerShell, Java, Maven et MongoDB sont fournis/utilises dans l'environnement conteneurise. M2b reutilise le service MongoDB de Compose au lieu de demarrer un conteneur Docker imbrique.

Dans le tableau ci-dessous, la **famille de métriques** suit la section 2.2 du sujet; le **périmètre ISO/mesure** indique la caractéristique et la sous-caractéristique étudiées. Responsabilité et Modularité sont des sous-caractéristiques, pas des familles de métriques. M1 est une mesure personnalisée de sécurité du code source rattachée à ISO 5055, sans être une métrique ISO 5055 normalisée. M2b est une mesure complémentaire par test d'intégration, hors des trois familles de la section 2.2. CBO et cycles relèvent des métriques orientées objet.

| Famille de métriques (section 2.2) | Périmètre ISO / mesure | Rapport | Preuve / valeurs | Script |
|---|---|---|---|---|
| ISO 5055 — qualité du code source | Sécurité — Responsabilité : M1, mesure personnalisée (non normalisée) des endpoints sensibles | [m1-audit-v0.md](./responsabilite/m1-endpoints-sensibles/m1-audit-v0.md) | — | [m1-audit.js](../../../scripts/mesures/responsabilite/m1-endpoints-sensibles/m1-audit.js) |
| Mesure complémentaire (hors des trois familles listées en 2.2) | Sécurité — Responsabilité : M2b, test d'intégration de l'impersonation | [m2b-impersonation-v0.md](./responsabilite/m2b-impersonation/m2b-impersonation-v0.md) | [m2b-impersonation-junit-v0.txt](./responsabilite/m2b-impersonation/m2b-impersonation-junit-v0.txt) | [m2b-audit.ps1](../../../scripts/mesures/responsabilite/m2b-impersonation/m2b-audit.ps1) |
| Orientées objet | Maintenabilité — Modularité : CBO (CKJM Extended) | [cbo-ckjm-v0.md](./modularite/cbo/cbo-ckjm-v0.md) | [cbo-ckjm-v0.csv](./modularite/cbo/cbo-ckjm-v0.csv) | [ckjm-audit.ps1](../../../scripts/mesures/modularite/cbo/ckjm-audit.ps1) |
| Orientées objet | Maintenabilité — Modularité : cycles inter-packages (ArchUnit) | [cycles-archunit-v0.md](./modularite/cycles/cycles-archunit-v0.md) | [cycles-archunit-junit-v0.txt](./modularite/cycles/cycles-archunit-junit-v0.txt) | [cycles-audit.ps1](../../../scripts/mesures/modularite/cycles/cycles-audit.ps1) |

Les tests Java utilises par les runners sont ranges avec leurs scripts :

- [M2bAuditBaselineTest.java](../../../scripts/mesures/responsabilite/m2b-impersonation/M2bAuditBaselineTest.java)
- [CyclesAuditBaselineTest.java](../../../scripts/mesures/modularite/cycles/CyclesAuditBaselineTest.java)

## Relancer toute la mesure v0

Depuis la racine du depot, dans PowerShell :

```powershell
docker compose -f infra/analyse/compose.yaml run --build --rm analyse
```

Cette commande produit les rapports des mesures generales et de M1, M2b, CBO et cycles sous `docs/mesures/v0/`. Le script [`analyse.sh`](../../../scripts/analyse.sh) ajoute le nettoyage des services Compose a la fin de l'execution.

Depuis la phase 4, les quatre runners acceptent une autre revision (`--ref` pour M1, `-Ref` pour M2b, CBO et cycles) ; le commit et l'arbre ne sont verifies que pour `v0-baseline`, et un fichier de sortie est alors obligatoire pour ne pas ecraser ces rapports. Le pipeline les lance pour toute valeur de `REF`, par exemple `scripts/analyse.sh v1-final docs/mesures/v1` (rapports suffixes `-v1`).

## Relancer un runner individuellement

Les commandes ci-dessous sont utiles pour diagnostiquer une mesure. Elles necessitent les outils correspondants installes localement; pour le poste vierge, utiliser la commande Docker ci-dessus.

Depuis la racine du depot, dans PowerShell :

```powershell
node scripts/mesures/responsabilite/m1-endpoints-sensibles/m1-audit.js
powershell -ExecutionPolicy Bypass -File scripts/mesures/responsabilite/m2b-impersonation/m2b-audit.ps1
powershell -ExecutionPolicy Bypass -File scripts/mesures/modularite/cbo/ckjm-audit.ps1
powershell -ExecutionPolicy Bypass -File scripts/mesures/modularite/cycles/cycles-audit.ps1
```

Les autres mesures et fichiers de l'equipe restent dans leurs emplacements existants sous `docs/mesures/v0/`.
