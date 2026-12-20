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

### Yosr : Y2, tests d'intégration et couverture (plan, ligne 1), branche `test/y2-integration`

- **Tâche demandée** : écrire au moins deux tests d'intégration (`*IT`) pour que le
  job Failsafe teste réellement l'application, et publier la couverture JaCoCo
  dans la CI.
- **Produit par l'IA** : `AbstractIT` (application complète sur port aléatoire,
  MongoDB `7.0.14` lancé par Testcontainers), `AuthFlowIT` (5 tests : health,
  inscription puis connexion puis `/api/auth/me`, mauvais mot de passe en 401,
  accès sans token en 401, inscription en ADMIN refusée) et `ApplicationStatusIT`
  (4 tests sur `PUT /api/applications/{id}`, le point chaud OWASP A01 de la
  Phase 2 : candidat 403, autre entreprise 403, sans token 401, entreprise
  propriétaire 200). Ajout de JaCoCo dans `backend/pom.xml` (couverture des tests
  unitaires et d'intégration fusionnée) et, dans `ci.yml`, publication du rapport
  et du taux dans le résumé du run.
- **Vérifié avant le commit** : `mvn clean verify` en local : 12 tests unitaires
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
- **Conservé** : aucun seuil bloquant sur la couverture pour l'instant. La cible
  de 30 % n'est pas atteinte, et le Quality Gate bloquant est la ligne 8 du plan
  (Y3).
- **Point à surveiller** : les tests d'intégration demandent Docker en local
  (Docker Desktop démarré).

## Analyse critique

*À compléter par chaque membre au fil du projet.*

- Situations où l'IA a réellement aidé :
- Situations où elle a induit en erreur ou fait perdre du temps :
- Erreurs de l'IA rattrapées par le pipeline :
- Ce que nous avons appris en évaluant ses réponses :
