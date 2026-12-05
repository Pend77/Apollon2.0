import { RekordAuswahl } from '../api/rekord-api';
import { filterParameter, geschlechter, LEERER_FILTER, neuerEintrag, regelwerkWechseln, tag } from './rekorde-logik';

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
