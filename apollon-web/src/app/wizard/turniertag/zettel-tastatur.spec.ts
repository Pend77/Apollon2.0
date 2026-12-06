import { Blatt, ZettelZeile } from '../../api/zettel-api';
import { LEER, codeAus, eintraegeAus, etwasEingetippt, naechsterOffener, unterschriftAus, unterschriftText } from './zettel-tastatur';

const zeile = (id: number, extra: Partial<ZettelZeile> = {}): ZettelZeile => ({
  teilnehmerId: id, position: 'A', name: 'N' + id, klasse: 'Herren', tabletFertig: false, zettel: null, tablet: null,
  gleich: null, zettelSumme: null, zettelPfeile: null, unterschriftSchuetze: false, unterschriftSchreiber: false,
  status: null, statusText: null, meldung: null, ohneTablet: false, ...extra,
});

describe('Zettel nur mit Tastatur (09 K5)', () => {
  it('liest das Zeichen der Unterschrift, groß oder klein', () => {
    expect(unterschriftAus('2')).toEqual({ schuetze: true, schreiber: true });
    expect(unterschriftAus('j')).toEqual({ schuetze: true, schreiber: true });
    expect(unterschriftAus('s')).toEqual({ schuetze: true, schreiber: false });
    expect(unterschriftAus('R')).toEqual({ schuetze: false, schreiber: true });
    expect(unterschriftAus('0')).toEqual({ schuetze: false, schreiber: false });
    expect(unterschriftAus('n')).toEqual({ schuetze: false, schreiber: false });
    expect(unterschriftAus('')).toBeNull();
    expect(unterschriftAus('x')).toBeNull();
    expect(unterschriftText('J')).toBe('beide unterschrieben');
    expect(unterschriftText('x')).toBe('2, J, S, R, 0 oder N');
    expect(codeAus(true, false)).toBe('S');
  });

  it('leeres Unterschriftenfeld ist ein Fehler der Zeile, leere Zeilen bleiben weg', () => {
    const { eintraege, fehler } = eintraegeAus([zeile(1), zeile(2), zeile(3)], {
      1: { ...LEER, ringe: '285', zaehler1: '20', zaehler2: '8', unterschrift: 'S' },
      2: { ...LEER, ringe: '280' },
    });
    expect(eintraege).toEqual([expect.objectContaining({ teilnehmerId: 1, ringe: 285, unterschriftSchuetze: true, unterschriftSchreiber: false })]);
    expect(fehler).toEqual({ 2: 'Unterschrift fehlt in der Eingabe.' });
  });

  it('der nächste offene Zettel folgt in Scheibenreihenfolge, am Ende wieder vorn', () => {
    const b = (scheibe: number, status: Blatt['status']): Blatt => ({ startgruppe: 1, scheibe, durchgang: 1, status, schuetzen: 4 });
    const liste = [b(1, 'OFFEN'), b(2, 'AMTLICH'), b(3, 'OFFEN'), b(4, 'OFFEN')];
    expect(naechsterOffener(liste, b(1, 'OFFEN'))?.scheibe).toBe(3);
    expect(naechsterOffener(liste, b(4, 'OFFEN'))?.scheibe).toBe(1);
    expect(naechsterOffener([b(1, 'AMTLICH')], b(1, 'AMTLICH'))).toBeNull();
  });

  it('vorbelegte Unterschriften erfasster Zettel zählen nicht als eingetippt', () => {
    const erfasst = zeile(1, { zettel: { ringe: 280, zaehler1: 1, zaehler2: 2 }, unterschriftSchuetze: true, unterschriftSchreiber: true, status: 'AMTLICH' });
    expect(etwasEingetippt([erfasst], { 1: { ...LEER, unterschrift: '2' } })).toBe(false);
    expect(etwasEingetippt([erfasst], { 1: { ...LEER, unterschrift: 'S' } })).toBe(true);
  });
});
