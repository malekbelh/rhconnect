import fs from 'node:fs';
import path from 'node:path';
import os from 'node:os';
import { createRequire } from 'node:module';
import { fileURLToPath } from 'node:url';
import lighthouse from 'lighthouse';
import desktopConfig from 'lighthouse/core/config/desktop-config.js';
import puppeteer from 'puppeteer';

const require = createRequire(import.meta.url);
const axePackage = require('axe-core/package.json');
const lighthousePackage = require('lighthouse/package.json');
const puppeteerPackage = require('puppeteer/package.json');
const axeSourcePath = require.resolve('axe-core/axe.min.js');

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const REPO_ROOT = path.resolve(__dirname, '../..');
const OUT_DIR = path.resolve(process.env.OUT_DIR || path.join(REPO_ROOT, 'docs/mesures/v0'));
const HTML_DIR = path.join(OUT_DIR, 'lighthouse-html');

const PUBLIC_URL = (process.env.PUBLIC_URL || 'http://localhost:5173').replace(/\/$/, '');
const ADMIN_URL = (process.env.ADMIN_URL || 'http://localhost:4200').replace(/\/$/, '');
const API_URL = (process.env.API_URL || 'http://localhost:8080/api').replace(/\/$/, '');
// TEST ONLY: identifiants de demonstration publics du DatabaseSeeder v0-baseline (aucun secret reel).
// Surcharger via variables d'environnement SEED_PASSWORD, CANDIDAT_EMAIL, ENTREPRISE_EMAIL, ADMIN_EMAIL.
const SEED_PASSWORD = process.env.SEED_PASSWORD || 'RhConnect2026!';
const LH_RUNS_RAW = (process.env.LH_RUNS || 'hybrid').toLowerCase();
const LH_RUNS = LH_RUNS_RAW === 'hybrid' ? 1 : Math.max(1, Number.parseInt(LH_RUNS_RAW, 10));
const REPRESENTATIVE_3RUN_IDS = new Set([
  'public-accueil',
  'public-connexion',
  'public-inscription',
  'candidat-dashboard',
  'candidat-profil',
  'candidat-offres',
  'entreprise-dashboard',
  'entreprise-offres',
  'entreprise-nouvelle-offre',
  'entreprise-modifier-offre',
  'admin-login',
  'admin-dashboard',
  'admin-verifications',
]);

function getRunsForRoute(routeId) {
  if (LH_RUNS_RAW === 'hybrid') {
    return REPRESENTATIVE_3RUN_IDS.has(routeId) ? 3 : 1;
  }
  return LH_RUNS;
}

const ACCOUNTS = {
  candidat: {
    app: 'public',
    baseUrl: PUBLIC_URL,
    loginPath: '/auth/login',
    emailSelector: '#login-email',
    passwordSelector: '#login-password',
    submitSelector: 'button[type="submit"]',
    expectedPathPrefix: '/candidate',
    email: process.env.CANDIDAT_EMAIL || 'mariem.gharbi@rhconnect.tn', // TEST ONLY (seed v0)
    password: SEED_PASSWORD,
  },
  entreprise: {
    app: 'public',
    baseUrl: PUBLIC_URL,
    loginPath: '/auth/login',
    emailSelector: '#login-email',
    passwordSelector: '#login-password',
    submitSelector: 'button[type="submit"]',
    expectedPathPrefix: '/company',
    email: process.env.ENTREPRISE_EMAIL || 'contact@instadeep.tn', // TEST ONLY (seed v0)
    password: SEED_PASSWORD,
  },
  admin: {
    app: 'admin',
    baseUrl: ADMIN_URL,
    loginPath: '/login',
    emailSelector: '#email',
    passwordSelector: '#password',
    submitSelector: 'button[type="submit"]',
    expectedPathPrefix: '/dashboard',
    email: process.env.ADMIN_EMAIL || 'admin@rhconnect.tn', // TEST ONLY (seed v0)
    password: SEED_PASSWORD,
  },
};

const ROUTES_BY_SCOPE = {
  public: [
    { id: 'public-accueil', interface: 'frontend-public', role: 'public', auth: false, url: `${PUBLIC_URL}/` },
    { id: 'public-connexion', interface: 'frontend-public', role: 'public', auth: false, url: `${PUBLIC_URL}/auth/login` },
    { id: 'public-inscription', interface: 'frontend-public', role: 'public', auth: false, url: `${PUBLIC_URL}/auth/register` },
    { id: 'public-mot-de-passe-oublie', interface: 'frontend-public', role: 'public', auth: false, url: `${PUBLIC_URL}/auth/forgot-password` },
  ],
  candidat: [
    { id: 'candidat-dashboard', interface: 'frontend-public', role: 'candidat', auth: true, url: `${PUBLIC_URL}/candidate/dashboard` },
    { id: 'candidat-profil', interface: 'frontend-public', role: 'candidat', auth: true, url: `${PUBLIC_URL}/candidate/profile` },
    { id: 'candidat-offres', interface: 'frontend-public', role: 'candidat', auth: true, url: `${PUBLIC_URL}/candidate/offers` },
    { id: 'candidat-candidatures', interface: 'frontend-public', role: 'candidat', auth: true, url: `${PUBLIC_URL}/candidate/applications` },
    { id: 'candidat-verification', interface: 'frontend-public', role: 'candidat', auth: true, url: `${PUBLIC_URL}/candidate/verification` },
    { id: 'candidat-ia', interface: 'frontend-public', role: 'candidat', auth: true, url: `${PUBLIC_URL}/candidate/ai-assistant` },
    { id: 'candidat-parametres', interface: 'frontend-public', role: 'candidat', auth: true, url: `${PUBLIC_URL}/candidate/settings` },
    { id: 'candidat-notifications', interface: 'frontend-public', role: 'candidat', auth: true, url: `${PUBLIC_URL}/candidate/notifications` },
  ],
  entreprise: [
    { id: 'entreprise-dashboard', interface: 'frontend-public', role: 'entreprise', auth: true, url: `${PUBLIC_URL}/company/dashboard` },
    { id: 'entreprise-offres', interface: 'frontend-public', role: 'entreprise', auth: true, url: `${PUBLIC_URL}/company/offers` },
    { id: 'entreprise-nouvelle-offre', interface: 'frontend-public', role: 'entreprise', auth: true, url: `${PUBLIC_URL}/company/offers/new` },
    { id: 'entreprise-profil', interface: 'frontend-public', role: 'entreprise', auth: true, url: `${PUBLIC_URL}/company/profile` },
    { id: 'entreprise-candidatures', interface: 'frontend-public', role: 'entreprise', auth: true, url: `${PUBLIC_URL}/company/applications` },
    { id: 'entreprise-dossiers', interface: 'frontend-public', role: 'entreprise', auth: true, url: `${PUBLIC_URL}/company/dossiers` },
    { id: 'entreprise-stats', interface: 'frontend-public', role: 'entreprise', auth: true, url: `${PUBLIC_URL}/company/stats` },
    { id: 'entreprise-ia', interface: 'frontend-public', role: 'entreprise', auth: true, url: `${PUBLIC_URL}/company/ai-assistant` },
    { id: 'entreprise-parametres', interface: 'frontend-public', role: 'entreprise', auth: true, url: `${PUBLIC_URL}/company/settings` },
    { id: 'entreprise-verification', interface: 'frontend-public', role: 'entreprise', auth: true, url: `${PUBLIC_URL}/company/verification` },
    { id: 'entreprise-notifications', interface: 'frontend-public', role: 'entreprise', auth: true, url: `${PUBLIC_URL}/company/notifications` },
  ],
  admin: [
    { id: 'admin-login', interface: 'backoffice-admin', role: 'admin-public', auth: false, url: `${ADMIN_URL}/login` },
    { id: 'admin-dashboard', interface: 'backoffice-admin', role: 'admin', auth: true, url: `${ADMIN_URL}/dashboard` },
    { id: 'admin-users', interface: 'backoffice-admin', role: 'admin', auth: true, url: `${ADMIN_URL}/users` },
    { id: 'admin-offers', interface: 'backoffice-admin', role: 'admin', auth: true, url: `${ADMIN_URL}/offers` },
    { id: 'admin-applications', interface: 'backoffice-admin', role: 'admin', auth: true, url: `${ADMIN_URL}/applications` },
    { id: 'admin-verifications', interface: 'backoffice-admin', role: 'admin', auth: true, url: `${ADMIN_URL}/verifications` },
    { id: 'admin-reporting', interface: 'backoffice-admin', role: 'admin', auth: true, url: `${ADMIN_URL}/reporting` },
    { id: 'admin-settings', interface: 'backoffice-admin', role: 'admin', auth: true, url: `${ADMIN_URL}/settings` },
    { id: 'admin-notifications', interface: 'backoffice-admin', role: 'admin', auth: true, url: `${ADMIN_URL}/notifications` },
  ],
};

function findChromeExecutable() {
  const candidates = [
    process.env.CHROME_PATH,
    process.env.PUPPETEER_EXECUTABLE_PATH,
    '/usr/bin/chromium',
    '/usr/bin/chromium-browser',
    '/usr/bin/google-chrome',
    'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe',
    'C:\\Program Files (x86)\\Google\\Chrome\\Application\\chrome.exe',
    'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
  ].filter(Boolean);

  for (const candidate of candidates) {
    if (fs.existsSync(candidate)) {
      return candidate;
    }
  }
  return undefined;
}

function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

function round(val, digits = 2) {
  if (val === null || val === undefined || Number.isNaN(val)) return null;
  const factor = 10 ** digits;
  return Math.round(val * factor) / factor;
}

function median(values) {
  const nums = values.filter((v) => typeof v === 'number' && !Number.isNaN(v)).sort((a, b) => a - b);
  if (nums.length === 0) return null;
  const mid = Math.floor(nums.length / 2);
  return nums.length % 2 === 0 ? (nums[mid - 1] + nums[mid]) / 2 : nums[mid];
}

function average(values) {
  const nums = values.filter((v) => typeof v === 'number' && !Number.isNaN(v));
  if (nums.length === 0) return null;
  return round(nums.reduce((a, b) => a + b, 0) / nums.length, 2);
}

function isLoginPathname(pathname) {
  return pathname === '/login' || pathname === '/auth/login';
}

async function clearOriginStorage(page, baseUrl) {
  await page.goto(baseUrl, { waitUntil: 'domcontentloaded', timeout: 30000 });
  await page.evaluate(() => {
    localStorage.clear();
    sessionStorage.clear();
  });
}

async function loginRole(page, roleName) {
  const cfg = ACCOUNTS[roleName];
  if (!cfg) return;

  console.log(`\n[AUTH] Connexion au role "${roleName}" (${cfg.email}) via ${cfg.baseUrl}${cfg.loginPath}...`);
  await clearOriginStorage(page, cfg.baseUrl);
  await page.goto(`${cfg.baseUrl}${cfg.loginPath}`, { waitUntil: 'networkidle2', timeout: 45000 });

  await page.waitForSelector(cfg.emailSelector, { visible: true, timeout: 15000 });
  await page.waitForSelector(cfg.passwordSelector, { visible: true, timeout: 15000 });

  await page.click(cfg.emailSelector, { clickCount: 3 });
  await page.type(cfg.emailSelector, cfg.email, { delay: 10 });
  await page.click(cfg.passwordSelector, { clickCount: 3 });
  await page.type(cfg.passwordSelector, cfg.password, { delay: 10 });

  await page.waitForFunction(
    (sel) => {
      const btn = document.querySelector(sel);
      return btn && !btn.disabled;
    },
    { timeout: 10000 },
    cfg.submitSelector
  );

  await Promise.all([
    page.click(cfg.submitSelector),
    page.waitForFunction(
      (prefix) => {
        const token = localStorage.getItem('rhconnect_access_token');
        return Boolean(token) && window.location.pathname.startsWith(prefix);
      },
      { timeout: 25000 },
      cfg.expectedPathPrefix
    ),
  ]);

  await sleep(800);
  const currentPath = new URL(page.url()).pathname;
  const hasToken = await page.evaluate(() => Boolean(localStorage.getItem('rhconnect_access_token')));
  console.log(`[AUTH] Succes "${roleName}" -> ${currentPath} (token=${hasToken})`);
}

async function discoverDynamicOfferRoute(page, roleName) {
  try {
    const token = await page.evaluate(() => localStorage.getItem('rhconnect_access_token'));
    if (!token) return null;
    const endpoint = roleName === 'entreprise' ? `${API_URL}/offers/my` : `${API_URL}/offers?page=0&limit=5`;
    const res = await fetch(endpoint, {
      headers: { Authorization: `Bearer ${token}` },
    });
    if (!res.ok) return null;
    const data = await res.json();
    const list = Array.isArray(data) ? data : data?.content || data?.offers || [];
    const firstOffer = list[0];
    if (!firstOffer?.id) return null;
    if (roleName === 'candidat') {
      return {
        id: 'candidat-offre-detail',
        interface: 'frontend-public',
        role: 'candidat',
        auth: true,
        url: `${PUBLIC_URL}/candidate/offers/${firstOffer.id}`,
      };
    }
    if (roleName === 'entreprise') {
      return {
        id: 'entreprise-modifier-offre',
        interface: 'frontend-public',
        role: 'entreprise',
        auth: true,
        url: `${PUBLIC_URL}/company/offers/${firstOffer.id}/edit`,
      };
    }
  } catch {
    return null;
  }
  return null;
}

async function runAxeOnPage(page, route) {
  await page.setViewport({ width: 1350, height: 940, deviceScaleFactor: 1 });
  await page.goto(route.url, { waitUntil: 'networkidle2', timeout: 45000 });
  await sleep(1500);
  // Wait briefly if a full-page spinner is still visible
  await page
    .waitForFunction(() => !document.querySelector('.animate-spin'), { timeout: 5000 })
    .catch(() => {});

  const finalUrl = page.url();
  const finalPath = new URL(finalUrl).pathname;
  const redirectedToLogin = route.auth && isLoginPathname(finalPath);
  if (redirectedToLogin) {
    throw new Error(`Redirection inattendue vers ${finalPath} lors de l'audit axe-core de ${route.url}`);
  }

  await page.addScriptTag({ path: axeSourcePath });
  const results = await page.evaluate(async () => {
    return await window.axe.run(document);
  });

  const violations = (results.violations || []).map((v) => ({
    id: v.id,
    impact: v.impact || 'minor',
    description: v.description,
    help: v.help,
    helpUrl: v.helpUrl,
    tags: v.tags,
    nodeCount: v.nodes?.length || 0,
    nodes: (v.nodes || []).slice(0, 5).map((n) => ({
      target: n.target,
      html: (n.html || '').slice(0, 220),
      failureSummary: n.failureSummary,
    })),
  }));

  return {
    id: route.id,
    interface: route.interface,
    role: route.role,
    url: route.url,
    finalUrl,
    redirectedToLogin,
    passesCount: results.passes?.length || 0,
    incompleteCount: results.incomplete?.length || 0,
    inapplicableCount: results.inapplicable?.length || 0,
    violationsCount: violations.length,
    totalNodesImpacted: violations.reduce((acc, v) => acc + v.nodeCount, 0),
    violations,
  };
}

function extractLighthouseMetrics(lhr) {
  const cats = lhr.categories || {};
  const audits = lhr.audits || {};
  const resourceItems = audits['resource-summary']?.details?.items || [];
  const totalBytesItem = resourceItems.find((i) => i.resourceType === 'total');
  const scriptBytesItem = resourceItems.find((i) => i.resourceType === 'script');
  const imageBytesItem = resourceItems.find((i) => i.resourceType === 'image');

  const failingByCategory = {};
  for (const catKey of ['performance', 'accessibility', 'best-practices', 'seo']) {
    const refs = cats[catKey]?.auditRefs || [];
    failingByCategory[catKey] = refs
      .map((r) => ({ id: r.id, weight: r.weight, audit: audits[r.id] }))
      .filter((x) => x.audit && x.audit.score !== null && x.audit.score < 1 && x.audit.scoreDisplayMode !== 'notApplicable' && x.audit.scoreDisplayMode !== 'informative')
      .map((x) => ({
        id: x.id,
        title: x.audit.title,
        score: round(x.audit.score, 2),
        displayValue: x.audit.displayValue || null,
      }));
  }

  return {
    finalUrl: lhr.finalDisplayedUrl || lhr.finalUrl,
    scores: {
      performance: cats.performance?.score !== null ? Math.round(cats.performance.score * 100) : null,
      accessibility: cats.accessibility?.score !== null ? Math.round(cats.accessibility.score * 100) : null,
      bestPractices: cats['best-practices']?.score !== null ? Math.round(cats['best-practices'].score * 100) : null,
      seo: cats.seo?.score !== null ? Math.round(cats.seo.score * 100) : null,
    },
    metrics: {
      fcp_ms: round(audits['first-contentful-paint']?.numericValue, 0),
      lcp_ms: round(audits['largest-contentful-paint']?.numericValue, 0),
      tbt_ms: round(audits['total-blocking-time']?.numericValue, 0),
      cls: round(audits['cumulative-layout-shift']?.numericValue, 4),
      si_ms: round(audits['speed-index']?.numericValue, 0),
      tti_ms: round(audits['interactive']?.numericValue, 0),
      totalByteWeight_bytes: audits['total-byte-weight']?.numericValue ?? totalBytesItem?.transferSize ?? null,
      jsTransfer_bytes: scriptBytesItem?.transferSize ?? null,
      imageTransfer_bytes: imageBytesItem?.transferSize ?? null,
      domElements: audits['dom-size']?.numericValue ?? null,
    },
    failingAudits: failingByCategory,
  };
}

async function runLighthouseOnRoute(chromePort, route) {
  const runs = [];
  let savedHtmlPath = null;
  const targetRuns = getRunsForRoute(route.id);

  for (let runIdx = 1; runIdx <= targetRuns; runIdx += 1) {
    const flags = {
      port: chromePort,
      output: ['json', 'html'],
      logLevel: 'error',
      disableStorageReset: true,
      onlyCategories: ['performance', 'accessibility', 'best-practices', 'seo'],
    };

    const result = await lighthouse(route.url, flags, desktopConfig);
    if (!result || !result.lhr) {
      throw new Error(`Lighthouse n'a pas retourne de LHR pour ${route.url}`);
    }

    const extracted = extractLighthouseMetrics(result.lhr);
    const finalPath = new URL(extracted.finalUrl).pathname;
    if (route.auth && isLoginPathname(finalPath)) {
      throw new Error(`Lighthouse a ete redirige vers ${finalPath} pour la route authentifiee ${route.url}`);
    }

    runs.push(extracted);

    if (runIdx === 1) {
      const htmlReport = Array.isArray(result.report) ? result.report[1] : result.report;
      savedHtmlPath = path.join(HTML_DIR, `${route.id}.html`);
      fs.writeFileSync(savedHtmlPath, htmlReport, 'utf8');
    }
  }

  return {
    id: route.id,
    interface: route.interface,
    role: route.role,
    auth: route.auth,
    url: route.url,
    finalUrl: runs[0].finalUrl,
    redirectedToLogin: false,
    runsCount: targetRuns,
    htmlReport: path.relative(REPO_ROOT, savedHtmlPath).replaceAll('\\', '/'),
    scores: {
      performance: Math.round(median(runs.map((r) => r.scores.performance))),
      accessibility: Math.round(median(runs.map((r) => r.scores.accessibility))),
      bestPractices: Math.round(median(runs.map((r) => r.scores.bestPractices))),
      seo: Math.round(median(runs.map((r) => r.scores.seo))),
    },
    metrics: {
      fcp_ms: median(runs.map((r) => r.metrics.fcp_ms)),
      lcp_ms: median(runs.map((r) => r.metrics.lcp_ms)),
      tbt_ms: median(runs.map((r) => r.metrics.tbt_ms)),
      cls: median(runs.map((r) => r.metrics.cls)),
      si_ms: median(runs.map((r) => r.metrics.si_ms)),
      tti_ms: median(runs.map((r) => r.metrics.tti_ms)),
      totalByteWeight_bytes: median(runs.map((r) => r.metrics.totalByteWeight_bytes)),
      jsTransfer_bytes: median(runs.map((r) => r.metrics.jsTransfer_bytes)),
      imageTransfer_bytes: median(runs.map((r) => r.metrics.imageTransfer_bytes)),
      domElements: median(runs.map((r) => r.metrics.domElements)),
    },
    failingAudits: runs[0].failingAudits,
    rawRuns: runs,
  };
}

function summarizeByGroup(pages, keyFn) {
  const groups = {};
  for (const p of pages) {
    if (p.error) continue;
    const k = keyFn(p);
    groups[k] = groups[k] || [];
    groups[k].push(p);
  }
  const summary = {};
  for (const [grp, items] of Object.entries(groups)) {
    summary[grp] = {
      pagesCount: items.length,
      performanceAvg: average(items.map((i) => i.scores.performance)),
      accessibilityAvg: average(items.map((i) => i.scores.accessibility)),
      bestPracticesAvg: average(items.map((i) => i.scores.bestPractices)),
      seoAvg: average(items.map((i) => i.scores.seo)),
      fcpAvg_ms: average(items.map((i) => i.metrics.fcp_ms)),
      lcpAvg_ms: average(items.map((i) => i.metrics.lcp_ms)),
      tbtAvg_ms: average(items.map((i) => i.metrics.tbt_ms)),
      clsAvg: average(items.map((i) => i.metrics.cls)),
    };
  }
  return summary;
}

function aggregateAxeViolations(axePages) {
  const byRule = new Map();
  for (const p of axePages) {
    if (p.error) continue;
    for (const v of p.violations) {
      const existing = byRule.get(v.id) || {
        id: v.id,
        impact: v.impact,
        description: v.description,
        help: v.help,
        helpUrl: v.helpUrl,
        pagesAffected: 0,
        totalNodes: 0,
        pages: [],
      };
      existing.pagesAffected += 1;
      existing.totalNodes += v.nodeCount;
      existing.pages.push({ id: p.id, interface: p.interface, nodeCount: v.nodeCount });
      byRule.set(v.id, existing);
    }
  }
  return Array.from(byRule.values()).sort(
    (a, b) => b.pagesAffected - a.pagesAffected || b.totalNodes - a.totalNodes
  );
}

function toCsv(pages) {
  const header = [
    'id',
    'interface',
    'role',
    'auth',
    'runs',
    'url',
    'final_url',
    'redirected_to_login',
    'performance',
    'accessibility',
    'best_practices',
    'seo',
    'fcp_ms',
    'lcp_ms',
    'tbt_ms',
    'cls',
    'si_ms',
    'tti_ms',
    'total_kb',
    'error',
  ].join(',');

  const rows = pages.map((p) => {
    const totalKb = p.metrics?.totalByteWeight_bytes ? round(p.metrics.totalByteWeight_bytes / 1024, 1) : '';
    const cols = [
      p.id,
      p.interface,
      p.role,
      p.auth,
      p.runsCount ?? '',
      p.url,
      p.finalUrl || '',
      Boolean(p.redirectedToLogin),
      p.scores?.performance ?? '',
      p.scores?.accessibility ?? '',
      p.scores?.bestPractices ?? '',
      p.scores?.seo ?? '',
      p.metrics?.fcp_ms ?? '',
      p.metrics?.lcp_ms ?? '',
      p.metrics?.tbt_ms ?? '',
      p.metrics?.cls ?? '',
      p.metrics?.si_ms ?? '',
      p.metrics?.tti_ms ?? '',
      totalKb,
      p.error ? `"${String(p.error).replaceAll('"', '""')}"` : '',
    ];
    return cols.join(',');
  });

  return [header, ...rows].join('\n') + '\n';
}

async function checkService(url, name) {
  const res = await fetch(url);
  if (!res.ok) {
    throw new Error(`Service ${name} (${url}) a repondu HTTP ${res.status}`);
  }
}

async function main() {
  const arg = (process.argv[2] || 'all').toLowerCase();
  const validScopes = ['all', 'public', 'candidat', 'entreprise', 'admin'];
  if (!validScopes.includes(arg)) {
    console.error(`Usage: node measure-web.mjs [${validScopes.join('|')}]`);
    process.exit(1);
  }

  const scopesToRun = arg === 'all' ? ['public', 'candidat', 'entreprise', 'admin'] : [arg];
  fs.mkdirSync(HTML_DIR, { recursive: true });

  console.log('[PREFLIGHT] Verification des 3 services...');
  await checkService(`${API_URL.replace(/\/api$/, '')}/v3/api-docs`, 'Backend API');
  await checkService(`${PUBLIC_URL}/`, 'Frontend Public');
  await checkService(`${ADMIN_URL}/`, 'Backoffice Admin');
  console.log('[PREFLIGHT] Backend, Frontend Public et Backoffice Admin repondent.');

  const executablePath = findChromeExecutable();
  console.log(`[BROWSER] Lancement Chrome/Chromium: ${executablePath || 'Puppeteer bundled'}`);

  const browser = await puppeteer.launch({
    executablePath,
    headless: 'new',
    args: [
      '--no-sandbox',
      '--disable-setuid-sandbox',
      '--disable-dev-shm-usage',
      '--disable-gpu',
      '--window-size=1350,940',
    ],
  });

  const chromePort = Number(new URL(browser.wsEndpoint()).port);
  const chromeVersion = await browser.version();
  const lighthouseResults = [];
  const axeResults = [];

  try {
    const page = await browser.newPage();

    for (const scope of scopesToRun) {
      let routes = [...ROUTES_BY_SCOPE[scope]];

      if (scope === 'public') {
        await clearOriginStorage(page, PUBLIC_URL);
      } else if (scope === 'candidat') {
        await loginRole(page, 'candidat');
        const dynamicOffer = await discoverDynamicOfferRoute(page, 'candidat');
        if (dynamicOffer) routes.push(dynamicOffer);
      } else if (scope === 'entreprise') {
        await loginRole(page, 'entreprise');
        const dynamicEditOffer = await discoverDynamicOfferRoute(page, 'entreprise');
        if (dynamicEditOffer) routes.push(dynamicEditOffer);
      } else if (scope === 'admin') {
        // Measure /login unauthenticated first, then authenticate for the remaining routes
        const [loginRoute, ...authAdminRoutes] = routes;
        await clearOriginStorage(page, ADMIN_URL);
        routes = [loginRoute];
        for (const r of routes) {
          console.log(`\n[MEASURE] ${r.id} -> ${r.url}`);
          try {
            const axe = await runAxeOnPage(page, r);
            axeResults.push(axe);
            const lh = await runLighthouseOnRoute(chromePort, r);
            lighthouseResults.push(lh);
            console.log(`  LH: Perf=${lh.scores.performance} A11y=${lh.scores.accessibility} BP=${lh.scores.bestPractices} SEO=${lh.scores.seo} | axe violations=${axe.violationsCount}`);
          } catch (err) {
            console.error(`  [ERROR] ${r.id}: ${err.message}`);
            lighthouseResults.push({ id: r.id, interface: r.interface, role: r.role, auth: r.auth, url: r.url, error: err.message });
            axeResults.push({ id: r.id, interface: r.interface, role: r.role, url: r.url, error: err.message });
          }
        }
        await loginRole(page, 'admin');
        routes = authAdminRoutes;
      }

      for (const r of routes) {
        console.log(`\n[MEASURE] ${r.id} -> ${r.url}`);
        try {
          const axe = await runAxeOnPage(page, r);
          axeResults.push(axe);
          const lh = await runLighthouseOnRoute(chromePort, r);
          lighthouseResults.push(lh);
          console.log(
            `  LH: Perf=${lh.scores.performance} A11y=${lh.scores.accessibility} BP=${lh.scores.bestPractices} SEO=${lh.scores.seo} | axe violations=${axe.violationsCount} (nodes=${axe.totalNodesImpacted})`
          );
        } catch (err) {
          console.error(`  [ERROR] ${r.id}: ${err.message}`);
          const redirected = err.message.includes('Redirection') || err.message.includes('redirige');
          lighthouseResults.push({
            id: r.id,
            interface: r.interface,
            role: r.role,
            auth: r.auth,
            url: r.url,
            redirectedToLogin: redirected,
            error: err.message,
          });
          axeResults.push({
            id: r.id,
            interface: r.interface,
            role: r.role,
            url: r.url,
            redirectedToLogin: redirected,
            error: err.message,
          });
        }
      }
    }
  } finally {
    await browser.close();
  }

  const cpus = os.cpus() || [];
  const metadata = {
    generatedAt: new Date().toISOString(),
    targetRef: 'v0-baseline',
    targetCommit: process.env.COMMIT_V0 || '2106a26',
    scope: arg,
    runsPerPage: LH_RUNS_RAW === 'hybrid' ? 'hybrid (3 sur 13 pages representatives, 1 sur 21 pages)' : LH_RUNS,
    representative3RunIds: LH_RUNS_RAW === 'hybrid' ? Array.from(REPRESENTATIVE_3RUN_IDS) : undefined,
    lighthouseConfig: 'desktop (disableStorageReset=true)',
    lighthouseSettings: {
      formFactor: desktopConfig.settings?.formFactor || 'desktop',
      throttlingMethod: 'simulate',
      throttling: desktopConfig.settings?.throttling || null,
      screenEmulation: desktopConfig.settings?.screenEmulation || null,
    },
    environment: {
      os: `${os.type()} ${os.release()} (${os.arch()})`,
      cpuModel: cpus[0]?.model || 'unknown',
      cpuCores: cpus.length,
      ramTotalGB: round(os.totalmem() / (1024 ** 3), 2),
      node: process.version,
      chrome: chromeVersion,
      lighthouse: lighthousePackage.version,
      axeCore: axePackage.version,
      puppeteer: puppeteerPackage.version,
    },
    urls: {
      publicUrl: PUBLIC_URL,
      adminUrl: ADMIN_URL,
      apiUrl: API_URL,
    },
  };

  const lhPayload = {
    metadata,
    summaryByInterface: summarizeByGroup(lighthouseResults, (p) => p.interface),
    summaryByRole: summarizeByGroup(lighthouseResults, (p) => p.role),
    pages: lighthouseResults,
  };

  const axePayload = {
    metadata,
    summary: {
      totalPagesMeasured: axeResults.filter((p) => !p.error).length,
      totalErrors: axeResults.filter((p) => p.error).length,
      totalViolationOccurrences: axeResults.reduce((acc, p) => acc + (p.violationsCount || 0), 0),
      totalNodesImpacted: axeResults.reduce((acc, p) => acc + (p.totalNodesImpacted || 0), 0),
      topRules: aggregateAxeViolations(axeResults),
    },
    pages: axeResults,
  };

  fs.writeFileSync(path.join(OUT_DIR, 'lighthouse-v0.json'), JSON.stringify(lhPayload, null, 2), 'utf8');
  fs.writeFileSync(path.join(OUT_DIR, 'lighthouse-v0.csv'), toCsv(lighthouseResults), 'utf8');
  fs.writeFileSync(path.join(OUT_DIR, 'axe-v0.json'), JSON.stringify(axePayload, null, 2), 'utf8');

  console.log(`\n[DONE] Rapports generes dans ${OUT_DIR}:`);
  console.log(' - lighthouse-v0.json');
  console.log(' - lighthouse-v0.csv');
  console.log(' - axe-v0.json');
  console.log(' - lighthouse-html/');

  const failures = lighthouseResults.filter((r) => r.error || r.redirectedToLogin);
  if (failures.length > 0) {
    console.error(`\n[WARN] ${failures.length} page(s) en erreur ou redirigee(s) vers login.`);
    process.exitCode = 2;
  }
}

main().catch((err) => {
  console.error('[FATAL]', err);
  process.exit(1);
});
