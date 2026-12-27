import { ExportFeld } from '../../api/export-api';
import { beschreibung, feldGewechselt, festeSpalte, leereVorlage, mitBeispiel, nochLeer, spalteAus, spaltenFehler, verschoben } from './export-logik';

const felder: ExportFeld[] = [
  { schluessel: 'name', name: 'Name (Nachname, Vorname)', datum: false },
  { schluessel: 'geburtsdatum', name: 'Geburtsdatum', datum: true },
];

describe('Export mit eigenen Spalten (14 M12)', () => {
  it('nimmt die Bezeichnung ohne Klammer als Überschrift und gibt Daten ein Format', () => {
    expect(spalteAus(felder[0])).toEqual({ ueberschrift: 'Name', feld: 'name', festwert: null, format: null });
    expect(spalteAus(felder[1]).format).toBe('dd.MM.yyyy');
  });

  it('verschiebt Spalten und bleibt am Rand stehen', () => {
    const s = felder.map(spalteAus);
    expect(verschoben(s, 1, -1).map((x) => x.feld)).toEqual(['geburtsdatum', 'name']);
    expect(verschoben(s, 0, -1)).toBe(s);
    expect(verschoben(s, 1, 1)).toBe(s);
    expect(s[0].feld).toBe('name');
  });

  it('hat nie Feld und festen Text zugleich', () => {
    const fest = feldGewechselt({ ...spalteAus(felder[1]), ueberschrift: 'geb' }, '', felder);
    expect(fest).toEqual({ ueberschrift: 'geb', feld: null, festwert: '', format: null });
    expect(feldGewechselt({ ...fest, festwert: 'x' }, 'geburtsdatum', felder)).toEqual({ ueberschrift: 'geb', feld: 'geburtsdatum', festwert: null, format: 'dd.MM.yyyy' });
  });

  it('übernimmt Spalten und Dateiart aus der Beispieldatei', () => {
    const v = mitBeispiel(leereVorlage('EINZEL'), { datei: 'CSV', spalten: [spalteAus(felder[0])], ohneFeld: [] });
    expect(v.datei).toBe('CSV');
    expect(beschreibung(v)).toBe('Eine Zeile je Schütze, 1 Spalte');
  });

  it('nennt unbekannte Überschriften nur, solange die Spalte leer ist', () => {
    const s = { ...festeSpalte(), ueberschrift: 'Schuhgröße' };
    expect(nochLeer([s], ['Schuhgröße'])).toEqual(['Schuhgröße']);
    expect(nochLeer([{ ...s, festwert: '42' }], ['Schuhgröße'])).toEqual([]);
    expect(nochLeer([], ['Schuhgröße'])).toEqual([]);
  });

  it('verlangt Spalten und mit Kopfzeile auch Überschriften', () => {
    const v = leereVorlage('MANNSCHAFT');
    expect(spaltenFehler(v)).toHaveLength(1);
    const mit = { ...v, spalten: [spalteAus(felder[0]), festeSpalte()] };
    expect(spaltenFehler(mit)[0]).toContain('Spalte 2');
    expect(spaltenFehler({ ...mit, kopfzeile: false })).toEqual([]);
  });
});
