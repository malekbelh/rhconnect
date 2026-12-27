# M2b - Attribution des journaux sous impersonation (v1-final)

- **Reference mesuree :** v1-final, commit a1442b433f86e4075f2400d99bf99ea0eb3f6777 (tree e02b7b7ce771d525ad1ef46c61841e4818261a5e).
- **Famille de metriques (section 2.2) :** mesure complementaire par test d'integration de securite, hors des trois familles listees dans le sujet (ISO 5055, orientees objet, applications web).
- **Caracteristique / sous-caracteristique ISO/IEC 25010 :** Securite - Responsabilite (accountability).
- **Outil :** JUnit 5, Spring Boot Test + MockMvc, Maven 3.10.2, Java 17.0.21.1, MongoDB 7.0.14.
- **Commande :** `pwsh -File scripts/mesures/responsabilite/m2b-impersonation/m2b-audit.ps1 -MongoUri mongodb://mongo:27017/rhconnect_m2b_test` (dans la chaîne conteneurisée).
- **Configuration :** les scenarios jouent les appels HTTP reels et interrogent audit_logs; les donnees sont isolees dans rhconnect_m2b_test. Le tag est extrait dans un dossier temporaire; le script y cree puis supprime un POM et un test temporaires, sans modifier le tag. Dans Compose, MongoDB est fourni par le service `mongo`.
- **Valeur exacte :** **2/2 = 100,0 %** (S1 et S2; S3 est un garde-fou hors calcul).
- **Seuil :** 100% des scenarios S1/S2 (seuil strict).
- **Interpretation :** seuil atteint; S1 et S2 reussissent.

## Resultats

| Scenario | Reussi | Acteur observe | Action | Cible journalisee | Date presente |
|---|:---:|---|---|---|:---:|
| S1 - forcer le statut sous impersonation du recruteur | PASS | m2b-admin-real | APPLICATION_FORCE_STATUS | m2b-application-s1 | oui (2026-12-26T13:25:38.666Z) |
| S2 - modifier le role sous impersonation d'un admin | PASS | m2b-admin-real | USER_UPDATE_ROLE | m2b-candidate | oui (2026-12-26T13:25:38.800Z) |
| S3 - admin reel sans impersonation (garde-fou) | PASS | m2b-admin-real | APPLICATION_FORCE_STATUS | m2b-application-s3 | oui (2026-12-26T13:25:38.833Z) |

S1 et S2 reussissent le critere d'attribution : le journal enregistre l'administrateur reel, et non le compte impersonne. S3 passe avec l'administrateur connecte.

- **Preuve brute :** docs/mesures/v1/responsabilite/m2b-impersonation/m2b-impersonation-junit-v1.txt (resume JUnit : [INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0).
- **Avertissement observe :** XssSanitizationAspect signale InaccessibleObjectException sous Java 17 pendant les requetes; les trois requetes ont repondu HTTP 200 et les journaux ont ete persistes.

_Mesure d'integration executee sur le code applicatif du tag; le test reste separe du baseline gele._
