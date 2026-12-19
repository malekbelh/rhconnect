# Traçabilité de l'usage de l'IA — Phase 4 (Improve)

Ce fichier recense chaque intervention assistée par IA sur le dépôt RHConnect conformément aux exigences du module DevOps & Qualité du logiciel.

---

## C1 — Build et erreurs console (ligne 15, branche `fix/build-console`)

- **Outil utilisé** : Antigravity (assistant de développement).
- **Date** : 2026-12-19.
- **Périmètre** : diagnostic et vérification du build (`tsc` / `npm run build`), cause racine de `GET /api/company/contacts` (HTTP 500), erreurs console des notifications admin.
- **Constat vérifié sur `develop` (`496901a`)** :
  - Une partie des correctifs avait déjà été intégrée par la PR #2 (`9c53b5c Fixversion0`) : suppression de `ShieldAlert` / `ShieldCheck` dans `CreateOfferPage.tsx`, retrait de l'appel à `/company/contacts` dans `frontend-public/src/api/notifications.api.ts`, ajout de `@ExceptionHandler(NoResourceFoundException.class)` dans `GlobalExceptionHandler.java` (renvoie HTTP 404 au lieu de 500), et utilisation de `API_BASE` dans `AdminNotificationService`.
- **Ce qui a été gardé** :
  - `backend/src/test/java/com/rhconnect/exception/GlobalExceptionHandlerTest.java` : 3 tests JUnit 5 / MockMvc standalone vérifiant que `NoResourceFoundException` (ex. `GET /api/company/contacts`) renvoie HTTP `404` JSON (`"Ressource introuvable"`) et qu'une `Exception` inattendue renvoie HTTP `500` sans divulguer le détail interne.
  - `backoffice-admin/src/app/core/services/admin-notification.service.ts` : injection de `AuthService` pour éviter les appels `/api/admin/notifications` et `/api/admin/notifications/count` sans session authentifiée (et filtrage du polling), plus gardes défensives `Array.isArray(...)` et `typeof response?.unreadCount === 'number'`.
- **Ce qui a été modifié** :
  - Ajout de commentaires explicatifs sur les tests et les gardes RxJS / TypeScript pour pouvoir expliquer chaque ligne en soutenance.
  - Les modifications locales non commitées présentes avant `git pull` (`backend/src/main/resources/application.properties`, `backoffice-admin/src/app/core/api-base.ts`, fichiers `package-lock.json`) ont été placées dans `git stash` (`local-modifs-avant-c1`) pour préserver l'historique sans perte de données.
- **Ce qui a été rejeté / non fait** :
  - Aucune réécriture de `CreateOfferPage.tsx` ni de `notifications.api.ts` (déjà corrigés sur `develop`).
  - Aucune suppression arbitraire de `console.error` dans les autres composants (hors périmètre notifications admin de C1).
  - La re-mesure Lighthouse (`LH_RUNS=3`) a été exécutée sur pile locale (`:8081` backend, `:5173` `frontend-public`, `:4200` `backoffice-admin`, car le port `8080` était occupé par le service Windows `PEMHTTPD-x64` ; `scripts/mesures/web` installé via `npm install --no-package-lock` faute de `package-lock.json` ; résultats enregistrés hors dépôt pour ne pas écraser `docs/mesures/v0/`). Résultats réels : `entreprise` `11/11` pages à `BP = 100` (`0` erreur console) ; `admin` `8/9` pages à `BP = 100` (`0` erreur de notifications sur `9/9`) ; `admin-applications` reste à `BP = 96` à cause de `9` requêtes `GET /api/candidates/{id}/photo` retournant HTTP `404` (candidats sans photo en base locale).
