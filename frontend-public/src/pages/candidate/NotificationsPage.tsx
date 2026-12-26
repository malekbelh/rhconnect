import React, { useEffect, useState } from 'react';
import { Calendar, Loader2, Sparkles, Trash2, User, XCircle } from 'lucide-react';
import { deleteAllNotifications, getNotifications } from '../../api/notifications.api';
import NotificationFilters from '../../components/notifications/NotificationFilters';
import NotificationItems from '../../components/notifications/NotificationItems';
import { MarkAllReadButton, NotificationsTitle } from '../../components/notifications/NotificationsHeader';
import {
  ALL_FILTER,
  UNREAD_FILTER,
  VERIFICATION_FILTER,
  buildNotifStyles,
  typeFilter,
} from '../../components/notifications/notificationConfig';
import { useNotificationList } from '../../components/notifications/useNotificationList';

const STYLES = buildNotifStyles({ interview: Calendar, refused: XCircle, offer: Sparkles, profile: User });

const FILTERS = [
  ALL_FILTER,
  UNREAD_FILTER,
  typeFilter(
    'APPLICATIONS',
    'Candidatures',
    'APPLICATION_STATUS',
    'INTERVIEW_SCHEDULED',
    'APPLICATION_ACCEPTED',
    'APPLICATION_REFUSED',
  ),
  typeFilter('INTERVIEWS', 'Entretiens', 'INTERVIEW_SCHEDULED'),
  VERIFICATION_FILTER,
  typeFilter('OFFERS', 'Offres', 'OFFER_RECOMMENDED'),
];

const NotificationsPage: React.FC = () => {
  const list = useNotificationList();
  const { notifications, setNotifications, unreadCount } = list;
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const load = async () => {
      try {
        setNotifications(await getNotifications());
      } finally {
        setLoading(false);
      }
    };
    void load();
  }, [setNotifications]);

  const handleDeleteAll = async () => {
    if (!window.confirm('Supprimer toutes les notifications ?')) return;
    await deleteAllNotifications(notifications);
    setNotifications([]);
  };

  return (
    <div className="max-w-7xl mx-auto py-5 space-y-5">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <NotificationsTitle total={notifications.length} unreadCount={unreadCount} />

        <div className="flex items-center gap-2 self-start sm:self-center flex-wrap">
          {unreadCount > 0 && <MarkAllReadButton onClick={list.markAll} />}

          {notifications.length > 0 && (
            <button
              type="button"
              onClick={handleDeleteAll}
              /* red-700 (#B91C1C) sur red-50 (#FEF2F2) : contraste 5,91:1 (vs 4,41:1 avec red-600). */
              className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl text-xs font-bold text-red-700 bg-red-50 hover:bg-red-100 border border-red-200 transition-all"
            >
              <Trash2 className="w-4 h-4" />
              Supprimer tout
            </button>
          )}
        </div>
      </div>

      <NotificationFilters filters={FILTERS} list={list} />

      {/* Contenu */}
      {loading ? (
        <div className="flex flex-col items-center justify-center py-20 gap-3">
          <Loader2 className="w-8 h-8 text-[#0F766E] animate-spin" />
          <p className="text-xs text-[#64748B]">Chargement des notifications...</p>
        </div>
      ) : (
        <NotificationItems
          list={list}
          styles={STYLES}
          emptyMessage="Les mises à jour de vos candidatures et dossiers apparaîtront ici."
          linked
        />
      )}
    </div>
  );
};

export default NotificationsPage;
