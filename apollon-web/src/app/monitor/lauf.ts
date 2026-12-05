/**
 * Gleichmäßiges Hoch- und Runterlaufen des Monitors (07 C3). Ist die Liste länger als der Bildschirm, läuft sie mit
 * der eingestellten Geschwindigkeit nach unten, hält 5 Sekunden, läuft zurück nach oben und hält wieder 5 Sekunden.
 * Reine Rechnung ohne Browser, damit sie sich testen lässt.
 */

/** So lange hält der Monitor oben und unten. */
export const HALT_MS = 5000;
/** Seitenweise (bei reduzierter Bewegung) alle so viele Millisekunden. */
export const SEITE_MS = 12000;

export type Phase = 'oben' | 'runter' | 'unten' | 'hoch';

export interface Lauf {
  phase: Phase;
  /** Laufposition in Pixel von oben. */
  pos: number;
  /** Restliche Haltezeit in Millisekunden. */
  warte: number;
}

export const START: Lauf = { phase: 'oben', pos: 0, warte: HALT_MS };

/**
 * Nächster Schritt nach {@code dtMs} Millisekunden.
 *
 * @param max   wie weit die Liste laufen kann (Höhe des Inhalts minus sichtbare Höhe)
 * @param tempo Pixel je Sekunde
 */
export function laufSchritt(z: Lauf, dtMs: number, max: number, tempo: number): Lauf {
  if (max <= 0) return START;
  // Neue Daten ändern die Position nicht, nur wenn die Liste kürzer wurde, bleibt sie am neuen Ende
  const pos = Math.min(z.pos, max);
  const weg = (tempo * dtMs) / 1000;
  switch (z.phase) {
    case 'oben':
    case 'unten': {
      const warte = z.warte - dtMs;
      if (warte > 0) return { ...z, pos, warte };
      return { phase: z.phase === 'oben' ? 'runter' : 'hoch', pos, warte: 0 };
    }
    case 'runter':
      return pos + weg >= max ? { phase: 'unten', pos: max, warte: HALT_MS } : { phase: 'runter', pos: pos + weg, warte: 0 };
    case 'hoch':
      return pos - weg <= 0 ? START : { phase: 'hoch', pos: pos - weg, warte: 0 };
  }
}

/** Bei reduzierter Bewegung: eine Bildschirmhöhe weiter, am Ende wieder oben. */
export function seiteWeiter(pos: number, max: number, sichtbar: number): number {
  if (max <= 0 || pos >= max - 5) return 0;
  return Math.min(max, pos + sichtbar * 0.85);
}
