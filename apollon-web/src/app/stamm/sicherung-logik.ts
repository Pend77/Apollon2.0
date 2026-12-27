import { SicherungPruefung, SicherungStatus } from '../api/sicherung-api';

/** Ein Satz über den Inhalt der Sicherung, für die Bestätigung (14 M1 Punkt 2). */
export function zusammenfassung(p: SicherungPruefung): string {
  const turniere = p.turniere.length === 1 ? '1 Turnier' : `${p.turniere.length} Turniere`;
  const schuetzen = p.schuetzen === 1 ? '1 Schütze' : `${p.schuetzen} Schützen`;
  return `Die Sicherung enthält ${turniere} und ${schuetzen} im Stamm.`;
}

/** Datum und Uhrzeit für die Anzeige, ohne Sekunden. */
export function zeitText(iso: string | null): string {
  if (!iso) return 'unbekannt';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return 'unbekannt';
  return d.toLocaleString('de-DE', { day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit' });
}

/**
 * Ist der Neustart fertig? Solange die Vormerkung steht, läuft noch das alte Programm oder der Tausch.
 *
 * @return null, solange es noch dauert
 */
export function neustartErgebnis(s: SicherungStatus): { ok: boolean; text: string } | null {
  if (s.fehler) return { ok: false, text: s.fehler };
  if (s.vorgemerkt || !s.zurueckgespielt) return null;
  const alt = s.alteDatei ? ` Der vorige Stand liegt als ${s.alteDatei} im Datenordner und zusätzlich als ZIP im Unterordner sicherungen.` : '';
  return { ok: true, text: `Die Sicherung ist zurückgespielt.${alt}` };
}
