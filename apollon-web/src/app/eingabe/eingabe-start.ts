import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { catchError, map, of } from 'rxjs';
import { datumLesbar } from '../ablauf/stationen';
import { geraetename, geraetenameMerken } from '../api/eingabe-api';
import { LigaApi, LigaKopf } from '../api/liga-api';
import { fehlertext, TurnierApi, TurnierDaten } from '../api/turnier-api';
import { HilfeKnopf } from '../hilfe/hilfe-knopf';

/** W5 Einstieg für Helfer: Turnier wählen. Keine Verwaltung, kein Menü. */
@Component({
  selector: 'app-eingabe-start',
  imports: [HilfeKnopf, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="eingabe-seite">
      <h1>Für welches Turnier werden Ergebnisse eingegeben? <app-hilfe stelle="tablets" /></h1>
      @if (zustand().fehler; as f) { <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div> }
      <div class="grosskacheln">
        @for (t of zustand().turniere ?? []; track t.id) {
          <a class="grosskachel" [routerLink]="['/eingabe', t.id]">
            <strong>{{ t.name }}</strong><span>{{ t.typBezeichnung }}, {{ datum(t.datum) }}</span>
          </a>
        }
        @for (l of ligen(); track l.id) {
          <a class="grosskachel" [routerLink]="['/eingabe/liga', l.id]"><strong>{{ l.name }}</strong><span>Liga, {{ l.laufenderTag }}. Wettkampftag</span></a>
        }
      </div>
      <label class="feld geraet">
        <span>Wie heißt dieses Gerät? <small>(steht im Korrekturprotokoll)</small></span>
        <input type="text" [value]="geraet()" placeholder="z. B. Tablet 1" (change)="merken($any($event.target).value)" />
      </label>
    </div>
  `,
})
export class EingabeStart {
  private readonly api = inject(TurnierApi);
  protected readonly geraet = signal(geraetename());
  protected readonly datum = datumLesbar;
  /** Ligen, an deren Wettkampftag gerade geschossen wird (14 M21) */
  protected readonly ligen = toSignal(inject(LigaApi).alle().pipe(map((l) => l.filter((x) => !x.abschluss && x.laufenderTag != null)), catchError(() => of([] as LigaKopf[]))), { initialValue: [] as LigaKopf[] });

  protected readonly zustand = toSignal(
    this.api.liste().pipe(
      map((turniere) => ({ turniere, fehler: null as string | null })),
      catchError((e) => of({ turniere: [] as TurnierDaten[], fehler: fehlertext(e) })),
    ),
    { initialValue: { turniere: [] as TurnierDaten[], fehler: null as string | null } },
  );

  protected merken(name: string): void {
    geraetenameMerken(name.trim());
    this.geraet.set(name.trim());
  }
}
