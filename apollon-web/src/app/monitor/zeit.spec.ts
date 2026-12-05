import { serverJetzt, startanzeige } from './zeit';

describe('Monitor Uhrzeit (07 C1)', () => {
  const START = '2026-12-12T10:00:00';

  it('rechnet mit der Serverzeit, auch wenn die Uhr des Fernsehers eine Stunde falsch geht', () => {
    const tvUhr = new Date('2026-12-12T08:50:00').getTime(); // Fernseher geht eine Stunde nach
    // Laptop sagt 09:50, zehn Sekunden später
    const a = startanzeige(START, '2026-12-12T09:50:00', tvUhr, tvUhr + 10_000);
    expect(a).toEqual({ art: 'countdown', text: '09:50', sekunden: 590 });
    expect(serverJetzt('2026-12-12T09:50:00', tvUhr, tvUhr + 10_000)).toBe(new Date('2026-12-12T09:50:10').getTime());
  });

  it('zeigt vor der letzten Stunde die Uhrzeit, an einem anderen Tag mit Datum', () => {
    const lokal = 1_000_000;
    expect(startanzeige(START, '2026-12-12T08:30:00', lokal, lokal)).toEqual({ art: 'uhrzeit', text: 'Beginn 10:00 Uhr' });
    const vortag = startanzeige(START, '2026-12-11T18:00:00', lokal, lokal);
    expect(vortag.art).toBe('uhrzeit');
    expect(vortag.art === 'uhrzeit' && vortag.text).toContain('12.12.');
  });

  it('nach dem Start und ohne Startzeit kein Countdown', () => {
    expect(startanzeige(START, '2026-12-12T10:00:05', 0, 0).art).toBe('gleich');
    expect(startanzeige(null, '2026-12-12T10:00:05', 0, 0).art).toBe('keine');
  });
});
