import React from 'react';
import { Bell, Briefcase, CheckCircle2, ShieldAlert, ShieldCheck, type LucideIcon } from 'lucide-react';
import type { Notification, NotifType } from '../../api/notifications.api';

/* ── Icônes et styles par type ── */
export interface NotifStyle {
  icon: React.ReactNode;
  bg: string;
  border: string;
  dot: string;
}

const icon = (Icon: LucideIcon, color: string) => <Icon className={`w-4 h-4 ${color}`} />;

const GREEN = { bg: 'bg-[#ECFDF5]', border: 'border-[#A7F3D0]', dot: 'bg-[#059669]' };
const RED = { bg: 'bg-red-50', border: 'border-red-200', dot: 'bg-[#E11D48]' };
const GOLD = { bg: 'bg-[#FDF8EC]', border: 'border-[#FDE68A]', dot: 'bg-[#D4A72C]' };

/** Icônes qui diffèrent entre l'espace candidat et l'espace entreprise. */
export interface RoleIcons {
  interview: LucideIcon;
  refused: LucideIcon;
  offer: LucideIcon;
  profile: LucideIcon;
}

export function buildNotifStyles(icons: RoleIcons): Record<NotifType, NotifStyle> {
  return {
    APPLICATION_STATUS: {
      icon: icon(Briefcase, 'text-[#4F46E5]'),
      bg: 'bg-[#EEF2FF]',
      border: 'border-[#C7D2FE]',
      dot: 'bg-[#4F46E5]',
    },
    INTERVIEW_SCHEDULED: {
      icon: icon(icons.interview, 'text-[#0F766E]'),
      bg: 'bg-[#E6F7F5]',
      border: 'border-[#99F6E4]',
      dot: 'bg-[#0F766E]',
    },
    APPLICATION_ACCEPTED: { icon: icon(CheckCircle2, 'text-[#059669]'), ...GREEN },
    APPLICATION_REFUSED: { icon: icon(icons.refused, 'text-[#E11D48]'), ...RED },
    VERIFICATION_REJECTED: { icon: icon(ShieldAlert, 'text-[#E11D48]'), ...RED },
    VERIFICATION_VALIDATED: { icon: icon(ShieldCheck, 'text-[#059669]'), ...GREEN },
    OFFER_RECOMMENDED: { icon: icon(icons.offer, 'text-[#D4A72C]'), ...GOLD },
    PROFILE_INCOMPLETE: { icon: icon(icons.profile, 'text-[#B45309]'), ...GOLD },
  };
}

export const DEFAULT_STYLE: NotifStyle = {
  icon: icon(Bell, 'text-[#64748B]'),
  bg: 'bg-[#F8FAFC]',
  border: 'border-[#E2E8F0]',
  dot: 'bg-[#64748B]',
};

/* ── Filtres ── */
export interface NotifFilter {
  id: string;
  label: string;
  matches: (n: Notification) => boolean;
}

export const UNREAD_FILTER_ID = 'UNREAD';

const ofTypes =
  (...types: NotifType[]) =>
  (n: Notification) =>
    types.includes(n.type);

export const typeFilter = (id: string, label: string, ...types: NotifType[]): NotifFilter => ({
  id,
  label,
  matches: ofTypes(...types),
});

export const ALL_FILTER: NotifFilter = { id: 'ALL', label: 'Toutes', matches: () => true };
export const UNREAD_FILTER: NotifFilter = { id: UNREAD_FILTER_ID, label: 'Non lues', matches: (n) => !n.read };
export const VERIFICATION_FILTER = typeFilter(
  'VERIFICATION',
  'Vérification',
  'VERIFICATION_REJECTED',
  'VERIFICATION_VALIDATED',
);

const DAY_MS = 86_400_000;

export const PERIODS = [
  { id: 'ALL', label: 'Toutes les dates', maxAge: Infinity },
  { id: 'TODAY', label: "Aujourd'hui", maxAge: DAY_MS },
  { id: 'WEEK', label: '7 derniers jours', maxAge: 7 * DAY_MS },
  { id: 'MONTH', label: '30 derniers jours', maxAge: 30 * DAY_MS },
] as const;

export type Period = (typeof PERIODS)[number];

export function isInPeriod(dateStr: string, period: Period): boolean {
  return period.id === 'ALL' || Date.now() - new Date(dateStr).getTime() < period.maxAge;
}

export function matchesSearch(n: Notification, search: string): boolean {
  const q = search.toLowerCase();
  return n.title.toLowerCase().includes(q) || n.message.toLowerCase().includes(q);
}

export function relativeTime(dateStr: string): string {
  const diff = Date.now() - new Date(dateStr).getTime();
  const m = Math.floor(diff / 60000);
  if (m < 1) return "à l'instant";
  if (m < 60) return `il y a ${m} min`;
  const h = Math.floor(m / 60);
  if (h < 24) return `il y a ${h}h`;
  const d = Math.floor(h / 24);
  if (d < 7) return `il y a ${d}j`;
  return new Date(dateStr).toLocaleDateString('fr-FR', { day: 'numeric', month: 'short' });
}
