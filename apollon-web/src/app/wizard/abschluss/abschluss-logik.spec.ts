import { abschlussFrage } from './abschluss-logik';

describe('Rückfrage beim Abschließen (14 M22 P1)', () => {
  it('fragt nicht, wenn nichts fehlt', () => {
    expect(abschlussFrage(0, [])).toBeNull();
  });

  it('nennt jede Klasse, deren Finale fehlt, und sagt, welche Plätze gelten', () => {
    const f = abschlussFrage(0, ['Recurve Herren', 'Compound Damen, Mixed'])!;
    expect(f).toContain('Recurve Herren');
    expect(f).toContain('Compound Damen, Mixed');
    expect(f).toContain('Qualifikation');
    expect(f).toContain('Trotzdem abschließen?');
  });

  it('fragt fehlende Ergebnisse und Finals in einer Frage', () => {
    const f = abschlussFrage(1, ['Recurve Herren'])!;
    expect(f).toContain('Es fehlt noch 1 Ergebnis.');
    expect(f).toContain('Recurve Herren');
    expect(abschlussFrage(2, [])).toContain('Es fehlen noch 2 Ergebnisse.');
  });
});
