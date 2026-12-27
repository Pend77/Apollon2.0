import { ChangeDetectionStrategy, Component, DestroyRef, computed, effect, inject, input } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { Ampel } from '../api/turnier-api';
import { DsRing } from '../design/bausteine';
import { TurnierLogo } from '../shared/turnier-logo';
import { AblaufStand } from './ablauf-stand';
import { AMPEL_TEXT, datumLesbar, stationAus, stationLink } from './stationen';

/** Rahmen aller Seiten eines Turniers: Stationen links am Laptop, unten am Tablet (14 M17). */
@Component({
  selector: 'app-turnier-rahmen',
  imports: [RouterLink, RouterOutlet, DsRing, TurnierLogo],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="ds-app-raster">
      <nav class="ds ds-seitenleiste" data-thema="hell" aria-label="Ablauf des Turniers">
        <a routerLink="/" class="ds-zurueck ds-nur-breit"><span class="ds-icon i-zurueck" aria-hidden="true"></span>Alle Turniere</a>
        <a class="ds-marke ds-nur-breit" [routerLink]="['/turnier', id()]">
          @if (stand.ablauf()?.turnier?.logo) { <app-turnier-logo [turnier]="+id()" /> }
          <span><strong>{{ stand.ablauf()?.turnier?.name ?? 'Turnier' }}</strong>
            <span class="ds-fussnote">{{ stand.ablauf()?.turnier?.typBezeichnung }}@if (stand.ablauf()?.turnier?.datum; as d) {, {{ datum(d) }}}</span></span>
        </a>
        <a class="ds-station ds-nur-schmal" [routerLink]="['/turnier', id()]" [attr.aria-current]="station() === null ? 'page' : null">
          <span class="ds-icon i-turnier" aria-hidden="true"></span><span class="ds-station-text"><span class="ds-station-titel">Übersicht</span></span>
        </a>
        @for (s of stand.ablauf()?.stationen ?? []; track s.nummer) {
          <a class="ds-station" [routerLink]="s.nummer === 1 ? ['/turnier', id(), 'einstellungen'] : link(+id(), s.nummer)" [class.vorgeschlagen]="naechste() === s.nummer"
             [attr.aria-current]="station() === s.nummer ? 'page' : null">
            <ds-ring [ampel]="s.ampel" [text]="ampelText[s.ampel]" />
            <span class="ds-station-text">
              <span class="ds-station-titel">{{ s.titel }}</span>
              <span class="ds-station-status">{{ naechste() === s.nummer ? 'als Nächstes' : ampelText[s.ampel] }}</span>
            </span>
          </a>
        }
      </nav>
      <div class="ds-inhalt"><router-outlet /></div>
    </div>
  `,
  styles: `app-turnier-logo { --logo-hoehe: 40px; }`,
})
export class TurnierRahmen {
  protected readonly stand = inject(AblaufStand);
  private readonly router = inject(Router);

  readonly id = input.required<string>();

  protected readonly link = stationLink;
  protected readonly datum = datumLesbar;
  protected readonly ampelText: Record<Ampel, string> = AMPEL_TEXT;
  protected readonly naechste = computed(() => this.stand.ablauf()?.naechster?.nummer ?? null);
  private readonly url = toSignal(
    this.router.events.pipe(filter((e) => e instanceof NavigationEnd), map((e) => (e as NavigationEnd).urlAfterRedirects)),
    { initialValue: this.router.url },
  );
  protected readonly station = computed(() => stationAus(this.url()));

  constructor() {
    effect(() => {
      this.url();
      void this.stand.oeffnen(Number(this.id()));
    });
    inject(DestroyRef).onDestroy(() => this.stand.schliessen());
  }
}
