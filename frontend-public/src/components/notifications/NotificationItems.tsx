import React from 'react';
import { Link } from 'react-router-dom';
import { BellOff, ChevronRight, Trash2 } from 'lucide-react';
import type { Notification, NotifType } from '../../api/notifications.api';
import { DEFAULT_STYLE, UNREAD_FILTER_ID, relativeTime, type NotifStyle } from './notificationConfig';
import type { NotificationListState } from './useNotificationList';

interface NotificationItemProps {
  notif: Notification;
  style: NotifStyle;
  linked: boolean;
  onRead: () => void;
  onDelete: () => void;
}

const NotificationItem: React.FC<NotificationItemProps> = ({ notif, style, linked, onRead, onDelete }) => {
  const className = `flex items-start gap-4 p-4 rounded-2xl border transition-all hover:shadow-xs group ${
    notif.read
      ? 'bg-white border-[#E2E8F0] hover:border-[#CBD5E1]'
      : `${style.bg} ${style.border} hover:shadow-sm`
  }`;

  const content = (
    <>
      {/* Icône */}
      <div
        className={`w-10 h-10 rounded-xl flex items-center justify-center flex-shrink-0 border ${
          notif.read ? 'bg-[#F8FAFC] border-[#E2E8F0]' : `${style.bg} ${style.border}`
        }`}
      >
        {style.icon}
      </div>

      {/* Contenu */}
      <div className="flex-1 min-w-0">
        <div className="flex items-start justify-between gap-2">
          <div className="min-w-0">
            <div className="flex items-center gap-2 flex-wrap">
              <p className={`text-xs font-bold ${notif.read ? 'text-[#334155]' : 'text-[#172A3A]'}`}>
                {notif.title}
              </p>
              {!notif.read && (
                <span className={`w-2 h-2 rounded-full flex-shrink-0 ${style.dot}`} title="Non lue" />
              )}
            </div>
            <p className={`text-[11px] mt-0.5 leading-relaxed ${notif.read ? 'text-[#94A3B8]' : 'text-[#475569]'}`}>
              {notif.message}
            </p>
          </div>
          <div className="flex items-center gap-2 flex-shrink-0 ml-2 pt-0.5">
            <span className="text-[10px] text-[#94A3B8] whitespace-nowrap">{relativeTime(notif.createdAt)}</span>
            <button
              type="button"
              onClick={(e) => {
                e.preventDefault();
                e.stopPropagation();
                onDelete();
              }}
              className="p-1.5 rounded-lg text-[#64748B] hover:text-red-600 hover:bg-red-50 transition-colors"
              title="Supprimer cette notification"
              aria-label="Supprimer cette notification"
            >
              <Trash2 className="w-3.5 h-3.5" />
            </button>
            <ChevronRight className="w-3.5 h-3.5 text-[#CBD5E1] group-hover:text-[#0F766E] transition-colors" />
          </div>
        </div>
      </div>
    </>
  );

  return linked ? (
    <Link to={notif.link} onClick={onRead} className={className}>
      {content}
    </Link>
  ) : (
    <div onClick={onRead} className={`${className} cursor-pointer`}>
      {content}
    </div>
  );
};

interface NotificationItemsProps {
  list: NotificationListState;
  styles: Record<NotifType, NotifStyle>;
  emptyMessage: string;
  /** true : la notification ouvre la page concernée ; false : le clic la marque seulement comme lue. */
  linked: boolean;
}

const NotificationItems: React.FC<NotificationItemsProps> = ({ list, styles, emptyMessage, linked }) => {
  const { filtered, filter, markRead, remove } = list;

  if (filtered.length === 0) {
    const upToDate = filter.id === UNREAD_FILTER_ID;
    return (
      <div className="bg-white border-2 border-dashed border-[#E2E8F0] rounded-3xl p-12 text-center">
        <BellOff className="w-12 h-12 text-[#CBD5E1] mx-auto mb-3" />
        <h2 className="font-bold text-[#172A3A] text-sm">{upToDate ? 'Tout est à jour !' : 'Aucune notification'}</h2>
        <p className="text-sm text-[#64748B] mt-1">
          {upToDate ? 'Vous avez lu toutes vos notifications.' : emptyMessage}
        </p>
      </div>
    );
  }

  return (
    <div className="space-y-2">
      {filtered.map((notif) => (
        <NotificationItem
          key={notif.id}
          notif={notif}
          style={styles[notif.type] ?? DEFAULT_STYLE}
          linked={linked}
          onRead={() => markRead(notif.id)}
          onDelete={() => void remove(notif.id)}
        />
      ))}
    </div>
  );
};

export default NotificationItems;
