#!/usr/bin/env node
'use strict';

const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { execFileSync } = require('node:child_process');

const BASELINE_COMMIT = '2106a2643b73131429f26b3bb826d80cd95fee56';
const BASELINE_TREE = '8a378e5cdf027fa7ad33b008ca412c07fd749771';
const REPO_ROOT = execFileSync('git', ['rev-parse', '--show-toplevel'], {
  cwd: __dirname,
  encoding: 'utf8',
}).trim();
const JAVA_ROOT = path.join('backend', 'src', 'main', 'java', 'com', 'rhconnect');

const groups = [
  {
    name: 'Auth',
    controller: 'controller/AuthController.java',
    prefix: '/api/auth',
    rows: [
      [1, 'écriture', 'POST', '/register', 'register', 'service/AuthService.java', 'register'],
      [2, 'écriture', 'POST', '/login', 'login', 'service/AuthService.java', 'login'],
      [3, 'écriture', 'POST', '/logout', 'logout', 'service/AuthService.java', 'logout'],
      [4, 'écriture', 'PUT', '/me/email', 'changeMyEmail', 'service/AuthService.java', 'changeMyEmail'],
      [5, 'écriture', 'PUT', '/me/password', 'changeMyPassword', 'service/AuthService.java', 'changeMyPassword'],
      [6, 'écriture', 'DELETE', '/me', 'deleteMyAccount', 'service/AuthService.java', 'deleteMyAccount'],
      [7, 'écriture', 'PATCH', '/admin/users/{id}/toggle-status', 'toggleUserStatus', 'service/AuthService.java', 'toggleUserStatus'],
      [8, 'écriture', 'PATCH', '/admin/users/{id}/toggle-verification', 'toggleUserVerification', 'service/AuthService.java', 'toggleUserVerification'],
      [9, 'écriture', 'PATCH', '/admin/users/{id}/role', 'updateUserRole', 'service/AuthService.java', 'updateUserRole'],
      [10, 'écriture', 'DELETE', '/admin/users/{id}', 'deleteUser', 'service/AuthService.java', 'deleteUser'],
      [11, 'écriture', 'PATCH', '/admin/users/{id}/reset-password', 'resetPassword', 'service/AuthService.java', 'resetUserPassword'],
      [12, 'écriture', 'POST', '/admin/users/{id}/impersonate', 'impersonate', 'service/AuthService.java', 'impersonateUser'],
      [13, 'écriture', 'POST', '/admin/maintenance/cleanup-tokens', 'cleanupExpiredTokens', 'service/TokenCleanupService.java', 'manualCleanup'],
      [14, 'écriture', 'POST', '/forgot-password', 'forgotPassword', 'service/AuthService.java', 'requestPasswordReset'],
      [15, 'écriture', 'POST', '/reset-password', 'resetPassword', 'service/AuthService.java', 'confirmPasswordReset', 2],
      [16, 'lecture', 'GET', '/admin/users', 'getAllUsers', 'service/AuthService.java', 'getAllUsers'],
      [17, 'lecture', 'GET', '/admin/users/{id}', 'getUserDetail', 'service/AuthService.java', 'getUserDetail'],
      [18, 'lecture', 'GET', '/admin/users/{id}/sessions', 'getUserSessions', 'service/AuthService.java', 'getUserSessions'],
    ],
  },
  {
    name: 'Application',
    controller: 'controller/ApplicationController.java',
    prefix: '',
    rows: [
      [19, 'écriture', 'POST', '/api/applications', 'submitApplication', 'service/ApplicationService.java', 'submitApplication'],
      [20, 'écriture', 'PUT', '/api/applications/{id}', 'updateApplication', 'service/ApplicationService.java', 'updateApplicationStatus'],
      [21, 'écriture', 'DELETE', '/api/applications/{id}', 'deleteMyApplication', 'service/ApplicationService.java', 'deleteMyApplication'],
      [22, 'écriture', 'DELETE', '/api/applications/admin/{id}', 'deleteApplicationAdmin', 'service/ApplicationService.java', 'deleteApplicationAdmin'],
      [23, 'écriture', 'PATCH', '/api/applications/{id}/status', 'updateStatus', 'service/ApplicationService.java', 'updateApplicationStatus'],
      [24, 'écriture', 'PATCH', '/api/applications/admin/{id}/force-status', 'forceStatus', 'controller/ApplicationController.java', 'forceStatus'],
      [25, 'écriture', 'POST', '/api/applications/admin/{id}/notes', 'addAdminNote', 'controller/ApplicationController.java', 'addAdminNote'],
      [26, 'écriture', 'POST', '/api/applications/admin/{id}/dispute', 'openDispute', 'controller/ApplicationController.java', 'openDispute'],
      [27, 'écriture', 'POST', '/api/applications/admin/{id}/dispute/resolve', 'resolveDispute', 'controller/ApplicationController.java', 'resolveDispute'],
      [28, 'écriture', 'PATCH', '/api/applications/admin/{id}/incomplete', 'toggleDossierIncomplet', 'controller/ApplicationController.java', 'toggleDossierIncomplet'],
      [29, 'lecture', 'GET', '/api/applications/{id}', 'getApplicationById', 'service/ApplicationService.java', 'getApplicationById'],
      [30, 'lecture', 'GET', '/api/applications/{id}/timeline', 'getTimeline', 'service/ApplicationService.java', 'getApplicationTimeline'],
      [31, 'lecture', 'GET', '/api/offers/{offerId}/applications', 'getApplicationsByOffer', 'service/ApplicationService.java', 'getApplicationsByOffer'],
      [32, 'lecture', 'GET', '/api/applications/admin/all', 'getAllApplicationsForAdmin', 'service/ApplicationService.java', 'getAllApplicationsForAdmin'],
    ],
  },
  {
    name: 'Candidate',
    controller: 'controller/CandidateController.java',
    prefix: '/api/candidates',
    rows: [
      [33, 'écriture', 'PUT', '/me', 'updateMyProfile', 'service/CandidateService.java', 'updateMyProfile'],
      [34, 'écriture', 'POST', '/me/cv', 'uploadCv', 'service/CandidateService.java', 'uploadCv'],
      [35, 'écriture', 'POST', '/me/photo', 'uploadPhoto', 'service/CandidateService.java', 'uploadPhoto'],
      [36, 'lecture', 'GET', '/{candidateId}/cv', 'downloadCandidateCv', 'service/CandidateService.java', 'downloadCvByCandidateId'],
      [37, 'lecture', 'GET', '/{candidateId}/photo', 'downloadCandidatePhoto', 'service/CandidateService.java', 'downloadPhotoByCandidateId'],
    ],
  },
  {
    name: 'Company',
    controller: 'controller/CompanyController.java',
    prefix: '/api/companies',
    rows: [
      [38, 'écriture', 'PUT', '/me', 'updateMyProfile', 'service/CompanyService.java', 'updateMyProfile'],
      [39, 'écriture', 'POST', '/me/logo', 'uploadLogo', 'service/CompanyService.java', 'uploadLogo'],
    ],
  },
  {
    name: 'Offer',
    controller: 'controller/OfferController.java',
    prefix: '/api/offers',
    rows: [
      [40, 'écriture', 'POST', '', 'createOffer', 'service/OfferService.java', 'createOffer'],
      [41, 'écriture', 'PUT', '/{id}', 'updateOffer', 'service/OfferService.java', 'updateOffer'],
      [42, 'écriture', 'DELETE', '/{id}', 'deleteOffer', 'service/OfferService.java', 'deleteOffer'],
      [43, 'écriture', 'PATCH', '/admin/{id}/moderate', 'moderateOffer', 'controller/OfferController.java', 'moderateOffer'],
      [44, 'écriture', 'PATCH', '/admin/{id}', 'updateOfferAdmin', 'controller/OfferController.java', 'updateOfferAdmin'],
      [45, 'écriture', 'POST', '/admin/{id}/duplicate', 'duplicateOffer', 'controller/OfferController.java', 'duplicateOffer'],
    ],
  },
  {
    name: 'OfferModeration',
    controller: 'controller/OfferModerationController.java',
    prefix: '/api/offers',
    rows: [
      [46, 'écriture', 'POST', '/{id}/submit-for-moderation', 'submitForModeration', 'service/OfferModerationService.java', 'submitForModeration'],
      [47, 'écriture', 'POST', '/{id}/approve', 'approveOffer', 'service/OfferModerationService.java', 'approveOffer'],
      [48, 'écriture', 'POST', '/{id}/reject', 'rejectOffer', 'service/OfferModerationService.java', 'rejectOffer'],
    ],
  },
  {
    name: 'SystemSettings',
    controller: 'controller/SystemSettingsController.java',
    prefix: '/api/admin/settings',
    rows: [
      [49, 'écriture', 'PATCH', '', 'patchSettings', 'service/SystemSettingsService.java', 'patchSettings'],
      [50, 'écriture', 'POST', '/referentiels/{referential}', 'addToReferential', 'service/SystemSettingsService.java', 'addToReferential'],
      [51, 'écriture', 'DELETE', '/referentiels/{referential}', 'removeFromReferential', 'service/SystemSettingsService.java', 'removeFromReferential'],
    ],
  },
  {
    name: 'Verification',
    controller: 'controller/VerificationController.java',
    prefix: '/api/verifications',
    rows: [
      [52, 'écriture', 'POST', '/upload-piece', 'uploadPiece', 'service/VerificationService.java', 'uploadPiece'],
      [53, 'écriture', 'POST', '/company/upload-piece', 'uploadCompanyPiece', 'service/VerificationService.java', 'uploadCompanyPiece'],
      [54, 'écriture', 'PATCH', '/{id}/validate', 'validate', 'controller/VerificationController.java', 'validate'],
      [55, 'écriture', 'POST', '/{id}/lock', 'lock', 'controller/VerificationController.java', 'lock'],
      [56, 'écriture', 'POST', '/{id}/unlock', 'unlock', 'controller/VerificationController.java', 'unlock'],
      [57, 'écriture', 'POST', '/{id}/assign', 'assign', 'controller/VerificationController.java', 'assign'],
      [58, 'écriture', 'PATCH', '/{id}/checklist', 'updateChecklist', 'controller/VerificationController.java', 'updateChecklist'],
      [59, 'lecture', 'GET', '', 'getAll', 'service/VerificationService.java', 'getAllVerifications'],
      [60, 'lecture', 'GET', '/pending', 'getPending', 'service/VerificationService.java', 'getPendingVerifications'],
      [61, 'lecture', 'GET', '/{id}', 'getById', 'service/VerificationService.java', 'getVerificationById'],
      [62, 'lecture', 'GET', '/{id}/download/{pieceId}', 'downloadPiece', 'service/VerificationService.java', 'downloadPiece'],
    ],
  },
];

function parseArgs(argv) {
  const options = { ref: 'v0-baseline', output: null, seuil: null };
  for (let i = 0; i < argv.length; i += 1) {
    const arg = argv[i];
    if (arg === '--help') {
      console.log('Usage: node scripts/mesures/responsabilite/m1-endpoints-sensibles/m1-audit.js [--ref <révision>] [--output <report.md>] [--seuil <n>]');
      console.log('  --ref    révision mesurée (défaut : v0-baseline, dont le commit est vérifié)');
      console.log('  --output rapport Markdown ; obligatoire si --ref n’est pas v0-baseline (protège le rapport v0)');
      console.log('  --seuil  code de sortie 1 si moins de n endpoints sont audités (contrôle de CI)');
      process.exit(0);
    }
    if (!['--output', '--ref', '--seuil'].includes(arg)) {
      throw new Error(`Option inconnue : ${arg}`);
    }
    if (!argv[i + 1]) {
      throw new Error(`Valeur manquante pour ${arg}`);
    }
    const value = argv[i + 1];
    if (arg === '--output') options.output = path.resolve(REPO_ROOT, value);
    else if (arg === '--seuil') options.seuil = Number.parseInt(value, 10);
    else options.ref = value;
    i += 1;
  }
  if (!options.output) {
    if (options.ref !== 'v0-baseline') {
      throw new Error('--output est obligatoire hors v0-baseline : le rapport v0 ne doit pas être écrasé.');
    }
    options.output = path.resolve(REPO_ROOT, 'docs', 'mesures', 'v0', 'responsabilite', 'm1-endpoints-sensibles', 'm1-audit-v0.md');
  }
  return options;
}

function escapeRegExp(value) {
  return value.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
}

function findClosingParenthesis(source, start) {
  let depth = 0;
  for (let i = start; i < source.length; i += 1) {
    if (source[i] === '(') depth += 1;
    if (source[i] === ')') {
      depth -= 1;
      if (depth === 0) return i;
    }
  }
  return -1;
}

function findMatchingBrace(source, start) {
  let depth = 0;
  let state = 'code';
  for (let i = start; i < source.length; i += 1) {
    const char = source[i];
    const next = source[i + 1];

    if (state === 'line-comment') {
      if (char === '\n') state = 'code';
      continue;
    }
    if (state === 'block-comment') {
      if (char === '*' && next === '/') {
        state = 'code';
        i += 1;
      }
      continue;
    }
    if (state === 'text-block') {
      if (source.startsWith('"""', i)) {
        state = 'code';
        i += 2;
      }
      continue;
    }
    if (state === 'string' || state === 'character') {
      if (char === '\\') {
        i += 1;
      } else if ((state === 'string' && char === '"') || (state === 'character' && char === "'")) {
        state = 'code';
      }
      continue;
    }

    if (char === '/' && next === '/') {
      state = 'line-comment';
      i += 1;
    } else if (char === '/' && next === '*') {
      state = 'block-comment';
      i += 1;
    } else if (source.startsWith('"""', i)) {
      state = 'text-block';
      i += 2;
    } else if (char === '"') {
      state = 'string';
    } else if (char === "'") {
      state = 'character';
    } else if (char === '{') {
      depth += 1;
    } else if (char === '}') {
      depth -= 1;
      if (depth === 0) return i;
    }
  }
  return -1;
}

function extractMethod(source, methodName, file, occurrence = 1) {
  const declarationPattern = new RegExp(
    `^[\\t ]*(?:public|protected|private)\\b[^\\n]*\\b${escapeRegExp(methodName)}\\s*\\(`,
    'gm',
  );
  let declaration;
  for (let found = 0; found < occurrence; found += 1) {
    declaration = declarationPattern.exec(source);
    if (!declaration) throw new Error(`Méthode ${methodName} (occurrence ${occurrence}) introuvable dans ${file}`);
  }

  const declarationStart = declaration.index;
  const methodNameOffset = declarationStart + declaration[0].lastIndexOf(methodName);
  const openParen = source.indexOf('(', methodNameOffset);
  const closeParen = findClosingParenthesis(source, openParen);
  if (closeParen < 0) throw new Error(`Signature invalide pour ${methodName} dans ${file}`);
  const bodyStart = source.indexOf('{', closeParen + 1);
  const nextSemicolon = source.indexOf(';', closeParen + 1);
  if (bodyStart < 0 || (nextSemicolon >= 0 && nextSemicolon < bodyStart)) {
    throw new Error(`Corps de méthode introuvable pour ${methodName} dans ${file}`);
  }
  const bodyEnd = findMatchingBrace(source, bodyStart);
  if (bodyEnd < 0) throw new Error(`Accolades non équilibrées pour ${methodName} dans ${file}`);

  const declarationLineStart = source.lastIndexOf('\n', declarationStart - 1) + 1;
  const precedingLines = source.slice(0, declarationLineStart).split('\n');
  const annotationLines = [];
  for (let i = precedingLines.length - 1; i >= 0; i -= 1) {
    const trimmed = precedingLines[i].trim();
    if (trimmed === '}') break;
    annotationLines.unshift(precedingLines[i]);
  }

  return {
    annotations: annotationLines.join('\n'),
    body: source.slice(bodyStart + 1, bodyEnd),
    bodyStart,
    declarationStart,
  };
}

function lineAt(source, index) {
  return source.slice(0, index).split('\n').length;
}

function readJava(sourceRoot, relativePath, cache) {
  const fullPath = path.join(sourceRoot, JAVA_ROOT, relativePath);
  if (!cache.has(fullPath)) {
    if (!fs.existsSync(fullPath)) throw new Error(`Fichier Java introuvable : ${fullPath}`);
    cache.set(fullPath, fs.readFileSync(fullPath, 'utf8'));
  }
  return cache.get(fullPath);
}

/**
 * Depuis la séparation des services admin (phase Improve), une partie des endpoints est servie par un
 * contrôleur Admin* et sa méthode cible vit dans un service Admin*. Les routes ne changent pas : on cherche
 * donc le handler dans le contrôleur d'origine puis dans son contrôleur admin, et la méthode cible dans son
 * fichier d'origine puis dans le service admin. Sur v0-baseline, ces fichiers n'existent pas : rien ne change.
 */
const ADMIN_CONTROLLERS = {
  'controller/AuthController.java': ['controller/AdminUserController.java'],
  'controller/ApplicationController.java': ['controller/AdminApplicationController.java'],
  'controller/OfferController.java': ['controller/AdminOfferController.java'],
  'controller/VerificationController.java': ['controller/AdminVerificationController.java'],
};
const ADMIN_SERVICES = {
  'service/AuthService.java': ['service/AdminUserService.java'],
  'service/ApplicationService.java': ['service/AdminApplicationService.java'],
  'service/OfferService.java': ['service/AdminOfferService.java'],
  'service/VerificationService.java': ['service/AdminVerificationService.java'],
};

function javaExists(sourceRoot, relativePath) {
  return fs.existsSync(path.join(sourceRoot, JAVA_ROOT, relativePath));
}

function classPrefix(source) {
  const classDeclaration = source.indexOf('public class');
  const classHeader = source.slice(0, classDeclaration < 0 ? source.length : classDeclaration);
  const requestMapping = classHeader.match(/@RequestMapping(?:\s*\(\s*"([^"]*)"\s*\))?/);
  return requestMapping && requestMapping[1] ? requestMapping[1] : '';
}

function mappingPath(annotationArguments) {
  if (!annotationArguments) return '';
  const value = annotationArguments.match(/(?:^|[,(\s])(?:value\s*=\s*)?"([^"]*)"/);
  return value ? value[1] : '';
}

/** Le handler dont le verbe et la route complète (préfixe de classe + chemin) correspondent à la ligne de l'inventaire. */
function findHandler(sourceRoot, cache, controllers, handler, verb, route, id) {
  const mappingName = `${verb[0]}${verb.slice(1).toLowerCase()}Mapping`;
  const mappingPattern = new RegExp(`@${mappingName}\\s*(?:\\(([^)]*)\\))?`);
  for (const controller of controllers) {
    const source = readJava(sourceRoot, controller, cache);
    const prefix = classPrefix(source);
    for (let occurrence = 1; ; occurrence += 1) {
      let method;
      try {
        method = extractMethod(source, handler, controller, occurrence);
      } catch (error) {
        break;
      }
      const mapping = method.annotations.match(mappingPattern);
      if (mapping && `${prefix}${mappingPath(mapping[1])}` === route) return { controller, method };
    }
  }
  throw new Error(`${id}: ${verb} ${route} (${handler}) introuvable dans ${controllers.join(', ')}`);
}

function findTarget(sourceRoot, cache, candidates, targetMethod, id) {
  for (const file of candidates) {
    if (!javaExists(sourceRoot, file)) continue;
    const source = readJava(sourceRoot, file, cache);
    try {
      return { file, source, target: extractMethod(source, targetMethod, file) };
    } catch (error) {
      // méthode absente de ce fichier : on essaie le suivant
    }
  }
  throw new Error(`${id}: méthode cible ${targetMethod} introuvable dans ${candidates.join(', ')}`);
}

function inspectGroup(group, sourceRoot, cache) {
  const actualPrefix = classPrefix(readJava(sourceRoot, group.controller, cache));
  if (actualPrefix !== group.prefix) {
    throw new Error(`${group.name}: préfixe attendu "${group.prefix}", trouvé "${actualPrefix}"`);
  }
  const controllers = [group.controller, ...(ADMIN_CONTROLLERS[group.controller] || [])]
    .filter((controller) => javaExists(sourceRoot, controller));

  return group.rows.map(([id, kind, verb, localPath, handler, targetFile, targetMethod]) => {
    const route = `${group.prefix}${localPath}`;
    const found = findHandler(sourceRoot, cache, controllers, handler, verb, route, id);
    const handlerMethod = found.method;

    // Une cible écrite « contrôleur » est la méthode du handler lui-même, là où il se trouve maintenant.
    const targetIsHandler = targetFile === group.controller;
    const candidates = targetIsHandler ? [found.controller] : [targetFile, ...(ADMIN_SERVICES[targetFile] || [])];
    const { file: actualTargetFile, source: targetSource, target } = findTarget(sourceRoot, cache, candidates, targetMethod, id);
    if (!targetIsHandler
      && !new RegExp(`\\b${escapeRegExp(targetMethod)}\\s*\\(`).test(handlerMethod.body)) {
      throw new Error(`${id}: ${group.name}#${handler} n’appelle pas ${targetMethod}`);
    }
    const auditAnnotation = target.annotations.match(/@Audit\s*\(/);
    const explicitLog = target.body.match(/\bauditService\s*\.\s*logAsUser\s*\(/);
    let mechanism = 'aucun';
    let line = lineAt(targetSource, target.declarationStart);
    if (auditAnnotation) {
      mechanism = '@Audit';
      line = lineAt(targetSource, target.annotations.indexOf(auditAnnotation[0]) + (target.declarationStart - target.annotations.length));
    } else if (explicitLog) {
      mechanism = 'auditService.logAsUser(...)';
      line = lineAt(targetSource, target.bodyStart + 1 + target.body.indexOf(explicitLog[0]));
    }

    const proofPath = path.posix.join('backend/src/main/java/com/rhconnect', actualTargetFile);
    const proof = mechanism === 'aucun'
      ? `aucun mécanisme dans \`${proofPath}#${targetMethod}\``
      : `\`${mechanism}\` — \`${proofPath}:${line}\` (\`${targetMethod}\`)`;
    return { id, kind, verb, route, group: group.name, audited: mechanism !== 'aucun', mechanism, proof };
  });
}

function markdownTable(rows) {
  return [
    '| # | Contrôleur | Type | Méthode | Route | Audité | Preuve statique |',
    '|---:|---|---|---|---|:---:|---|',
    ...rows.map((row) => `| ${row.id} | ${row.group} | ${row.kind} | ${row.verb} | \`${row.route}\` | ${row.audited ? 'Oui' : 'Non'} | ${row.proof} |`),
  ].join('\n');
}

function createBaselineSnapshot(ref) {
  const commit = execFileSync('git', ['-C', REPO_ROOT, 'rev-parse', `${ref}^{commit}`], { encoding: 'utf8' }).trim();
  const tree = execFileSync('git', ['-C', REPO_ROOT, 'rev-parse', `${ref}^{tree}`], { encoding: 'utf8' }).trim();
  if (ref === 'v0-baseline' && (commit !== BASELINE_COMMIT || tree !== BASELINE_TREE)) {
    throw new Error(`Tag incorrect : attendu ${BASELINE_COMMIT} (${BASELINE_TREE}), trouvé ${commit} (${tree})`);
  }

  const directory = fs.mkdtempSync(path.join(os.tmpdir(), 'rhconnect-m1-'));
  const sourcePath = path.join(directory, 'source');
  const archivePath = path.join(directory, 'baseline.tar');
  fs.mkdirSync(sourcePath);
  try {
    execFileSync('git', ['-C', REPO_ROOT, 'archive', '--format=tar', `--output=${archivePath}`, commit]);
    execFileSync('tar', ['-xf', archivePath, '-C', sourcePath]);
    return { directory, sourcePath, commit, tree };
  } catch (error) {
    fs.rmSync(directory, { recursive: true, force: true });
    throw error;
  }
}

function main() {
  const options = parseArgs(process.argv.slice(2));
  const baseline = createBaselineSnapshot(options.ref);
  options.source = baseline.sourcePath;
  const { commit, tree } = baseline;

  try {
    const cache = new Map();
    const rows = groups.flatMap((group) => inspectGroup(group, options.source, cache)).sort((a, b) => a.id - b.id);
    if (rows.length !== 62 || rows.some((row, index) => row.id !== index + 1)) {
      throw new Error(`Inventaire invalide : ${rows.length} lignes, attendu 62 lignes numérotées de 1 à 62.`);
    }
    const writes = rows.filter((row) => row.kind === 'écriture').length;
    const reads = rows.filter((row) => row.kind === 'lecture').length;
    if (writes !== 49 || reads !== 13) throw new Error(`Dénominateur inattendu : ${writes} écritures et ${reads} lectures.`);

    const audited = rows.filter((row) => row.audited).length;
    const percent = (audited / rows.length * 100).toFixed(1).replace('.', ',');
    const summary = groups.map((group) => {
      const groupRows = rows.filter((row) => row.group === group.name);
      return `| ${group.name} | ${groupRows.filter((row) => row.audited).length}/${groupRows.length} |`;
    });
    const report = [
      `# M1 — Audit des endpoints sensibles (${options.ref})`,
      '',
      '- **Famille de métriques (section 2.2) :** ISO 5055 — qualité du code source; mesure personnalisée de sécurité du code source, non normalisée par ISO 5055.',
      '- **Caractéristique / sous-caractéristique ISO/IEC 25010 :** Sécurité — Responsabilité (*accountability*).',
      `- **Référence mesurée :** \`${options.ref}\`, commit \`${commit}\` (arbre \`${tree}\`).`,
      `- **Outil :** script de contrôle statique \`scripts/mesures/responsabilite/m1-endpoints-sensibles/m1-audit.js\` — Node.js ${process.version}; Git; tar.`,
      '- **Préparation :** le tag est extrait dans un dossier temporaire avec `git archive`, puis ce dossier est supprimé après la mesure.',
      '- **Règle :** un endpoint est compté comme audité si sa méthode cible porte `@Audit` ou appelle `auditService.logAsUser(...)`.',
      `- **Commande :** \`node scripts/mesures/responsabilite/m1-endpoints-sensibles/m1-audit.js${options.ref === 'v0-baseline' ? '' : ` --ref ${options.ref} --output <rapport>`}\` (lancée depuis la racine du dépôt).`,
      `- **Valeur exacte :** **${audited}/${rows.length} = ${percent} %** (${audited} endpoints instrumentés sur 62).`,
      `- **Composition du dénominateur :** ${writes} endpoints d’écriture et ${reads} endpoints de lecture de données de tiers.`,
      '- **Seuil :** 100 % des 62 endpoints sensibles (seuil FERME).',
      audited === rows.length
        ? '- **Interprétation :** seuil atteint; les 62 endpoints sensibles sont instrumentés.'
        : `- **Interprétation :** seuil non atteint; il manque **${rows.length - audited} endpoints** à instrumenter, soit ${(100 - audited / rows.length * 100).toFixed(1).replace('.', ',')} points de pourcentage.`,
      '- **Limite :** mesure statique de la présence du mécanisme dans le code; elle ne vérifie pas l’écriture effective en base à l’exécution. L’aspect `@Audit` traite les appels réussis; les échecs d’audit runtime ne sont pas testés ici.',
      '',
      '## Résumé par contrôleur',
      '',
      '| Contrôleur | Audités / inventoriés |',
      '|---|---:|',
      ...summary,
      '',
      '## Inventaire détaillé',
      '',
      markdownTable(rows),
      '',
      '_Rapport généré automatiquement par `scripts/mesures/responsabilite/m1-endpoints-sensibles/m1-audit.js`._',
      '',
    ].join('\n');

    fs.mkdirSync(path.dirname(options.output), { recursive: true });
    fs.writeFileSync(options.output, report, 'utf8');
    console.log(`M1 : ${audited}/${rows.length} (${percent} %)`);
    console.log(`Rapport : ${options.output}`);
    if (options.seuil !== null && audited < options.seuil) {
      console.error(`M1 sous le seuil : ${audited} < ${options.seuil}. Endpoints sans audit :`);
      rows.filter((row) => !row.audited).forEach((row) => console.error(`  #${row.id} ${row.verb} ${row.route} — ${row.proof}`));
      process.exitCode = 1;
    }
  } finally {
    fs.rmSync(baseline.directory, { recursive: true, force: true });
  }
}

try {
  main();
} catch (error) {
  console.error(`Erreur M1 : ${error.message}`);
  process.exitCode = 1;
}
