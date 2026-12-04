import { Ergebnisse } from '../../api/abschluss-api';
import { ergebnisHtml } from './ergebnis-html';

const ERGEBNISSE: Ergebnisse = {
  turnier: 'Test', gesamttitel: 'Hallen <Cup>', typBezeichnung: 'Halle', datum: '2027-01-16', ort: null,
  zaehler1: '10er', zaehler2: '9er', durchgaenge: 1, meisterschaft: false, abgeschlossen: false,
  klassen: [{
    nummer: 1, name: 'Recurve Herren', spoZiffer: '6.20.10', mitFinale: false,
    zeilen: [{ platz: 1, teilnehmerId: 1, vorname: 'Max', nachname: '<script>alert(1)</script>', verein: 'BSC & Co',
      durchgang: 1, distanzen: [280], ringe: 280, zaehler1: 14, zaehler2: 12, kennzeichen: '', ausFinale: false, vollstaendig: true }],
  }],
  mannschaften: [], qualifikation: [], geaendertNachAbschluss: null,
};

describe('Ergebnisliste als HTML', () => {
  it('maskiert Namen, damit nichts als HTML ausgeführt wird', () => {
    const html = ergebnisHtml(ERGEBNISSE);
    expect(html).not.toContain('<script>');
    expect(html).toContain('&lt;script&gt;');
    expect(html).toContain('BSC &amp; Co');
    expect(html).toContain('Hallen &lt;Cup&gt;');
  });

  it('enthält Ergebnis und Datum im deutschen Format', () => {
    const html = ergebnisHtml(ERGEBNISSE);
    expect(html).toContain('16.01.2027');
    expect(html).toContain('>280<');
  });
});
