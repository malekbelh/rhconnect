import React, { useEffect } from 'react';
import { AlertTriangle, Briefcase, Clock } from 'lucide-react';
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
import { useCompanyNotifications } from '../../context/CompanyNotificationsContext';

const STYLES = buildNotifStyles({
  interview: Clock,
  refused: AlertTriangle,
  offer: Briefcase,
  profile: AlertTriangle,
});

const FILTERS = [
  ALL_FILTER,
  UNREAD_FILTER,
  typeFilter('NEW_APPLICATION', 'Nouvelles candidatures', 'APPLICATION_STATUS'),
  typeFilter(
    'STATUS_CHANGE',
    'Changements de statut',
    'INTERVIEW_SCHEDULED',
    'APPLICATION_ACCEPTED',
    'APPLICATION_REFUSED',
  ),
  VERIFICATION_FILTER,
];

const CompanyNotificationsPage: React.FC = () => {
  const { notifications: contextNotifs } = useCompanyNotifications();
  const list = useNotificationList();
  const { notifications, setNotifications, unreadCount } = list;

  // Charger depuis le context (déjà chargé et mis à jour par CompanyNotificationsContext)
  useEffect(() => {
    setNotifications(contextNotifs);
  }, [contextNotifs, setNotifications]);

  return (
    <div className="max-w-7xl mx-auto py-5 space-y-5">
      {/* Header */}
      <NotificationsTitle total={notifications.length} unreadCount={unreadCount} />

      {/* Action buttons */}
      <div className="flex items-center gap-2 flex-wrap">
        {unreadCount > 0 && <MarkAllReadButton onClick={list.markAll} />}
      </div>

      <NotificationFilters filters={FILTERS} list={list} />

      {/* Contenu */}
      <NotificationItems
        list={list}
        styles={STYLES}
        emptyMessage="Les nouvelles candidatures et changements de statut apparaîtront ici."
        linked={false}
      />

      {/* Footer info */}
      {notifications.length > 0 && (
        <p className="text-[11px] text-center text-[#94A3B8]">
          Les notifications sont conservées sur cet appareil et se mettent à jour à chaque visite.
        </p>
      )}
    </div>
  );
};

export default CompanyNotificationsPage;
