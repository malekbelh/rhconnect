# Sécurité — Confidentialité & Intégrité (`v0-baseline`)

*Rapport produit par `scripts/mesures/securite/securite-audit.sh` (pas de saisie manuelle).*

**Révision mesurée :** `v0-baseline` (commit `2106a2643b73131429f26b3bb826d80cd95fee56`) · **Référence :** `v0-baseline`

| Indicateur du contrat | Seuil | Valeur | Statut |
|---|---|---|---|
| Secrets ajoutés après `v0-baseline` (Gitleaks) | 0 (FERME) | **0** sur 0 commit(s) | atteint |
| Routes de statut couvertes par un test négatif + tests service | 3/3 (FERME) | **0/3** | **non atteint** |

## 1. Confidentialité

**C1 — Gitleaks sur les commits ajoutés** (règles : sans objet (REF = v0-baseline))

```bash
gitleaks detect --source . --log-opts="v0-baseline..v0-baseline" --redact --config .gitleaks.toml \
  --gitleaks-ignore-path .gitleaksignore --report-format json --exit-code 0
```

Résultat : **0** secret(s). Preuve : `gitleaks-nouveaux-commits.json` (valeurs masquées).



**C2 — Relevé ciblé du mot de passe de démonstration** (même commande qu'en phase 2)

```bash
git grep -c -E "RhC[a-z]+[0-9]{4}" v0-baseline
```

| Catégorie | Résultat |
|---|---|
| Code applicatif (`src/main`, `src` des frontends) | 2 fichier(s), 3 occurrence(s) |
| Scripts | 2 fichier(s), 9 occurrence(s) |
| Documentation | 1 fichier(s), 7 occurrence(s) |
| Tests (hors mesure : valeurs jetables, liste blanche de `.gitleaks.toml`) | 0 fichier(s), 0 occurrence(s) |

Liste des fichiers (chemins et nombres seulement, jamais la valeur) : `mot-de-passe-demo-v0-rejoue.tsv`.

## 2. Intégrité

Commande : `mvn -B -ntp test -Dtest="ApplicationStatusRoutesSecurityTest,ApplicationServiceTest"` dans `backend/` de `v0-baseline`.
Journal : `integrite-tests-v0-rejoue.log`.

| Route | Candidat → 403 | Anonyme → 401 | Couverte |
|---|---|---|---|
| `PATCH /api/applications/{id}/status` | absent | absent | non |
| `PUT /api/applications/{id}` | absent | absent | non |
| `PATCH /api/applications/admin/{id}/force-status` | absent | absent | non |

Tests service communs aux 3 routes (`ApplicationService.updateApplicationStatus`) :
propriété de l'offre **absent**, transitions invalides refusées **absent**.
En plus : entreprise → 403 sur `force-status` **absent**.

Une route n'est comptée que si ses deux tests HTTP négatifs **et** les deux tests service passent.

## 3. Rappel : CVE critiques (Trivy, même commande qu'en phase 2)

Trivy est lancé sans `.trivyignore.yaml`, comme en phase 2. Sur les CVE critiques trouvées :
**0** sont acceptées avec justification dans `.trivyignore.yaml`, **16** ne le sont pas.

- CVE-2024-38821 : **non acceptée**
- CVE-2025-24813 : **non acceptée**
- CVE-2026-118028 : **non acceptée**
- CVE-2026-22732 : **non acceptée**
- CVE-2026-41293 : **non acceptée**
- CVE-2026-43512 : **non acceptée**
- CVE-2026-43515 : **non acceptée**
- CVE-2026-47884 : **non acceptée**
- CVE-2026-47892 : **non acceptée**
- CVE-2026-55276 : **non acceptée**
- CVE-2026-59313 : **non acceptée**
- CVE-2026-59414 : **non acceptée**
- CVE-2026-65182 : **non acceptée**
- CVE-2026-65905 : **non acceptée**
- CVE-2026-68525 : **non acceptée**
- CVE-2026-75595 : **non acceptée**
