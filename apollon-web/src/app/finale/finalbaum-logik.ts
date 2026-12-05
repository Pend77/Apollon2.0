import { Wettbewerb } from '../api/auswertung-api';
import { Baum, BaumMatch, BaumRunde } from '../api/finalbaum-api';

/**
 * Aufbau des öffentlichen Finalbaums (07 D4), reine Funktionen. Je Runde eine Spalte, das Spiel um Platz 3
 * steht in der letzten Spalte unter dem Finale.
 */
export interface Spalte {
  name: string;
  runden: BaumRunde[];
}

export function spalten(b: Baum): Spalte[] {
  const normal = b.runden.filter((r) => r.runde > 0).sort((x, y) => x.runde - y.runde);
  const bronze = b.runden.filter((r) => r.runde === 0);
  return normal.map((r, i) => ({
    name: r.name,
    runden: i === normal.length - 1 ? [r, ...bronze] : [r],
  }));
}

/** Schlüssel eines Baums für Auswahl und Adresse: „3“ beim Einzel, sonst „3-MIXED“. */
export function schluessel(b: { klasse: number; wettbewerb: Wettbewerb }): string {
  return b.wettbewerb === 'EINZEL' ? String(b.klasse) : `${b.klasse}-${b.wettbewerb}`;
}

/**
 * Welcher Baum gezeigt wird. ?klasse=3 wählt das Einzel der Klasse 3, gibt es dort keins, den ersten Baum der Klasse.
 * Ohne Angabe oder bei unbekannter Klasse den ersten Baum.
 */
export function waehle(baeume: Baum[], klasse: string | null): Baum | null {
  if (!baeume.length) return null;
  if (klasse) {
    const genau = baeume.find((b) => schluessel(b) === klasse);
    if (genau) return genau;
    const nr = parseInt(klasse, 10);
    const derKlasse = baeume.find((b) => b.klasse === nr);
    if (derKlasse) return derKlasse;
  }
  return baeume[0];
}

/**
 * Hat diese Klasse schon ein Finale? Dann führt der QR-Code vom Schießzettel (Monitor mit ?klasse=3) auf den
 * Finalbaum (07 D5). Leere Klasse heißt: kein Filter, also nie.
 */
export function finaleDerKlasse(baeume: Baum[], klasse: string): Baum | null {
  const nr = parseInt(klasse, 10);
  return Number.isNaN(nr) ? null : baeume.find((b) => b.klasse === nr) ?? null;
}

/** Name für die Auswahl: „Recurve Herren“, beim Team mit Wettbewerb. */
export function titel(b: Baum): string {
  const zusatz: Record<Wettbewerb, string> = { EINZEL: '', MANNSCHAFT: ', Mannschaft', MIXED: ', Mixed', GESAMT: '' };
  return b.name + (b.name.includes('Mannschaft') || b.name.includes('Mixed') ? '' : zusatz[b.wettbewerb]);
}

/** Satzsummen einer Seite als kurze Zeile, z. B. „28 27 30“, im Stechen mit „S 10“. */
export function verlauf(m: BaumMatch, seite: 'A' | 'B'): string {
  const saetze = seite === 'A' ? m.saetzeA : m.saetzeB;
  const stechen = seite === 'A' ? m.stechenA : m.stechenB;
  const teile = saetze.map(String);
  if (stechen.length) teile.push('S ' + stechen.join(' '));
  return teile.join(' ');
}

/** Seite und Monitor fragen alle fünf Sekunden neu ab. Im WLAN der Halle reicht das, der Baum braucht keinen eigenen Strom. */
export const ABFRAGE_MS = 5000;
