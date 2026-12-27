import { AltRekordZeile, AltVorschau } from '../api/altdaten-api';
import { angabenAus, auswahlNach, bericht, berichtText, ergebnisText } from './altdaten-logik';

const rekord = (nr: number, r: Partial<AltRekordZeile> = {}): AltRekordZeile => ({
  nr, klasse: 'Recurve Herren', mannschaft: false, runde: 'HALLE', ringe: 590, inhaber: 'Muster, Max', verein: null, ort: null, datum: null,
  frage: null, bemerkung: null, fehler: null, vorhanden: false, gewaehlt: false, ...r,
});

const vorschau = (v: Partial<AltVorschau> = {}): AltVorschau => ({
  kennung: 'k', dateien: ['a.mdb'], schonEingelesen: null, vereineNeu: [], vereineVorhanden: 0, schuetzenNeu: [], schuetzenVorhanden: 0,
  fragen: [], ohneKomma: [], rekorde: null, turnier: null, meldungen: [], neu: false, ...v,
});

describe('Altes Apollon einlesen (14 M15)', () => {
  it('beginnt mit den Vorschlägen des Servers', () => {
    const a = angabenAus(vorschau({ rekorde: { ebene: 'DEUTSCH', gebiet: null, zeilen: [], platzhalterEinzel: 0, platzhalterMannschaft: 0 } }));
    expect(a.rekorde).toEqual({ ebene: 'DEUTSCH', gebiet: null, runden: {}, auswahl: null });
    expect(a.turnier).toBeNull();
  });

  it('behält beim Ankreuzen die übrige Auswahl', () => {
    const zeilen = [rekord(1, { gewaehlt: true }), rekord(2, { frage: 'Halle?' }), rekord(3, { vorhanden: true }), rekord(4, { vorhanden: true, frage: '?' })];
    expect(auswahlNach(zeilen, 2, true)).toEqual([1, 2, 3]);
    expect(auswahlNach(zeilen, 1, false)).toEqual([3]);
  });

  it('gliedert den Bericht nach Bereich', () => {
    const b = bericht([{ bereich: 'TURNIER', stufe: 'HINWEIS', text: 'h' }, { bereich: 'REKORDE', stufe: 'FEHLT', text: 'f' }]);
    expect(b).toEqual([{ name: 'Rekorde', fehlt: ['f'], hinweise: [] }, { name: 'Turnier', fehlt: [], hinweise: ['h'] }]);
  });

  it('nennt im Text jeden Rekord, auch den, der nicht mitkommt', () => {
    const t = berichtText(vorschau({ rekorde: { ebene: 'DEUTSCH', gebiet: null, platzhalterEinzel: 0, platzhalterMannschaft: 0,
      zeilen: [rekord(1, { gewaehlt: true }), rekord(2), rekord(3, { vorhanden: true }), rekord(4, { fehler: 'höchstens 600' })] } }));
    for (const s of ['1. Recurve Herren, 590, Muster, Max: kommt neu', 'kommt nicht mit', 'schon da', 'höchstens 600']) expect(t).toContain(s);
  });

  it('sagt, was übernommen wurde und wo die Sicherung liegt', () => {
    expect(ergebnisText({ vereine: 1, schuetzen: 2, rekorde: 0, rekordeVorhanden: 0, turnierId: 4, turnier: 'LM', sicherung: 'x.zip' }))
      .toBe('Übernommen: 1 Verein, 2 Schützen, 0 Rekorde und das Turnier „LM“. Der Stand von vorher liegt als x.zip im Ordner sicherungen.');
  });
});
