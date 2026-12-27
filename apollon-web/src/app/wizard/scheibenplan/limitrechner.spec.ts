import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { KlassenLimit, Limitrechner } from '../../api/planung-api';
import { LimitrechnerKarte } from './limitrechner';

const KLASSE: KlassenLimit = {
  nummer: 1, klasse: 'Recurve Herren', meldungen: 12, ohneVorleistung: 0, anteil: 100, scheiben: 3, scheibenVorschlag: true, plaetze: 10,
  plaetzeAusStation1: true, ringe: 280, zugelassen: 10, grenzfall: false, ringeHoeher: null, zugelassenHoeher: 0, bestaetigt: null, abgemeldet: 0, text: '',
};
const RECHNER: Limitrechner = { aktiv: true, scheiben: 3, jeScheibe: 4, verteilt: 3, ohneVorleistung: 0, klassen: [KLASSE], ausStation1: true, verteiltPlaetze: 10, nachStation1: true };

describe('Limitrechner mit Plätzen aus Station 1', () => {
  async function zeige(r: Limitrechner): Promise<string> {
    TestBed.configureTestingModule({ imports: [LimitrechnerKarte], providers: [provideHttpClient(), provideHttpClientTesting()] });
    const fixture = TestBed.createComponent(LimitrechnerKarte);
    fixture.componentRef.setInput('turnier', 1);
    await fixture.whenStable();
    TestBed.inject(HttpTestingController).expectOne('/api/turnier/1/limit').flush(r);
    for (let i = 0; i < 4; i++) {
      await fixture.whenStable();
      await new Promise((f) => setTimeout(f));
    }
    return (fixture.nativeElement as HTMLElement).textContent!.replace(/\s+/g, ' ');
  }

  it('nennt die Herkunft und zählt in Plätzen', async () => {
    const text = await zeige(RECHNER);
    expect(text).toContain('Die Plätze je Klasse sind der Vorschlag aus Station 1.');
    expect(text).toContain('Verteilt sind 10 von 12 Plätzen.');
    expect(text).not.toContain('Wieder die Plätze aus Station 1 nehmen');
  });

  it('bietet bei einer eigenen Zahl den Weg zurück an', async () => {
    const text = await zeige({ ...RECHNER, klassen: [{ ...KLASSE, scheibenVorschlag: false, plaetzeAusStation1: false }] });
    expect(text).toContain('Wieder die Plätze aus Station 1 nehmen');
  });

  it('verteilt ohne Plätze aus Station 1 weiter nach Anteil', async () => {
    const text = await zeige({ ...RECHNER, nachStation1: false, verteilt: 2 });
    expect(text).toContain('Verteilt sind 2 von 3 Scheiben.');
    expect(text).toContain('Wieder nach Anteil verteilen');
  });
});
