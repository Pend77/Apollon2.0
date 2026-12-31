import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { NeueRekorde as Uebersicht, NeuerRekord, RekordApi, UeberholterRekord } from '../../api/rekord-api';
import { fehlertext } from '../../api/turnier-api';
import { Info } from '../shared/info';

/** Vorauswahl: alle vorgeschlagenen, die noch nicht im Stamm stehen. */
export function vorauswahl(rekorde: NeuerRekord[]): Set<string> {
  return new Set(rekorde.filter((r) => r.vorgeschlagen && !r.uebernommen).map((r) => r.kennung));
}

/** „15.01.2020“ aus „2020-01-15“ */
export function datumText(iso: string | null): string {
  if (!iso) return '';
  const [j, m, t] = iso.split('-');
  return `${t}.${m}.${j}`;
}

/**
 * W8 „Neue Rekorde“ (07 Aufgabe F3): Ebene, alter und neuer Wert. Nach dem Abschluss bestätigt das Büro die Übernahme
 * in den Stamm. Rekordliste alt und neu als PDF.
 */
@Component({
  selector: 'app-neue-rekorde',
  imports: [Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (u(); as u) {
      @if (!u.pruefung) {
        <p class="leise">In diesem Turnier werden keine Rekorde geprüft.</p>
      } @else if (!u.rekorde.length) {
        <p class="leise">In diesem Turnier wurde kein Rekord gebrochen.</p>
      } @else {
        @if (!u.abgeschlossen) {
          <p class="hinweis">Übernommen wird erst nach dem Abschluss, damit sich die Ergebnisse nicht mehr ändern.</p>
        }
        <table class="tabelle">
          <thead>
            <tr><th></th><th>Ebene</th><th>Klasse</th><th class="zahl">Bisher</th><th>Bisher gehalten von</th><th class="zahl">Neu</th><th>Neu gehalten von</th></tr>
          </thead>
          <tbody>
            @for (r of u.rekorde; track r.kennung) {
              <tr>
                <td>
                  @if (r.uebernommen) {
                    <span class="leise">im Stamm</span>
                  } @else {
                    <input type="checkbox" [checked]="gewaehlt().has(r.kennung)" [disabled]="!u.abgeschlossen"
                           [attr.aria-label]="'Rekord von ' + r.inhaber + ' übernehmen'" (change)="waehlen(r, $event)" />
                  }
                </td>
                <td><span class="rekord-kuerzel">{{ r.kuerzel }}</span> {{ r.gebiet ?? '' }}</td>
                <td>{{ r.klasse }}</td>
                <td class="zahl">{{ r.bisherRinge }}</td>
                <td>{{ r.bisherInhaber }} @if (r.bisherDatum) { <small class="leise">{{ datum(r.bisherDatum) }}</small> }</td>
                <td class="zahl"><strong>{{ r.ringe }}</strong></td>
                <td>{{ r.inhaber }}@if (r.verein && !r.mannschaft) {, {{ r.verein }}}
                  @if (r.gleichstand) { <small class="leise">(eingestellt)</small> }
                  @if (r.hinweis) { <br /><small class="leise">{{ r.hinweis }}</small> }
                </td>
              </tr>
            }
          </tbody>
        </table>
        <div class="knopfreihe">
          @if (u.abgeschlossen && offen()) {
            <button type="button" class="knopf haupt" [disabled]="!gewaehlt().size" (click)="uebernehmen()">
              {{ gewaehlt().size === 1 ? 'Diesen Rekord' : 'Diese ' + gewaehlt().size + ' Rekorde' }} in den Stamm übernehmen
            </button>
          }
          <a class="knopf zweitrangig" target="_blank" rel="noopener" [href]="'/api/turnier/' + turnier() + '/pdf/REKORDE'">Rekordliste alt und neu (PDF)</a>
          <app-info text="Vorgeschlagen ist je Rekord das beste Ergebnis des Turniers. Jede Übernahme steht im Änderungsprotokoll." />
        </div>
      }
      @if (u.ueberholt.length) {
        <div class="hinweis warnung">
          <p><strong>Diese Rekorde stehen im Stamm, passen aber nicht mehr zu diesem Turnier.</strong> Sollen sie heraus?</p>
          <ul>
            @for (r of u.ueberholt; track r.id) {
              <li>
                <span class="rekord-kuerzel">{{ r.kuerzel }}</span> {{ r.gebiet ?? '' }} {{ r.klasse }}: {{ r.ringe }} Ringe, {{ r.inhaber }}. {{ r.grund }}
                @if (u.abgeschlossen) {
                  <button type="button" class="knopf link" (click)="zuruecknehmen(r)">Aus dem Stamm nehmen</button>
                }
              </li>
            }
          </ul>
        </div>
      }
      @if (meldung()) { <p class="hinweis erfolg">{{ meldung() }}</p> }
    }
    @if (fehler()) { <p class="hinweis fehler">{{ fehler() }}</p> }
  `,
})
export class NeueRekorde {
  private readonly api = inject(RekordApi);

  readonly turnier = input.required<number>();
  /** Nur damit nach dem Abschluss neu geladen wird. */
  readonly abgeschlossen = input(false);

  protected readonly u = signal<Uebersicht | null>(null);
  protected readonly gewaehlt = signal<Set<string>>(new Set());
  protected readonly fehler = signal<string | null>(null);
  protected readonly meldung = signal<string | null>(null);
  protected readonly offen = computed(() => (this.u()?.rekorde ?? []).some((r) => !r.uebernommen));
  protected readonly datum = datumText;

  constructor() {
    effect(() => {
      const t = this.turnier();
      this.abgeschlossen();
      void this.laden(t);
    });
  }

  private async laden(t: number): Promise<void> {
    try {
      this.zeigen(await firstValueFrom(this.api.neue(t)));
      this.fehler.set(null);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  private zeigen(u: Uebersicht): void {
    this.u.set(u);
    this.gewaehlt.set(vorauswahl(u.rekorde));
  }

  protected waehlen(r: NeuerRekord, ev: Event): void {
    const neu = new Set(this.gewaehlt());
    if ((ev.target as HTMLInputElement).checked) neu.add(r.kennung);
    else neu.delete(r.kennung);
    this.gewaehlt.set(neu);
  }

  protected async zuruecknehmen(r: UeberholterRekord): Promise<void> {
    if (!confirm(`Soll der Rekord von ${r.inhaber} (${r.ringe} Ringe) aus dem Stamm genommen werden? Der vorige gilt dann wieder.`)) return;
    try {
      this.zeigen(await firstValueFrom(this.api.neueZuruecknehmen(this.turnier(), r.id)));
      this.meldung.set('Der Rekord ist nicht mehr im Stamm.');
      this.fehler.set(null);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected async uebernehmen(): Promise<void> {
    const n = this.gewaehlt().size;
    if (!confirm(n === 1 ? 'Soll dieser Rekord in den Stamm übernommen werden? Der bisherige gilt dann als abgelöst.'
      : `Sollen diese ${n} Rekorde in den Stamm übernommen werden? Die bisherigen gelten dann als abgelöst.`)) return;
    try {
      this.zeigen(await firstValueFrom(this.api.neueUebernehmen(this.turnier(), [...this.gewaehlt()])));
      this.meldung.set(n === 1 ? 'Der Rekord steht jetzt im Stamm.' : `${n} Rekorde stehen jetzt im Stamm.`);
      this.fehler.set(null);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }
}
