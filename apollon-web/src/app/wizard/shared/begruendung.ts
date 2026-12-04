import { HttpErrorResponse, HttpEvent, HttpHandlerFn, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, Injectable, inject, signal } from '@angular/core';
import { Observable, catchError, from, switchMap, throwError } from 'rxjs';

/** Header, die der Server liest (Aenderungskontext.java). */
export const GRUND = 'X-Apollon-Grund';
export const BESTAETIGT = 'X-Apollon-Bestaetigt';

export interface Frage {
  frage: string;
  detail: string;
  /** Nach dem Abschluss muss die Änderung zusätzlich bestätigt werden. */
  bestaetigung: boolean;
}

export interface Antwort {
  grund: string;
  bestaetigt: boolean;
}

/** Hält die offene Frage nach dem Grund einer Änderung (07 A2). Der Dialog steht einmal in der App. */
@Injectable({ providedIn: 'root' })
export class Begruendung {
  readonly offen = signal<Frage | null>(null);
  private antworten: ((a: Antwort | null) => void) | null = null;

  fragen(frage: Frage): Promise<Antwort | null> {
    // Eine ältere offene Frage gilt als abgebrochen
    this.antworten?.(null);
    this.offen.set(frage);
    return new Promise((resolve) => (this.antworten = resolve));
  }

  beenden(a: Antwort | null): void {
    const r = this.antworten;
    this.antworten = null;
    this.offen.set(null);
    r?.(a);
  }
}

/** Liest aus einer 428-Antwort die Frage. Ohne {@code begruendung} ist es kein Fall für den Dialog. */
export function frageAus(e: unknown): Frage | null {
  if (!(e instanceof HttpErrorResponse) || e.status !== 428) return null;
  const p = e.error as { begruendung?: string; frage?: string; detail?: string } | null;
  if (!p?.begruendung) return null;
  return {
    frage: p.frage ?? 'Warum wird das geändert?',
    detail: p.detail ?? '',
    bestaetigung: p.begruendung === 'BESTAETIGUNG',
  };
}

/** Die Anfrage noch einmal mit Grund und Bestätigung im Header. */
export function mitAntwort<T>(req: HttpRequest<T>, a: Antwort): HttpRequest<T> {
  const headers: Record<string, string> = { [GRUND]: encodeURIComponent(a.grund) };
  if (a.bestaetigt) headers[BESTAETIGT] = 'true';
  return req.clone({ setHeaders: headers });
}

/**
 * Fängt "Begründung fehlt" ab, fragt nach dem Grund und schickt die Anfrage noch einmal.
 * So braucht keine Seite eigenen Code dafür, auch nicht die Eingabe auf dem Tablet.
 */
export const begruendungInterceptor: HttpInterceptorFn = (req, next) => {
  const dialog = inject(Begruendung);
  const senden = (r: HttpRequest<unknown>): Observable<HttpEvent<unknown>> =>
    next(r).pipe(
      catchError((e: unknown) => {
        const frage = frageAus(e);
        if (!frage) return throwError(() => e);
        return from(dialog.fragen(frage)).pipe(
          switchMap((a) => (a ? senden(mitAntwort(req, a)) : throwError(() => abgebrochen(e as HttpErrorResponse)))),
        );
      }),
    );
  return senden(req);
};

/** Ohne Grund wird nichts gespeichert. Die Seite zeigt diesen Text wie jeden anderen Fehler. */
function abgebrochen(e: HttpErrorResponse): HttpErrorResponse {
  return new HttpErrorResponse({
    status: e.status,
    url: e.url ?? undefined,
    error: { detail: 'Die Änderung wurde nicht gespeichert.' },
  });
}

/** Dialog "Warum wird das geändert?". Steht einmal im App-Gerüst, damit er auf jeder Seite erscheint. */
@Component({
  selector: 'app-begruendung-dialog',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (dienst.offen(); as f) {
      <div class="dialog-hintergrund">
        <form class="dialog" role="dialog" aria-modal="true" aria-labelledby="begruendung-titel" (submit)="ok($event)">
          <h2 id="begruendung-titel">{{ f.frage }}</h2>
          @if (f.detail) { <p class="leise">{{ f.detail }}</p> }
          <label class="feld">
            <span>Grund</span>
            <textarea rows="3" [value]="grund()" (input)="grund.set($any($event.target).value)"
                      placeholder="Zum Beispiel: Zettel falsch addiert" autofocus></textarea>
          </label>
          @if (f.bestaetigung) {
            <label class="haken">
              <input type="checkbox" [checked]="bestaetigt()" (change)="bestaetigt.set($any($event.target).checked)" />
              Das Turnier ist abgeschlossen. Soll die Änderung trotzdem gelten?
            </label>
          }
          <p class="leise">Die Änderung wird mit diesem Grund im Änderungsprotokoll vermerkt.</p>
          <div class="knopfreihe">
            <button type="submit" class="knopf haupt" [disabled]="!fertig(f)">Speichern</button>
            <button type="button" class="knopf zweitrangig" (click)="abbrechen()">Nicht ändern</button>
          </div>
        </form>
      </div>
    }
  `,
})
export class BegruendungDialog {
  protected readonly dienst = inject(Begruendung);
  protected readonly grund = signal('');
  protected readonly bestaetigt = signal(false);

  protected fertig(f: Frage): boolean {
    return this.grund().trim().length > 0 && (!f.bestaetigung || this.bestaetigt());
  }

  protected ok(ev: Event): void {
    ev.preventDefault();
    const f = this.dienst.offen();
    if (!f || !this.fertig(f)) return;
    const a = { grund: this.grund().trim(), bestaetigt: this.bestaetigt() };
    this.zuruecksetzen();
    this.dienst.beenden(a);
  }

  protected abbrechen(): void {
    this.zuruecksetzen();
    this.dienst.beenden(null);
  }

  private zuruecksetzen(): void {
    this.grund.set('');
    this.bestaetigt.set(false);
  }
}
