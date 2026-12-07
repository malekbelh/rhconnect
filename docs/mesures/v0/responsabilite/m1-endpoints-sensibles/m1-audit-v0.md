# M1 — Audit des endpoints sensibles (v0-baseline)

- **Famille de métriques (section 2.2) :** ISO 5055 — qualité du code source; mesure personnalisée de sécurité du code source, non normalisée par ISO 5055.
- **Caractéristique / sous-caractéristique ISO/IEC 25010 :** Sécurité — Responsabilité (*accountability*).
- **Référence mesurée :** tag `v0-baseline`, commit `2106a2643b73131429f26b3bb826d80cd95fee56` (arbre `8a378e5cdf027fa7ad33b008ca412c07fd749771`).
- **Outil :** script de contrôle statique `scripts/mesures/responsabilite/m1-endpoints-sensibles/m1-audit.js` — Node.js v24.18.0; Git; tar.
- **Préparation :** le tag est extrait dans un dossier temporaire avec `git archive`, puis ce dossier est supprimé après la mesure.
- **Règle :** un endpoint est compté comme audité si sa méthode cible porte `@Audit` ou appelle `auditService.logAsUser(...)`.
- **Commande :** `node scripts/mesures/responsabilite/m1-endpoints-sensibles/m1-audit.js` (lancée depuis la racine du dépôt).
- **Valeur exacte :** **26/62 = 41,9 %** (26 endpoints instrumentés sur 62).
- **Composition du dénominateur :** 49 endpoints d’écriture et 13 endpoints de lecture de données de tiers.
- **Seuil :** 100 % des 62 endpoints sensibles (seuil FERME).
- **Interprétation :** seuil non atteint; il manque **36 endpoints** à instrumenter, soit 58,1 points de pourcentage.
- **Limite :** mesure statique de la présence du mécanisme dans le code; elle ne vérifie pas l’écriture effective en base à l’exécution. L’aspect `@Audit` traite les appels réussis; les échecs d’audit runtime ne sont pas testés ici.

## Résumé par contrôleur

| Contrôleur | Audités / inventoriés |
|---|---:|
| Auth | 13/18 |
| Application | 5/14 |
| Candidate | 0/5 |
| Company | 0/2 |
| Offer | 3/6 |
| OfferModeration | 0/3 |
| SystemSettings | 0/3 |
| Verification | 5/11 |

## Inventaire détaillé

| # | Contrôleur | Type | Méthode | Route | Audité | Preuve statique |
|---:|---|---|---|---|:---:|---|
| 1 | Auth | écriture | POST | `/api/auth/register` | Oui | `auditService.logAsUser(...)` — `backend/src/main/java/com/rhconnect/service/AuthService.java:148` (`register`) |
| 2 | Auth | écriture | POST | `/api/auth/login` | Oui | `auditService.logAsUser(...)` — `backend/src/main/java/com/rhconnect/service/AuthService.java:161` (`login`) |
| 3 | Auth | écriture | POST | `/api/auth/logout` | Oui | `auditService.logAsUser(...)` — `backend/src/main/java/com/rhconnect/service/AuthService.java:210` (`logout`) |
| 4 | Auth | écriture | PUT | `/api/auth/me/email` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/AuthService.java#changeMyEmail` |
| 5 | Auth | écriture | PUT | `/api/auth/me/password` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/AuthService.java#changeMyPassword` |
| 6 | Auth | écriture | DELETE | `/api/auth/me` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/AuthService.java#deleteMyAccount` |
| 7 | Auth | écriture | PATCH | `/api/auth/admin/users/{id}/toggle-status` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/AuthService.java:349` (`toggleUserStatus`) |
| 8 | Auth | écriture | PATCH | `/api/auth/admin/users/{id}/toggle-verification` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/AuthService.java:306` (`toggleUserVerification`) |
| 9 | Auth | écriture | PATCH | `/api/auth/admin/users/{id}/role` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/AuthService.java:332` (`updateUserRole`) |
| 10 | Auth | écriture | DELETE | `/api/auth/admin/users/{id}` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/AuthService.java:359` (`deleteUser`) |
| 11 | Auth | écriture | PATCH | `/api/auth/admin/users/{id}/reset-password` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/AuthService.java:372` (`resetUserPassword`) |
| 12 | Auth | écriture | POST | `/api/auth/admin/users/{id}/impersonate` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/AuthService.java:399` (`impersonateUser`) |
| 13 | Auth | écriture | POST | `/api/auth/admin/maintenance/cleanup-tokens` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/TokenCleanupService.java#manualCleanup` |
| 14 | Auth | écriture | POST | `/api/auth/forgot-password` | Oui | `auditService.logAsUser(...)` — `backend/src/main/java/com/rhconnect/service/AuthService.java:485` (`requestPasswordReset`) |
| 15 | Auth | écriture | POST | `/api/auth/reset-password` | Oui | `auditService.logAsUser(...)` — `backend/src/main/java/com/rhconnect/service/AuthService.java:525` (`confirmPasswordReset`) |
| 16 | Auth | lecture | GET | `/api/auth/admin/users` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/AuthService.java:300` (`getAllUsers`) |
| 17 | Auth | lecture | GET | `/api/auth/admin/users/{id}` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/service/AuthService.java:392` (`getUserDetail`) |
| 18 | Auth | lecture | GET | `/api/auth/admin/users/{id}/sessions` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/AuthService.java#getUserSessions` |
| 19 | Application | écriture | POST | `/api/applications` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/ApplicationService.java#submitApplication` |
| 20 | Application | écriture | PUT | `/api/applications/{id}` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/ApplicationService.java#updateApplicationStatus` |
| 21 | Application | écriture | DELETE | `/api/applications/{id}` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/ApplicationService.java#deleteMyApplication` |
| 22 | Application | écriture | DELETE | `/api/applications/admin/{id}` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/ApplicationService.java#deleteApplicationAdmin` |
| 23 | Application | écriture | PATCH | `/api/applications/{id}/status` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/ApplicationService.java#updateApplicationStatus` |
| 24 | Application | écriture | PATCH | `/api/applications/admin/{id}/force-status` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/ApplicationController.java:129` (`forceStatus`) |
| 25 | Application | écriture | POST | `/api/applications/admin/{id}/notes` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/ApplicationController.java:143` (`addAdminNote`) |
| 26 | Application | écriture | POST | `/api/applications/admin/{id}/dispute` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/ApplicationController.java:155` (`openDispute`) |
| 27 | Application | écriture | POST | `/api/applications/admin/{id}/dispute/resolve` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/ApplicationController.java:167` (`resolveDispute`) |
| 28 | Application | écriture | PATCH | `/api/applications/admin/{id}/incomplete` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/ApplicationController.java:179` (`toggleDossierIncomplet`) |
| 29 | Application | lecture | GET | `/api/applications/{id}` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/ApplicationService.java#getApplicationById` |
| 30 | Application | lecture | GET | `/api/applications/{id}/timeline` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/ApplicationService.java#getApplicationTimeline` |
| 31 | Application | lecture | GET | `/api/offers/{offerId}/applications` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/ApplicationService.java#getApplicationsByOffer` |
| 32 | Application | lecture | GET | `/api/applications/admin/all` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/ApplicationService.java#getAllApplicationsForAdmin` |
| 33 | Candidate | écriture | PUT | `/api/candidates/me` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/CandidateService.java#updateMyProfile` |
| 34 | Candidate | écriture | POST | `/api/candidates/me/cv` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/CandidateService.java#uploadCv` |
| 35 | Candidate | écriture | POST | `/api/candidates/me/photo` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/CandidateService.java#uploadPhoto` |
| 36 | Candidate | lecture | GET | `/api/candidates/{candidateId}/cv` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/CandidateService.java#downloadCvByCandidateId` |
| 37 | Candidate | lecture | GET | `/api/candidates/{candidateId}/photo` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/CandidateService.java#downloadPhotoByCandidateId` |
| 38 | Company | écriture | PUT | `/api/companies/me` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/CompanyService.java#updateMyProfile` |
| 39 | Company | écriture | POST | `/api/companies/me/logo` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/CompanyService.java#uploadLogo` |
| 40 | Offer | écriture | POST | `/api/offers` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/OfferService.java#createOffer` |
| 41 | Offer | écriture | PUT | `/api/offers/{id}` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/OfferService.java#updateOffer` |
| 42 | Offer | écriture | DELETE | `/api/offers/{id}` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/OfferService.java#deleteOffer` |
| 43 | Offer | écriture | PATCH | `/api/offers/admin/{id}/moderate` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/OfferController.java:105` (`moderateOffer`) |
| 44 | Offer | écriture | PATCH | `/api/offers/admin/{id}` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/OfferController.java:118` (`updateOfferAdmin`) |
| 45 | Offer | écriture | POST | `/api/offers/admin/{id}/duplicate` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/OfferController.java:129` (`duplicateOffer`) |
| 46 | OfferModeration | écriture | POST | `/api/offers/{id}/submit-for-moderation` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/OfferModerationService.java#submitForModeration` |
| 47 | OfferModeration | écriture | POST | `/api/offers/{id}/approve` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/OfferModerationService.java#approveOffer` |
| 48 | OfferModeration | écriture | POST | `/api/offers/{id}/reject` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/OfferModerationService.java#rejectOffer` |
| 49 | SystemSettings | écriture | PATCH | `/api/admin/settings` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/SystemSettingsService.java#patchSettings` |
| 50 | SystemSettings | écriture | POST | `/api/admin/settings/referentiels/{referential}` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/SystemSettingsService.java#addToReferential` |
| 51 | SystemSettings | écriture | DELETE | `/api/admin/settings/referentiels/{referential}` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/SystemSettingsService.java#removeFromReferential` |
| 52 | Verification | écriture | POST | `/api/verifications/upload-piece` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/VerificationService.java#uploadPiece` |
| 53 | Verification | écriture | POST | `/api/verifications/company/upload-piece` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/VerificationService.java#uploadCompanyPiece` |
| 54 | Verification | écriture | PATCH | `/api/verifications/{id}/validate` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/VerificationController.java:109` (`validate`) |
| 55 | Verification | écriture | POST | `/api/verifications/{id}/lock` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/VerificationController.java:120` (`lock`) |
| 56 | Verification | écriture | POST | `/api/verifications/{id}/unlock` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/VerificationController.java:128` (`unlock`) |
| 57 | Verification | écriture | POST | `/api/verifications/{id}/assign` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/VerificationController.java:136` (`assign`) |
| 58 | Verification | écriture | PATCH | `/api/verifications/{id}/checklist` | Oui | `@Audit` — `backend/src/main/java/com/rhconnect/controller/VerificationController.java:148` (`updateChecklist`) |
| 59 | Verification | lecture | GET | `/api/verifications` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/VerificationService.java#getAllVerifications` |
| 60 | Verification | lecture | GET | `/api/verifications/pending` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/VerificationService.java#getPendingVerifications` |
| 61 | Verification | lecture | GET | `/api/verifications/{id}` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/VerificationService.java#getVerificationById` |
| 62 | Verification | lecture | GET | `/api/verifications/{id}/download/{pieceId}` | Non | aucun mécanisme dans `backend/src/main/java/com/rhconnect/service/VerificationService.java#downloadPiece` |

_Rapport généré automatiquement par `scripts/mesures/responsabilite/m1-endpoints-sensibles/m1-audit.js`._
