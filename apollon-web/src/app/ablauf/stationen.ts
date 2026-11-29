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
