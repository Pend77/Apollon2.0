import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Klassenaufstieg, umsetzenText } from './klassenaufstieg';

describe('Alle in die nächsthöhere Klasse setzen (04 Nr. 63)', () => {
  it('nennt am Knopf die Zahl', () => {
    expect(umsetzenText(1)).toBe('1 Schützen umsetzen');
    expect(umsetzenText(3)).toBe('3 Schützen umsetzen');
  });

  it('zeigt erst die Vorschau und schickt nach der Bestätigung genau die Wechselnden', async () => {
    TestBed.configureTestingModule({ imports: [Klassenaufstieg], providers: [provideHttpClient(), provideHttpClientTesting()] });
    const backend = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Klassenaufstieg);
    fixture.componentRef.setInput('turnier', 1);
    fixture.componentRef.setInput('klasse', { nummer: 2, name: 'Recurve Senioren', anzahl: 2, zuWenige: true });
    let geaendert = 0;
    fixture.componentInstance.geaendert.subscribe(() => geaendert++);
    const seite = fixture.nativeElement as HTMLElement;
    const warten = async () => {
      for (let i = 0; i < 4; i++) {
        await fixture.whenStable();
        await new Promise((r) => setTimeout(r));
      }
    };
    await warten();
    seite.querySelector('button')!.click();
    await warten();
    backend.expectOne((r) => r.method === 'GET' && r.url === '/api/turnier/1/klassen/2/aufstieg').flush({
      klasseNummer: 2, klasse: 'Recurve Senioren', hinweis: null,
      wechsel: [
        { teilnehmerId: 7, name: 'Anton A', verein: 'BSC', zielNummer: 1, ziel: 'Recurve Master', grund: null },
        { teilnehmerId: 8, name: 'Bert B', verein: 'BSC', zielNummer: 1, ziel: 'Recurve Master', grund: 'Für Bert B sind schon Ergebnisse erfasst.' },
      ],
      ziele: [{ nummer: 1, klasse: 'Recurve Master', vorher: 5, nachher: 6, plaetze: 8, voll: false }],
    });
    await warten();
    expect(seite.textContent).toContain('Recurve Master hat danach 6 Meldungen für 8 Plätze, jetzt 5.');
    expect(seite.textContent).toContain('Bleibt. Für Bert B sind schon Ergebnisse erfasst.');
    backend.verify();
    const knopf = seite.querySelector<HTMLButtonElement>('.dialog .knopf.haupt')!;
    expect(knopf.textContent).toBe('1 Schützen umsetzen');
    knopf.click();
    await warten();
    const anfrage = backend.expectOne((r) => r.method === 'POST' && r.url === '/api/turnier/1/klassen/2/aufstieg');
    expect(anfrage.request.body).toEqual({ wechsel: { 7: 1 } });
    anfrage.flush(null);
    await warten();
    expect(geaendert).toBe(1);
    expect(seite.querySelector('.dialog')).toBeNull();
  });
});
