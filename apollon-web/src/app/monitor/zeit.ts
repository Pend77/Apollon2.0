/**
 * Uhrzeit für den Monitor (07 C1). Die Zeit kommt vom Laptop, nicht vom Fernseher: Der Monitor merkt sich beim
 * Empfang die Serverzeit und seine eigene Uhr und rechnet nur mit dem Abstand. So stört eine falsch gestellte Uhr
 * am Fernseher nicht. Serverzeit und Startzeit haben keine Zeitzone und werden gleich gelesen.
 */

/** Ab so vielen Minuten vor dem Start läuft der Countdown (Monitoransicht.COUNTDOWN_MINUTEN). */
export const COUNTDOWN_MINUTEN = 60;

export type Startanzeige =
  | { art: 'uhrzeit'; text: string }
  | { art: 'countdown'; text: string; sekunden: number }
  | { art: 'gleich'; text: string }
  | { art: 'keine' };

/** Millisekunden einer Zeitangabe ohne Zeitzone, z. B. "2026-12-12T10:00:00". */
export function zeitpunkt(iso: string): number {
  return new Date(iso).getTime();
}

/** Jetzige Zeit des Laptops, hochgerechnet mit der Uhr dieses Geräts seit dem Empfang. */
export function serverJetzt(serverzeit: string, empfangenLokal: number, jetztLokal: number): number {
  return zeitpunkt(serverzeit) + (jetztLokal - empfangenLokal);
}

function zweistellig(n: number): string {
  return String(n).padStart(2, '0');
}

/** Was im Vorlauf zur Startzeit steht: die Uhrzeit, ab 60 Minuten vorher ein Countdown. */
export function startanzeige(startzeit: string | null, serverzeit: string, empfangenLokal: number, jetztLokal: number): Startanzeige {
  if (!startzeit) return { art: 'keine' };
  const start = zeitpunkt(startzeit);
  const jetzt = serverJetzt(serverzeit, empfangenLokal, jetztLokal);
  const rest = Math.floor((start - jetzt) / 1000);
  if (rest <= 0) return { art: 'gleich', text: 'Es geht gleich los' };
  if (rest > COUNTDOWN_MINUTEN * 60) {
    const s = new Date(start);
    const heute = new Date(jetzt).toDateString() === s.toDateString();
    const uhr = `${zweistellig(s.getHours())}:${zweistellig(s.getMinutes())} Uhr`;
    const tag = heute ? '' : `${s.toLocaleDateString('de-DE', { weekday: 'long' })}, ${zweistellig(s.getDate())}.${zweistellig(s.getMonth() + 1)}., `;
    return { art: 'uhrzeit', text: `Beginn ${tag}${uhr}` };
  }
  const min = Math.floor(rest / 60);
  return { art: 'countdown', text: `${zweistellig(min)}:${zweistellig(rest % 60)}`, sekunden: rest };
}
