import { MatchPfeile, Seite } from '../../api/finale-api';

/**
 * Eingabe eines Finalmatches (07 D3), reine Funktionen. Reihenfolge wie auf dem Finalzettel: je Satz erst alle
 * Pfeile von A, dann alle von B, dann der nächste Satz. Satz -1 ist das Stechen. Satzpunkte, Sieger und Stechen
 * rechnet der Server, hier stehen nur Cursor und Anzeige.
 */
export interface MatchCursor {
  seite: Seite;
  /** Satz ab 0, -1 ist das Stechen. */
  satz: number;
  pfeil: number;
}

export interface Pfeilstand {
  a: string[][];
  b: string[][];
  stechenA: string[];
  stechenB: string[];
}

/** Wer welchen Pfeil geschossen hat (13 B1), gleicher Aufbau wie der Pfeilstand. */
export interface Schuetzenstand {
  a: (number | null)[][];
  b: (number | null)[][];
  stechenA: (number | null)[];
  stechenB: (number | null)[];
}

export function schuetzeAn(s: Schuetzenstand, c: MatchCursor): number | null {
  if (c.satz < 0) return (c.seite === 'A' ? s.stechenA : s.stechenB)[c.pfeil] ?? null;
  return (c.seite === 'A' ? s.a : s.b)[c.satz]?.[c.pfeil] ?? null;
}

export function setzeSchuetze(s: Schuetzenstand, c: MatchCursor, id: number | null): Schuetzenstand {
  const n: Schuetzenstand = { a: s.a.map((x) => [...x]), b: s.b.map((x) => [...x]), stechenA: [...s.stechenA], stechenB: [...s.stechenB] };
  if (c.satz < 0) {
    (c.seite === 'A' ? n.stechenA : n.stechenB)[c.pfeil] = id;
  } else {
    const l = c.seite === 'A' ? n.a : n.b;
    while (l.length <= c.satz) l.push([]);
    l[c.satz][c.pfeil] = id;
  }
  return n;
}

export function leer(): Pfeilstand {
  return { a: [], b: [], stechenA: [], stechenB: [] };
}

export function kopie(a: string[][], b: string[][], stechenA: string[], stechenB: string[]): Pfeilstand {
  return { a: a.map((s) => [...s]), b: b.map((s) => [...s]), stechenA: [...stechenA], stechenB: [...stechenB] };
}

/** Wert eines Pfeils für die Anzeige: X = 10, M = 0, sonst die Zahl am Anfang (10X = 10). */
export function wert(w: string | undefined): number {
  if (!w || w === 'M') return 0;
  if (w === 'X') return 10;
  const n = parseInt(w, 10);
  return Number.isNaN(n) ? 0 : n;
}

export function summe(pfeile: (string | undefined)[]): number {
  return pfeile.reduce((s, w) => s + wert(w), 0);
}

export function wertAn(p: Pfeilstand, c: MatchCursor): string | undefined {
  if (c.satz < 0) return (c.seite === 'A' ? p.stechenA : p.stechenB)[c.pfeil];
  return (c.seite === 'A' ? p.a : p.b)[c.satz]?.[c.pfeil];
}

/** Setzt einen Wert. Leerer Text löscht ihn. Liefert einen neuen Stand. */
export function setze(p: Pfeilstand, c: MatchCursor, w: string): Pfeilstand {
  const n = kopie(p.a, p.b, p.stechenA, p.stechenB);
  if (c.satz < 0) {
    const l = c.seite === 'A' ? n.stechenA : n.stechenB;
    l[c.pfeil] = w;
  } else {
    const l = c.seite === 'A' ? n.a : n.b;
    while (l.length <= c.satz) l.push([]);
    l[c.satz][c.pfeil] = w;
  }
  return n;
}

function voll(l: (string | undefined)[] | undefined, anzahl: number): boolean {
  if (!l || l.length < anzahl) return false;
  for (let i = 0; i < anzahl; i++) if (!l[i]) return false;
  return true;
}

/** Beide Seiten haben in diesem Satz alle Pfeile. */
export function satzVoll(p: Pfeilstand, satz: number, pfeileJeSatz: number): boolean {
  return voll(p.a[satz], pfeileJeSatz) && voll(p.b[satz], pfeileJeSatz);
}

export function stechenVoll(p: Pfeilstand, stechenPfeile: number): boolean {
  return voll(p.stechenA, stechenPfeile) && voll(p.stechenB, stechenPfeile);
}

/**
 * Nächstes Feld nach c: im Satz erst A, dann B, dann der nächste Satz. Im Stechen erst A, dann B.
 * @param saetze sichtbare Sätze
 * @return null am Ende
 */
export function weiter(c: MatchCursor, pfeileJeSatz: number, saetze: number, stechenPfeile: number): MatchCursor | null {
  const n = c.satz < 0 ? stechenPfeile : pfeileJeSatz;
  if (c.pfeil + 1 < n) return { ...c, pfeil: c.pfeil + 1 };
  if (c.seite === 'A') return { seite: 'B', satz: c.satz, pfeil: 0 };
  if (c.satz < 0 || c.satz + 1 >= saetze) return null;
  return { seite: 'A', satz: c.satz + 1, pfeil: 0 };
}

/** Erstes leeres Feld in den sichtbaren Sätzen, danach im Stechen (wenn sichtbar). */
export function erstesLeeres(p: Pfeilstand, pfeileJeSatz: number, saetze: number, stechenPfeile: number,
                             mitStechen: boolean): MatchCursor | null {
  for (let s = 0; s < saetze; s++) {
    for (const seite of ['A', 'B'] as Seite[]) {
      for (let i = 0; i < pfeileJeSatz; i++) {
        if (!wertAn(p, { seite, satz: s, pfeil: i })) return { seite, satz: s, pfeil: i };
      }
    }
  }
  if (mitStechen) {
    for (const seite of ['A', 'B'] as Seite[]) {
      for (let i = 0; i < stechenPfeile; i++) {
        if (!wertAn(p, { seite, satz: -1, pfeil: i })) return { seite, satz: -1, pfeil: i };
      }
    }
  }
  return null;
}

/** Anfrage an den Server: Lücken und leere Sätze am Ende fallen weg. */
export function anfrage(p: Pfeilstand, naeher: Seite | null, wer?: Schuetzenstand): MatchPfeile {
  const saetze = (l: string[][]) => {
    const out = l.map((s) => s.filter((w) => !!w));
    while (out.length && !out[out.length - 1].length) out.pop();
    return out;
  };
  const out: MatchPfeile = {
    saetzeA: saetze(p.a), saetzeB: saetze(p.b),
    stechenA: p.stechenA.filter((w) => !!w), stechenB: p.stechenB.filter((w) => !!w), naeher,
  };
  if (!wer) return out;
  // Lücken fallen bei den Schützen an denselben Stellen weg wie bei den Pfeilen
  const passend = (werte: string[], ids: (number | null)[] | undefined) =>
    werte.map((w, i) => ({ w, id: ids?.[i] ?? null })).filter((x) => !!x.w).map((x) => x.id);
  return {
    ...out,
    mitgliederA: p.a.map((s, i) => passend(s, wer.a[i])), mitgliederB: p.b.map((s, i) => passend(s, wer.b[i])),
    stechenMitgliederA: passend(p.stechenA, wer.stechenA), stechenMitgliederB: passend(p.stechenB, wer.stechenB),
  };
}

/** Farben wie auf der Auflage. Bei Zielen und Ständen (Feld, 3D, Wald) neutral. */
export function farbe(w: string | undefined, scheibe: boolean): string {
  if (!w) return 'leer';
  if (w === 'M') return 'm';
  if (!scheibe) return 'neutral';
  const r = wert(w);
  return r >= 9 ? 'gold' : r >= 7 ? 'rot' : r >= 5 ? 'blau' : r >= 3 ? 'schwarz' : 'weiss';
}
