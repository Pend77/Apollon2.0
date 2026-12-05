import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { BESTAETIGT, Begruendung, GRUND, begruendungInterceptor } from './begruendung';

describe('Begründung (07 A2)', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  let dialog: Begruendung;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors([begruendungInterceptor])), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
    dialog = TestBed.inject(Begruendung);
  });

  const fehlt = (stufe: string) => ({ begruendung: stufe, frage: 'Warum wird das geändert?', detail: 'Die Ergebnisliste hängt schon aus.' });

  it('fragt nach dem Grund und schickt die Anfrage mit Grund noch einmal', async () => {
    const antwort = firstValueFrom(http.put('/api/x', {}));
    backend.expectOne('/api/x').flush(fehlt('BEGRUENDUNG'), { status: 428, statusText: 'Precondition Required' });
    await Promise.resolve();
    expect(dialog.offen()?.bestaetigung).toBe(false);
    expect(dialog.offen()?.detail).toContain('hängt schon aus');

    dialog.beenden({ grund: 'Zettel falsch addiert', bestaetigt: false });
    await Promise.resolve();
    const zweite = backend.expectOne('/api/x');
    expect(decodeURIComponent(zweite.request.headers.get(GRUND)!)).toBe('Zettel falsch addiert');
    expect(zweite.request.headers.has(BESTAETIGT)).toBe(false);
    zweite.flush({ ok: true });
    expect(await antwort).toEqual({ ok: true });
  });

  it('nach dem Abschluss verlangt sie zusätzlich die Bestätigung', async () => {
    const antwort = firstValueFrom(http.put('/api/x', {}));
    backend.expectOne('/api/x').flush(fehlt('BESTAETIGUNG'), { status: 428, statusText: 'Precondition Required' });
    await Promise.resolve();
    expect(dialog.offen()?.bestaetigung).toBe(true);
    dialog.beenden({ grund: 'Nachkontrolle', bestaetigt: true });
    await Promise.resolve();
    const zweite = backend.expectOne('/api/x');
    expect(zweite.request.headers.get(BESTAETIGT)).toBe('true');
    zweite.flush(null);
    await antwort;
  });

  it('ohne Grund wird nichts gespeichert', async () => {
    const antwort = firstValueFrom(http.put('/api/x', {}));
    backend.expectOne('/api/x').flush(fehlt('BEGRUENDUNG'), { status: 428, statusText: 'Precondition Required' });
    await Promise.resolve();
    dialog.beenden(null);
    await expect(antwort).rejects.toMatchObject({ error: { detail: 'Die Änderung wurde nicht gespeichert.' } });
    backend.verify();
  });

  it('andere Fehler gehen unverändert weiter', async () => {
    const antwort = firstValueFrom(http.put('/api/x', {}));
    backend.expectOne('/api/x').flush({ detail: 'Ein anderes Gerät' }, { status: 409, statusText: 'Conflict' });
    await expect(antwort).rejects.toMatchObject({ status: 409 });
    expect(dialog.offen()).toBeNull();
  });
});
