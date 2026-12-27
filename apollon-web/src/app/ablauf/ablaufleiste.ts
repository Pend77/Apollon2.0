import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { catchError, map, of, switchMap } from 'rxjs';
import { RekordApi } from '../api/rekord-api';
import { AblaufStand } from './ablauf-stand';
import { datumLesbar, stationLink } from './stationen';

/** Übersicht eines Turniers: genau ein vorgeschlagener nächster Schritt, dazu die Angaben aus W1. Die Stationen zeigt der Rahmen. */
@Component({
  selector: 'app-ablaufleiste',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="ds" data-thema="hell">
      <div class="ds-seite">
        @if (stand.fehler(); as f) {
          <div class="ds-hinweis fehler" role="alert"><span class="ds-icon i-info" aria-hidden="true"></span><span>{{ f }}</span></div>
        } @else if (stand.ablauf(); as a) {
          <a routerLink="/" class="ds-zurueck ds-nur-schmal"><span class="ds-icon i-zurueck" aria-hidden="true"></span>Alle Turniere</a>
          <header class="ds-seitenkopf">
            <h1 class="ds-grosser-titel">{{ a.turnier.name }}</h1>
            <p class="ds-unterzeile">{{ a.turnier.typBezeichnung }}, {{ datum(a.turnier.datum) }}@if (a.turnier.ort) {, {{ a.turnier.ort }}}</p>
          </header>

          @if (a.naechster; as n) {
            <section class="ds-karte betont naechstes">
              <div>
                <p class="ds-unterzeile">Als Nächstes</p>
                <h2 class="ds-titel-2">{{ n.text }}</h2>
              </div>
              <a class="ds-knopf gefuellt gross" [routerLink]="n.nummer === 1 ? ['/turnier', a.turnier.id, 'einstellungen'] : link(a.turnier.id, n.nummer)">Los geht's</a>
            </section>
          } @else {
            <div class="ds-hinweis naechstes"><span class="ds-icon i-haken" aria-hidden="true"></span>
              <span>{{ a.turnier.abgeschlossen ? 'Das Turnier ist abgeschlossen.' : 'Alle Stationen sind erledigt.' }}</span></div>
          }

          <section class="ds-gruppe">
            <h2 class="ds-gruppe-titel">Zum Turnier</h2>
            <ul class="ds-liste mit-icon">
              <li><a class="ds-zeile" [href]="'/monitor/' + a.turnier.id" target="_blank" rel="noopener">
                <span class="ds-zeile-icon"><span class="ds-icon i-monitor" aria-hidden="true"></span></span>
                <span class="ds-zeile-text"><span>Live-Ergebnisse</span><span class="ds-fussnote">Für Fernseher und Handys, öffnet sich in einem eigenen Fenster</span></span>
                <span class="ds-icon i-weiter" aria-hidden="true"></span></a></li>
              <li><a class="ds-zeile" [routerLink]="['/turnier', a.turnier.id, 'ausschreibung']">
                <span class="ds-zeile-icon"><span class="ds-icon i-drucken" aria-hidden="true"></span></span>
                <span class="ds-zeile-text"><span>Ausschreibung</span><span class="ds-fussnote">Als Word-Datei oder Text zum Verschicken</span></span>
                <span class="ds-icon i-weiter" aria-hidden="true"></span></a></li>
              <li><a class="ds-zeile" [routerLink]="['/turnier', a.turnier.id, 'einstellungen']">
                <span class="ds-zeile-icon"><span class="ds-icon i-einstellungen" aria-hidden="true"></span></span>
                <span class="ds-zeile-text"><span>Einstellungen ändern</span><span class="ds-fussnote">Ablauf, Klassen, Finale und Mannschaften</span></span>
                <span class="ds-icon i-weiter" aria-hidden="true"></span></a></li>
            </ul>
          </section>

          <section class="ds-gruppe">
            <h2 class="ds-gruppe-titel">Was ist eingestellt?</h2>
            <div class="ds-karte">
              <dl class="zusammenfassung">
                <dt>Ablauf</dt>
                <dd>
                  {{ a.turnier.durchgaenge }} {{ a.turnier.durchgaenge === 1 ? 'Startgruppe' : 'Startgruppen' }},
                  je {{ a.turnier.distanzen }} {{ a.turnier.distanzen === 1 ? 'Durchgang' : 'Durchgänge' }}
                  @for (d of a.turnier.durchgangsplan; track d.nummer) {
                    <br />{{ d.nummer }}. Startgruppe: {{ datum(d.datum) }}@if (d.startzeit) {, {{ d.startzeit.slice(11, 16) }} Uhr}
                    @if (klassenImDurchgang(d.nummer); as k) { <span class="leise">({{ k }})</span> }
                  }
                </dd>
                <dt>Meisterschaft</dt><dd>{{ a.turnier.meisterschaft ? 'ja' : 'nein' }}</dd>
                <dt>Finale</dt><dd>{{ a.turnier.finale ? 'ja' : 'nein' }}</dd>
                <dt>Rekorde prüfen</dt><dd>{{ a.turnier.rekorde ? (rekordwertung() || 'ja') : 'nein' }}</dd>
                <dt>Mannschaften</dt><dd>{{ a.turnier.nurMannschaften ? 'ja, nur Mannschaften' : a.turnier.mannschaften ? 'ja' : 'nein' }}</dd>
                <dt>Klassen</dt><dd>{{ klassenText() }}</dd>
              </dl>
            </div>
          </section>
        } @else {
          <p class="ds-unterzeile">Wird geladen ...</p>
        }
      </div>
    </div>
  `,
  styles: `
    .naechstes { margin-bottom: var(--ds-8); }
    .ds-karte.naechstes { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: var(--ds-4); }
    .zusammenfassung { margin: 0; }
  `,
})
export class Ablaufleiste {
  private readonly rekordApi = inject(RekordApi);
  /** Der Rahmen lädt und aktualisiert ihn. */
  protected readonly stand = inject(AblaufStand);

  /** Aus der Route /turnier/:id */
  readonly id = input.required<string>();

  protected readonly link = stationLink;
  protected readonly datum = datumLesbar;

  /** Welche Rekorde zählen (07 F2), z. B. „LR Westfalen“. */
  protected readonly rekordwertung = toSignal(
    toObservable(this.id).pipe(
      switchMap((id) => this.rekordApi.wertung(Number(id)).pipe(map((w) => w.beschreibung), catchError(() => of('')))),
    ),
    { initialValue: '' },
  );

  protected readonly klassenText = computed(() => (this.stand.ablauf()?.turnier.klassen ?? []).map((k) => k.name).join(', '));

  protected klassenImDurchgang(n: number): string {
    return (this.stand.ablauf()?.turnier.klassen ?? []).filter((k) => k.durchgang === n).map((k) => k.name).join(', ');
  }
}
