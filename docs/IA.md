# Déclaration d'usage de l'IA

Ce fichier répond à la charte d'usage de l'IA du sujet (section XI). Chaque membre
y ajoute une entrée pour chaque tâche où il a utilisé un assistant, au moment où
il le fait, et non à la fin du projet.

Pour chaque entrée : l'outil, la tâche précise, ce qui a été conservé, modifié ou
rejeté, et pourquoi. L'analyse critique est complétée au fil du projet.

## Outils utilisés

| Membre | Outil | Usage principal |
|--------|-------|-----------------|
| Yosr | Claude Code (modèle Claude Opus 5.5), dans VS Code | Pipeline CI, configuration Maven, tests d'intégration |

## Journal

### Yosr : Y1, pipeline de base (plan, ligne 12), branche `ci/pipeline`

- **Tâche demandée** : écrire `.github/workflows/ci.yml` (build, tests unitaires,
  tests d'intégration, publication du jar), à partir de la fiche Y1 du guide de la
  phase 4.
- **Produit par l'IA** : le workflow complet, et l'ajout de Surefire et Failsafe
  dans `backend/pom.xml` avec la propriété `skipUTs`, pour que le job
  d'intégration ne relance pas les tests unitaires.
- **Vérifié avant le commit** : `mvn test` (12 tests verts) et
  `mvn verify -DskipUTs=true` (Failsafe ne trouve encore aucun `*IT`), en local.
  L'IA a d'abord obtenu des erreurs de compilation ; la cause était des classes
  périmées dans `backend/target/`, réglée par `mvn clean`, et non un problème du
  code.
- **Conservé** : la structure en quatre jobs reliés par `needs`, et la
  publication du jar seulement après les tests.
- **Point à surveiller** : le job « Tests d'intégration » passait sans rien
  tester, faute de classe `*IT`. Réglé par Y2 (entrée suivante) ; les tests S1 et
  S2 de Ghaya s'y ajouteront.
- **Preuve que le pipeline bloque** : un test cassé volontairement sur une
  branche jetable rend le pipeline rouge (lien du run dans la PR de `ci/pipeline`).

### Yosr : Y2, tests et couverture (plan, ligne 9), branche `test/y2-integration`

- **Tâche demandée** : ajouter JaCoCo, écrire au moins 5 tests unitaires utiles
  sur `VerificationService`, `OfferService`, `AuthService` et
  `ApplicationService`, au moins 2 tests d'intégration (`*IT`) pour que le job
  Failsafe teste réellement l'application, et publier la couverture dans la CI.
  Cible : au moins 30 % de couverture au total (v0 : 0 %).
- **Première partie, tests d'intégration (produits par l'IA)** : `AbstractIT` (application complète sur port aléatoire,
  MongoDB `7.0.14` lancé par Testcontainers), `AuthFlowIT` (5 tests : health,
  inscription puis connexion puis `/api/auth/me`, mauvais mot de passe en 401,
  accès sans token en 401, inscription en ADMIN refusée) et `ApplicationStatusIT`
  (4 tests sur `PUT /api/applications/{id}`, le point chaud OWASP A01 de la
  Phase 2 : candidat 403, autre entreprise 403, sans token 401, entreprise
  propriétaire 200). Ajout de JaCoCo dans `backend/pom.xml` (couverture des tests
  unitaires et d'intégration fusionnée) et, dans `ci.yml`, publication du rapport
  et du taux dans le résumé du run.
- **Vérifié (première partie)** : `mvn clean verify` en local : 12 tests unitaires
  et 9 tests d'intégration verts. Couverture des lignes : 5,2 % avec les seuls
  tests unitaires, 20,9 % avec les deux (0 % en v0).
- **Erreur de l'IA corrigée** : la première version déclarait le conteneur avec
  `@Container`, qui l'arrête à la fin de la première classe de test, alors que
  Spring réutilise le même contexte pour la classe suivante : les 5 tests
  d'`AuthFlowIT` échouaient (connexion refusée à MongoDB). Remplacé par un
  conteneur unique démarré une fois pour toute l'exécution.
- **Erreur de l'IA rattrapée par le pipeline** : la clé JWT de test était écrite
  dans `application-it.properties` ; Gitleaks (job « Secrets » de Malek) l'a
  signalée comme `generic-api-key` et a fait échouer la PR. Plutôt que d'élargir
  la configuration Gitleaks, la clé est maintenant tirée au hasard à chaque
  exécution (`@DynamicPropertySource` dans `AbstractIT`), et le commit fautif a
  été réécrit pour que la clé ne reste pas dans l'historique de la branche.
- **Preuve que les tests détectent une régression** : en désactivant
  temporairement le contrôle « pas votre offre » dans
  `ApplicationService.updateApplicationStatus`, le test « une autre entreprise ne
  peut pas changer le statut » échoue (200 au lieu de 403). Modification annulée,
  non commitée. Retirer seulement le `@PreAuthorize` du contrôleur n'aurait rien
  prouvé : le service refuse aussi le candidat.
- **Deuxième partie, tests unitaires (produits par l'IA)** : 70 tests Mockito en
  quatre classes. `VerificationServiceTest` (16) : validation et rejet des
  dossiers candidat et entreprise, verrou de modération de 15 minutes, accès aux
  pièces, dépôt. `OfferServiceTest` (21) : entreprise non vérifiée refusée,
  brouillon imposé, salaires et dates invalides, droits sur l'offre d'une autre
  entreprise, modération, visibilité des offres fermées, mot-clé de recherche
  échappé. `AuthServiceTest` (20) : rôles interdits à l'inscription, email
  normalisé, compte désactivé révélé seulement avec le bon mot de passe, actions
  réservées à l'ADMIN, mot de passe oublié. `ApplicationServiceSuiviTest` (13) :
  ce que `ApplicationServiceTest` (M2, Malek) ne couvre pas, c'est-à-dire la
  propagation après vérification, les actions d'administration et les listes.
  Le code de production n'a pas été modifié.
- **Vérifié** : `mvn clean verify` : 97 tests unitaires et 9 tests d'intégration
  verts. Couverture des lignes : **40,8 %** au total (31,6 % avec les seuls tests
  unitaires), 30,7 % des branches ; sur les quatre services : Verification 65 %,
  Offer 81 %, Auth 74 %, Application 82 %. En désactivant temporairement le refus
  d'une entreprise non vérifiée dans `OfferService.createOffer`, le test
  correspondant échoue ; modification annulée. Scan Gitleaks local des tests :
  aucune fuite.
- **Erreur de l'IA corrigée** : un test vérifiait le filtre de recherche en
  convertissant la requête MongoDB en JSON, ce qui échoue sur une énumération ;
  la vérification passe par la représentation texte de la requête.
- **Choix** : la clé JWT des tests unitaires d'`AuthService` est aussi tirée au
  hasard (`@BeforeAll`), pour ne pas répéter l'erreur relevée par Gitleaks.
  `impersonateUser` n'est pas testé ici, car Ghaya le modifie (G2).
- **Conservé** : aucun seuil bloquant sur la couverture. Le Quality Gate est
  préparé dans Y3 (ligne 12) et ne devient bloquant qu'en phase 5.
- **Point à surveiller** : les tests d'intégration demandent Docker en local
  (Docker Desktop démarré).

## Analyse critique

*À compléter par chaque membre au fil du projet.*

- Situations où l'IA a réellement aidé :
- Situations où elle a induit en erreur ou fait perdre du temps :
- Erreurs de l'IA rattrapées par le pipeline :
- Ce que nous avons appris en évaluant ses réponses :
