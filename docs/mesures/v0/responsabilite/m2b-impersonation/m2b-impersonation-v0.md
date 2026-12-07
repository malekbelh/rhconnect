# M2b - Attribution des journaux sous impersonation (v0-baseline)

- **Reference mesuree :** tag v0-baseline, commit 2106a2643b73131429f26b3bb826d80cd95fee56 (tree 8a378e5cdf027fa7ad33b008ca412c07fd749771).
- **Famille de métriques (section 2.2) :** mesure complémentaire par test d'intégration de sécurité, hors des trois familles listées dans le sujet (ISO 5055, orientées objet, applications web).
- **Caractéristique / sous-caractéristique ISO/IEC 25010 :** Sécurité — Responsabilité (*accountability*).
- **Outil :** JUnit 5, Spring Boot Test + MockMvc, Maven 3.10.2, Java 17.0.21.1, MongoDB 7.0.14.
- **Commande :** powershell -ExecutionPolicy Bypass -File scripts\mesures\responsabilite\m2b-impersonation\m2b-audit.ps1 (depuis la racine du depot).
- **Configuration :** les scenarios jouent les appels HTTP reels et interrogent audit_logs; les donnees sont isolees dans rhconnect_m2b_test. Le tag est extrait dans un dossier temporaire; le script y cree puis supprime un POM et un test temporaires, sans modifier le tag.
- **Valeur exacte :** **0/2 = 0,0 %** (S1 et S2; S3 est un garde-fou hors calcul).
- **Seuil :** 100% des scenarios S1/S2 (seuil strict).
- **Interpretation :** seuil non atteint; il manque 2 scenarios a reussir pour atteindre la cible.

## Resultats

| Scenario | Reussi | Acteur observe | Action | Cible journalisee | Date presente |
|---|:---:|---|---|---|:---:|
| S1 - forcer le statut sous impersonation du recruteur | FAIL | m2b-recruiter | APPLICATION_FORCE_STATUS | m2b-application-s1 | oui (2026-12-07T13:03:43.030Z) |
| S2 - modifier le role sous impersonation d'un admin | FAIL | m2b-admin-target | USER_UPDATE_ROLE | m2b-candidate | oui (2026-12-07T13:03:43.886Z) |
| S3 - admin reel sans impersonation (garde-fou) | PASS | m2b-admin-real | APPLICATION_FORCE_STATUS | m2b-application-s3 | oui (2026-12-07T13:03:44.037Z) |

S1 et S2 echouent au critere d'attribution : le journal enregistre le compte impersonne, et non l'administrateur reel. S3 passe avec l'administrateur connecte.

- **Preuve brute :** docs/mesures/v0/responsabilite/m2b-impersonation/m2b-impersonation-junit-v0.txt (resume JUnit : [INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0).
- **Avertissement observe :** XssSanitizationAspect signale InaccessibleObjectException sous Java 17 pendant les requetes; les trois requetes ont repondu HTTP 200 et les journaux ont ete persistes.

_Mesure d'integration executee sur le code applicatif du tag; le test reste separe du baseline gele._
