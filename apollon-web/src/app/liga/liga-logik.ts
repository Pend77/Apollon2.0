import { LigaBegegnung, LigaMeldung, LigaSatz, LigaZeile, MannschaftAngabe, MatchGrund, MatchStatus, TagAngabe } from '../api/liga-api';

/** Reine Funktionen der Ligaseiten (14 M21). Punkte, Tabelle und Reihenfolge rechnet immer der Server. */

export const SAETZE = 5;
export const PFEILE = 6;

export const STATUS: Record<MatchStatus, { text: string; farbe: string }> = {
  SPIELFREI: { text: 'spielfrei', farbe: '' },
  OFFEN: { text: 'offen', farbe: '' },
  LAEUFT: { text: 'läuft', farbe: 'blau' },
  VORLAEUFIG: { text: 'vorläufig', farbe: 'orange' },
  AMTLICH: { text: 'amtlich', farbe: 'gruen' },
  GESTRICHEN: { text: 'gestrichen', farbe: '' },
};

export const GRUENDE: { wert: MatchGrund; text: string }[] = [
  { wert: 'NICHT_ANGETRETEN', text: 'nicht angetreten' },
  { wert: 'UNVOLLSTAENDIG', text: 'nicht vollständig' },
  { wert: 'NICHT_STARTBERECHTIGT', text: 'Schütze ohne Startrecht' },
  { wert: 'FALSCHE_AUFSTELLUNG', text: 'falsche Aufstellung' },
  { wert: 'REGELVERSTOSS', text: 'Entscheidung des Kampfrichters' },
];

/** Begegnungen eines Wettkampftages nach Match gruppiert. */
export function nachMatch(liste: LigaBegegnung[]): { match: number; begegnungen: LigaBegegnung[] }[] {
  const out: { match: number; begegnungen: LigaBegegnung[] }[] = [];
  for (const b of liste) {
    const letzte = out[out.length - 1];
    if (letzte?.match === b.match) letzte.begegnungen.push(b);
    else out.push({ match: b.match, begegnungen: [b] });
  }
  return out;
}

/** Eine Begegnung steht auf zwei Scheiben nebeneinander: Paarung 1 auf 1 und 2, Paarung 2 auf 3 und 4. */
export function scheiben(b: LigaBegegnung): string {
  return `${b.scheibe} und ${b.scheibe + 1}`;
}

export function ergebnis(b: LigaBegegnung): string {
  if (b.status === 'SPIELFREI' || b.status === 'OFFEN' || b.status === 'GESTRICHEN') return '';
  return `${b.stand.satzpunkteA} : ${b.stand.satzpunkteB}`;
}

/** Farbe einer Taste wie auf der Auflage. */
export function ringfarbe(w: string): string {
  if (w === 'M') return 'ring-m';
  const n = pfeilwert(w);
  return n >= 9 ? 'ring-gold' : n >= 7 ? 'ring-rot' : n >= 5 ? 'ring-blau' : n >= 3 ? 'ring-schwarz' : 'ring-weiss';
}

/** Wert eines Pfeils, nur für die Anzeige beim Tippen. */
export function pfeilwert(w: string): number {
  return w === 'X' ? 10 : w === 'M' ? 0 : Number(w);
}

export function pfeilsumme(l: string[]): number {
  return l.reduce((s, w) => s + pfeilwert(w), 0);
}

/** Eine Zeile der Zettelmaske, wie sie getippt wird. */
export interface SatzZeile {
  a: string;
  b: string;
  abzugA: number;
  abzugB: number;
  pfeileA: string[] | null;
  pfeileB: string[] | null;
}

export function leereZeile(): SatzZeile {
  return { a: '', b: '', abzugA: 0, abzugB: 0, pfeileA: null, pfeileB: null };
}

export function zeilenAus(saetze: LigaSatz[]): SatzZeile[] {
  const out = saetze.map((s) => ({ a: String(s.ringeA), b: String(s.ringeB), abzugA: s.abzugA, abzugB: s.abzugB, pfeileA: s.pfeileA, pfeileB: s.pfeileB }));
  while (out.length < SAETZE) out.push(leereZeile());
  return out;
}

/**
 * Getippte Zeilen für den Server. Leere Zeilen am Ende fallen weg, eine Lücke ist ein Fehler.
 * @param allein nur diese Mannschaft hat geschossen, die andere verliert kampflos
 */
export function saetzeAus(eingabe: SatzZeile[], allein: 'A' | 'B' | null = null): { saetze: LigaSatz[]; fehler: string | null } {
  const zeilen = !allein ? eingabe : eingabe.map((z) => (allein === 'A' ? { ...z, b: z.a.trim() && '0', abzugB: 0, pfeileB: null } : { ...z, a: z.b.trim() && '0', abzugA: 0, pfeileA: null }));
  let letzte = zeilen.length;
  while (letzte && !zeilen[letzte - 1].a.trim() && !zeilen[letzte - 1].b.trim()) letzte--;
  const saetze: LigaSatz[] = [];
  for (let i = 0; i < letzte; i++) {
    const z = zeilen[i];
    if (!/^\d{1,2}$/.test(z.a.trim()) || !/^\d{1,2}$/.test(z.b.trim())) {
      return { saetze: [], fehler: `In Satz ${i + 1} fehlen die Ringe einer Mannschaft.` };
    }
    const a = Number(z.a);
    const b = Number(z.b);
    // Wer die Summe ändert, meint den Zettel. Die Pfeile vom Tablet passen dann nicht mehr.
    const pa = z.pfeileA && pfeilsumme(z.pfeileA) === a ? z.pfeileA : null;
    const pb = z.pfeileB && pfeilsumme(z.pfeileB) === b ? z.pfeileB : null;
    saetze.push({ ringeA: a, ringeB: b, abzugA: z.abzugA, abzugB: z.abzugB, pfeileA: pa, pfeileB: pb });
  }
  return { saetze, fehler: null };
}

/** Setzplätze nach der Reihenfolge der Liste, leere Zeilen fallen weg. */
export function mannschaftenFuerServer(liste: MannschaftAngabe[]): MannschaftAngabe[] {
  return liste.filter((m) => m.name.trim() || m.verein?.trim())
    .map((m, i) => ({ ...m, name: m.name.trim() || (m.verein ?? '').trim(), setzplatz: i + 1 }));
}

/** Verschiebt einen Eintrag um eins nach oben oder unten. */
export function verschiebe<T>(liste: T[], von: number, um: number): T[] {
  const nach = von + um;
  if (nach < 0 || nach >= liste.length) return liste;
  const out = [...liste];
  [out[von], out[nach]] = [out[nach], out[von]];
  return out;
}

export function tageAuf(tage: TagAngabe[], anzahl: number): TagAngabe[] {
  const out = tage.slice(0, anzahl);
  while (out.length < anzahl) out.push({ datum: null, ort: null, ausrichter: null });
  return out;
}

/** Vor dem Sommer beginnt noch die Saison des Vorjahres, ab April geht es um die nächste (RSB 4.1). */
export function saisonVorschlag(heute: Date): number {
  return heute.getMonth() >= 3 ? heute.getFullYear() : heute.getFullYear() - 1;
}

/** Mannschaften, zwischen denen gestochen wird, je Platz eine Gruppe. */
export function stechgruppen(tabelle: LigaZeile[]): LigaZeile[][] {
  const m = new Map<number, LigaZeile[]>();
  for (const z of tabelle) if (z.stechen && z.platz != null) m.set(z.platz, [...(m.get(z.platz) ?? []), z]);
  return [...m.values()];
}

export function meldungText(m: LigaMeldung): string {
  return `${m.startnummer}  ${m.vorname} ${m.nachname}${m.auslaender ? ' (A)' : ''}`;
}
