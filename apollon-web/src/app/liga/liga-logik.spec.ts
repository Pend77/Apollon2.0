import { mannschaftenFuerServer, ringfarbe, saetzeAus, saisonVorschlag, stechgruppen, tageAuf, verschiebe, zeilenAus } from './liga-logik';
import { LigaZeile } from '../api/liga-api';

describe('Liga (14 M21)', () => {
  it('liest die Zettelmaske, leere Sätze am Ende fallen weg', () => {
    const z = zeilenAus([{ ringeA: 55, ringeB: 50, abzugA: 0, abzugB: 10, pfeileA: ['X', '9', '9', '9', '9', '9'], pfeileB: null }]);
    expect(z.length).toBe(5);
    expect(saetzeAus(z).saetze).toEqual([{ ringeA: 55, ringeB: 50, abzugA: 0, abzugB: 10, pfeileA: ['X', '9', '9', '9', '9', '9'], pfeileB: null }]);
    // Eine geänderte Summe verwirft die Pfeile vom Tablet
    z[0].a = '54';
    expect(saetzeAus(z).saetze[0].pfeileA).toBeNull();
    z[2] = { ...z[2], a: '50', b: '50' };
    expect(saetzeAus(z).fehler).toContain('Satz 2');
  });

  it('nimmt bei kampflosem Sieg nur die Ringe der angetretenen Mannschaft', () => {
    const z = zeilenAus([{ ringeA: 58, ringeB: 51, abzugA: 10, abzugB: 0, pfeileA: null, pfeileB: null }]);
    expect(saetzeAus(z, 'B').saetze).toEqual([{ ringeA: 0, ringeB: 51, abzugA: 0, abzugB: 0, pfeileA: null, pfeileB: null }]);
    // Wer allein schießt, muss nichts eintragen
    expect(saetzeAus(zeilenAus([]), 'A')).toEqual({ saetze: [], fehler: null });
    z[2] = { ...z[2], b: '50' };
    expect(saetzeAus(z, 'B').fehler).toContain('Satz 2');
  });

  it('färbt die Tasten wie die Vollauflage des Blankbogens', () => {
    expect(['X', '10', '9', '8', '7', '6', '5', '4', '3', '2', '1', 'M'].map((w) => ringfarbe(w).slice(5)))
      .toEqual(['gold', 'gold', 'gold', 'rot', 'rot', 'blau', 'blau', 'schwarz', 'schwarz', 'weiss', 'weiss', 'm']);
  });

  it('nimmt den Verein als Namen und zählt die Setzplätze durch', () => {
    const leer = { id: null, vereinId: null, setzplatz: 0 };
    expect(mannschaftenFuerServer([{ ...leer, name: '', verein: 'BSC A' }, { ...leer, name: ' ', verein: null }, { ...leer, name: 'B II', verein: 'BSC B' }])
      .map((m) => `${m.setzplatz} ${m.name}`)).toEqual(['1 BSC A', '2 B II']);
  });

  it('verschiebt, füllt Wettkampftage auf und schlägt die Saison vor', () => {
    expect(verschiebe(['a', 'b', 'c'], 2, -1)).toEqual(['a', 'c', 'b']);
    expect(verschiebe(['a', 'b'], 0, -1)).toEqual(['a', 'b']);
    expect(tageAuf([{ datum: '2026-11-01', ort: null, ausrichter: null }], 4).length).toBe(4);
    expect(saisonVorschlag(new Date(2027, 1, 1))).toBe(2026);
    expect(saisonVorschlag(new Date(2027, 8, 1))).toBe(2027);
  });

  it('bildet je Platz eine Gruppe für das Stechen', () => {
    const z = (id: number, platz: number, stechen: boolean) => ({ id, platz, stechen }) as LigaZeile;
    expect(stechgruppen([z(1, 1, true), z(2, 1, true), z(3, 3, false), z(4, 4, true), z(5, 4, true)]).map((g) => g.map((x) => x.id))).toEqual([[1, 2], [4, 5]]);
  });
});
