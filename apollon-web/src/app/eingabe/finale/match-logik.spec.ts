import { anfrage, erstesLeeres, leer, satzVoll, schuetzeAn, setze, setzeSchuetze, stechenVoll, summe, weiter } from './match-logik';

describe('Eingabe eines Finalmatches (07 D3)', () => {
  it('geht im Satz erst über A, dann über B, dann in den nächsten Satz', () => {
    expect(weiter({ seite: 'A', satz: 0, pfeil: 2 }, 3, 5, 1)).toEqual({ seite: 'B', satz: 0, pfeil: 0 });
    expect(weiter({ seite: 'B', satz: 0, pfeil: 2 }, 3, 5, 1)).toEqual({ seite: 'A', satz: 1, pfeil: 0 });
    expect(weiter({ seite: 'B', satz: 4, pfeil: 2 }, 3, 5, 1)).toBeNull();
    // Stechen im Team: drei Pfeile je Seite
    expect(weiter({ seite: 'A', satz: -1, pfeil: 2 }, 6, 4, 3)).toEqual({ seite: 'B', satz: -1, pfeil: 0 });
    expect(weiter({ seite: 'B', satz: -1, pfeil: 2 }, 6, 4, 3)).toBeNull();
  });

  it('erkennt volle Sätze und das erste leere Feld', () => {
    let p = leer();
    for (const [i, w] of ['10', '9', '9'].entries()) p = setze(p, { seite: 'A', satz: 0, pfeil: i }, w);
    expect(satzVoll(p, 0, 3)).toBe(false);
    expect(erstesLeeres(p, 3, 1, 1, false)).toEqual({ seite: 'B', satz: 0, pfeil: 0 });
    for (const [i, w] of ['X', 'M', '8'].entries()) p = setze(p, { seite: 'B', satz: 0, pfeil: i }, w);
    expect(satzVoll(p, 0, 3)).toBe(true);
    expect(summe(p.a[0])).toBe(28);
    expect(summe(p.b[0])).toBe(18);
    expect(erstesLeeres(p, 3, 1, 1, true)).toEqual({ seite: 'A', satz: -1, pfeil: 0 });
    p = setze(p, { seite: 'A', satz: -1, pfeil: 0 }, '9');
    p = setze(p, { seite: 'B', satz: -1, pfeil: 0 }, '9');
    expect(stechenVoll(p, 1)).toBe(true);
  });

  it('schickt im Team-Finale zu jedem Pfeil den Schützen (13 B1)', () => {
    let p = leer();
    let wer = { a: [], b: [], stechenA: [], stechenB: [] } as Parameters<typeof setzeSchuetze>[0];
    // Pfeil 2 fehlt noch: seine Lücke darf die Kürzel nicht verschieben
    for (const i of [0, 2]) p = setze(p, { seite: 'A', satz: 0, pfeil: i }, '9');
    wer = setzeSchuetze(wer, { seite: 'A', satz: 0, pfeil: 2 }, 7);
    p = setze(p, { seite: 'B', satz: -1, pfeil: 0 }, '10');
    wer = setzeSchuetze(wer, { seite: 'B', satz: -1, pfeil: 0 }, 8);
    expect(schuetzeAn(wer, { seite: 'A', satz: 0, pfeil: 2 })).toBe(7);
    expect(schuetzeAn(wer, { seite: 'A', satz: 1, pfeil: 0 })).toBeNull();
    const a = anfrage(p, null, wer);
    expect(a.saetzeA).toEqual([['9', '9']]);
    expect(a.mitgliederA).toEqual([[null, 7]]);
    expect(a.stechenMitgliederB).toEqual([8]);
  });

  it('schickt keine Lücken und keine leeren Sätze', () => {
    let p = setze(leer(), { seite: 'A', satz: 0, pfeil: 0 }, '10');
    p = setze(p, { seite: 'A', satz: 2, pfeil: 0 }, '');
    expect(anfrage(p, null)).toEqual({ saetzeA: [['10']], saetzeB: [], stechenA: [], stechenB: [], naeher: null });
  });
});
