#!/usr/bin/env node
/**
 * Script versionné et rejouable (idempotent) de données de staging pour RHConnect.
 *
 * Objectif (tâche C4, ligne 17 du plan d'action) :
 * garantir la présence des 4 prérequis nécessaires aux 8 tâches d'évaluation
 * d'usage (A1–A4 candidat, B1–B4 entreprise) sur un environnement local ou staging :
 *   1. Une entreprise validée (verified = true, verifiedStatus = VALIDE)
 *   2. Une offre PFE active (STAGE, DEBUTANT, matchingTags vide -> score >= 50)
 *   3. Une offre existante active (CDI, JUNIOR, pour le scénario B3)
 *   4. Une candidature vérifiée (VERIFIE, visible par l'entreprise pour B4)
 *
 * Aucun mot de passe en clair : lit obligatoirement SEED_PASSWORD.
 * Zéro dépendance npm externe : utilise uniquement fetch natif (Node >= 18).
 *
 * Usage :
 *   SEED_PASSWORD="..." API_URL="http://localhost:8080/api" node scripts/seed-staging.mjs
 */

const API_URL = (process.env.API_URL || 'http://localhost:8080/api').replace(/\/+$/, '');
const SEED_PASSWORD = process.env.SEED_PASSWORD;

if (!SEED_PASSWORD || !SEED_PASSWORD.trim()) {
  console.error(
    '[seed-staging] ERREUR : la variable d\'environnement SEED_PASSWORD est absente ou vide.\n' +
    'Définissez SEED_PASSWORD avant de lancer ce script (aucun mot de passe par défaut n\'est stocké dans le dépôt).\n' +
    'Exemple : SEED_PASSWORD="<votre-mot-de-passe>" API_URL="http://localhost:8080/api" node scripts/seed-staging.mjs'
  );
  process.exit(1);
}

// Comptes et données de staging déterministes pour permettre le rejeu sans doublon.
const ADMIN_EMAIL = process.env.SEED_ADMIN_EMAIL || 'admin@rhconnect.tn';
const COMPANY_EMAIL = 'staging-entreprise@rhconnect.tn';
const CANDIDATE_EMAIL = 'staging-candidat@rhconnect.tn';

const COMPANY_PROFILE = {
  companyName: 'StagingTech Tunisie',
  siret: '12345678901234',
  sector: 'Technologies de l\'information',
  size: '50-200',
  description: 'Éditeur tunisien de solutions web et mobiles pour les entreprises.',
  address: 'Tunis, Tunisie',
  phone: '+216 71 000 100',
  website: 'https://stagingtech.example.tn',
};

const CANDIDATE_PROFILE = {
  firstName: 'Sami',
  lastName: 'Ben Ali',
  phone: '+216 20 000 100',
  address: 'Tunis, Tunisie',
  bio: 'Développeur Java / React, à la recherche d\'un poste backend à Tunis.',
  competences: ['Java', 'Spring Boot', 'React', 'TypeScript'],
  matchingTags: [],
};

// Expiration fixée à +90 jours pour rester ouverte sur toute la campagne de test.
function futureDateISO(days = 90) {
  const d = new Date();
  d.setUTCDate(d.getUTCDate() + days);
  return d.toISOString().slice(0, 10);
}

const TODAY_ISO = new Date().toISOString().slice(0, 10);

const PFE_OFFER = {
  title: 'Stage PFE - Développeur Fullstack (React / Spring Boot)',
  description:
    'Rejoignez notre équipe produit pour un stage PFE de 6 mois. ' +
    'Vous concevrez et ferez évoluer un module web React/TypeScript et une API REST Spring Boot.',
  competencesRequises: ['React', 'Java', 'Spring Boot'],
  niveauExperience: 'DEBUTANT',
  typeContrat: 'STAGE',
  localisation: 'Tunis',
  salaireMin: 400,
  salaireMax: 600,
  // matchingTags vide : MatchingService attribue automatiquement +20 pts,
  // combiné au niveau DEBUTANT (+30 pts) -> score >= 50 pour tout nouveau candidat A1+A2.
  matchingTags: [],
  statut: 'ACTIVE',
};

const EXISTING_OFFER = {
  title: 'Ingénieur Backend Java / Spring Boot (Staging)',
  description:
    'Nous recherchons un ingénieur backend pour développer et maintenir nos API Java / Spring Boot ' +
    'et nos bases de données MongoDB.',
  competencesRequises: ['Java', 'Spring Boot', 'MongoDB'],
  niveauExperience: 'JUNIOR',
  typeContrat: 'CDI',
  localisation: 'Tunis',
  salaireMin: 1800,
  salaireMax: 2500,
  matchingTags: [],
  statut: 'ACTIVE',
};

async function apiRequest(path, { method = 'GET', token, body } = {}) {
  const headers = { 'Content-Type': 'application/json' };
  if (token) headers.Authorization = `Bearer ${token}`;

  const res = await fetch(`${API_URL}${path}`, {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });

  const rawText = await res.text();
  let data = null;
  if (rawText) {
    try {
      data = JSON.parse(rawText);
    } catch {
      data = rawText;
    }
  }

  return { ok: res.ok, status: res.status, data };
}

async function login(email, password) {
  const res = await apiRequest('/auth/login', {
    method: 'POST',
    body: { email, password },
  });
  if (!res.ok || !res.data?.accessToken) {
    throw new Error(`Connexion impossible pour ${email} (HTTP ${res.status}): ${JSON.stringify(res.data)}`);
  }
  return res.data;
}

async function ensureAccount({ email, role, extra }) {
  const loginAttempt = await apiRequest('/auth/login', {
    method: 'POST',
    body: { email, password: SEED_PASSWORD },
  });

  if (loginAttempt.ok && loginAttempt.data?.accessToken) {
    console.log(`[OK] Compte ${role} existant réutilisé : ${email}`);
    return { token: loginAttempt.data.accessToken, user: loginAttempt.data.user, created: false };
  }

  const registerAttempt = await apiRequest('/auth/register', {
    method: 'POST',
    body: { email, password: SEED_PASSWORD, role, ...extra },
  });

  if (registerAttempt.ok && registerAttempt.data?.accessToken) {
    console.log(`[CRÉÉ] Compte ${role} créé : ${email}`);
    return { token: registerAttempt.data.accessToken, user: registerAttempt.data.user, created: true };
  }

  throw new Error(
    `Impossible de créer ou connecter ${email} (login HTTP ${loginAttempt.status}, register HTTP ${registerAttempt.status}): ` +
    JSON.stringify(registerAttempt.data)
  );
}

async function findUserByEmail(adminToken, email) {
  let page = 0;
  while (page < 20) {
    const res = await apiRequest(`/auth/admin/users?page=${page}&size=50`, { token: adminToken });
    if (!res.ok) {
      throw new Error(`Lecture des utilisateurs admin échouée (HTTP ${res.status}): ${JSON.stringify(res.data)}`);
    }
    const content = Array.isArray(res.data?.content) ? res.data.content : [];
    const found = content.find((u) => (u.email || '').toLowerCase() === email.toLowerCase());
    if (found) return found;
    if (res.data?.last || page + 1 >= (res.data?.totalPages || 0)) break;
    page += 1;
  }
  return null;
}

function isOfferOpen(offer) {
  if (!offer) return false;
  if (!offer.dateExpiration) return true;
  return String(offer.dateExpiration).slice(0, 10) >= TODAY_ISO;
}

async function ensureOffer(adminToken, companyToken, companyId, offerPayload) {
  const myOffersRes = await apiRequest('/offers/my', { token: companyToken });
  if (!myOffersRes.ok) {
    throw new Error(`Lecture des offres de l'entreprise échouée (HTTP ${myOffersRes.status})`);
  }
  const myOffers = Array.isArray(myOffersRes.data) ? myOffersRes.data : [];
  const existing = myOffers.find(
    (o) => (o.title || '').trim().toLowerCase() === offerPayload.title.trim().toLowerCase() && isOfferOpen(o)
  );

  if (existing) {
    if (existing.statut !== 'ACTIVE') {
      const patchRes = await apiRequest(`/offers/admin/${existing.id}`, {
        method: 'PATCH',
        token: adminToken,
        body: { statut: 'ACTIVE', moderationComment: 'Réactivée par seed-staging.mjs' },
      });
      if (!patchRes.ok) {
        throw new Error(`Réactivation de l'offre "${offerPayload.title}" échouée (HTTP ${patchRes.status})`);
      }
      console.log(`[MIS À JOUR] Offre réactivée : ${offerPayload.title}`);
      return patchRes.data;
    }
    console.log(`[OK] Offre active existante : ${offerPayload.title}`);
    return existing;
  }

  const createRes = await apiRequest(`/offers?companyId=${encodeURIComponent(companyId)}`, {
    method: 'POST',
    token: adminToken,
    body: { ...offerPayload, dateExpiration: futureDateISO(90) },
  });

  if (!createRes.ok) {
    throw new Error(
      `Création de l'offre "${offerPayload.title}" échouée (HTTP ${createRes.status}): ${JSON.stringify(createRes.data)}`
    );
  }
  console.log(`[CRÉÉ] Offre active créée : ${offerPayload.title}`);
  return createRes.data;
}

async function main() {
  console.log(`[seed-staging] Cible API : ${API_URL}`);

  // 0. Vérifier la disponibilité du backend
  const health = await apiRequest('/public/health');
  if (!health.ok) {
    throw new Error(`Le backend ne répond pas sur ${API_URL}/public/health (HTTP ${health.status})`);
  }

  // 1. Connexion administrateur (créé au démarrage par DatabaseSeeder.ensureAdminExists si SEED_PASSWORD défini)
  const adminSession = await login(ADMIN_EMAIL, SEED_PASSWORD);
  const adminToken = adminSession.accessToken;
  console.log(`[OK] Administrateur connecté : ${ADMIN_EMAIL}`);

  // 2. Entreprise validée (prérequis B2, B3, B4)
  const companyAccount = await ensureAccount({
    email: COMPANY_EMAIL,
    role: 'COMPANY',
    extra: {
      companyName: COMPANY_PROFILE.companyName,
      siret: COMPANY_PROFILE.siret,
      phone: COMPANY_PROFILE.phone,
      address: COMPANY_PROFILE.address,
    },
  });

  const updateCompanyRes = await apiRequest('/companies/me', {
    method: 'PUT',
    token: companyAccount.token,
    body: COMPANY_PROFILE,
  });
  if (!updateCompanyRes.ok) {
    throw new Error(`Mise à jour profil entreprise échouée (HTTP ${updateCompanyRes.status}): ${JSON.stringify(updateCompanyRes.data)}`);
  }

  let companyProfile = updateCompanyRes.data;
  if (!companyProfile?.verified || companyProfile?.verifiedStatus !== 'VALIDE') {
    const adminCompanyUser = await findUserByEmail(adminToken, COMPANY_EMAIL);
    if (!adminCompanyUser) {
      throw new Error(`Utilisateur entreprise introuvable côté admin : ${COMPANY_EMAIL}`);
    }
    const toggleRes = await apiRequest(`/auth/admin/users/${adminCompanyUser.id}/toggle-verification`, {
      method: 'PATCH',
      token: adminToken,
    });
    if (!toggleRes.ok) {
      throw new Error(`Validation de l'entreprise échouée (HTTP ${toggleRes.status}): ${JSON.stringify(toggleRes.data)}`);
    }
    const refreshProfile = await apiRequest('/companies/me', { token: companyAccount.token });
    companyProfile = refreshProfile.data;
    if (!companyProfile?.verified || companyProfile?.verifiedStatus !== 'VALIDE') {
      // Si toggle a désactivé un état incohérent, un second appel réactive verified + VALIDE.
      await apiRequest(`/auth/admin/users/${adminCompanyUser.id}/toggle-verification`, {
        method: 'PATCH',
        token: adminToken,
      });
      companyProfile = (await apiRequest('/companies/me', { token: companyAccount.token })).data;
    }
    console.log(`[MIS À JOUR] Entreprise validée : ${COMPANY_EMAIL} (status=${companyProfile?.verifiedStatus})`);
  } else {
    console.log(`[OK] Entreprise déjà validée : ${COMPANY_EMAIL} (status=${companyProfile.verifiedStatus})`);
  }

  // 3. Offre PFE active (prérequis A3/A4) et offre existante (prérequis B3/B4)
  const pfeOffer = await ensureOffer(adminToken, companyAccount.token, companyProfile.id, PFE_OFFER);
  const existingOffer = await ensureOffer(adminToken, companyAccount.token, companyProfile.id, EXISTING_OFFER);

  // 4. Candidat de référence + candidature vérifiée (prérequis B4)
  const candidateAccount = await ensureAccount({
    email: CANDIDATE_EMAIL,
    role: 'CANDIDATE',
    extra: {
      firstName: CANDIDATE_PROFILE.firstName,
      lastName: CANDIDATE_PROFILE.lastName,
      phone: CANDIDATE_PROFILE.phone,
      address: CANDIDATE_PROFILE.address,
    },
  });

  const updateCandidateRes = await apiRequest('/candidates/me', {
    method: 'PUT',
    token: candidateAccount.token,
    body: CANDIDATE_PROFILE,
  });
  if (!updateCandidateRes.ok) {
    throw new Error(`Mise à jour profil candidat échouée (HTTP ${updateCandidateRes.status}): ${JSON.stringify(updateCandidateRes.data)}`);
  }

  const myAppsRes = await apiRequest('/applications/me', { token: candidateAccount.token });
  if (!myAppsRes.ok) {
    throw new Error(`Lecture des candidatures échouée (HTTP ${myAppsRes.status})`);
  }
  const myApps = Array.isArray(myAppsRes.data) ? myAppsRes.data : [];
  let targetApp = myApps.find((a) => a.offerId === existingOffer.id);

  if (!targetApp) {
    const createAppRes = await apiRequest('/applications', {
      method: 'POST',
      token: candidateAccount.token,
      body: {
        offerId: existingOffer.id,
        lettreMotivation: 'Bonjour, ce poste d\'ingénieur backend m\'intéresse beaucoup. Mon expérience en Java, Spring Boot et MongoDB correspond à vos besoins. Je reste disponible pour un entretien.',
      },
    });
    if (!createAppRes.ok) {
      throw new Error(`Création de la candidature échouée (HTTP ${createAppRes.status}): ${JSON.stringify(createAppRes.data)}`);
    }
    targetApp = createAppRes.data;
    console.log(`[CRÉÉ] Candidature créée sur "${existingOffer.title}" (statut=${targetApp.statut || targetApp.status})`);
  } else {
    const currentStatus = targetApp.statut || targetApp.status;
    if (currentStatus !== 'VERIFIE') {
      const resetRes = await apiRequest(`/applications/admin/${targetApp.id}/force-status`, {
        method: 'PATCH',
        token: adminToken,
        body: { statut: 'VERIFIE', motif: 'Réinitialisation idempotente par seed-staging.mjs' },
      });
      if (!resetRes.ok) {
        throw new Error(`Réinitialisation de la candidature échouée (HTTP ${resetRes.status}): ${JSON.stringify(resetRes.data)}`);
      }
      targetApp = resetRes.data;
      console.log(`[MIS À JOUR] Candidature remise à VERIFIE (id=${targetApp.id})`);
    } else {
      console.log(`[OK] Candidature déjà VERIFIE (id=${targetApp.id})`);
    }
  }

  // 5. Contrôles finaux
  const companyAppsRes = await apiRequest('/applications', { token: companyAccount.token });
  const companyApps = Array.isArray(companyAppsRes.data) ? companyAppsRes.data : [];
  const visibleApp = companyApps.find((a) => a.id === targetApp.id);

  if (!companyProfile?.verified || companyProfile?.verifiedStatus !== 'VALIDE') {
    throw new Error('Vérification finale échouée : entreprise non validée.');
  }
  if (!pfeOffer?.id || pfeOffer?.statut !== 'ACTIVE') {
    throw new Error('Vérification finale échouée : offre PFE non active.');
  }
  if (!existingOffer?.id || existingOffer?.statut !== 'ACTIVE') {
    throw new Error('Vérification finale échouée : offre existante non active.');
  }
  if (!visibleApp || (visibleApp.statut || visibleApp.status) !== 'VERIFIE') {
    throw new Error('Vérification finale échouée : candidature VERIFIE non visible côté entreprise.');
  }

  console.log('\n[seed-staging] SUCCÈS — Prérequis staging prêts :');
  console.log(`  - Entreprise validée : ${COMPANY_EMAIL} (id=${companyProfile.id}, status=${companyProfile.verifiedStatus})`);
  console.log(`  - Offre PFE active   : ${pfeOffer.title} (id=${pfeOffer.id}, type=${pfeOffer.typeContrat}, statut=${pfeOffer.statut})`);
  console.log(`  - Offre existante    : ${existingOffer.title} (id=${existingOffer.id}, type=${existingOffer.typeContrat}, statut=${existingOffer.statut})`);
  console.log(`  - Candidature        : id=${visibleApp.id}, statut=${visibleApp.statut || visibleApp.status}, visible côté entreprise=oui`);
}

main().catch((err) => {
  console.error(`[seed-staging] ÉCHEC : ${err.message}`);
  process.exit(1);
});
