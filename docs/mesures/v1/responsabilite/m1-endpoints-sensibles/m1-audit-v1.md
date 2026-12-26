# M1 — Audit des endpoints sensibles (v1-final)

- **Famille de métriques (section 2.2) :** ISO 5055 — qualité du code source; mesure personnalisée de sécurité du code source, non normalisée par ISO 5055.
- **Caractéristique / sous-caractéristique ISO/IEC 25010 :** Sécurité — Responsabilité (*accountability*).
- **Référence mesurée :** `v1-final`, commit `a1442b433f86e4075f2400d99bf99ea0eb3f6777` (arbre `e02b7b7ce771d525ad1ef46c61841e4818261a5e`).
- **Outil :** script de contrôle statique `scripts/mesures/responsabilite/m1-endpoints-sensibles/m1-audit.js` — Node.js v22.14.0; Git; tar.
- **Préparation :** le tag est extrait dans un dossier temporaire avec `git archive`, puis ce dossier est supprimé après la mesure.
- **Règle :** un endpoint est compté comme audité si sa méthode cible porte `@Audit` ou appelle `auditService.logAsUser(...)`.
- **Commande :** `node scripts/mesures/responsabilite/m1-endpoints-sensibles/m1-audit.js --ref v1-final --output <rapport>` (lancée depuis la racine du dépôt).
- **Valeur exacte :** **62/62 = 100,0 %** (62 endpoints instrumentés sur 62).
- **Composition du dénominateur :** 49 endpoints d’écriture et 13 endpoints de lecture de données de tiers.
- **Seuil :** 100 % des 62 endpoints sensibles (seuil FERME).
- **Interprétation :** seuil atteint; les 62 endpoints sensibles sont instrumentés.
- **Limite :** mesure statique de la présence du mécanisme dans le code; elle ne vérifie pas l’écriture effective en base à l’exécution. L’aspect `@Audit` traite les appels réussis; les échecs d’audit runtime ne sont pas testés ici.

## Résumé par contrôleur

| Contrôleur | Audités / inventoriés |
|---|---:|
| Auth | 18/18 |
| Application | 14/14 |
| Candidate | 5/5 |
| Company | 2/2 |
| Offer | 6/6 |
| OfferModeration | 3/3 |
| SystemSettings | 3/3 |
| Verification | 11/11 |

## Inventaire détaillé

| # | Contrôleur | Type | Méthode | Route | Audité | Preuve statique |
|---:|---|---|---|---|:---:|---|
| 1 | Auth | écriture | POST | `/api/auth/register` | Oui | `auditService.logAsUser(...)` — `backend/src/main/java/com/rhconnect/service/AuthService.java:148` (`register`) |
| 2 | Auth | écriture | POST | `/api/auth/login` | Oui | `auditService.logAsUser(...)` — `backend/src/main/java/com/rhconnect/service/AuthService.java:162` (`login`) |
| 3 | Auth | écriture | POST | `/api/auth/logout` | Oui | `auditService.logAsUser(...)` — `backend/src/main/java/com/rhconnect/service/AuthService.java:225` (`logout`) |
| 4 | Auth | écriture | PUT | `/api/auth/me/email` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/AuthService.java:238` (`changeMyEmail`) |
| 5 | Auth | écriture | PUT | `/api/auth/me/password` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/AuthService.java:272` (`changeMyPassword`) |
| 6 | Auth | écriture | DELETE | `/api/auth/me` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/AuthService.java:298` (`deleteMyAccount`) |
| 7 | Auth | écriture | PATCH | `/api/auth/admin/users/{id}/toggle-status` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/AuthService.java:365` (`toggleUserStatus`) |
| 8 | Auth | écriture | PATCH | `/api/auth/admin/users/{id}/toggle-verification` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/AuthService.java:322` (`toggleUserVerification`) |
| 9 | Auth | écriture | PATCH | `/api/auth/admin/users/{id}/role` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/AuthService.java:348` (`updateUserRole`) |
| 10 | Auth | écriture | DELETE | `/api/auth/admin/users/{id}` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/AuthService.java:378` (`deleteUser`) |
| 11 | Auth | écriture | PATCH | `/api/auth/admin/users/{id}/reset-password` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/AuthService.java:391` (`resetUserPassword`) |
| 12 | Auth | écriture | POST | `/api/auth/admin/users/{id}/impersonate` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/AuthService.java:419` (`impersonateUser`) |
| 13 | Auth | écriture | POST | `/api/auth/admin/maintenance/cleanup-tokens` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/TokenCleanupService.java:52` (`manualCleanup`) |
| 14 | Auth | écriture | POST | `/api/auth/forgot-password` | Oui | `auditService.logAsUser(...)` — `backend/src/main/java/com/rhconnect/service/AuthService.java:514` (`requestPasswordReset`) |
| 15 | Auth | écriture | POST | `/api/auth/reset-password` | Oui | `auditService.logAsUser(...)` — `backend/src/main/java/com/rhconnect/service/AuthService.java:554` (`confirmPasswordReset`) |
| 16 | Auth | lecture | GET | `/api/auth/admin/users` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/AuthService.java:316` (`getAllUsers`) |
| 17 | Auth | lecture | GET | `/api/auth/admin/users/{id}` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/AuthService.java:412` (`getUserDetail`) |
| 18 | Auth | lecture | GET | `/api/auth/admin/users/{id}/sessions` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/AuthService.java:460` (`getUserSessions`) |
| 19 | Application | écriture | POST | `/api/applications` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/ApplicationService.java:62` (`submitApplication`) |
| 20 | Application | écriture | PUT | `/api/applications/{id}` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/ApplicationService.java:289` (`updateApplicationStatus`) |
| 21 | Application | écriture | DELETE | `/api/applications/{id}` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/ApplicationService.java:199` (`deleteMyApplication`) |
| 22 | Application | écriture | DELETE | `/api/applications/admin/{id}` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/ApplicationService.java:496` (`deleteApplicationAdmin`) |
| 23 | Application | écriture | PATCH | `/api/applications/{id}/status` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/ApplicationService.java:289` (`updateApplicationStatus`) |
| 24 | Application | écriture | PATCH | `/api/applications/admin/{id}/force-status` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/ApplicationController.java:129` (`forceStatus`) |
| 25 | Application | écriture | POST | `/api/applications/admin/{id}/notes` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/ApplicationController.java:143` (`addAdminNote`) |
| 26 | Application | écriture | POST | `/api/applications/admin/{id}/dispute` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/ApplicationController.java:155` (`openDispute`) |
| 27 | Application | écriture | POST | `/api/applications/admin/{id}/dispute/resolve` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/ApplicationController.java:167` (`resolveDispute`) |
| 28 | Application | écriture | PATCH | `/api/applications/admin/{id}/incomplete` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/ApplicationController.java:179` (`toggleDossierIncomplet`) |
| 29 | Application | lecture | GET | `/api/applications/{id}` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/ApplicationService.java:191` (`getApplicationById`) |
| 30 | Application | lecture | GET | `/api/applications/{id}/timeline` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/ApplicationService.java:215` (`getApplicationTimeline`) |
| 31 | Application | lecture | GET | `/api/offers/{offerId}/applications` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/ApplicationService.java:239` (`getApplicationsByOffer`) |
| 32 | Application | lecture | GET | `/api/applications/admin/all` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/ApplicationService.java:457` (`getAllApplicationsForAdmin`) |
| 33 | Candidate | écriture | PUT | `/api/candidates/me` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/CandidateService.java:42` (`updateMyProfile`) |
| 34 | Candidate | écriture | POST | `/api/candidates/me/cv` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/CandidateService.java:61` (`uploadCv`) |
| 35 | Candidate | écriture | POST | `/api/candidates/me/photo` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/CandidateService.java:85` (`uploadPhoto`) |
| 36 | Candidate | lecture | GET | `/api/candidates/{candidateId}/cv` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/CandidateService.java:145` (`downloadCvByCandidateId`) |
| 37 | Candidate | lecture | GET | `/api/candidates/{candidateId}/photo` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/CandidateService.java:160` (`downloadPhotoByCandidateId`) |
| 38 | Company | écriture | PUT | `/api/companies/me` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/CompanyService.java:35` (`updateMyProfile`) |
| 39 | Company | écriture | POST | `/api/companies/me/logo` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/CompanyService.java:53` (`uploadLogo`) |
| 40 | Offer | écriture | POST | `/api/offers` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/OfferService.java:139` (`createOffer`) |
| 41 | Offer | écriture | PUT | `/api/offers/{id}` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/OfferService.java:221` (`updateOffer`) |
| 42 | Offer | écriture | DELETE | `/api/offers/{id}` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/OfferService.java:254` (`deleteOffer`) |
| 43 | Offer | écriture | PATCH | `/api/offers/admin/{id}/moderate` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/OfferController.java:105` (`moderateOffer`) |
| 44 | Offer | écriture | PATCH | `/api/offers/admin/{id}` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/OfferController.java:118` (`updateOfferAdmin`) |
| 45 | Offer | écriture | POST | `/api/offers/admin/{id}/duplicate` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/OfferController.java:129` (`duplicateOffer`) |
| 46 | OfferModeration | écriture | POST | `/api/offers/{id}/submit-for-moderation` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/OfferModerationService.java:40` (`submitForModeration`) |
| 47 | OfferModeration | écriture | POST | `/api/offers/{id}/approve` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/OfferModerationService.java:74` (`approveOffer`) |
| 48 | OfferModeration | écriture | POST | `/api/offers/{id}/reject` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/OfferModerationService.java:84` (`rejectOffer`) |
| 49 | SystemSettings | écriture | PATCH | `/api/admin/settings` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/SystemSettingsService.java:55` (`patchSettings`) |
| 50 | SystemSettings | écriture | POST | `/api/admin/settings/referentiels/{referential}` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/SystemSettingsService.java:82` (`addToReferential`) |
| 51 | SystemSettings | écriture | DELETE | `/api/admin/settings/referentiels/{referential}` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/SystemSettingsService.java:93` (`removeFromReferential`) |
| 52 | Verification | écriture | POST | `/api/verifications/upload-piece` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/VerificationService.java:121` (`uploadPiece`) |
| 53 | Verification | écriture | POST | `/api/verifications/company/upload-piece` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/VerificationService.java:56` (`uploadCompanyPiece`) |
| 54 | Verification | écriture | PATCH | `/api/verifications/{id}/validate` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/VerificationController.java:109` (`validate`) |
| 55 | Verification | écriture | POST | `/api/verifications/{id}/lock` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/VerificationController.java:120` (`lock`) |
| 56 | Verification | écriture | POST | `/api/verifications/{id}/unlock` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/VerificationController.java:128` (`unlock`) |
| 57 | Verification | écriture | POST | `/api/verifications/{id}/assign` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/VerificationController.java:136` (`assign`) |
| 58 | Verification | écriture | PATCH | `/api/verifications/{id}/checklist` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/VerificationController.java:148` (`updateChecklist`) |
| 59 | Verification | lecture | GET | `/api/verifications` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/VerificationService.java:216` (`getAllVerifications`) |
| 60 | Verification | lecture | GET | `/api/verifications/pending` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/VerificationService.java:203` (`getPendingVerifications`) |
| 61 | Verification | lecture | GET | `/api/verifications/{id}` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/VerificationService.java:239` (`getVerificationById`) |
| 62 | Verification | lecture | GET | `/api/verifications/{id}/download/{pieceId}` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/VerificationService.java:246` (`downloadPiece`) |

_Rapport généré automatiquement par `scripts/mesures/responsabilite/m1-endpoints-sensibles/m1-audit.js`._
