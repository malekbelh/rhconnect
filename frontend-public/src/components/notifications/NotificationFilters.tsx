import React from 'react';
import { Bell } from 'lucide-react';
import { PERIODS, UNREAD_FILTER_ID, type NotifFilter } from './notificationConfig';
import type { NotificationListState } from './useNotificationList';

interface FilterButtonProps {
  filter: NotifFilter;
  active: boolean;
  count: number;
  onSelect: () => void;
}

function badgeStyle(filter: NotifFilter, active: boolean): string {
  if (active) return 'bg-white/20 text-white';
  if (filter.id === UNREAD_FILTER_ID) return 'bg-[#E11D48] text-white';
  return 'bg-[#E2E8F0] text-[#64748B]';
}

const FilterButton: React.FC<FilterButtonProps> = ({ filter, active, count, onSelect }) => (
  <button
    type="button"
    onClick={onSelect}
    className={`flex items-center gap-1.5 px-3.5 py-1.5 rounded-xl text-xs font-bold whitespace-nowrap transition-all cursor-pointer ${
      active
        ? 'bg-[#172A3A] text-white shadow-xs'
        : 'bg-white text-[#64748B] border border-[#E2E8F0] hover:text-[#172A3A] hover:border-[#CBD5E1]'
    }`}
  >
    {filter.label}
    {count > 0 && (
      <span className={`text-[10px] px-1.5 py-0.5 rounded-full font-extrabold ${badgeStyle(filter, active)}`}>
        {count}
      </span>
    )}
  </button>
);

interface NotificationFiltersProps {
  filters: NotifFilter[];
  list: NotificationListState;
}

/** Filtres par type, recherche, période et récapitulatif des filtres actifs. */
const NotificationFilters: React.FC<NotificationFiltersProps> = ({ filters, list }) => {
  const { notifications, filter, setFilter, period, setPeriod, search, setSearch, filtered } = list;

  return (
    <>
      {/* Filtres type */}
      <div className="flex gap-1.5 overflow-x-auto pb-1">
        {filters.map((f) => (
          <FilterButton
            key={f.id}
            filter={f}
            active={filter.id === f.id}
            count={notifications.filter(f.matches).length}
            onSelect={() => setFilter(f)}
          />
        ))}
      </div>

      {/* Barre de recherche + filtre période */}
      <div className="flex flex-col sm:flex-row gap-3">
        <div className="relative flex-1">
          <Bell className="w-4 h-4 text-[#94A3B8] absolute left-3.5 top-2.5" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Rechercher dans les notifications..."
            className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-[#CBD5E1] text-sm font-medium text-[#172A3A] placeholder-[#94A3B8] focus:outline-none focus:ring-2 focus:ring-[#0F766E]/20 focus:border-[#0F766E]"
          />
        </div>
        <div className="flex gap-1.5 flex-shrink-0">
          {PERIODS.map((p) => (
            <button
              key={p.id}
              type="button"
              onClick={() => setPeriod(p)}
              className={`px-3.5 py-2.5 rounded-xl text-xs font-bold whitespace-nowrap transition-all cursor-pointer ${
                period.id === p.id
                  ? 'bg-[#0F766E] text-white shadow-xs'
                  : 'bg-white text-[#64748B] border border-[#E2E8F0] hover:text-[#0F766E] hover:border-[#0F766E]/40'
              }`}
            >
              {p.label}
            </button>
          ))}
        </div>
      </div>

      {/* Récap filtres actifs */}
      {(search || period.id !== 'ALL') && (
        <div className="flex items-center gap-2 text-xs">
          <span className="text-[#64748B]">{filtered.length} résultat{filtered.length > 1 ? 's' : ''}</span>
          <button
            onClick={() => {
              setSearch('');
              setPeriod(PERIODS[0]);
            }}
            className="text-[#0F766E] font-bold hover:underline"
          >
            Effacer les filtres
          </button>
        </div>
      )}
    </>
  );
};

export default NotificationFilters;
