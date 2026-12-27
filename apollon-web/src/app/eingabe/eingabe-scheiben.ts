import { ChangeDetectionStrategy, Component, computed, inject, input, OnDestroy, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { EingabeApi, EingabeUebersicht } from '../api/eingabe-api';
import { fehlertext } from '../api/turnier-api';
import { HilfeKnopf } from '../hilfe/hilfe-knopf';

/** W5 Schritt 1 und 2: Durchgang und Scheibe wählen. Farbe zeigt den Stand, aktualisiert sich selbst. */
@Component({
  selector: 'app-eingabe-scheiben',
  imports: [HilfeKnopf, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="eingabe-seite">
      <a routerLink="/eingabe" class="zurueck-link">Anderes Turnier</a>
      @if (fehler(); as f) { <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div> }
      @if (u(); as u) {
        <h1>{{ u.turnier }} <app-hilfe stelle="tablets" /></h1>
        @if (u.durchgaenge.length > 1) {
          <div class="reiter" role="tablist">
            @for (d of u.durchgaenge; track d.nummer) {
              <button type="button" role="tab" [class.an]="durchgang() === d.nummer" [attr.aria-selected]="durchgang() === d.nummer"
                      (click)="durchgang.set(d.nummer)">{{ d.nummer }}. Startgruppe <small>{{ tag(d.datum) }}</small></button>
            }
          </div>
        }
        @if (aktuell(); as d) {
          <p class="fortschritt-text">{{ d.fertig }} von {{ d.scheiben.length }} {{ u.scheibenwort }}n fertig</p>
          <h2 class="frage">Welche {{ u.scheibenwort }}?</h2>
          <div class="scheibenkacheln">
            @for (s of d.scheiben; track s.nummer) {
              <a class="scheibenkachel" [class]="'scheibenkachel status-' + s.status.toLowerCase()"
                 [routerLink]="['/eingabe', id(), d.nummer, s.nummer]"
                 [attr.aria-label]="u.scheibenwort + ' ' + s.nummer + ', ' + statusText[s.status]">
                <strong>{{ s.nummer }}</strong><span>{{ statusText[s.status] }}</span>
              </a>
            } @empty {
              <p class="hinweis">In dieser Startgruppe hat noch niemand einen Startplatz.</p>
            }
          </div>
        }
      } @else if (!fehler()) {
        <p class="leise">Wird geladen ...</p>
      }
    </div>
  `,
})
export class EingabeScheiben implements OnDestroy {
  private readonly api = inject(EingabeApi);

  readonly id = input.required<string>();

  protected readonly u = signal<EingabeUebersicht | null>(null);
  protected readonly fehler = signal<string | null>(null);
  protected readonly durchgang = signal<number | null>(null);
  protected readonly statusText = { LEER: 'offen', TEIL: 'begonnen', FERTIG: 'fertig' };
  protected readonly aktuell = computed(() => {
    const u = this.u();
    if (!u) return null;
    return u.durchgaenge.find((d) => d.nummer === (this.durchgang() ?? u.laufenderDurchgang)) ?? null;
  });

  /** Andere Tablets geben gleichzeitig ein, deshalb regelmäßig neu laden. */
  private readonly takt = setInterval(() => void this.laden(), 15000);

  constructor() {
    queueMicrotask(() => void this.laden());
  }

  private async laden(): Promise<void> {
    try {
      const u = await firstValueFrom(this.api.uebersicht(Number(this.id())));
      this.u.set(u);
      if (this.durchgang() === null) this.durchgang.set(u.laufenderDurchgang);
      this.fehler.set(null);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected tag(iso: string): string {
    return new Date(iso + 'T12:00:00').toLocaleDateString('de-DE', { weekday: 'short', day: '2-digit', month: '2-digit' });
  }

  ngOnDestroy(): void {
    clearInterval(this.takt);
  }
}
