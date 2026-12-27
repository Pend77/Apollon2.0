import { ChangeDetectionStrategy, Component, computed, inject, input, OnDestroy, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { EingabeApi, EingabeUebersicht } from '../../api/eingabe-api';
import { ZettelApi, ZettelUebersicht } from '../../api/zettel-api';
import { fehlertext } from '../../api/turnier-api';
import { Info } from '../shared/info';
import { SicherungHinweis } from '../../shared/sicherung-hinweis';
import { MonitorEinstellungKarte } from './monitor-einstellung';
import { HilfeKnopf } from '../../hilfe/hilfe-knopf';

/** Station 5 für den Vorbereiter: Fortschritt, Adresse für Tablets, Monitor, Testdaten verwerfen, Feld umgruppieren. */
@Component({
  selector: 'app-turniertag-seite',
  imports: [HilfeKnopf, SicherungHinweis, RouterLink, Info, MonitorEinstellungKarte],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="seite">
      <h1>Wie weit ist die Eingabe? <app-hilfe stelle="turniertag" /></h1>
      <app-sicherung-hinweis />
      @if (fehler(); as f) { <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div> }
      @if (meldung(); as m) { <p class="hinweis erfolg" role="status">{{ m }}</p> }

      @if (u(); as u) {
        @if (zettel(); as z) {
          @if (z.blaetter.length) {
            <section class="karte" [class.warnung-rand]="z.beanstandet">
              <h2>Zettel</h2>
              <p>{{ z.offen }} Zettel noch nicht erfasst, {{ z.unterschrift }} ohne Unterschrift, {{ z.amtlich }} amtlich.
                @if (z.beanstandet) { {{ z.beanstandet }} beanstandet. }
                Ergebnisse ohne erfassten und unterschriebenen Zettel sind vorläufig.</p>
              <a class="knopf haupt" [routerLink]="['/turnier', turnier(), 'zettel']">Zettel erfassen und vergleichen</a>
            </section>
          }
        }
        @for (d of u.durchgaenge; track d.nummer) {
          <section class="karte">
            <h2>{{ d.nummer }}. Startgruppe: {{ d.fertig }} von {{ d.scheiben.length }} {{ u.scheibenwort }}n fertig</h2>
            <div class="fortschrittsbalken" role="progressbar" [attr.aria-valuenow]="d.fertig" aria-valuemin="0"
                 [attr.aria-valuemax]="d.scheiben.length">
              <span [style.width.%]="d.scheiben.length ? (100 * d.fertig) / d.scheiben.length : 0"></span>
            </div>
            <div class="mini-scheiben">
              @for (s of d.scheiben; track s.nummer) {
                <a [class]="'mini-scheibe status-' + s.status.toLowerCase()" [routerLink]="['/eingabe', turnier(), d.nummer, s.nummer]"
                   [title]="u.scheibenwort + ' ' + s.nummer">{{ s.nummer }}</a>
              }
            </div>
            <div class="knopfreihe">
              <span class="knopfgruppe">
                <a class="knopf haupt" target="_blank" rel="noopener" [href]="'/druck/' + turnier() + '/ERGEBNISLISTE?durchgang=' + d.nummer">
                  Ergebnisliste zum Aushängen
                </a>
                <a class="knopf zweitrangig" target="_blank" rel="noopener" [href]="'/monitor/' + turnier() + '?durchgang=' + d.nummer">Live</a>
              </span>
              @if (u.typ === 'FELD') {
                <button type="button" class="knopf zweitrangig" (click)="umgruppieren(d.nummer)">
                  Für den zweiten Tag umgruppieren
                </button>
              }
              <button type="button" class="knopf link gefahr" (click)="verwerfen(d.nummer)">Ergebnisse dieser Startgruppe verwerfen</button>
            </div>
          </section>
        }

        @if (u.typ !== 'FELD' && u.typ !== 'DREI_D') {
          <section class="karte">
            <h2>Welche Auflage hängt wo?</h2>
            <p>Der Auflagenplan zeigt je {{ u.scheibenwort }} das Schema mit den Buchstaben der Schützen und was zwischen den Startgruppen umgebaut wird.</p>
            <a class="knopf zweitrangig" target="_blank" rel="noopener" [href]="'/druck/' + turnier() + '/AUFLAGENPLAN'">Auflagenplan für die Helfer</a>
          </section>
        }

        <section class="karte">
          <h2>Wie kommen Handys und Tablets dazu?
            <app-info text="Die Geräte müssen im selben WLAN sein wie dieser Laptop. Dann im Browser diese Adresse öffnen." />
          </h2>
          @for (a of adressen(); track a) { <p class="adresse">{{ a }}/eingabe</p> }
          @if (!adressen().length) { <p class="leise">Dieser Laptop ist mit keinem Netz verbunden.</p> }
          @if (adressen().length) {
            <p>Live-Ergebnisse für Zuschauer und Handys:</p>
            @for (a of adressen(); track a) { <p class="adresse klein">{{ a }}/monitor/{{ turnier() }}</p> }
          }
          <div class="knopfreihe">
            <a class="knopf haupt" [routerLink]="['/eingabe', turnier()]">Hier eingeben</a>
            <a class="knopf zweitrangig" [href]="'/monitor/' + turnier()" target="_blank" rel="noopener">Monitor öffnen</a>
          </div>
        </section>
        <app-monitor-einstellung [turnier]="turnier()" />
      } @else if (!fehler()) {
        <p class="leise">Wird geladen ...</p>
      }
    </div>
  `,
})
export class TurniertagSeite implements OnDestroy {
  private readonly api = inject(EingabeApi);

  readonly id = input.required<string>();
  protected readonly turnier = computed(() => Number(this.id()));
  protected readonly u = signal<EingabeUebersicht | null>(null);
  protected readonly zettel = signal<ZettelUebersicht | null>(null);
  private readonly zettelApi = inject(ZettelApi);
  protected readonly adressen = signal<string[]>([]);
  protected readonly fehler = signal<string | null>(null);
  protected readonly meldung = signal<string | null>(null);
  private readonly takt = setInterval(() => void this.laden(), 10000);

  constructor() {
    queueMicrotask(async () => {
      await this.laden();
      this.adressen.set(await firstValueFrom(this.api.adressen()).catch(() => []));
    });
  }

  private async laden(): Promise<void> {
    try {
      this.u.set(await firstValueFrom(this.api.uebersicht(this.turnier())));
      this.zettel.set(await firstValueFrom(this.zettelApi.uebersicht(this.turnier())));
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected async verwerfen(durchgang: number): Promise<void> {
    if (!confirm(`Sollen alle Ergebnisse der ${durchgang}. Startgruppe gelöscht werden? Das ist für Testeingaben gedacht und lässt sich nicht rückgängig machen.`)) return;
    try {
      const r = await firstValueFrom(this.api.verwerfen(this.turnier(), durchgang));
      this.meldung.set(`${r.geloescht} Ergebnisse gelöscht.`);
      await this.laden();
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected async umgruppieren(durchgang: number): Promise<void> {
    if (!confirm('Die Gruppen werden nach dem Ergebnis des ersten Durchgangs neu gebildet. Die Besten jeder Klasse schießen zusammen. Weiter?')) return;
    try {
      await firstValueFrom(this.api.umgruppieren(this.turnier(), durchgang));
      this.meldung.set('Die Gruppen sind neu gebildet. Bitte neue Gruppenlisten drucken.');
      await this.laden();
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  ngOnDestroy(): void {
    clearInterval(this.takt);
  }
}
