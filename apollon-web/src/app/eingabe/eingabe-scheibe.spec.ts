import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { DistanzWert, EingabeSchuetze, EingabeUebersicht, ScheibeDaten } from '../api/eingabe-api';
import { EingabeScheibe } from './eingabe-scheibe';

const UEBERSICHT = {
  turnierId: 1, turnier: 'T', typ: 'HALLE', zaehler1: '10er', zaehler2: '9er', eingabeart: 'PFEILWERTE',
  zaehlerFelder: [{ feld: 1, name: '10er' }, { feld: 2, name: '9er' }], distanzen: 1, pfeileProDistanz: 3, pfeileProPasse: 3,
  pfeilwerte: ['10', '9', 'M'], scheibenwort: 'Scheibe', laufenderDurchgang: 1, durchgaenge: [],
} as EingabeUebersicht;

const wert = (x: Partial<DistanzWert>): DistanzWert =>
  ({ distanz: 1, ringe: 0, zaehler1: 0, zaehler2: 0, pfeile: null, version: 1, zettel: false, nurBuero: false, ...x });

const schuetze = (id: number, position: string, ergebnisse: DistanzWert[]): EingabeSchuetze => ({
  teilnehmerId: id, position, name: 'Schütze ' + position, klasse: 'Herren', distanzen: 1, pfeileProDistanz: 3,
  pfeileProPasse: 3, pfeilwerte: ['10', '9', 'M'], auflage: null, ergebnisse, eingabeart: 'PFEILWERTE', zonen: [],
});

const scheibe = (a: DistanzWert[], b: DistanzWert[]): ScheibeDaten =>
  ({ durchgang: 1, scheibe: 1, naechsteScheibe: 2, schuetzen: [schuetze(1, 'A', a), schuetze(2, 'B', b)] });

/** 14 M22 Fund P3: Der Zettel ist im Büro erfasst, das Tablet zeigt das und nimmt nichts mehr an. */
describe('Eingabe nach erfasstem Zettel', () => {
  let fixture: ComponentFixture<EingabeScheibe>;
  let backend: HttpTestingController;
  const seite = () => fixture.nativeElement as HTMLElement;
  const text = () => seite().textContent!.replace(/\s+/g, ' ');
  // jsdom kennt scrollIntoView nicht, die Pfeil-Eingabe ruft es verzögert auf
  beforeAll(() => (Element.prototype.scrollIntoView ??= () => {}));
  const warten = async () => {
    for (let i = 0; i < 4; i++) {
      await fixture.whenStable();
      await new Promise((r) => setTimeout(r));
    }
  };

  const oeffnen = async (daten: ScheibeDaten, art: 'PFEILE' | 'SUMMEN') => {
    localStorage.setItem('apollon.eingabeart', art);
    TestBed.configureTestingModule({
      imports: [EingabeScheibe], providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(EingabeScheibe);
    fixture.componentRef.setInput('id', '1');
    fixture.componentRef.setInput('durchgang', '1');
    fixture.componentRef.setInput('scheibe', '1');
    fixture.detectChanges();
    await warten();
    backend.expectOne('/api/turnier/1/eingabe').flush(UEBERSICHT);
    await warten();
    backend.expectOne('/api/turnier/1/eingabe/1/1').flush(daten);
    await warten();
  };

  afterEach(() => localStorage.clear());

  const VOM_ZETTEL = wert({ ringe: 27, zettel: true, nurBuero: true });

  it('zeigt Hinweis und Ringe des Zettels, keine Tastatur', async () => {
    await oeffnen(scheibe([VOM_ZETTEL], [VOM_ZETTEL]), 'PFEILE');
    expect(text()).toContain('Der Zettel ist schon im Büro erfasst');
    expect(seite().querySelector('.tastatur')).toBeNull();
    expect([...seite().querySelectorAll('.ze-fuss strong')].map((x) => x.textContent)).toEqual(['27', '27']);
    expect(text()).not.toContain('Alle Pfeile dieses Durchgangs sind eingegeben');
    expect(text()).not.toContain('Speichern');
  });

  it('sperrt nur die Schützen mit erfasstem Zettel', async () => {
    await oeffnen(scheibe([VOM_ZETTEL], []), 'PFEILE');
    expect(text()).toContain('Schütze A');
    const tasten = () => [...seite().querySelectorAll<HTMLButtonElement>('.tastatur .taste')];
    for (let i = 0; i < 3; i++) {
      tasten()[0].click();
      await warten();
    }
    const r = backend.expectOne((x) => x.method === 'PUT');
    expect(r.request.body.eintraege.map((e: { teilnehmerId: number }) => e.teilnehmerId)).toEqual([2]);
  });

  it('sperrt auch die Eingabe der Summen, aber nicht am Laptop', async () => {
    await oeffnen(scheibe([VOM_ZETTEL], [VOM_ZETTEL]), 'SUMMEN');
    expect(text()).toContain('Der Zettel ist schon im Büro erfasst');
    expect([...seite().querySelectorAll<HTMLInputElement>('.eingabefeld')].every((i) => i.disabled)).toBe(true);
    expect(text()).not.toContain('speichern');
    fixture.destroy();
    TestBed.resetTestingModule();
    const laptop = wert({ ringe: 27, zettel: true, nurBuero: false });
    await oeffnen(scheibe([laptop], [laptop]), 'SUMMEN');
    expect([...seite().querySelectorAll<HTMLInputElement>('.eingabefeld')].some((i) => i.disabled)).toBe(false);
  });

  it('sperrt sich selbst, wenn das Büro den Zettel während der Eingabe erfasst', async () => {
    await oeffnen(scheibe([], []), 'PFEILE');
    for (let i = 0; i < 6; i++) {
      (seite().querySelector('.tastatur .taste') as HTMLButtonElement).click();
      await warten();
    }
    backend.expectOne((x) => x.method === 'PUT').flush({ detail: 'Der Zettel ist schon im Büro erfasst.' }, { status: 400, statusText: 'Bad Request' });
    await warten();
    backend.expectOne('/api/turnier/1/eingabe/1/1').flush(scheibe([VOM_ZETTEL], [VOM_ZETTEL]));
    await warten();
    expect(seite().querySelector('.tastatur')).toBeNull();
    expect([...seite().querySelectorAll('.ze-fuss strong')].map((x) => x.textContent)).toEqual(['27', '27']);
  });
});
