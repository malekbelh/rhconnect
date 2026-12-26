import type { OfferFiltersParams } from '../../types';

/** Nombre de filtres renseignés, affiché sur le bouton « Filtres ». */
export const countActiveFilters = (filters: OfferFiltersParams): number =>
  [filters.keyword, filters.localisation, filters.niveauExperience, filters.typeContrat?.length].filter(Boolean).length;
