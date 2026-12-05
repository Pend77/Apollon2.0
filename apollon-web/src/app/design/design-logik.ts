/** Reine Hilfsfunktionen der Bausteine im Designsystem (07 A3). */

/** Ampel der Ablaufleiste, wie sie der Server liefert. */
export type AmpelWert = 'GRAU' | 'GELB' | 'GRUEN';

/**
 * Anteil für den Fortschrittsring zwischen 0 und 1.
 * Sind Zahlen bekannt (z. B. 37 von 48 Ergebnissen), zählen sie. Sonst gilt die Ampel:
 * grau leer, gelb halb, grün voll. Gelb bleibt immer sichtbar unter voll, damit begonnen nie wie fertig aussieht.
 */
export function ringAnteil(ampel: AmpelWert, erledigt?: number | null, gesamt?: number | null): number {
  if (ampel === 'GRUEN') return 1;
  if (ampel === 'GRAU') return 0;
  if (erledigt != null && gesamt) return Math.min(0.95, Math.max(0.05, erledigt / gesamt));
  return 0.5;
}

/** stroke-dasharray für einen Kreis mit Radius r, der zu `anteil` gefüllt ist. */
export function ringStrich(anteil: number, r: number): string {
  const umfang = 2 * Math.PI * r;
  const sichtbar = Math.min(1, Math.max(0, anteil)) * umfang;
  return `${sichtbar.toFixed(2)} ${umfang.toFixed(2)}`;
}

/**
 * Tastatur in der Segmentsteuerung wie bei einer Radiogruppe:
 * Pfeile wechseln (am Ende geht es vorne weiter), Pos1 und Ende springen an den Rand.
 * Gibt null zurück, wenn die Taste nichts mit der Auswahl zu tun hat.
 */
export function segmentZiel(index: number, taste: string, anzahl: number): number | null {
  if (anzahl <= 0) return null;
  switch (taste) {
    case 'ArrowRight':
    case 'ArrowDown':
      return (index + 1) % anzahl;
    case 'ArrowLeft':
    case 'ArrowUp':
      return (index - 1 + anzahl) % anzahl;
    case 'Home':
      return 0;
    case 'End':
      return anzahl - 1;
    default:
      return null;
  }
}
