import React from 'react';
import { CheckCheck } from 'lucide-react';

interface NotificationsTitleProps {
  total: number;
  unreadCount: number;
}

const plural = (count: number) => (count > 1 ? 's' : '');

function summary(total: number, unreadCount: number): string {
  if (total === 0) return 'Aucune notification pour le moment.';
  const unread = unreadCount > 0 ? `, ${unreadCount} non lue${plural(unreadCount)}` : '';
  return `${total} notification${plural(total)}${unread}`;
}

export const NotificationsTitle: React.FC<NotificationsTitleProps> = ({ total, unreadCount }) => (
  <div>
    <div className="flex items-center gap-3">
      <h1 className="font-display text-2xl sm:text-3xl font-bold text-[#172A3A]">Notifications</h1>
      {unreadCount > 0 && (
        <span className="inline-flex items-center justify-center min-w-[22px] h-[22px] px-1.5 rounded-full bg-[#E11D48] text-white text-[11px] font-extrabold shadow-xs">
          {unreadCount > 99 ? '99+' : unreadCount}
        </span>
      )}
    </div>
    <p className="text-sm text-[#64748B] mt-1">{summary(total, unreadCount)}</p>
  </div>
);

export const MarkAllReadButton: React.FC<{ onClick: () => void }> = ({ onClick }) => (
  <button
    type="button"
    onClick={onClick}
    className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl text-xs font-bold text-[#0F766E] bg-[#E6F7F5] hover:bg-[#CCF0EB] border border-[#0F766E]/20 transition-all"
  >
    <CheckCheck className="w-4 h-4" />
    Tout marquer comme lu
  </button>
);
