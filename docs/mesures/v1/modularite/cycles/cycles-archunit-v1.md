# Cycles entre packages - v1-final

- **Reference mesuree :** `v1-final`, commit `a1442b433f86e4075f2400d99bf99ea0eb3f6777`, tree `e02b7b7ce771d525ad1ef46c61841e4818261a5e`.
- **Famille :** Maintenabilite - Modularite (dependances entre packages).
- **Outil :** ArchUnit 1.4.1, regle `slices().should().beFreeOfCycles()`; JUnit 5.
- **Perimetre :** classes compilees sous `target/classes`; 13 packages directs de `com.rhconnect`, sous-packages regroupes dans leur package parent; package racine exclu par le pattern `com.rhconnect.(*)..`.
- **Commande :** `powershell -ExecutionPolicy Bypass -File scripts\mesures\modularite\cycles\cycles-audit.ps1` (depuis la racine du depot).
- **Configuration :** le test mesure 182 classes dans la copie temporaire de `v0-baseline`; ArchUnit est ajoute uniquement au POM temporaire, car le POM baseline desactive Surefire (`<skip>true</skip>`).
- **Valeur exacte :** **0 cycles inter-packages**.
- **Seuil :** 0 cycle inter-packages (**provisoire**, a confirmer).
- **Interpretation :** Le seuil de zero cycle est respecte.
- **Preuve brute :** `docs/mesures/v1/modularite/cycles/cycles-archunit-junit-v1.txt` (resume JUnit : [INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0).

## Cycles detectes

Aucun cycle detecte.
