import { SicherungPruefung, SicherungStatus } from '../api/sicherung-api';
import { neustartErgebnis, zeitText, zusammenfassung } from './sicherung-logik';

const pruefung = (turniere: number, schuetzen: number): SicherungPruefung => ({
  kennung: 'k', stand: null, vonVersion: '40', bisVersion: '40', angehoben: false, schuetzen,
  turniere: Array.from({ length: turniere }, (_, i) => ({ id: i, name: 'T' + i, datum: '2027-01-16', teilnehmer: 1, abgeschlossen: false })),
});

const status = (s: Partial<SicherungStatus>): SicherungStatus => ({
  vorgemerkt: false, zurueckgespielt: null, alteDatei: null, fehler: null, datenordner: 'C:/daten', ...s,
});

describe('Sicherung zurückspielen (14 M1)', () => {
  it('fasst den Inhalt in einem Satz zusammen', () => {
    expect(zusammenfassung(pruefung(1, 1))).toBe('Die Sicherung enthält 1 Turnier und 1 Schütze im Stamm.');
    expect(zusammenfassung(pruefung(3, 120))).toBe('Die Sicherung enthält 3 Turniere und 120 Schützen im Stamm.');
  });

  it('zeigt eine fehlende Zeit als unbekannt', () => {
    expect(zeitText(null)).toBe('unbekannt');
    expect(zeitText('kein Datum')).toBe('unbekannt');
  });

  it('wartet, solange die Vormerkung steht oder noch nicht getauscht ist', () => {
    expect(neustartErgebnis(status({ vorgemerkt: true }))).toBeNull();
    expect(neustartErgebnis(status({}))).toBeNull();
  });

  it('meldet den Tausch mit der alten Datei', () => {
    const e = neustartErgebnis(status({ zurueckgespielt: '2026-12-27T10:00:00Z', alteDatei: 'apollon.mv.db.alt-x' }));
    expect(e?.ok).toBe(true);
    expect(e?.text).toContain('apollon.mv.db.alt-x');
  });

  it('meldet einen Fehler beim Tausch', () => {
    expect(neustartErgebnis(status({ fehler: 'Der vorige Stand ist wieder da.' }))).toEqual({ ok: false, text: 'Der vorige Stand ist wieder da.' });
  });
});
