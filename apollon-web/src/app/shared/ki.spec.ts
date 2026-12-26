import { KI_NICHT_BEREIT, KI_STATUS_FEHLT, KI_WIRD_GEPRUEFT, kiGesperrt, zustimmungsfrage } from './ki';

describe('KI-Knöpfe (07 I1)', () => {
  it('sind ohne Status, ohne Netz oder ohne Schlüssel ausgegraut', () => {
    expect(kiGesperrt(null)).toBe(KI_WIRD_GEPRUEFT);
    expect(kiGesperrt({ eingerichtet: true, erreichbar: false, modell: 'm', hinweis: null })).toBe(KI_NICHT_BEREIT);
    expect(kiGesperrt(KI_STATUS_FEHLT)).toContain('nicht abfragen');
    // Nie mehr pauschal „Braucht Internet“, der Grund kommt vom Server (11 L4)
    expect(KI_NICHT_BEREIT).not.toContain('Internet');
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
