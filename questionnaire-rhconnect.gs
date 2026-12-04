/**
 * Phase 1 DEFINE, 1.1 Questionnaire de recueil : RHConnect (ISAMM, DevOps & Qualité du Logiciel)
 *
 * creerQuestionnaireUtilisateurs() : testeurs jouant un candidat (carte A) ou une entreprise (carte B)
 *
 * Utilisation : https://script.google.com > Nouveau projet > coller > exécuter creerQuestionnaireUtilisateurs une fois.
 * Les liens s'affichent dans le journal d'exécution.
 */

// Mêmes lignes AVANT (importance) et APRÈS (satisfaction) l'essai : elles doivent rester identiques
// pour comparer attente et constat. Correspondance ISO/IEC 25010:2023 en commentaire.
var ATTENTES = [
  "Je peux faire tout ce que je suis venu faire",              // adéquation fonctionnelle
  "Les pages s'affichent vite",                                // efficacité de performance
  "Les textes et les boutons sont clairs",                     // capacité d'interaction
  "L'affichage est lisible sur mon appareil",                  // flexibilité (adaptabilité)
  "L'application fonctionne sans erreur ni blocage",           // fiabilité (absence de défauts)
  "Ce que j'ai saisi ou envoyé n'est jamais perdu ni modifié", // fiabilité / sécurité (intégrité)
  "Mes données personnelles sont protégées",                   // sécurité (confidentialité)
  "Les comptes et les offres sont vérifiés"                    // sécurité (authenticité)
];

// Ordre et sens des phrases à ne pas modifier : le calcul du score SUS en dépend.
var SUS = [
  "1. Je voudrais utiliser ce système fréquemment.",
  "2. Ce système est inutilement complexe.",
  "3. Ce système est facile à utiliser.",
  "4. J'aurais besoin du soutien d'un technicien pour être capable d'utiliser ce système.",
  "5. Les différentes fonctionnalités de ce système sont bien intégrées.",
  "6. Il y a trop d'incohérences dans ce système.",
  "7. Je suppose que la plupart des gens apprendraient très rapidement à utiliser ce système.",
  "8. Ce système est très contraignant à utiliser.",
  "9. Je me suis senti(e) très confiant(e) en utilisant ce système.",
  "10. J'ai dû apprendre beaucoup de choses avant de me familiariser avec ce système."
];

var AUCUN = 'Aucun(e)';

// ---------- Fonctions utilitaires ----------

function page(form, titre, aide) {
  var p = form.addPageBreakItem().setTitle(titre);
  if (aide) p.setHelpText(aide);
  return p;
}

function choix(form, titre, valeurs, obligatoire) {
  return form.addMultipleChoiceItem().setTitle(titre).setChoiceValues(valeurs)
    .setRequired(obligatoire !== false);
}

function cases(form, titre, valeurs, obligatoire) {
  return form.addCheckboxItem().setTitle(titre).setChoiceValues(valeurs)
    .showOtherOption(true).setRequired(obligatoire !== false);
}

function echelle(form, titre, max, gauche, droite) {
  return form.addScaleItem().setTitle(titre).setBounds(1, max).setLabels(gauche, droite).setRequired(true);
}

function texteLong(form, titre, obligatoire) {
  return form.addParagraphTextItem().setTitle(titre).setRequired(obligatoire === true);
}

function grille(form, titre, lignes, colonnes) {
  return form.addGridItem().setTitle(titre).setRows(lignes).setColumns(colonnes).setRequired(true);
}

function reglagesCommuns(form) {
  form.setCollectEmail(false)            // anonymat
    .setLimitOneResponsePerUser(false)   // « true » obligerait à se connecter à Google
    .setAllowResponseEdits(false)
    .setProgressBar(true)
    .setShuffleQuestions(false);
}

function numeroTesteur(form) {
  var numeros = [];
  for (var i = 1; i <= 30; i++) numeros.push('Testeur ' + i);
  numeros.push("Je n'ai pas de numéro");
  form.addListItem()
    .setTitle('Quel est votre numéro de testeur ?')
    .setHelpText(
      "Avant le test, l'équipe vous a donné une carte papier. Votre numéro est écrit en haut de cette carte. " +
      "Exemple : si votre carte indique « Testeur 4 », choisissez « Testeur 4 ». " +
      "Ce numéro remplace votre nom : personne ne saura qui a répondu.")
    .setChoiceValues(numeros)
    .setRequired(true);
}

// Titres préfixés (A1, A2, B1...) : sinon les colonnes du tableur portent toutes le même nom.
function etape(form, code, libelle) {
  form.addSectionHeaderItem().setTitle('Étape ' + code + ' : ' + libelle);
  choix(form, code + '. Avez-vous réussi cette étape ?', ['Oui, seul(e)', 'Oui, avec aide', 'Non']);
  form.addTextItem()
    .setTitle(code + '. Durée en minutes')
    .setHelpText("Valeur donnée par l'observateur, par exemple 3.")
    .setValidation(FormApp.createTextValidation()
      .setHelpText('Entrez un nombre entre 0 et 60.')
      .requireNumberBetween(0, 60)
      .build())
    .setRequired(true);
  echelle(form, code + '. Cette étape était :', 7, 'Très difficile', 'Très facile');
  texteLong(form, code + ". Qu'est-ce qui vous a bloqué ou ralenti ? (laisser vide si rien)");
}

function afficherLiens(form) {
  Logger.log(form.getTitle());
  Logger.log('  Modifier : ' + form.getEditUrl());
  Logger.log('  Partager : ' + form.getPublishedUrl());
}

// ---------- Questionnaire ----------

function creerQuestionnaireUtilisateurs() {
  var form = FormApp.create('RHConnect : questionnaire utilisateurs (ISAMM)');
  reglagesCommuns(form);
  form.setDescription(
    "Nous sommes étudiants à l'ISAMM et nous améliorons la qualité de RHConnect, une plateforme de recrutement. " +
    "Nous testons l'application, pas vous : il n'y a pas de mauvaise réponse. Durée : environ 30 minutes, essai compris.\n\n" +
    "Vos réponses sont identifiées par un numéro de testeur, sans nom ni e-mail, et servent uniquement à notre projet de cours. " +
    "Pendant l'essai, utilisez SEULEMENT les données fictives de votre carte : " +
    "jamais votre vrai CV, votre pièce d'identité ni un mot de passe que vous utilisez ailleurs."
  );
  form.setConfirmationMessage('Merci pour votre aide !');

  // Accord (seul sur la première page : une page ne peut porter qu'un aiguillage)
  var accord = form.addMultipleChoiceItem()
    .setTitle("J'ai lu ces informations et j'accepte de participer. Je peux arrêter à tout moment.")
    .setRequired(true);

  // ----- Bloc 1 : à qui sert RHConnect ? -----
  var pageProfil = page(form, 'Bloc 1 : votre profil');
  accord.setChoices([
    accord.createChoice("Oui, j'accepte", pageProfil),
    accord.createChoice('Non', FormApp.PageNavigationType.SUBMIT)
  ]);

  numeroTesteur(form);
  choix(form, "Votre tranche d'âge", ['Moins de 18 ans', '18 à 24 ans', '25 à 34 ans', '35 à 44 ans', '45 ans et plus']);
  choix(form, 'Votre situation actuelle', ['Étudiant(e)', "En recherche d'emploi", 'Salarié(e)', 'Enseignant(e)', 'Autre']);
  choix(form, "Votre domaine d'études ou de travail", ['Informatique', 'Gestion ou commerce', 'Ressources humaines', 'Arts, médias ou communication', 'Autre']);
  choix(form, 'Cherchez-vous actuellement un stage ou un emploi ?', ['Oui, un stage', 'Oui, un emploi', 'Non']);
  choix(form, "Avez-vous déjà cherché un stage ou un emploi en ligne ?", ['Souvent', 'Quelques fois', 'Jamais']);
  choix(form, 'Avez-vous déjà recruté quelqu\'un (entreprise, association, club) ?', ['Oui', 'Non']);
  cases(form, "Quelles plateformes avez-vous utilisées ?",
    ['LinkedIn', 'Tanitjobs', 'Indeed', "Site d'une entreprise", 'Réseaux sociaux', AUCUN]);
  choix(form, 'Appareil principal pour ces recherches', ['Ordinateur', 'Téléphone', 'Les deux']);
  echelle(form, 'Votre aisance avec les outils numériques', 5, 'Débutant(e)', 'Expert(e)');

  // ----- Bloc 2 : qu'est-ce qui gêne, et que veut dire « bon » ? -----
  page(form, "Bloc 2 : vos attentes (avant l'essai)",
    "Pensez aux plateformes de recrutement en général, pas à RHConnect.");
  cases(form, "Qu'est-ce qui vous gêne souvent sur ces plateformes ?", [
    'Lenteur', "Inscription trop longue", 'Formulaires trop longs', 'Offres peu pertinentes',
    'Pas de retour après une candidature', 'Textes ou boutons peu clairs', 'Difficile sur téléphone',
    'Erreurs ou bugs', 'Offres douteuses ou fausses', 'Candidatures peu pertinentes', AUCUN
  ]);
  texteLong(form, 'Racontez une situation récente où une plateforme de ce type vous a posé problème. (facultatif)');
  grille(form, 'Quelle importance accordez-vous à chaque point ?', ATTENTES,
    ['1 (Pas important)', '2', '3', '4', '5 (Indispensable)']);
  choix(form, 'À partir de combien de temps une page vous paraît-elle trop lente ?',
    ['1 seconde', '2 secondes', '3 secondes', '5 secondes', '10 secondes ou plus']);
  choix(form, 'Quelle durée maximale acceptez-vous pour créer un compte ?',
    ['2 minutes', '5 minutes', '10 minutes', 'Plus de 10 minutes']);
  choix(form, 'Combien d\'erreurs acceptez-vous avant d\'abandonner une plateforme ?',
    ['Aucune', '1', '2 ou 3', 'Plus de 3']);
  echelle(form, "Êtes-vous à l'aise pour déposer un CV ou une pièce d'identité en ligne ?", 5, 'Pas du tout', 'Tout à fait');
  texteLong(form, "Qu'est-ce qui vous donne confiance dans une plateforme ? (facultatif)");

  // Aiguillage unique : dernière question de la page
  var carte = form.addMultipleChoiceItem().setTitle('Quelle carte avez-vous reçue ?').setRequired(true);

  // ----- Parcours A : candidat -----
  var pageA = page(form, 'Bloc 3 : vos tâches de candidat');
  cases(form, 'A. Quelles actions faites-vous, ou feriez-vous, pendant une recherche ?', [
    'Chercher des offres', 'Filtrer par ville ou contrat', 'Compléter mon profil', 'Déposer mon CV',
    'Postuler avec une lettre', "Suivre l'état de mes candidatures", 'Recevoir des notifications'
  ]);
  choix(form, 'A. Laquelle est la plus importante pour vous ?', [
    'Chercher des offres', 'Filtrer par ville ou contrat', 'Compléter mon profil', 'Déposer mon CV',
    'Postuler avec une lettre', "Suivre l'état de mes candidatures", 'Recevoir des notifications'
  ]);
  choix(form, "A. À quelle fréquence utilisez-vous une plateforme pendant une recherche ?",
    ['Tous les jours', 'Chaque semaine', 'Rarement', 'Jamais']);
  page(form, "Essai de RHConnect : carte A, candidat",
    "Faites maintenant le scénario de votre carte, puis répondez. " +
    "« Vous cherchez un stage. Créez un compte, complétez votre profil, trouvez l'offre de stage PFE et postulez. »");
  etape(form, 'A1', 'créer un compte');
  etape(form, 'A2', 'compléter le profil');
  etape(form, 'A3', "trouver l'offre");
  etape(form, 'A4', "postuler et retrouver sa candidature");

  // ----- Parcours B : entreprise -----
  var pageB = page(form, "Bloc 3 : vos tâches d'entreprise",
    "Si vous n'avez jamais recruté, imaginez que vous cherchez un stagiaire.");
  cases(form, 'B. Quelles actions faites-vous, ou feriez-vous, pour recruter ?', [
    "Présenter l'entreprise", 'Publier une offre', 'Modifier ou clôturer une offre', 'Trier les candidatures',
    'Lire un CV', "Changer l'état d'une candidature", 'Consulter des statistiques'
  ]);
  choix(form, 'B. Laquelle est la plus importante pour vous ?', [
    "Présenter l'entreprise", 'Publier une offre', 'Modifier ou clôturer une offre', 'Trier les candidatures',
    'Lire un CV', "Changer l'état d'une candidature", 'Consulter des statistiques'
  ]);
  page(form, "Essai de RHConnect : carte B, entreprise",
    "Faites maintenant le scénario de votre carte, puis répondez. " +
    "« Votre entreprise cherche un stagiaire. Connectez-vous avec le compte de la carte, créez une offre, " +
    "corrigez-la, puis traitez une candidature reçue. »");
  etape(form, 'B1', "se connecter et vérifier le profil de l'entreprise");
  etape(form, 'B2', 'créer une offre');
  etape(form, 'B3', 'modifier une offre');
  etape(form, 'B4', "consulter une candidature et changer son état");

  // ----- Bloc 4 : évaluation commune -----
  var pageFinale = page(form, "Bloc 4 : votre avis après l'essai");
  grille(form, "Dans quelle mesure êtes-vous d'accord avec chaque phrase ? (le système = RHConnect)", SUS,
    ["1 (Pas du tout d'accord)", '2', '3', '4', "5 (Tout à fait d'accord)"]);
  grille(form, "D'après votre essai de RHConnect, êtes-vous satisfait(e) de chaque point ?", ATTENTES,
    ['1 (Pas du tout)', '2', '3', '4', '5 (Tout à fait)', 'Je ne sais pas']);
  choix(form, 'Avez-vous vu une erreur ou un comportement inattendu ?', ['Oui', 'Non']);
  texteLong(form, "Si oui, décrivez-la : page, action, résultat. N'écrivez aucune donnée personnelle.");
  texteLong(form, 'Quelle est la première chose à améliorer ? (facultatif)');
  texteLong(form, "Qu'est-ce qui vous a plu ? (facultatif)");

  // ----- Navigation -----
  carte.setChoices([
    carte.createChoice('Carte A : candidat', pageA),
    carte.createChoice('Carte B : entreprise', pageB)
  ]);
  // setGoToPage agit à la fin de la page qui PRÉCÈDE le saut : la fin du parcours A saute donc par-dessus B.
  // La fin du parcours B arrive naturellement sur la page finale.
  pageB.setGoToPage(pageFinale);

  afficherLiens(form);
  return form;
}
