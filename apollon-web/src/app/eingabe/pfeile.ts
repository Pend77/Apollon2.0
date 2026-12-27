import type { ScheibeDaten } from '../api/eingabe-api';

/**
 * Hilfen für die Eingabe Pfeil für Pfeil (W5). Die Summen hier sind nur die sofortige Anzeige beim Tippen.
 * Maßgeblich rechnet der Server (Fachkern Pfeilwertung), auch die Zähler für Gleichstände.
 */

/** Wo der nächste Tipp landet: Schütze (Index in der Reihenfolge A, B, C, D) und Pfeil-Nummer in der Distanz. */
export interface Cursor {
  schuetze: number;
  pfeil: number;
}

/** Wert eines Pfeils. M ist kein Treffer, X allein die Innenzehn. Sonst die Zahl am Anfang ("15X" ist 15). */
export function ringe(p: string): number {
  if (p === 'M') return 0;
  if (p === 'X') return 10;
  return parseInt(p, 10) || 0;
}

/** Zonentabelle eines Durchgangs (ab 1), die letzte gilt für alle weiteren. */
export function zonenFuer<T>(zonen: T[], distanz: number): T | null {
  if (!zonen.length) return null;
  return zonen[Math.min(Math.max(distanz, 1), zonen.length) - 1];
}

export function summe(pfeile: (string | undefined)[]): number {
  return pfeile.reduce((s, p) => s + (p ? ringe(p) : 0), 0);
}

export function passenAnzahl(proDistanz: number, proPasse: number): number {
  return Math.ceil(proDistanz / proPasse);
}

/** Pfeile einer Passe (Passe ab 0). */
export function passe(pfeile: (string | undefined)[], nr: number, proPasse: number): (string | undefined)[] {
  return Array.from({ length: proPasse }, (_, i) => pfeile[nr * proPasse + i]);
}

/** Summen aller Passen bis zur letzten mit Pfeilen. */
export function passensummen(pfeile: (string | undefined)[], proPasse: number): number[] {
  const n = Math.ceil(pfeile.length / proPasse);
  return Array.from({ length: n }, (_, i) => summe(passe(pfeile, i, proPasse)));
}

/**
 * Nächstes Feld wie auf dem Schießzettel: erst die Pfeile einer Passe für Schütze A, dann B, C, D,
 * danach die nächste Passe wieder ab A. Schützen mit weniger Pfeilen (kürzere Distanz) werden übersprungen.
 *
 * @param soll Pfeile je Schütze in dieser Distanz (0 = schießt diese Distanz nicht)
 */
export function weiter(c: Cursor, proPasse: number, soll: number[]): Cursor | null {
  const passeNr = Math.floor(c.pfeil / proPasse);
  const imPasse = c.pfeil % proPasse;
  if (imPasse + 1 < proPasse && c.pfeil + 1 < soll[c.schuetze]) return { schuetze: c.schuetze, pfeil: c.pfeil + 1 };
  for (let s = c.schuetze + 1; s < soll.length; s++) {
    if (passeNr * proPasse < soll[s]) return { schuetze: s, pfeil: passeNr * proPasse };
  }
  const naechste = passeNr + 1;
  for (let s = 0; s < soll.length; s++) {
    if (naechste * proPasse < soll[s]) return { schuetze: s, pfeil: naechste * proPasse };
  }
  return null;
}

/** Erstes leeres Feld, an dem die Eingabe weitergeht. null, wenn alles eingegeben ist. */
export function erstesLeeres(pfeile: (string | undefined)[][], proPasse: number, soll: number[]): Cursor | null {
  const passen = Math.max(0, ...soll.map((x) => Math.ceil(x / proPasse)));
  for (let p = 0; p < passen; p++) {
    for (let s = 0; s < pfeile.length; s++) {
      for (let i = 0; i < proPasse; i++) {
        const nr = p * proPasse + i;
        if (nr < soll[s] && !pfeile[s][nr]) return { schuetze: s, pfeil: nr };
      }
    }
  }
  return null;
}

/** Ist eine Passe für alle Schützen, die sie schießen, vollständig? */
export function passeKomplett(pfeile: (string | undefined)[][], nr: number, proPasse: number, soll: number[]): boolean {
  return pfeile.every((liste, s) => {
    for (let i = 0; i < proPasse; i++) {
      const p = nr * proPasse + i;
      if (p < soll[s] && !liste[p]) return false;
    }
    return true;
  });
}

/** Pfeile ohne Lücken bis zum letzten eingegebenen, so wie der Server sie speichert. Lücke = Fehler. */
export function ohneLuecken(liste: (string | undefined)[]): string[] | null {
  let letzter = -1;
  liste.forEach((p, i) => { if (p) letzter = i; });
  const teil = liste.slice(0, letzter + 1);
  return teil.every((p) => !!p) ? (teil as string[]) : null;
}

/**
 * Laufende Gesamtsumme je Passe, wie die Spalte "Ges." auf dem Schießzettel.
 * null für Passen, in denen noch kein Pfeil steht.
 */
export function laufendeSummen(pfeile: (string | undefined)[], proPasse: number, passen: number): (number | null)[] {
  let gesamt = 0;
  return Array.from({ length: passen }, (_, i) => {
    const p = passe(pfeile, i, proPasse);
    if (!p.some((x) => x)) return null;
    gesamt += summe(p);
    return gesamt;
  });
}

/** Vorgabe eines Schützen in einem Durchgang. */
export interface Durchgangsvorgabe<Z> {
  pfeile: number;
  pfeileProPasse: number;
  pfeilwerte: string[];
  /** Zonentabelle bei Treffer nach Pfeil, sonst null (Tastatur mit Pfeilwerten). */
  zonen: Z | null;
}

/**
 * Vorgabe eines Schützen im Durchgang (ab 1). Weichen die Durchgänge ab (DBSV FeWa), gilt der Eintrag aus
 * jeDistanz, sonst die Vorgabe des Schützen.
 */
export function vorgabeFuer<Z>(s: {
  pfeileProDistanz: number; pfeileProPasse: number; pfeilwerte: string[]; eingabeart: string; zonen: Z[];
  jeDistanz?: { distanz: number; pfeile: number; pfeileProPasse: number; pfeilwerte: string[]; eingabeart: string; zonen: Z | null }[];
}, distanz: number): Durchgangsvorgabe<Z> {
  const d = s.jeDistanz?.length ? zonenFuer(s.jeDistanz, distanz) : null;
  if (d) {
    return { pfeile: d.pfeile, pfeileProPasse: d.pfeileProPasse, pfeilwerte: d.pfeilwerte,
      zonen: d.eingabeart === 'TREFFER_NACH_PFEIL' ? d.zonen : null };
  }
  return { pfeile: s.pfeileProDistanz, pfeileProPasse: s.pfeileProPasse, pfeilwerte: s.pfeilwerte,
    zonen: s.eingabeart === 'TREFFER_NACH_PFEIL' ? zonenFuer(s.zonen, distanz) : null };
}

/** Ist ein Schütze in neu gesperrt, der es in alt noch nicht war (14 M22 P3)? */
export function neuGesperrt(alt: ScheibeDaten, neu: ScheibeDaten, distanz: number, feld: 'zettel' | 'nurBuero'): boolean {
  const gesperrt = (d: ScheibeDaten) =>
    new Set(d.schuetzen.filter((s) => s.ergebnisse.some((e) => e.distanz === distanz && e[feld])).map((s) => s.teilnehmerId));
  const vorher = gesperrt(alt);
  return [...gesperrt(neu)].some((id) => !vorher.has(id));
}
