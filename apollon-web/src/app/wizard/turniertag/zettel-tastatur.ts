import { Blatt, ZettelEintrag, ZettelZeile } from '../../api/zettel-api';

/**
 * Zettelerfassung nur mit der Tastatur (09 K5, 04 Nr. 57). Reine Funktionen, damit sie ohne Oberfläche testbar sind.
 * Fachregeln (Plausibilität, Zettelregel) prüft weiter der Server.
 */

/** Was im Feld „Unterschrift“ steht: ein Zeichen, groß oder klein. */
export interface Unterschrift {
  schuetze: boolean;
  schreiber: boolean;
}

/**
 * `2` oder `J`: beide, `S`: nur der Schütze, `R`: nur der Schreiber, `0` oder `N`: keine. Leer oder ein anderes
 * Zeichen ergibt null.
 */
export function unterschriftAus(code: string | null | undefined): Unterschrift | null {
  switch ((code ?? '').trim().toUpperCase()) {
    case '2': case 'J': return { schuetze: true, schreiber: true };
    case 'S': return { schuetze: true, schreiber: false };
    case 'R': return { schuetze: false, schreiber: true };
    case '0': case 'N': return { schuetze: false, schreiber: false };
    default: return null;
  }
}

/** Das Zeichen für schon gespeicherte Unterschriften, damit das Feld sie zeigt. */
export function codeAus(schuetze: boolean, schreiber: boolean): string {
  return schuetze && schreiber ? '2' : schuetze ? 'S' : schreiber ? 'R' : '0';
}

/** Kurzer Text neben dem Feld. */
export function unterschriftText(code: string | null | undefined): string {
  if (!(code ?? '').trim()) return '';
  const u = unterschriftAus(code);
  if (!u) return '2, J, S, R, 0 oder N';
  if (u.schuetze && u.schreiber) return 'beide unterschrieben';
  if (u.schuetze) return 'nur der Schütze';
  if (u.schreiber) return 'nur der Schreiber';
  return 'keine Unterschrift';
}

/** Eingetipptes einer Zeile. */
export interface Eingabe {
  ringe: string;
  zaehler1: string;
  zaehler2: string;
  zaehler3: string;
  pfeile: string;
  unterschrift: string;
}

export const LEER: Eingabe = { ringe: '', zaehler1: '', zaehler2: '', zaehler3: '', pfeile: '', unterschrift: '' };

/** Noch abzutippen: ohne Zettel und nicht beanstandet, mit oder ohne Tablet (09 K4). */
export function abzutippen(z: ZettelZeile): boolean {
  return z.status === 'VORLAEUFIG' || z.status === null;
}

/** Hat die Zeile schon Werte (Summe oder Pfeile)? */
export function hatWerte(e: Eingabe | undefined): boolean {
  return !!e && (!!e.ringe.trim() || !!e.pfeile.trim());
}

/** Ist schon etwas eingetippt, das noch nicht gespeichert ist? Dann fragt Escape nach. */
export function etwasEingetippt(zeilen: ZettelZeile[], eingabe: Record<number, Eingabe>): boolean {
  return zeilen.some((z) => abzutippen(z) && Object.values(eingabe[z.teilnehmerId] ?? LEER).some((v) => !!v.trim()))
    || geaenderteUnterschriften(zeilen, eingabe).length > 0;
}

/**
 * Baut die Einträge zum Speichern. Zeilen ohne Werte bleiben weg (z. B. wer nicht angetreten ist). Fehlt bei einer
 * Zeile mit Werten die Unterschrift oder ist das Zeichen unbekannt, ist das ein Fehler der Zeile.
 */
export function eintraegeAus(zeilen: ZettelZeile[], eingabe: Record<number, Eingabe>):
  { eintraege: ZettelEintrag[]; fehler: Record<number, string> } {
  const eintraege: ZettelEintrag[] = [];
  const fehler: Record<number, string> = {};
  for (const z of zeilen.filter(abzutippen)) {
    const e = eingabe[z.teilnehmerId];
    if (!hatWerte(e)) continue;
    const u = unterschriftAus(e!.unterschrift);
    if (!u) {
      fehler[z.teilnehmerId] = e!.unterschrift.trim()
        ? 'Unbekanntes Zeichen bei der Unterschrift. Erlaubt sind 2, J, S, R, 0 oder N.'
        : 'Unterschrift fehlt in der Eingabe.';
      continue;
    }
    const pfeile = e!.pfeile.split(/[\s,;]+/).map((p) => p.trim()).filter((p) => p);
    eintraege.push({
      teilnehmerId: z.teilnehmerId, ringe: e!.ringe ? +e!.ringe : null,
      zaehler1: e!.zaehler1 ? +e!.zaehler1 : 0, zaehler2: e!.zaehler2 ? +e!.zaehler2 : 0, zaehler3: e!.zaehler3 ? +e!.zaehler3 : 0,
      pfeile: pfeile.length ? pfeile : null, unterschriftSchuetze: u.schuetze, unterschriftSchreiber: u.schreiber,
    });
  }
  return { eintraege, fehler };
}

/** Geänderte Unterschriften auf schon erfassten Zetteln. */
export function geaenderteUnterschriften(zeilen: ZettelZeile[], eingabe: Record<number, Eingabe>):
  { teilnehmerId: number; schuetze: boolean; schreiber: boolean }[] {
  const out: { teilnehmerId: number; schuetze: boolean; schreiber: boolean }[] = [];
  for (const z of zeilen) {
    if (!z.zettel) continue;
    const u = unterschriftAus(eingabe[z.teilnehmerId]?.unterschrift);
    if (u && (u.schuetze !== z.unterschriftSchuetze || u.schreiber !== z.unterschriftSchreiber)) {
      out.push({ teilnehmerId: z.teilnehmerId, ...u });
    }
  }
  return out;
}

/** Der nächste offene Zettel nach dem aktuellen in Scheibenreihenfolge, am Ende wieder von vorn. */
export function naechsterOffener(blaetter: Blatt[], aktuell: { startgruppe: number; scheibe: number; durchgang: number }): Blatt | null {
  const gleich = (b: Blatt) => b.startgruppe === aktuell.startgruppe && b.scheibe === aktuell.scheibe && b.durchgang === aktuell.durchgang;
  const i = blaetter.findIndex(gleich);
  const reihe = i < 0 ? blaetter : [...blaetter.slice(i + 1), ...blaetter.slice(0, i)];
  return reihe.find((b) => b.status === 'OFFEN' && !gleich(b)) ?? null;
}
