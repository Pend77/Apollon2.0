import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { DateiImport } from './datei-import';

/** 14 M22 Fund P12: Bei einer großen Datei steht da, dass Apollon arbeitet. */
describe('Import einer Teilnehmerliste', () => {
  it('sagt beim Prüfen und Anlegen, dass Apollon arbeitet', async () => {
    TestBed.configureTestingModule({ imports: [DateiImport], providers: [provideHttpClient(), provideHttpClientTesting()] });
    const backend = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(DateiImport);
    fixture.componentRef.setInput('turnier', 1);
    const seite = fixture.nativeElement as HTMLElement;
    const warten = async () => {
      for (let i = 0; i < 4; i++) {
        await fixture.whenStable();
        await new Promise((r) => setTimeout(r));
      }
    };
    const meldung = () => [...seite.querySelectorAll('[role=status]')].map((e) => e.textContent!.trim()).join(' ');
    const antworten = async () => {
      backend.expectOne((r) => r.url.includes('/teilnehmer/import')).flush({
        kopf: ['Name'], kopfzeile: 1, spalten: {}, spaltenNamen: [], fehlt: null, zweistellig: null,
        zeilen: [{ zeile: 2, name: 'Anton Adler', klasse: 'Recurve Herren', status: 'OK', meldung: null, stamm: false }],
      });
      await warten();
    };
    await warten();
    expect(meldung()).toBe('');

    const feld = seite.querySelector<HTMLInputElement>('input[type=file]')!;
    Object.defineProperty(feld, 'files', { value: [new File(['x'], 'liste.csv')] });
    feld.dispatchEvent(new Event('change'));
    await warten();
    expect(meldung()).toBe('Die Datei wird geprüft. Bei vielen Zeilen dauert das einige Sekunden.');
    await antworten();
    expect(meldung()).toBe('');

    seite.querySelector<HTMLButtonElement>('.knopf.haupt')!.click();
    await warten();
    expect(meldung()).toBe('Die Teilnehmer werden angelegt. Bei vielen Zeilen dauert das einige Sekunden.');
    await antworten();
    expect(meldung()).toBe('');
  });
});
