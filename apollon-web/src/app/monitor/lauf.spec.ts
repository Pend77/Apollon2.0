import { HALT_MS, laufSchritt, seiteWeiter, START } from './lauf';

describe('Laufen des Monitors (07 C3)', () => {
  it('hält oben 5 Sekunden, läuft gleichmäßig nach unten, hält unten und läuft zurück', () => {
    let z = laufSchritt(START, 4000, 100, 40);
    expect(z.phase).toBe('oben');
    z = laufSchritt(z, 1000, 100, 40);
    expect(z.phase).toBe('runter');
    z = laufSchritt(z, 1000, 100, 40);
    expect(z.pos).toBe(40);
    z = laufSchritt(laufSchritt(z, 1000, 100, 40), 1000, 100, 40);
    expect(z).toEqual({ phase: 'unten', pos: 100, warte: HALT_MS });
    z = laufSchritt(z, HALT_MS, 100, 40);
    expect(z.phase).toBe('hoch');
    z = laufSchritt(z, 1000, 100, 40);
    expect(z.pos).toBe(60);
    expect(laufSchritt(z, 2000, 100, 40)).toEqual(START);
  });

  it('bleibt stehen, wenn alles auf den Bildschirm passt', () => {
    expect(laufSchritt({ phase: 'runter', pos: 30, warte: 0 }, 1000, 0, 40)).toEqual(START);
  });

  it('behält die Position bei neuen Daten und rückt nur bei kürzerer Liste ans Ende', () => {
    expect(laufSchritt({ phase: 'runter', pos: 50, warte: 0 }, 0, 500, 40).pos).toBe(50);
    expect(laufSchritt({ phase: 'unten', pos: 200, warte: 3000 }, 0, 120, 40).pos).toBe(120);
  });

  it('blättert bei reduzierter Bewegung seitenweise und beginnt am Ende oben', () => {
    expect(seiteWeiter(0, 1000, 400)).toBe(340);
    expect(seiteWeiter(900, 1000, 400)).toBe(1000);
    expect(seiteWeiter(1000, 1000, 400)).toBe(0);
  });
});
