import { RekordAuswahl } from '../api/rekord-api';
import { filterParameter, geschlechter, LEERER_FILTER, neuerEintrag, regelwerkWechseln, tag, vorschauText } from './rekorde-logik';

const auswahl: RekordAuswahl = {
  regelwerke: [
    {
      schluessel: 'DSB', name: 'DSB', runden: [{ schluessel: 'HALLE', name: 'Halle' }],
      bogenklassen: [{ schluessel: 'RECURVE', name: 'Recurve' }],
      altersgruppen: [{ schluessel: 'HERREN', nameM: 'Herren', nameW: 'Damen', gemischt: false }],
    },
    {
      schluessel: 'WA', name: 'World Archery', runden: [{ schluessel: 'HALLE_18', name: '18 m Halle' }],
      bogenklassen: [{ schluessel: 'R', name: 'Recurve' }],
      altersgruppen: [{ schluessel: 'U21', nameM: 'U21 Men', nameW: 'U21 Women', gemischt: false }],
    },
  ],
  ebenen: [],
  gebiete: [],
};

describe('Rekorde (07 F1)', () => {
  it('schickt nur gesetzte Filter', () => {
    expect(filterParameter(LEERER_FILTER)).toEqual({});
    expect(filterParameter({ ...LEERER_FILTER, ebene: 'LAND', abgeloeste: true })).toEqual({ ebene: 'LAND', abgeloeste: 'true' });
  });

  it('schlägt den nächsten Rekord wie den letzten vor, ohne Inhaber und Ringe', () => {
    const erster = neuerEintrag(auswahl, null);
    expect(erster).toMatchObject({ regelwerk: 'DSB', runde: 'HALLE', bogenklasse: 'RECURVE', ebene: 'LAND' });
    const zweiter = neuerEintrag(auswahl, { ...erster, gebiet: 'Westfalen', ringe: 580, inhaber: 'Max' });
    expect(zweiter.gebiet).toBe('Westfalen');
    expect(zweiter.ringe).toBeNull();
    expect(zweiter.inhaber).toBe('');
  });

  it('setzt beim Wechsel des Regelwerks Runde, Bogen und Altersklasse neu', () => {
    const e = regelwerkWechseln(neuerEintrag(auswahl, null), auswahl, 'WA');
    expect(e).toMatchObject({ regelwerk: 'WA', runde: 'HALLE_18', bogenklasse: 'R', altersgruppe: 'U21' });
  });

  it('bietet gemischt nur bei Mannschaften oder gemischten Klassen an', () => {
    const herren = auswahl.regelwerke[0].altersgruppen[0];
    expect(geschlechter(herren, false).map((g) => g.name)).toEqual(['Herren', 'Damen']);
    expect(geschlechter(herren, true).map((g) => g.wert)).toContain('GEMISCHT');
    expect(tag('2024-01-21')).toBe('21.01.2024');
  });
});

/** 14 M22 Fund P13 */
describe('Satz über der Vorschau', () => {
  it('trifft Einzahl und Mehrzahl', () => {
    expect(vorschauText({ lesbar: 1, vorhanden: 1, fehler: 1 })).toBe('1 Rekord gelesen, 1 steht schon im Stamm, 1 Zeile lässt sich nicht lesen.');
    expect(vorschauText({ lesbar: 5, vorhanden: 2, fehler: 3 })).toBe('5 Rekorde gelesen, 2 stehen schon im Stamm, 3 Zeilen lassen sich nicht lesen.');
    expect(vorschauText({ lesbar: 0, vorhanden: 0, fehler: 0 })).toBe('0 Rekorde gelesen.');
  });
});
