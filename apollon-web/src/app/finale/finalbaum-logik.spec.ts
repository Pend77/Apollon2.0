import { Baum, BaumMatch } from '../api/finalbaum-api';
import { schluessel, spalten, verlauf, waehle } from './finalbaum-logik';

function baum(klasse: number, wettbewerb: Baum['wettbewerb'], runden: number[]): Baum {
  return {
    klasse, name: 'Recurve Herren', wettbewerb, wort: 'Satz', satzsystem: true, platzierung: [], fertig: false,
    runden: runden.map((r) => ({ runde: r, name: r === 0 ? 'Bronze' : `Runde ${r}`, matches: [] })),
  };
}

describe('Öffentlicher Finalbaum (07 D4)', () => {
  it('stellt Bronze in die Spalte des Finales', () => {
    const s = spalten(baum(1, 'EINZEL', [1, 2, 3, 0]));
    expect(s.map((x) => x.name)).toEqual(['Runde 1', 'Runde 2', 'Runde 3']);
    expect(s[2].runden.map((r) => r.runde)).toEqual([3, 0]);
  });

  it('wählt den Baum über die Klasse in der Adresse', () => {
    const b = [baum(1, 'EINZEL', [1]), baum(2, 'EINZEL', [1]), baum(2, 'MIXED', [1])];
    expect(schluessel(b[2])).toBe('2-MIXED');
    expect(waehle(b, '2')).toBe(b[1]);
    expect(waehle(b, '2-MIXED')).toBe(b[2]);
    expect(waehle(b, '9')).toBe(b[0]);
    expect(waehle(b, null)).toBe(b[0]);
    expect(waehle([], '1')).toBeNull();
  });

  it('zeigt Satzsummen und Stechen', () => {
    const m = { saetzeA: [28, 27], saetzeB: [29, 26], stechenA: ['10'], stechenB: [] } as unknown as BaumMatch;
    expect(verlauf(m, 'A')).toBe('28 27 S 10');
    expect(verlauf(m, 'B')).toBe('29 26');
  });
});
