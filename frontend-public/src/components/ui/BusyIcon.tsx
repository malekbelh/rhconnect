import React from 'react';
import { Loader2 } from 'lucide-react';
import type { LucideIcon } from 'lucide-react';

interface BusyIconProps {
  busy: boolean;
  icon: LucideIcon;
  /** Classes de taille, communes aux deux icônes. */
  size?: string;
}

/** Icône d'un bouton d'action, remplacée par un indicateur animé pendant le traitement. */
const BusyIcon: React.FC<BusyIconProps> = ({ busy, icon: Icon, size = 'w-4 h-4' }) =>
  busy ? <Loader2 className={`${size} animate-spin`} /> : <Icon className={size} />;

export default BusyIcon;
