import { erstesLeeres, laufendeSummen, ohneLuecken, passeKomplett, passensummen, ringe, summe, weiter, zonenFuer, vorgabeFuer } from './pfeile';

describe('Pfeil-Eingabe', () => {
  it('rechnet X als 10 und M als 0', () => {
    expect(summe(['X', '10', 'M', '9'])).toBe(29);
    expect(passensummen(['10', '9', '8', '7', '7'], 3)).toEqual([27, 14]);
  });

  it('springt wie auf dem Schießzettel: Passe für A, dann B, dann nächste Passe ab A', () => {
    const soll = [30, 30];
    expect(weiter({ schuetze: 0, pfeil: 0 }, 3, soll)).toEqual({ schuetze: 0, pfeil: 1 });
    expect(weiter({ schuetze: 0, pfeil: 2 }, 3, soll)).toEqual({ schuetze: 1, pfeil: 0 });
    expect(weiter({ schuetze: 1, pfeil: 2 }, 3, soll)).toEqual({ schuetze: 0, pfeil: 3 });
    expect(weiter({ schuetze: 1, pfeil: 29 }, 3, soll)).toBeNull();
  });

  it('überspringt Schützen, die diese Passe nicht schießen', () => {
    // B schießt in dieser Distanz nichts (Schüler C mit nur einer Distanz)
    expect(weiter({ schuetze: 0, pfeil: 2 }, 3, [30, 0, 30])).toEqual({ schuetze: 2, pfeil: 0 });
  });

  it('findet das erste leere Feld und erkennt komplette Passen', () => {
    const p = [['10', '9', '8'], ['10', undefined, undefined]];
    expect(erstesLeeres(p, 3, [30, 30])).toEqual({ schuetze: 1, pfeil: 1 });
    expect(passeKomplett(p, 0, 3, [30, 30])).toBe(false);
    expect(passeKomplett([['10', '9', '8'], ['7', '7', '7']], 0, 3, [30, 30])).toBe(true);
  });

  it('meldet Lücken, weil der Server Pfeile lückenlos braucht', () => {
    expect(ohneLuecken(['10', '9', undefined, undefined])).toEqual(['10', '9']);
    expect(ohneLuecken(['10', undefined, '9'])).toBeNull();
    expect(ohneLuecken([])).toEqual([]);
  });

  it('rechnet die laufende Gesamtsumme je Passe wie auf dem Schießzettel', () => {
    expect(laufendeSummen(['10', '9', '8', '7', 'M', '6'], 3, 4)).toEqual([27, 40, null, null]);
  });

  it('liest bei Treffer nach Pfeil die Zahl am Anfang (07 B3)', () => {
    expect(ringe('15X')).toBe(15);
    expect(ringe('10X')).toBe(10);
    expect(summe(['15X', '7', 'M'])).toBe(22);
  });

  it('nimmt die Zonentabelle des Durchgangs, die letzte gilt für alle weiteren', () => {
    expect(zonenFuer(['wald', 'jagd'], 1)).toBe('wald');
    expect(zonenFuer(['wald', 'jagd'], 3)).toBe('jagd');
    expect(zonenFuer([], 1)).toBeNull();
  });

  it('nimmt je Durchgang die eigene Vorgabe (DBSV FeWa)', () => {
    const s = { pfeileProDistanz: 36, pfeileProPasse: 3, pfeilwerte: ['6', 'M'], eingabeart: 'PFEILWERTE', zonen: [] as string[],
      jeDistanz: [
        { distanz: 1, pfeile: 36, pfeileProPasse: 3, pfeilwerte: ['6', 'M'], eingabeart: 'PFEILWERTE', zonen: null },
        { distanz: 2, pfeile: 12, pfeileProPasse: 1, pfeilwerte: [], eingabeart: 'TREFFER_NACH_PFEIL', zonen: 'wald' }] };
    expect(vorgabeFuer(s, 1)).toEqual({ pfeile: 36, pfeileProPasse: 3, pfeilwerte: ['6', 'M'], zonen: null });
    expect(vorgabeFuer(s, 2).zonen).toBe('wald');
    expect(vorgabeFuer(s, 2).pfeile).toBe(12);
    expect(vorgabeFuer({ ...s, jeDistanz: [] }, 2).pfeile).toBe(36);
  });
});
