import { Aenderungseintrag } from '../../api/abschluss-api';
import { arten, gefiltert, pdfAdresse, personen } from './aenderungen-seite';

const eintrag = (id: number, art: string, betrifft: string | null): Aenderungseintrag => ({
  id, art, betrifft, artBezeichnung: art === 'ERGEBNIS' ? 'Ergebnis' : 'Startplatz', zeitpunkt: '2027-01-16T10:00:00',
  geraet: 'Laptop', feld: null, alt: null, neu: null, grund: null,
});

describe('Änderungsprotokoll filtern', () => {
  const liste = [eintrag(1, 'ERGEBNIS', 'Zander, Uwe'), eintrag(2, 'STARTPLATZ', 'Adler, Anton'), eintrag(3, 'ERGEBNIS', 'Adler, Anton'), eintrag(4, 'ABSCHLUSS', null)];

  it('bietet jede Art und jeden Schützen einmal an', () => {
    expect(arten(liste).map((a) => a.art)).toEqual(['ERGEBNIS', 'STARTPLATZ', 'ABSCHLUSS']);
    expect(personen(liste)).toEqual(['Adler, Anton', 'Zander, Uwe']);
  });

  it('filtert nach Art und Schütze zusammen', () => {
    expect(gefiltert(liste, { art: 'ERGEBNIS', person: 'Adler, Anton' }).map((e) => e.id)).toEqual([3]);
    expect(gefiltert(liste, { art: '', person: '' }).length).toBe(4);
  });

  it('das PDF bekommt dieselben Filter', () => {
    expect(pdfAdresse(7, { art: '', person: '' })).toBe('/api/turnier/7/pdf/AENDERUNGEN');
    expect(pdfAdresse(7, { art: 'ERGEBNIS', person: 'Adler, Anton' }))
      .toBe('/api/turnier/7/pdf/AENDERUNGEN?art=ERGEBNIS&person=Adler%2C+Anton');
  });
});
