#!/usr/bin/env node
// Construit le rapport DMAIC final en un seul document compact.
//
//   node scripts/rapport-final.mjs
//
// 1. Lit le modèle docs/rapport-final.tex.
// 2. Remplace %%PREAMBULES%% par les macros des chapitres (sans doublons).
// 3. Remplace chaque ligne \chapitre{fichier}{titre du sommaire} par le contenu
//    du chapitre (le texte entre \begin{document} et \end{document}).
// 4. Compile docs/build/rapport-final.tex (deux passes) et copie le PDF dans docs/.
//
// Le texte des chapitres n'est pas modifié : seuls leur bloc de titre est réduit,
// leur table des matières locale retirée et leurs entrées de sommaire remplacées
// par une seule entrée par chapitre.

import fs from 'node:fs';
import path from 'node:path';
import { execFileSync } from 'node:child_process';

const racine = path.resolve(path.dirname(new URL(import.meta.url).pathname.replace(/^\/([A-Za-z]:)/, '$1')), '..');
const docs = path.join(racine, 'docs');
const build = path.join(docs, 'build');
fs.mkdirSync(build, { recursive: true });

const lire = (f) => fs.readFileSync(f, 'utf8').replace(/\r\n/g, '\n');

// Paquets et réglages déjà fixés par le modèle : on ne les reprend pas des chapitres.
const ignores = [
  /^\\documentclass/, /^\\usepackage(\[[^\]]*\])?\{(inputenc|fontenc|babel|geometry|hyperref|fancyhdr|xcolor|parskip)\}/,
  /^\\pagestyle/, /^\\fancyhf/, /^\\fancyhead/, /^\\fancyfoot/, /^\\renewcommand\{\\headrulewidth\}/,
  /^\\setlength\{\\headheight\}/, /^\\setlength\{\\parskip\}/, /^\\renewcommand\{\\arraystretch\}/,
  /^\\setlength\{\\tabcolsep\}/,
];

// Découpe un préambule en instructions complètes (accolades et crochets équilibrés).
function instructions(preambule) {
  const lignes = preambule.split('\n').map((l) => l.replace(/(^|[^\\])%.*$/, '$1').trimEnd());
  const res = [];
  let courant = '';
  let solde = 0;
  for (const l of lignes) {
    if (!courant && !l.trim()) continue;
    courant += (courant ? '\n' : '') + l;
    for (const c of l.replace(/\\[{}\[\]]/g, '')) {
      if (c === '{' || c === '[') solde++;
      if (c === '}' || c === ']') solde--;
    }
    if (solde <= 0) { res.push(courant.trim()); courant = ''; solde = 0; }
  }
  return res.filter(Boolean);
}

const modele = lire(path.join(docs, 'rapport-final.tex'));
const appels = [...modele.matchAll(/^\\chapitre\{([^}]+)\}\{(.*)\}\s*$/gm)];

const vues = new Set();
const preambules = [];
const corps = {};

for (const [, fichier] of appels) {
  const source = lire(path.join(docs, fichier + '.tex'));
  const debut = source.indexOf('\\begin{document}');
  const fin = source.lastIndexOf('\\end{document}');
  if (debut < 0 || fin < 0) throw new Error(`Chapitre sans document : ${fichier}`);

  for (let ins of instructions(source.slice(0, debut))) {
    if (ignores.some((re) => re.test(ins))) continue;
    ins = ins.replace(/^\\newcommand/, '\\providecommand');
    const cle = ins.replace(/\s+/g, ' ');
    if (vues.has(cle)) continue;
    vues.add(cle);
    preambules.push(ins);
  }

  let texte = source.slice(debut + '\\begin{document}'.length, fin);
  texte = texte.replace(/\\tableofcontents\s*/g, '');
  // Bloc de titre du chapitre : plus petit, car les chapitres se suivent.
  texte = texte.replace('\\begin{center}', '\\begin{center}\\renewcommand{\\LARGE}{\\Large}');
  corps[fichier] = texte.trim();
}

let sortie = modele.replace('%%PREAMBULES%%', preambules.join('\n'));
for (const [ligne, fichier, titre] of appels) {
  const bloc = [
    `% ----- ${fichier}.tex -----`,
    '\\debutChapitre',
    `\\phantomsection\\addcontentsline{toc}{subsection}{${titre}}`,
    '\\begingroup\\renewcommand{\\addcontentsline}[3]{}',
    corps[fichier],
    '\\endgroup',
    '\\finChapitre',
  ].join('\n');
  sortie = sortie.replace(ligne, () => bloc);
}

const cible = path.join(build, 'rapport-final.tex');
fs.writeFileSync(cible, sortie);

for (let passe = 1; passe <= 2; passe++) {
  try {
    execFileSync('pdflatex', ['-interaction=nonstopmode', '-halt-on-error', 'rapport-final.tex'],
      { cwd: build, stdio: 'ignore' });
  } catch {
    console.error('Échec de compilation : voir docs/build/rapport-final.log');
    process.exit(1);
  }
}
fs.copyFileSync(path.join(build, 'rapport-final.pdf'), path.join(docs, 'rapport-final.pdf'));
const log = lire(path.join(build, 'rapport-final.log'));
const pages = (log.match(/Output written on rapport-final\.pdf \((\d+) pages?/) || [])[1];
console.log(`OK : docs/rapport-final.pdf (${pages} pages)`);
