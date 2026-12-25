import { useState } from 'react';
import {
  deleteNotification,
  getUnreadCount,
  markAllAsRead,
  markAsRead,
  type Notification,
} from '../../api/notifications.api';
import { ALL_FILTER, PERIODS, isInPeriod, matchesSearch, type NotifFilter, type Period } from './notificationConfig';

/** État, filtres et actions communs aux centres de notifications candidat et entreprise. */
export function useNotificationList() {
  const [notifications, setNotifications] = useState<Notification[]>([]);
  const [filter, setFilter] = useState<NotifFilter>(ALL_FILTER);
  const [period, setPeriod] = useState<Period>(PERIODS[0]);
  const [search, setSearch] = useState('');

  const markRead = (id: string) => {
    markAsRead(id);
    setNotifications((prev) => prev.map((n) => (n.id === id ? { ...n, read: true } : n)));
  };

  const markAll = async () => {
    await markAllAsRead(notifications);
    setNotifications((prev) => prev.map((n) => ({ ...n, read: true })));
  };

  const remove = async (id: string) => {
    await deleteNotification(id);
    setNotifications((prev) => prev.filter((n) => n.id !== id));
  };

  const filtered = notifications.filter(
    (n) => filter.matches(n) && isInPeriod(n.createdAt, period) && matchesSearch(n, search),
  );

  return {
    notifications,
    setNotifications,
    filter,
    setFilter,
    period,
    setPeriod,
    search,
    setSearch,
    filtered,
    unreadCount: getUnreadCount(notifications),
    markRead,
    markAll,
    remove,
  };
}

export type NotificationListState = ReturnType<typeof useNotificationList>;
