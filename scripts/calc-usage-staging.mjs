#!/usr/bin/env node
/**
 * Script de calcul des indicateurs d'usage — Campagne staging C5 (n = 15).
 *
 * Calcule à partir d'un fichier CSV respectant `docs/usage-staging/reponses-staging-modele.csv` :
 *   - Contrôle strict : aucune réponse vide obligatoire, plages valides
 *   - Taux de réussite global et par étape (cible >= 60 %)
 *   - Taux de blocage global et par étape (cible <= 20 %)
 *   - Durée médiane globale et par étape (en secondes et minutes)
 *   - Score SUS individuel, moyen et médian (cible >= 68 / 100)
 *
 * Formule SUS standard (John Brooke, 1996, "SUS: A quick and dirty usability scale") :
 *   - items impairs (Q1, Q3, Q5, Q7, Q9) : contribution = score - 1
 *   - items pairs   (Q2, Q4, Q6, Q8, Q10) : contribution = 5 - score
 *   - SUS = (somme des contributions) * 2.5
 *
 * Zéro dépendance npm externe (Node >= 18).
 *
 * Usage :
 *   node scripts/calc-usage-staging.mjs docs/usage-staging/reponses-staging.csv
 *   node scripts/calc-usage-staging.mjs docs/usage-staging/reponses-staging.csv --json
 */

import fs from 'node:fs';
import path from 'node:path';

const REQUIRED_COLUMNS = [
  'participant_id',
  'date',
  'role',
  'appareil',
  'etape',
  'reussi',
  'bloque',
  'duree_sec',
  'aisance_1_7',
  'commentaire',
  'sus_q1',
  'sus_q2',
  'sus_q3',
  'sus_q4',
  'sus_q5',
  'sus_q6',
  'sus_q7',
  'sus_q8',
  'sus_q9',
  'sus_q10',
  'confiance_donnees_1_5',
  'confiance_verif_1_5',
  'confiance_saisies_1_5',
];

const CONFIDENCE_FIELDS = [
  { key: 'confiance_donnees_1_5', label: 'Mes données personnelles sont protégées' },
  { key: 'confiance_verif_1_5', label: 'Les comptes et les offres sont vérifiés' },
  { key: 'confiance_saisies_1_5', label: "Ce que j'ai saisi ou envoyé est conservé" },
];

const NON_EMPTY_COLUMNS = REQUIRED_COLUMNS.filter((c) => c !== 'commentaire');
const VALID_ROLES = new Set(['CANDIDAT', 'ENTREPRISE']);
const STEPS_BY_ROLE = {
  CANDIDAT: ['A1', 'A2', 'A3', 'A4'],
  ENTREPRISE: ['B1', 'B2', 'B3', 'B4'],
};
const VALID_STEPS = new Set(['A1', 'A2', 'A3', 'A4', 'B1', 'B2', 'B3', 'B4']);

const TARGETS = {
  minParticipants: 15,
  successRatePct: 60,
  blockRatePct: 20,
  susMean: 68,
  maxMedianStepSec: 180,
  minConfidenceMean: 4.0,
};

function formatVerdict(sampleComplete, sampleCount, conditionMet) {
  if (!sampleComplete) {
    return `échantillon incomplet (${sampleCount}/${TARGETS.minParticipants})`;
  }
  return conditionMet ? 'ATTEINTE' : 'NON ATTEINTE';
}

function parseCsvLine(line) {
  const result = [];
  let current = '';
  let inQuotes = false;

  for (let i = 0; i < line.length; i += 1) {
    const ch = line[i];
    if (ch === '"') {
      if (inQuotes && line[i + 1] === '"') {
        current += '"';
        i += 1;
      } else {
        inQuotes = !inQuotes;
      }
    } else if (ch === ',' && !inQuotes) {
      result.push(current.trim());
      current = '';
    } else {
      current += ch;
    }
  }
  result.push(current.trim());
  return result;
}

function median(values) {
  if (values.length === 0) return null;
  const sorted = [...values].sort((a, b) => a - b);
  const mid = Math.floor(sorted.length / 2);
  if (sorted.length % 2 === 1) return sorted[mid];
  return (sorted[mid - 1] + sorted[mid]) / 2;
}

function mean(values) {
  if (values.length === 0) return null;
  return values.reduce((acc, v) => acc + v, 0) / values.length;
}

function round(value, digits = 2) {
  if (value === null || Number.isNaN(value)) return null;
  const factor = 10 ** digits;
  return Math.round(value * factor) / factor;
}

function normalizeBoolToken(raw) {
  const v = String(raw || '').trim().toUpperCase();
  if (v === 'OUI' || v === 'YES' || v === 'TRUE' || v === '1') return true;
  if (v === 'NON' || v === 'NO' || v === 'FALSE' || v === '0') return false;
  return null;
}

function computeSusScore(susValues) {
  let sum = 0;
  for (let i = 0; i < 10; i += 1) {
    const score = susValues[i];
    // Items impairs (index pair) : score - 1 ; items pairs (index impair) : 5 - score
    sum += i % 2 === 0 ? score - 1 : 5 - score;
  }
  return sum * 2.5;
}

function main() {
  const args = process.argv.slice(2);
  const asJson = args.includes('--json');
  const fileArg = args.find((a) => !a.startsWith('--')) || 'docs/usage-staging/reponses-staging.csv';
  const resolvedPath = path.resolve(fileArg);

  if (!fs.existsSync(resolvedPath)) {
    console.error(`[calc-usage-staging] Fichier introuvable : ${resolvedPath}`);
    process.exit(1);
  }

  const rawContent = fs.readFileSync(resolvedPath, 'utf8').replace(/^\uFEFF/, '');
  const lines = rawContent.split(/\r?\n/).filter((l) => l.trim().length > 0);

  if (lines.length === 0) {
    console.error('[calc-usage-staging] Le fichier CSV est vide.');
    process.exit(1);
  }

  const header = parseCsvLine(lines[0]).map((h) => h.toLowerCase());
  const missingColumns = REQUIRED_COLUMNS.filter((col) => !header.includes(col));
  if (missingColumns.length > 0) {
    console.error(`[calc-usage-staging] Colonnes manquantes : ${missingColumns.join(', ')}`);
    process.exit(1);
  }

  if (lines.length === 1) {
    console.error('[calc-usage-staging] Aucune ligne de réponse trouvée (en-tête seul).');
    process.exit(1);
  }

  const colIndex = Object.fromEntries(header.map((col, idx) => [col, idx]));
  const errors = [];
  const rows = [];

  for (let lineNo = 2; lineNo <= lines.length; lineNo += 1) {
    const cells = parseCsvLine(lines[lineNo - 1]);
    if (cells.length !== header.length) {
      errors.push(`Ligne ${lineNo} : ${cells.length} colonnes au lieu de ${header.length}`);
      continue;
    }

    const row = Object.fromEntries(REQUIRED_COLUMNS.map((col) => [col, cells[colIndex[col]]]));

    for (const col of NON_EMPTY_COLUMNS) {
      if (!row[col] || row[col].trim() === '') {
        errors.push(`Ligne ${lineNo} : cellule vide interdite pour "${col}"`);
      }
    }

    const role = row.role.toUpperCase();
    const etape = row.etape.toUpperCase();
    if (role && !VALID_ROLES.has(role)) {
      errors.push(`Ligne ${lineNo} : rôle invalide "${row.role}" (attendu : CANDIDAT ou ENTREPRISE)`);
    }
    if (etape && !VALID_STEPS.has(etape)) {
      errors.push(`Ligne ${lineNo} : étape invalide "${row.etape}" (attendu : A1-A4 ou B1-B4)`);
    } else if (VALID_ROLES.has(role) && !STEPS_BY_ROLE[role].includes(etape)) {
      errors.push(`Ligne ${lineNo} : étape "${etape}" incompatible avec le rôle "${role}"`);
    }

    const reussi = normalizeBoolToken(row.reussi);
    const bloque = normalizeBoolToken(row.bloque);
    if (row.reussi && reussi === null) {
      errors.push(`Ligne ${lineNo} : valeur invalide pour "reussi" ("${row.reussi}", attendu : OUI/NON)`);
    }
    if (row.bloque && bloque === null) {
      errors.push(`Ligne ${lineNo} : valeur invalide pour "bloque" ("${row.bloque}", attendu : OUI/NON)`);
    }

    const dureeSec = Number(row.duree_sec);
    if (!Number.isFinite(dureeSec) || dureeSec <= 0) {
      errors.push(`Ligne ${lineNo} : "duree_sec" doit être un nombre > 0 ("${row.duree_sec}")`);
    }

    const aisance = Number(row.aisance_1_7);
    if (!Number.isInteger(aisance) || aisance < 1 || aisance > 7) {
      errors.push(`Ligne ${lineNo} : "aisance_1_7" doit être un entier entre 1 et 7 ("${row.aisance_1_7}")`);
    }

    const susValues = [];
    for (let i = 1; i <= 10; i += 1) {
      const rawSus = row[`sus_q${i}`];
      const numSus = Number(rawSus);
      if (!Number.isInteger(numSus) || numSus < 1 || numSus > 5) {
        errors.push(`Ligne ${lineNo} : "sus_q${i}" doit être un entier entre 1 et 5 ("${rawSus}")`);
      } else {
        susValues.push(numSus);
      }
    }

    const confidenceValues = [];
    for (const { key } of CONFIDENCE_FIELDS) {
      const rawConf = row[key];
      const numConf = Number(rawConf);
      if (!Number.isInteger(numConf) || numConf < 1 || numConf > 5) {
        errors.push(`Ligne ${lineNo} : "${key}" doit être un entier entre 1 et 5 ("${rawConf}")`);
      } else {
        confidenceValues.push(numConf);
      }
    }

    rows.push({
      participantId: row.participant_id,
      role,
      etape,
      reussi,
      bloque,
      dureeSec,
      aisance,
      susValues,
      confidenceValues,
    });
  }

  // Vérifier que chaque participant a les 4 étapes de son rôle et des scores SUS cohérents
  const byParticipant = new Map();
  for (const r of rows) {
    if (!byParticipant.has(r.participantId)) byParticipant.set(r.participantId, []);
    byParticipant.get(r.participantId).push(r);
  }

  const susByParticipant = [];
  const confidenceByParticipant = [];
  for (const [pid, pRows] of byParticipant.entries()) {
    const role = pRows[0].role;
    const expectedSteps = STEPS_BY_ROLE[role] || [];
    const seenSteps = pRows.map((r) => r.etape);
    const missingSteps = expectedSteps.filter((s) => !seenSteps.includes(s));
    if (missingSteps.length > 0) {
      errors.push(`Participant ${pid} (${role}) : étapes manquantes (${missingSteps.join(', ')})`);
    }
    const firstSusKey = pRows[0].susValues.join(',');
    for (const r of pRows.slice(1)) {
      if (r.susValues.join(',') !== firstSusKey) {
        errors.push(`Participant ${pid} : les scores SUS (Q1-Q10) diffèrent entre les lignes`);
        break;
      }
    }
    const firstConfKey = pRows[0].confidenceValues.join(',');
    for (const r of pRows.slice(1)) {
      if (r.confidenceValues.join(',') !== firstConfKey) {
        errors.push(`Participant ${pid} : les notes de confiance U5 diffèrent entre les lignes`);
        break;
      }
    }
    if (pRows[0].susValues.length === 10) {
      susByParticipant.push({
        participantId: pid,
        role,
        sus: computeSusScore(pRows[0].susValues),
      });
    }
    if (pRows[0].confidenceValues.length === CONFIDENCE_FIELDS.length) {
      confidenceByParticipant.push({
        participantId: pid,
        role,
        values: pRows[0].confidenceValues,
      });
    }
  }

  if (errors.length > 0) {
    console.error(`[calc-usage-staging] VALIDATION ÉCHOUÉE (${errors.length} erreur(s)) :`);
    for (const err of errors) {
      console.error(`  - ${err}`);
    }
    process.exit(1);
  }

  const totalSteps = rows.length;
  const participantCount = byParticipant.size;
  const sampleComplete = participantCount >= TARGETS.minParticipants;
  const successCount = rows.filter((r) => r.reussi).length;
  const blockCount = rows.filter((r) => r.bloque).length;
  const allDurationsSec = rows.map((r) => r.dureeSec);
  const allSusScores = susByParticipant.map((p) => p.sus);

  const byStep = ['A1', 'A2', 'A3', 'A4', 'B1', 'B2', 'B3', 'B4'].map((step) => {
    const stepRows = rows.filter((r) => r.etape === step);
    const n = stepRows.length;
    const sCount = stepRows.filter((r) => r.reussi).length;
    const bCount = stepRows.filter((r) => r.bloque).length;
    const medSec = median(stepRows.map((r) => r.dureeSec));
    const dureeOk = medSec !== null ? medSec <= TARGETS.maxMedianStepSec : null;
    return {
      etape: step,
      n,
      reussi: sCount,
      tauxReussitePct: n ? round((sCount / n) * 100, 1) : null,
      bloques: bCount,
      tauxBlocagePct: n ? round((bCount / n) * 100, 1) : null,
      dureeMedianeSec: medSec !== null ? round(medSec, 1) : null,
      dureeMedianeMin: medSec !== null ? round(medSec / 60, 2) : null,
      dureeCibleAtteinte: dureeOk,
      verdictDuree:
        n === 0
          ? 'aucune donnée'
          : formatVerdict(sampleComplete, participantCount, dureeOk),
      aisanceMoyenne: n ? round(mean(stepRows.map((r) => r.aisance)), 2) : null,
    };
  });

  const allStepsDurationMet = byStep.every((s) => s.n > 0 && s.dureeCibleAtteinte === true);
  const successRatePct = (successCount / totalSteps) * 100;
  const blockRatePct = (blockCount / totalSteps) * 100;
  const susMeanVal = mean(allSusScores);

  const u5Confiance = CONFIDENCE_FIELDS.map((field, idx) => {
    const vals = confidenceByParticipant.map((p) => p.values[idx]);
    const avg = round(mean(vals), 2);
    return {
      key: field.key,
      label: field.label,
      moyenne: avg,
      cibleAtteinte: avg !== null && avg >= TARGETS.minConfidenceMean,
      verdict: formatVerdict(sampleComplete, participantCount, avg !== null && avg >= TARGETS.minConfidenceMean),
    };
  });
  const allConfidenceMet = u5Confiance.every((c) => c.cibleAtteinte);

  const summary = {
    source: resolvedPath,
    participants: participantCount,
    echantillonComplet: sampleComplete,
    etapesTotal: totalSteps,
    tauxReussitePct: round(successRatePct, 1),
    reussites: `${successCount}/${totalSteps}`,
    tauxBlocagePct: round(blockRatePct, 1),
    blocages: `${blockCount}/${totalSteps}`,
    dureeMedianeSec: round(median(allDurationsSec), 1),
    dureeMedianeMin: round(median(allDurationsSec) / 60, 2),
    susMoyen: round(susMeanVal, 1),
    susMedian: round(median(allSusScores), 1),
    susParParticipant: susByParticipant,
    u5Confiance,
    parEtape: byStep,
    cibles: {
      reussite: formatVerdict(sampleComplete, participantCount, successRatePct >= TARGETS.successRatePct),
      blocage: formatVerdict(sampleComplete, participantCount, blockRatePct <= TARGETS.blockRatePct),
      sus: formatVerdict(sampleComplete, participantCount, susMeanVal >= TARGETS.susMean),
      u5Confiance: formatVerdict(sampleComplete, participantCount, allConfidenceMet),
      dureeToutesEtapes: formatVerdict(sampleComplete, participantCount, allStepsDurationMet),
    },
  };

  if (asJson) {
    console.log(JSON.stringify(summary, null, 2));
    return;
  }

  console.log('=== Synthèse campagne staging (C5) ===');
  console.log(`Source       : ${summary.source}`);
  console.log(`Participants : ${summary.participants}/${TARGETS.minParticipants} (${summary.etapesTotal} exécutions d'étapes)`);
  console.log(
    `Réussite     : ${summary.reussites} (${summary.tauxReussitePct} %) — cible >= ${TARGETS.successRatePct} % : ${summary.cibles.reussite}`
  );
  console.log(
    `Blocages     : ${summary.blocages} (${summary.tauxBlocagePct} %) — cible <= ${TARGETS.blockRatePct} % : ${summary.cibles.blocage}`
  );
  console.log(
    `Durée médiane: ${summary.dureeMedianeSec} s (${summary.dureeMedianeMin} min) — cible <= 3 min (180 s) / étape : ${summary.cibles.dureeToutesEtapes}`
  );
  console.log(
    `SUS moyen    : ${summary.susMoyen} / 100 (médiane : ${summary.susMedian}) — cible >= ${TARGETS.susMean} : ${summary.cibles.sus}`
  );
  console.log(`Confiance U5 : cible >= ${TARGETS.minConfidenceMean} / 5 chacun : ${summary.cibles.u5Confiance}`);
  for (const c of u5Confiance) {
    console.log(`  - ${c.label} : ${c.moyenne} / 5 (${c.verdict})`);
  }
  console.log('\nPar étape (cible durée médiane <= 180 s / 3 min) :');
  for (const s of byStep) {
    if (s.n === 0) {
      console.log(`  ${s.etape} (n=0) | aucune donnée | verdict durée : ${s.verdictDuree}`);
      continue;
    }
    console.log(
      `  ${s.etape} (n=${s.n}) | réussite ${s.tauxReussitePct}% | blocage ${s.tauxBlocagePct}% | médiane ${s.dureeMedianeSec}s (${s.dureeMedianeMin} min) | verdict durée : ${s.verdictDuree} | aisance ${s.aisanceMoyenne}/7`
    );
  }
}

main();
