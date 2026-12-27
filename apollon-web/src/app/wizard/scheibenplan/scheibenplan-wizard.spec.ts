import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { DurchgangPlan, Platz, Scheibenplan } from '../../api/planung-api';
import { Turniertyp } from '../../api/turnier-api';
import { ScheibenplanWizard } from './scheibenplan-wizard';

const platz = (id: number, position = ''): Platz =>
  ({ position, teilnehmerId: id, name: 'Schütze ' + id, verein: null, klasse: 'Recurve Herren', auflage: '40er' });

const gruppe = (nummer: number, belegt: number, ohne: number): DurchgangPlan => ({
  nummer, warnungen: [], startzeit: null, sortierung: null,
  scheiben: belegt ? [{ nummer: 1, auflage: '40er', entfernung: 18, plaetze: Array.from({ length: belegt }, (_, i) => platz(nummer * 100 + i, 'ABCD'[i])) }] : [],
  ohnePlatz: Array.from({ length: ohne }, (_, i) => platz(nummer * 100 + 50 + i)),
  material: belegt ? [{ auflage: '40er', schuetzen: belegt, scheiben: 1 }] : [],
});

const plan = (typ: Turniertyp, ...durchgaenge: DurchgangPlan[]): Scheibenplan =>
  ({ typ, scheibenwort: typ === 'HALLE' ? 'Scheibe' : 'Gruppe', proScheibeVorschlag: 4, maxProScheibe: 4, maxScheiben: 100, durchgaenge });

/** Station 3 mit leeren Startgruppen und mit Schützen ohne Platz (14 M22 Funde P5 und P6). */
describe('Scheibenplan', () => {
  let fixture: ComponentFixture<ScheibenplanWizard>;
  let backend: HttpTestingController;
  const seite = () => fixture.nativeElement as HTMLElement;
  const text = () => seite().textContent!.replace(/\s+/g, ' ');
  const knopf = (t: string) => [...seite().querySelectorAll('button')].find((b) => b.textContent!.includes(t))!;
  const warten = async () => {
    for (let i = 0; i < 4; i++) {
      await fixture.whenStable();
      await new Promise((r) => setTimeout(r));
    }
  };
  const oeffnen = async (p: Scheibenplan) => {
    TestBed.configureTestingModule({
      imports: [ScheibenplanWizard], providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ScheibenplanWizard);
    fixture.componentRef.setInput('id', '1');
    fixture.detectChanges();
    await warten();
    backend.expectOne('/api/turnier/1/scheibenplan').flush(p);
    await warten();
    backend.expectOne('/api/turnier/1/eroeffnung').flush({ aktiv: false, mindestens: 1, mindestensJugend: 1, vorgabe: 1, vorgabeJugend: 1, vorschlaege: [] });
    await warten();
  };

  it('P5: Material einer leeren Startgruppe in der Halle spricht nicht von 3D', async () => {
    await oeffnen(plan('HALLE', gruppe(1, 4, 0), gruppe(2, 0, 0), gruppe(3, 0, 2)));
    knopf('Weiter').click();
    await warten();
    expect(text()).toContain('Was wird an Material gebraucht?');
    expect(text()).not.toContain('3D');
    expect(text()).toContain('In dieser Startgruppe schießt noch niemand.');
    expect(text()).toContain('In dieser Startgruppe hat noch niemand einen Platz.');
  });

  it('P6: öffnet bei der ersten Startgruppe mit Schützen ohne Platz und nennt alle', async () => {
    await oeffnen(plan('HALLE', gruppe(1, 4, 0), gruppe(2, 4, 3), gruppe(3, 0, 1)));
    expect(text()).toContain('Passt die Einteilung?');
    expect(text()).toContain('4 Schützen haben noch keinen Platz');
    expect(text()).toContain('Noch ohne Platz (3)');
    // auch bei der letzten Frage noch zu sehen
    knopf('Weiter').click();
    await warten();
    expect(text()).toContain('4 Schützen haben noch keinen Platz');
    knopf('3. Startgruppe: 1').click();
    await warten();
    expect(text()).toContain('Passt die Einteilung?');
    expect(text()).toContain('Noch ohne Platz (1)');
  });

  it('P6: teilt auch eine ganz leere Startgruppe ein, ohne die anderen anzufassen', async () => {
    await oeffnen(plan('HALLE', gruppe(1, 4, 0), gruppe(2, 0, 3)));
    knopf('Automatisch').click();
    await warten();
    const r = backend.expectOne('/api/turnier/1/scheibenplan/erstellen');
    expect(r.request.body).toEqual({ proScheibe: 4, verteilung: 'AUSLOSEN', durchgang: 2 });
    r.flush(plan('HALLE', gruppe(1, 4, 0), gruppe(2, 3, 0)));
    await warten();
    expect(text()).not.toContain('noch keinen Platz');
  });

  it('P6: Nachmeldungen lassen die bestehende Einteilung stehen', async () => {
    await oeffnen(plan('HALLE', gruppe(1, 4, 1)));
    expect(text()).toContain('1 Schütze hat noch keinen Platz');
    knopf('Automatisch').click();
    await warten();
    expect(backend.expectOne('/api/turnier/1/scheibenplan/erstellen').request.body.verteilung).toBe('NUR_NEUE');
  });

  it('P5: Im Parcours bleibt der Hinweis auf die Ziele', async () => {
    const p = plan('DREI_D', { ...gruppe(1, 4, 0), material: [] });
    await oeffnen(p);
    knopf('Weiter').click();
    await warten();
    expect(text()).toContain('Bei 3D gibt es keine Auflagen');
  });
});
