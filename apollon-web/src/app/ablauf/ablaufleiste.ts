import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { NgTemplateOutlet } from '@angular/common';
import { RouterLink } from '@angular/router';
import { catchError, map, of, startWith, switchMap } from 'rxjs';
import { Ablauf, Ampel, fehlertext, TurnierApi } from '../api/turnier-api';
import { stationLink } from './stationen';
import { RekordApi } from '../api/rekord-api';

type Zustand = { ablauf: Ablauf | null; fehler: string | null };

const AMPEL_TEXT: Record<Ampel, string> = {
  GRAU: 'noch nicht dran',
  GELB: 'begonnen',
  GRUEN: 'erledigt',
};

/** Startseite eines Turniers: Stationen mit Ampel und genau ein vorgeschlagener nächster Schritt. */
@Component({
  selector: 'app-ablaufleiste',
  imports: [RouterLink, NgTemplateOutlet],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="seite">
      <a routerLink="/" class="zurueck-link">Alle Turniere</a>
      @if (zustand().fehler; as f) {
        <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div>
      } @else if (zustand().ablauf; as a) {
        <div class="titelzeile">
          <h1>{{ a.turnier.name }}</h1>
          <a class="knopf zweitrangig" [routerLink]="['/turnier', a.turnier.id, 'ausschreibung']">Ausschreibung</a>
          <a class="knopf zweitrangig" [href]="'/monitor/' + a.turnier.id" target="_blank" rel="noopener">Live-Ergebnisse</a>
        </div>
        <p class="leise">
          {{ a.turnier.typBezeichnung }}, {{ datumLesbar(a.turnier.datum) }}@if (a.turnier.ort) {, {{ a.turnier.ort }}}
        </p>

        <ol class="ablaufleiste">
          @for (s of a.stationen; track s.nummer) {
            <li>
              <ng-template #inhalt>
                <span class="ampel" aria-hidden="true"></span>
                <span class="station-nummer">{{ s.nummer }}</span>
                <span class="station-titel">{{ s.titel }}</span>
                <span class="station-status">{{ ampelText[s.ampel] }}</span>
              </ng-template>
              @if (s.nummer === 1) {
                <!-- Station 1 zeigt die Einstellungen, „Einstellungen ändern“ öffnet W1 (14 M3). -->
                <button type="button" [class]="'station ampel-' + s.ampel.toLowerCase()"
                        [class.vorgeschlagen]="a.naechster?.nummer === s.nummer"
                        [attr.aria-expanded]="zeigeEinstellungen()"
                        (click)="zeigeEinstellungen.set(!zeigeEinstellungen())">
                  <ng-container [ngTemplateOutlet]="inhalt" />
                </button>
              } @else {
                <a [class]="'station ampel-' + s.ampel.toLowerCase()"
                   [class.vorgeschlagen]="a.naechster?.nummer === s.nummer"
                   [routerLink]="link(a.turnier.id, s.nummer)">
                  <ng-container [ngTemplateOutlet]="inhalt" />
                </a>
              }
            </li>
          }
        </ol>

        @if (a.naechster; as n) {
          <a class="knopf haupt gross" [routerLink]="link(a.turnier.id, n.nummer)">
            Als Nächstes: {{ n.text }}
          </a>
        } @else {
          <p class="hinweis">{{ a.turnier.abgeschlossen ? 'Das Turnier ist abgeschlossen.' : 'Alle Stationen sind erledigt.' }}</p>
        }

        @if (zeigeEinstellungen()) {
          <section class="karte">
            <h2>Was ist eingestellt?</h2>
            <dl class="zusammenfassung">
              <dt>Ablauf</dt>
              <dd>
                {{ a.turnier.durchgaenge }} {{ a.turnier.durchgaenge === 1 ? 'Startgruppe' : 'Startgruppen' }},
                je {{ a.turnier.distanzen }} {{ a.turnier.distanzen === 1 ? 'Durchgang' : 'Durchgänge' }}
                @for (d of a.turnier.durchgangsplan; track d.nummer) {
                  <br />{{ d.nummer }}. Startgruppe: {{ datumLesbar(d.datum) }}@if (d.startzeit) {, {{ d.startzeit.slice(11, 16) }} Uhr}
                  @if (klassenImDurchgang(d.nummer); as k) { <span class="leise">({{ k }})</span> }
                }
              </dd>
              <dt>Meisterschaft</dt><dd>{{ a.turnier.meisterschaft ? 'ja' : 'nein' }}</dd>
              <dt>Finale</dt><dd>{{ a.turnier.finale ? 'ja' : 'nein' }}</dd>
              <dt>Rekorde prüfen</dt><dd>{{ a.turnier.rekorde ? (rekordwertung() || 'ja') : 'nein' }}</dd>
              <dt>Mannschaften</dt><dd>{{ a.turnier.nurMannschaften ? 'ja, nur Mannschaften' : a.turnier.mannschaften ? 'ja' : 'nein' }}</dd>
              <dt>Klassen</dt><dd>{{ klassenText() }}</dd>
            </dl>
            <a class="knopf" [routerLink]="['/turnier', a.turnier.id, 'einstellungen']">Einstellungen ändern</a>
          </section>
        }
      } @else {
        <p class="leise">Wird geladen ...</p>
      }
    </div>
  `,
})
export class Ablaufleiste {
  private readonly api = inject(TurnierApi);
  private readonly rekordApi = inject(RekordApi);

  /** Aus der Route /turnier/:id */
  readonly id = input.required<string>();

  protected readonly ampelText = AMPEL_TEXT;
  protected readonly link = stationLink;
  protected readonly zeigeEinstellungen = signal(false);

  protected readonly zustand = toSignal(
    toObservable(this.id).pipe(
      switchMap((id) =>
        this.api.ablauf(Number(id)).pipe(
          map((ablauf): Zustand => ({ ablauf, fehler: null })),
          catchError((err) => of<Zustand>({ ablauf: null, fehler: fehlertext(err) })),
          startWith<Zustand>({ ablauf: null, fehler: null }),
        ),
      ),
    ),
    { initialValue: { ablauf: null, fehler: null } as Zustand },
  );

  /** Welche Rekorde zählen (07 F2), z. B. „LR Westfalen“. */
  protected readonly rekordwertung = toSignal(
    toObservable(this.id).pipe(
      switchMap((id) => this.rekordApi.wertung(Number(id)).pipe(map((w) => w.beschreibung), catchError(() => of('')))),
    ),
    { initialValue: '' },
  );

  protected readonly klassenText = computed(() =>
    (this.zustand().ablauf?.turnier.klassen ?? []).map((k) => k.name).join(', '),
  );

  protected klassenImDurchgang(n: number): string {
    return (this.zustand().ablauf?.turnier.klassen ?? []).filter((k) => k.durchgang === n).map((k) => k.name).join(', ');
  }

  protected datumLesbar(iso: string): string {
    const [j, m, t] = iso.split('-');
    return `${t}.${m}.${j}`;
  }
}
