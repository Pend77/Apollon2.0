import { KI_OHNE_NETZ, kiGesperrt, zustimmungsfrage } from './ki';

describe('KI-Knöpfe (07 I1)', () => {
  it('sind ohne Status, ohne Netz oder ohne Schlüssel ausgegraut', () => {
    expect(kiGesperrt(null)).toBe(KI_OHNE_NETZ);
    expect(kiGesperrt({ eingerichtet: true, erreichbar: false, modell: 'm', hinweis: null })).toBe(KI_OHNE_NETZ);
    expect(kiGesperrt({ eingerichtet: false, erreichbar: false, modell: 'm', hinweis: 'Für die KI fehlt der Schlüssel.' }))
      .toBe('Für die KI fehlt der Schlüssel.');
    expect(kiGesperrt({ eingerichtet: true, erreichbar: true, modell: 'm', hinweis: null })).toBeNull();
  });

  it('fragt vor dem Senden von Personen', () => {
    expect(zustimmungsfrage('Namen und Geburtsdaten')).toBe(
      'Das Dokument wird zur Auswertung an Anthropic gesendet. Es enthält Namen und Geburtsdaten. Fortfahren?',
    );
  });
});
