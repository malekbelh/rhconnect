# Sécurité — Confidentialité & Intégrité (`v1-final`)

*Rapport produit par `scripts/mesures/securite/securite-audit.sh` (pas de saisie manuelle).*

**Révision mesurée :** `v1-final` (commit `a1442b433f86e4075f2400d99bf99ea0eb3f6777`) · **Référence :** `v0-baseline`

| Indicateur du contrat | Seuil | Valeur | Statut |
|---|---|---|---|
| Secrets ajoutés après `v0-baseline` (Gitleaks) | 0 (FERME) | **4** sur 187 commit(s) | **non atteint** |
| Routes de statut couvertes par un test négatif + tests service | 3/3 (FERME) | **3/3** | atteint |

## 1. Confidentialité

**C1 — Gitleaks sur les commits ajoutés** (règles : défaut + règles du projet (.gitleaks.toml))

```bash
gitleaks detect --source . --log-opts="v0-baseline..v1-final" --redact --config .gitleaks.toml \
  --gitleaks-ignore-path .gitleaksignore --report-format json --exit-code 0
```

Résultat : **4** secret(s). Preuve : `gitleaks-nouveaux-commits.json` (valeurs masquées).

| Commit | Date | Auteur | Fichier | Ligne | Règle | Fichier à `v1-final` |
|---|---|---|---|---|---|---|
| `3df569b4` | 2026-12-07 | HizaouiChaima1 | `chaima-phase2/scripts/run-chaima.sh` | 11 | rhconnect-valeur-par-defaut | fichier supprimé |
| `bcda9c73` | 2026-12-06 | malekbelh | `docs/mesures/v0/securite/mesure-confidentialite-integrite-v0.md` | 29 | rhconnect-mot-de-passe-litteral | fichier présent |
| `9c53b5cc` | 2026-12-01 | malekbelh | `backend/src/main/java/com/rhconnect/seeder/DatabaseSeeder.java` | 42 | rhconnect-valeur-par-defaut | fichier présent |
| `9c53b5cc` | 2026-12-01 | malekbelh | `backend/src/main/resources/application.properties` | 63 | rhconnect-valeur-par-defaut | fichier présent |

**C2 — Relevé ciblé du mot de passe de démonstration** (même commande qu'en phase 2)

```bash
git grep -c -E "RhC[a-z]+[0-9]{4}" v1-final
```

| Catégorie | Résultat |
|---|---|
| Code applicatif (`src/main`, `src` des frontends) | 0 fichier(s), 0 occurrence(s) |
| Scripts | 0 fichier(s), 0 occurrence(s) |
| Documentation | 0 fichier(s), 0 occurrence(s) |
| Tests (hors mesure : valeurs jetables, liste blanche de `.gitleaks.toml`) | 0 fichier(s), 0 occurrence(s) |

Liste des fichiers (chemins et nombres seulement, jamais la valeur) : `mot-de-passe-demo-v1.tsv`.

## 2. Intégrité

Commande : `mvn -B -ntp test -Dtest="ApplicationStatusRoutesSecurityTest,ApplicationServiceTest"` dans `backend/` de `v1-final`.
Journal : `integrite-tests-v1.log`.

| Route | Candidat → 403 | Anonyme → 401 | Couverte |
|---|---|---|---|
| `PATCH /api/applications/{id}/status` | ok | ok | oui |
| `PUT /api/applications/{id}` | ok | ok | oui |
| `PATCH /api/applications/admin/{id}/force-status` | ok | ok | oui |

Tests service communs aux 3 routes (`ApplicationService.updateApplicationStatus`) :
propriété de l'offre **ok**, transitions invalides refusées **ok**.
En plus : entreprise → 403 sur `force-status` **ok**.

Une route n'est comptée que si ses deux tests HTTP négatifs **et** les deux tests service passent.

## 3. Rappel : CVE critiques (Trivy, même commande qu'en phase 2)

Trivy est lancé sans `.trivyignore.yaml`, comme en phase 2. Sur les CVE critiques trouvées :
**5** sont acceptées avec justification dans `.trivyignore.yaml`, **0** ne le sont pas.

- CVE-2026-47884 : acceptée
- CVE-2026-47890 : acceptée
- CVE-2026-47892 : acceptée
- CVE-2026-59313 : acceptée
- CVE-2026-59414 : acceptée
