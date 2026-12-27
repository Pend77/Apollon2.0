import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MeldungZeile } from '../../api/meldekette-api';
import { UntereMeldungen, entfernenFrage, uebernahmeText } from './untere-meldungen';

const ZEILEN: MeldungZeile[] = [
  { id: 'N2', art: 'NEU', name: 'Carl Neu', klasse: 'Recurve Herren', vorher: null, nachher: '498 Ringe', vorgewaehlt: true, waehlbar: true, hinweis: null },
  { id: 'V3', art: 'VON_HAND', name: 'Fritz Test', klasse: 'Recurve Herren', vorher: 'Recurve Herren', nachher: 'Recurve Master', vorgewaehlt: false, waehlbar: true, hinweis: null },
  { id: 'E7', art: 'ENTFAELLT', name: 'Emil Probe', klasse: 'Compound Herren', vorher: 'gemeldet', nachher: 'nicht mehr in der Datei', vorgewaehlt: false, waehlbar: false, hinweis: 'Hat schon ein Ergebnis und bleibt deshalb im Turnier.' },
];

describe('Meldungen der unteren Meisterschaften (14 M9)', () => {
  it('nennt am Knopf und in der Rückfrage die Zahl', () => {
    expect(uebernahmeText(ZEILEN, new Set())).toBe('Datei als gelesen merken, nichts ändern');
    expect(uebernahmeText(ZEILEN, new Set(['N2']))).toBe('1 Änderung übernehmen');
    expect(uebernahmeText(ZEILEN, new Set(['N2', 'V3']))).toBe('2 Änderungen übernehmen');
    expect(entfernenFrage({ id: 1, name: 'Kreis Hamm', stand: null, eingelesenAm: '', gemeldet: 42, nichtGestartet: 0, woanders: 2 }))
      .toContain('40 Schützen werden aus dem Turnier gelöscht');
  });

  it('wählt nur Neues und Geändertes vor und schickt genau die Auswahl', async () => {
    TestBed.configureTestingModule({ imports: [UntereMeldungen], providers: [provideHttpClient(), provideHttpClientTesting()] });
    const backend = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(UntereMeldungen);
    fixture.componentRef.setInput('turnier', 1);
    const seite = fixture.nativeElement as HTMLElement;
    const warten = async () => {
      for (let i = 0; i < 4; i++) {
        await fixture.whenStable();
        await new Promise((r) => setTimeout(r));
      }
    };
    await warten();
    backend.expectOne('/api/turnier/1/meldungen').flush({ aktiv: true, herkuenfte: [] });
    await warten();
    const feld = seite.querySelector<HTMLInputElement>('input[type=file]')!;
    Object.defineProperty(feld, 'files', { value: [new File(['x'], 'meldung.csv')] });
    feld.dispatchEvent(new Event('change'));
    await warten();
    backend.expectOne('/api/turnier/1/meldungen/pruefen').flush({
      herkunft: 'Kreis Hamm', bekannt: true, stand: null, aelter: null, gleich: 3, zeilen: ZEILEN, zweistellig: null, kennung: 'k1',
    });
    await warten();
    const haken = [...seite.querySelectorAll<HTMLInputElement>('input[type=checkbox]')];
    expect(haken.map((h) => h.checked)).toEqual([true, false]);
    expect(seite.textContent).toContain('3 Schützen sind unverändert');
    haken[1].click();
    await warten();
    seite.querySelector<HTMLButtonElement>('.knopf.haupt')!.click();
    await warten();
    const anfrage = backend.expectOne((r) => r.method === 'POST' && r.url === '/api/turnier/1/meldungen');
    const form = anfrage.request.body as FormData;
    expect(form.getAll('wahl')).toEqual(['N2', 'V3']);
    expect(form.get('kennung')).toBe('k1');
    expect(form.get('herkunft')).toBe('Kreis Hamm');
  });
});
