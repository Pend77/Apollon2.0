import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { BlattDaten, ZettelUebersicht, ZettelZeile } from '../../api/zettel-api';
import { ZettelSeite } from './zettel-seite';

const UEBERSICHT: ZettelUebersicht = {
  scheibenwort: 'Scheibe', zaehler1: '10er', zaehler2: 'X', zaehler3: null,
  zaehlerFelder: [{ feld: 1, name: '10er' }, { feld: 2, name: 'X' }], startgruppen: 1,
  blaetter: [1, 2].map((scheibe) => ({ startgruppe: 1, scheibe, durchgang: 1, status: 'OFFEN' as const, schuetzen: 4 })),
  offen: 2, unterschrift: 0, beanstandet: 0, amtlich: 0, abweichungen: 0,
};

const zeile = (id: number, position: string): ZettelZeile => ({
  teilnehmerId: id, position, name: 'Schütze ' + position, klasse: 'Herren', tabletFertig: false, zettel: null,
  tablet: null, gleich: null, zettelSumme: null, zettelPfeile: null, unterschriftSchuetze: false,
  unterschriftSchreiber: false, status: null, statusText: null, meldung: null, ohneTablet: false,
});

const blatt = (scheibe: number): BlattDaten => ({
  startgruppe: 1, scheibe, durchgang: 1, naechstesOffenes: null,
  zeilen: ['A', 'B', 'C', 'D'].map((p, i) => zeile(scheibe * 10 + i, p)),
});

describe('Zettelseite nur mit Tastatur (09 K5)', () => {
  let fixture: ComponentFixture<ZettelSeite>;
  let backend: HttpTestingController;

  const warten = async () => {
    for (let i = 0; i < 5; i++) {
      await fixture.whenStable();
      await new Promise((r) => setTimeout(r));
    }
  };
  const dialog = () => fixture.nativeElement.querySelector('.zettel-dialog') as HTMLElement;
  /** Felder in der Reihenfolge der Tab-Taste: alle Eingabefelder ohne tabindex -1. */
  const tabFolge = () => [...dialog().querySelectorAll<HTMLInputElement>('input')].filter((i) => i.tabIndex >= 0);
  const aktiv = () => document.activeElement as HTMLInputElement;
  const tippe = (text: string) => {
    aktiv().value = text;
    aktiv().dispatchEvent(new Event('input', { bubbles: true }));
  };
  const tab = () => {
    const f = tabFolge();
    f[f.indexOf(aktiv()) + 1].focus();
  };
  const taste = (key: string, extra: KeyboardEventInit = {}) =>
    aktiv().dispatchEvent(new KeyboardEvent('keydown', { key, bubbles: true, cancelable: true, ...extra }));
  /** Prüfungen beim Tippen beantwortet der Server hier immer mit „plausibel“. */
  const pruefungenBeantworten = () =>
    backend.match((r) => r.url.endsWith('/eingabe/pruefen')).forEach((r) => r.flush({ gueltig: true, meldungen: [] }));

  beforeEach(async () => {
    TestBed.configureTestingModule({
      imports: [ZettelSeite],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ZettelSeite);
    document.body.appendChild(fixture.nativeElement);
    fixture.componentRef.setInput('id', '7');
    await warten();
    backend.expectOne('/api/turnier/7/zettel').flush(UEBERSICHT);
    await warten();
    (fixture.nativeElement.querySelector('.zettelkachel') as HTMLButtonElement).click();
    await warten();
    backend.expectOne('/api/turnier/7/zettel/1/1/1').flush(blatt(1));
    await warten();
  });

  afterEach(() => fixture.nativeElement.remove());

  it('285 Tab 20 Tab 8 Tab 2 Enter für vier Zeilen speichert vier Einträge mit beiden Unterschriften', async () => {
    expect(aktiv().getAttribute('aria-label')).toBe('Summe');
    for (let n = 0; n < 4; n++) {
      tippe('285'); tab(); tippe('20'); tab(); tippe('8'); tab(); tippe('2');
      if (n < 3) tab();
    }
    await warten();
    pruefungenBeantworten();
    await warten();
    taste('Enter');
    await warten();
    const put = backend.expectOne((r) => r.method === 'PUT' && r.url === '/api/turnier/7/zettel/1/1/1');
    expect(put.request.body.eintraege).toHaveLength(4);
    for (const e of put.request.body.eintraege) {
      expect(e).toMatchObject({ ringe: 285, zaehler1: 20, zaehler2: 8, unterschriftSchuetze: true, unterschriftSchreiber: true });
    }
    put.flush(blatt(1));
    await warten();
    backend.expectOne('/api/turnier/7/zettel').flush({ ...UEBERSICHT, blaetter: [{ ...UEBERSICHT.blaetter[0], status: 'AMTLICH' }, UEBERSICHT.blaetter[1]] });
    await warten();
    // Danach steht der Cursor im ersten Feld des nächsten offenen Zettels
    backend.expectOne('/api/turnier/7/zettel/1/2/1').flush(blatt(2));
    await warten();
    expect(dialog().querySelector('h2')!.textContent).toContain('Scheibe 2');
    expect(aktiv()).toBe(tabFolge()[0]);
    expect(aktiv().getAttribute('aria-label')).toBe('Summe');
  });

  it('S setzt nur die Unterschrift des Schützen, leeres Feld verhindert das Speichern', async () => {
    tippe('285'); tab(); tippe('20'); tab(); tippe('8'); tab(); tippe('s'); tab();
    tippe('280'); tab(); tippe('10'); tab(); tippe('3');
    await warten();
    expect(dialog().textContent).toContain('nur der Schütze');
    pruefungenBeantworten();
    await warten();
    (dialog().querySelector('.zettel-speichern') as HTMLButtonElement).click();
    await warten();
    backend.expectNone((r) => r.method === 'PUT');
    expect(dialog().textContent).toContain('Unterschrift fehlt in der Eingabe.');
    // Unterschrift nachtragen, dann wird gespeichert
    const felder = tabFolge();
    felder[7].focus();
    tippe('0');
    await warten();
    (dialog().querySelector('.zettel-speichern') as HTMLButtonElement).click();
    await warten();
    const put = backend.expectOne((r) => r.method === 'PUT');
    expect(put.request.body.eintraege[0]).toMatchObject({ unterschriftSchuetze: true, unterschriftSchreiber: false });
    expect(put.request.body.eintraege[1]).toMatchObject({ unterschriftSchuetze: false, unterschriftSchreiber: false });
  });

  it('das Pfeilfeld ist nicht in der Tab-Reihenfolge und öffnet sich mit P', async () => {
    expect(dialog().querySelector('input.zettelpfeil')).toBeNull();
    // Je Zeile Summe, zwei Zähler, Unterschrift, sonst nichts
    expect(tabFolge()).toHaveLength(16);
    taste('p');
    await warten();
    const pfeil = dialog().querySelector<HTMLInputElement>('input.zettelpfeil')!;
    expect(pfeil).not.toBeNull();
    expect(pfeil.tabIndex).toBe(-1);
    expect(tabFolge()).not.toContain(pfeil);
    expect(aktiv()).toBe(pfeil);
  });

  it('Escape fragt erst nach, wenn schon etwas eingetippt ist', async () => {
    tippe('285');
    await warten();
    pruefungenBeantworten();
    taste('Escape');
    await warten();
    expect(dialog()).not.toBeNull();
    expect(dialog().textContent).toContain('Noch einmal Escape');
    taste('Escape');
    await warten();
    expect(fixture.nativeElement.querySelector('.zettel-dialog')).toBeNull();
  });
});
