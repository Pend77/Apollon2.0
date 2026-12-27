import { Ampel } from '../api/turnier-api';

/** Seite je Station unter /turnier/:id/... Station 1 zeigt die Einstellungen direkt auf der Ablaufleiste. */
export const STATION_PFAD: Record<number, string> = {
  2: 'teilnehmer',
  3: 'scheibenplan',
  4: 'drucken',
  5: 'turniertag',
  6: 'gleichstaende',
  7: 'finale',
  8: 'abschluss',
};

export function stationLink(turnier: number, nummer: number): (string | number)[] {
  const pfad = STATION_PFAD[nummer];
  return pfad ? ['/turnier', turnier, pfad] : ['/turnier', turnier];
}

export function datumLesbar(iso: string | null | undefined): string {
  if (!iso) return '';
  const [j, m, t] = iso.slice(0, 10).split('-');
  return `${t}.${m}.${j}`;
}

export const AMPEL_TEXT: Record<Ampel, string> = { GRAU: 'noch nicht dran', GELB: 'begonnen', GRUEN: 'erledigt' };

/** Unterseiten gehören zur Station, von der sie geöffnet werden. */
const UNTERSEITEN: Record<string, number> = { einstellungen: 1, zettel: 5, export: 8, aenderungen: 8 };

/** Station der geöffneten Seite, null auf der Übersicht. */
export function stationAus(url: string): number | null {
  const pfad = /^\/turnier\/\d+\/([a-z]+)/.exec(url)?.[1];
  if (!pfad) return null;
  const s = Object.entries(STATION_PFAD).find(([, p]) => p === pfad);
  return s ? Number(s[0]) : (UNTERSEITEN[pfad] ?? null);
}
