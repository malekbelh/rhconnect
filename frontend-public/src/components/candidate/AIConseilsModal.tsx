import React from 'react';
import { Sparkles } from 'lucide-react';

interface AIConseilsModalProps {
  scoreAmelioration: number;
  conseils: string[];
  onClose: () => void;
}

/**
 * Modale de conseils IA chargée à la demande (React.lazy) afin de ne pas alourdir
 * le premier affichage de DashboardCandidat.
 */
const AIConseilsModal: React.FC<AIConseilsModalProps> = ({
  scoreAmelioration,
  conseils,
  onClose,
}) => (
  <div className="fixed inset-0 bg-[#172A3A]/60 backdrop-blur-xs z-50 flex items-center justify-center p-4">
    <div className="bg-white rounded-2xl max-w-lg w-full max-h-[85vh] overflow-y-auto shadow-xl border border-slate-200 dark:border-slate-700 animate-in fade-in zoom-in duration-200">
      <div className="p-5 border-b border-[#F1F5F9] flex items-center justify-between sticky top-0 bg-white z-10">
        <div className="flex items-center gap-2.5">
          <div className="w-8 h-8 bg-gradient-to-br from-[#0F766E] to-[#14B8A6] rounded-lg flex items-center justify-center text-white">
            <Sparkles className="w-4 h-4" />
          </div>
          <div>
            <h2 className="font-bold text-slate-900 dark:text-white text-sm">Conseils IA Personnalisés</h2>
            <p className="text-[11px] text-slate-600 dark:text-slate-400">
              Impact potentiel :{' '}
              <span className="font-bold text-signal dark:text-cyan-400">+{scoreAmelioration}%</span>
            </p>
          </div>
        </div>
        <button
          type="button"
          onClick={onClose}
          aria-label="Fermer les conseils IA"
          className="w-7 h-7 rounded-full hover:bg-neutral-100 flex items-center justify-center text-neutral-400 hover:text-neutral-700 transition-colors"
        >
          ✕
        </button>
      </div>
      <div className="p-5 space-y-2.5">
        {conseils.map((c, i) => (
          <div key={i} className="flex gap-3 p-3 bg-emerald-50 dark:bg-signal/10 border border-[#CCF0EB] rounded-xl">
            <span className="w-5 h-5 bg-signal dark:bg-cyan-600 text-white rounded-full flex items-center justify-center text-[10px] font-bold flex-shrink-0 mt-0.5">
              {i + 1}
            </span>
            <p className="text-xs text-[#134E4A] leading-relaxed font-medium">{c}</p>
          </div>
        ))}
      </div>
      <div className="p-4 border-t border-[#F1F5F9] bg-slate-100 dark:bg-slate-800 rounded-b-2xl flex justify-end">
        <button
          type="button"
          onClick={onClose}
          className="px-4 py-2 bg-[#172A3A] text-white text-xs font-bold rounded-lg hover:bg-[#1E3A52] transition-colors"
        >
          Fermer
        </button>
      </div>
    </div>
  </div>
);

export default AIConseilsModal;
