/**
 * Centre de notifications candidat — RhConnect
 *
 * Architecture : les notifications sont construites côté client à partir
 * des données réelles (candidatures, vérification, profil).
 * Un endpoint backend `/notifications` peut être branché plus tard
 * en remplaçant la fonction `buildNotifications`.
 *
 * Persistance des lectures : localStorage (clé `rhconnect_read_notifs`).
 */
import client from './client';

export type NotifType =
  | 'APPLICATION_STATUS'   // changement de statut candidature
  | 'VERIFICATION_REJECTED' // pièce rejetée
  | 'VERIFICATION_VALIDATED' // dossier validé
  | 'OFFER_RECOMMENDED'    // nouvelle offre matchante
  | 'PROFILE_INCOMPLETE'   // profil à compléter
  | 'INTERVIEW_SCHEDULED'  // entretien planifié
  | 'APPLICATION_ACCEPTED' // candidature acceptée
  | 'APPLICATION_REFUSED'; // candidature refusée

export interface Notification {
  id: string;
  type: NotifType;
  title: string;
  message: string;
  link: string;
  createdAt: string;
  read: boolean;
}

const READ_KEY = 'rhconnect_read_notifs';
const DELETED_KEY = 'rhconnect_deleted_notifs';

function getReadIds(): Set<string> {
  try {
    const raw = localStorage.getItem(READ_KEY);
    return new Set(raw ? JSON.parse(raw) : []);
  } catch {
    return new Set();
  }
}

function saveReadIds(ids: Set<string>): void {
  try {
    localStorage.setItem(READ_KEY, JSON.stringify([...ids]));
  } catch {}
}

function getDeletedIds(): Set<string> {
  try {
    const raw = localStorage.getItem(DELETED_KEY);
    return new Set(raw ? JSON.parse(raw) : []);
  } catch {
    return new Set();
  }
}

function saveDeletedIds(ids: Set<string>): void {
  try {
    localStorage.setItem(DELETED_KEY, JSON.stringify([...ids]));
  } catch {}
}

/** Tente un endpoint backend, retourne null si absent (graceful) */
async function fetchFromBackend(): Promise<Notification[] | null> {
  try {
    const res = await client.get<any[]>('/notifications');
    if (Array.isArray(res.data)) return res.data;
    return null;
  } catch {
    return null; // endpoint non implémenté — on passe au fallback local
  }
}

/** Détecte le contexte actuel (candidat ou company) */
function getCurrentRole(): string {
  try {
    const stored = localStorage.getItem('rhconnect_user');
    if (!stored) return 'CANDIDATE';
    const user = JSON.parse(stored);
    return user?.role || 'CANDIDATE';
  } catch {
    return 'CANDIDATE';
  }
}

type RawNotif = Omit<Notification, 'read'>;

const now = (): string => new Date().toISOString();

/** Notification associée à chaque statut de candidature (les autres statuts n'en génèrent pas). */
const APPLICATION_NOTIFS: Record<
  string,
  { idPrefix: string; type: NotifType; title: string; message: (offerTitle: string, companyName?: string) => string }
> = {
  ENTRETIEN: {
    idPrefix: 'app-interview',
    type: 'INTERVIEW_SCHEDULED',
    title: 'Entretien planifié',
    message: (offerTitle, companyName) =>
      `${companyName || 'Une entreprise'} vous invite à un entretien pour le poste "${offerTitle}".`,
  },
  ACCEPTE: {
    idPrefix: 'app-accepted',
    type: 'APPLICATION_ACCEPTED',
    title: 'Candidature acceptée 🎉',
    message: (offerTitle, companyName) =>
      `Votre candidature pour "${offerTitle}"${companySuffix(companyName)} a été acceptée.`,
  },
  REFUSE: {
    idPrefix: 'app-refused',
    type: 'APPLICATION_REFUSED',
    title: 'Candidature non retenue',
    message: (offerTitle, companyName) =>
      `Votre candidature pour "${offerTitle}"${companySuffix(companyName)} n'a pas été retenue.`,
  },
  TRANSMIS: {
    idPrefix: 'app-transmis',
    type: 'APPLICATION_STATUS',
    title: 'Dossier transmis au recruteur',
    message: (offerTitle, companyName) =>
      `Votre dossier pour "${offerTitle}"${companySuffix(companyName)} a été transmis à l'entreprise.`,
  },
};

function companySuffix(companyName?: string): string {
  return companyName ? ` — ${companyName}` : '';
}

async function addApplications(notifs: RawNotif[]): Promise<void> {
  const res = await client.get<any[]>('/applications/me');
  for (const app of res.data || []) {
    const model = APPLICATION_NOTIFS[app.status || app.statut];
    if (!model) continue;
    notifs.push({
      id: `${model.idPrefix}-${app.id}`,
      type: model.type,
      title: model.title,
      message: model.message(app.offerTitle || "l'offre", app.companyName),
      link: '/candidate/applications',
      createdAt: app.updatedAt || app.dateSoumission || now(),
    });
  }
}

async function addVerification(notifs: RawNotif[]): Promise<void> {
  const { data: verif } = await client.get<any>('/verifications/me');
  if (!verif) return;

  if (['VERIFIE', 'VALIDE'].includes(verif.statusGlobal || verif.statut)) {
    notifs.push({
      id: 'verif-validated',
      type: 'VERIFICATION_VALIDATED',
      title: 'Dossier certifié ✓',
      message: 'Toutes vos pièces justificatives ont été vérifiées. Votre badge Certifié est actif.',
      link: '/candidate/verification',
      createdAt: verif.updatedAt || now(),
    });
  }

  for (const piece of verif.pieces || []) {
    if (piece.status !== 'REJETE') continue;
    notifs.push({
      id: `piece-rejected-${piece.id}`,
      type: 'VERIFICATION_REJECTED',
      title: 'Document rejeté — action requise',
      message: piece.commentaire
        ? `"${piece.nomFichier}" rejeté : ${piece.commentaire}`
        : `Le document "${piece.nomFichier}" n'a pas pu être validé. Veuillez déposer une version corrigée.`,
      link: '/candidate/verification',
      createdAt: piece.uploadedAt || now(),
    });
  }
}

async function addIncompleteProfile(notifs: RawNotif[]): Promise<void> {
  const res = await client.get<any>('/candidates/me');
  const prof = res.data || {};
  const isComplete = prof.bio && prof.phone && prof.competences?.length >= 3 && prof.cvFileName;
  if (isComplete) return;
  notifs.push({
    id: 'profile-incomplete',
    type: 'PROFILE_INCOMPLETE',
    title: 'Profil incomplet',
    message: 'Complétez votre profil pour augmenter votre visibilité auprès des recruteurs.',
    link: '/candidate/profile',
    createdAt: now(),
  });
}

/** Offre recommandée : la plus récente. */
async function addRecommendedOffer(notifs: RawNotif[]): Promise<void> {
  const res = await client.get<any>('/offers', { params: { limit: 1 } });
  const offers = res.data?.content || res.data?.data || res.data || [];
  if (!Array.isArray(offers) || offers.length === 0) return;
  const offer = offers[0];
  notifs.push({
    id: `offer-rec-${offer.id}`,
    type: 'OFFER_RECOMMENDED',
    title: 'Nouvelle offre recommandée',
    message: `"${offer.title}" chez ${offer.companyName || 'une entreprise partenaire'} correspond à votre profil.`,
    link: `/candidate/offers/${offer.id}`,
    createdAt: offer.createdAt || now(),
  });
}

/** Construit les notifications à partir des données réelles du candidat ou company */
async function buildFromData(): Promise<Notification[]> {
  // Détecte le contexte (candidat ou company) depuis localStorage
  const role = getCurrentRole();
  const isCompany = role === 'COMPANY' || role === 'RECRUITER';

  if (isCompany) {
    return []; // les notifications entreprise viennent toutes du backend
  }

  // ===== CANDIDAT =====
  const notifs: RawNotif[] = [];

  for (const addNotifs of [addApplications, addVerification, addIncompleteProfile, addRecommendedOffer]) {
    try {
      await addNotifs(notifs);
    } catch {
      // Source indisponible : les notifications des autres sources restent affichées.
    }
  }

  // Tri anti-chronologique
  notifs.sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime());

  // Déduplique par id (au cas où backend renvoie aussi des entrées)
  const seen = new Set<string>();
  return notifs
    .filter((n) => {
      if (seen.has(n.id)) return false;
      seen.add(n.id);
      return true;
    })
    .map((n) => ({ ...n, read: false }));
}

/* ── Fonctions publiques ─────────────────────────────────────────── */

export async function getNotifications(): Promise<Notification[]> {
  const readIds = getReadIds();
  const deletedIds = getDeletedIds();

  // Récupérer à la fois le backend et les alertes basées sur les données réelles
  const fromBackend = await fetchFromBackend();
  const fromData = await buildFromData();

  const combined: any[] = [];
  const seenIds = new Set<string>();

  if (Array.isArray(fromBackend)) {
    for (const n of fromBackend) {
      if (n && n.id && !seenIds.has(n.id)) {
        seenIds.add(n.id);
        combined.push(n);
      }
    }
  }

  for (const n of fromData) {
    if (n && n.id && !seenIds.has(n.id)) {
      seenIds.add(n.id);
      combined.push(n);
    }
  }

  // Tri anti-chronologique
  combined.sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime());

  return combined
    .filter((n: any) => !deletedIds.has(n.id))
    .map((n: any) => ({
      ...n,
      read: n.read || readIds.has(n.id),
    })) as Notification[];
}

export async function deleteNotification(id: string): Promise<void> {
  const ids = getDeletedIds();
  ids.add(id);
  saveDeletedIds(ids);

  try {
    await client.delete(`/notifications/${id}`);
  } catch {}
}

export async function deleteAllNotifications(notifications: Notification[]): Promise<void> {
  const ids = getDeletedIds();
  for (const n of notifications) ids.add(n.id);
  saveDeletedIds(ids);

  try {
    await client.delete('/notifications');
  } catch {}
}

export function markAsRead(id: string): void {
  const ids = getReadIds();
  ids.add(id);
  saveReadIds(ids);
  // Les notifications locales (non stockées en base) sont simplement ignorées par le backend
  client.patch(`/notifications/${encodeURIComponent(id)}/read`).catch(() => {});
}

export async function markAllAsRead(notifications: Notification[]): Promise<void> {
  const ids = getReadIds();
  for (const n of notifications) ids.add(n.id);
  saveReadIds(ids);

  try {
    await client.patch('/notifications/read-all');
  } catch {}
}

export function getUnreadCount(notifications: Notification[]): number {
  return notifications.filter((n) => !n.read).length;
}
