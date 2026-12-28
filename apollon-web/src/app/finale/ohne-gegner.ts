import { Seite } from '../api/finale-api';

/** Was W7, Finalbaum, Monitor und Tablet von einem Match brauchen, um „ohne Gegner“ gleich anzuzeigen. */
interface Match {
  a: { name: string } | null;
  b: { name: string } | null;
  freilos: boolean;
  entfallen: boolean;
  nichtAngetreten: Seite | null;
}

/** Hier wird geschossen, also gibt es auch einen Finalzettel. */
export function wirdGeschossen(m: Match): boolean {
  return !m.freilos && !m.entfallen && !m.nichtAngetreten;
}

/** Name einer Seite. Ist sie leer, steht da, warum. */
export function seitenname(m: Match, s: Seite): string {
  const x = s === 'A' ? m.a : m.b;
  if (x) return x.name;
  if (m.entfallen) return 'entfällt';
  // Beim Freilos ist nur eine Seite ohne Gegner. Fehlen beide Namen, steht der Vorhandene noch nicht fest
  return m.freilos && (m.a || m.b) ? 'Freilos' : 'offen';
}

/** Um Platz 3 kann niemand antreten außer einem: Er ist ohne Match Dritter. */
export function platzDreiOhneGegner(runde: number, m: Match): boolean {
  return runde === 0 && m.freilos;
}

/** Der Dritte ohne Gegner, solange das Halbfinale läuft, noch ohne Namen. */
export function dritter(m: Match): string {
  return (m.a ?? m.b)?.name ?? 'Steht nach dem Halbfinale fest';
}
