import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { KlassenLimit, Limitrechner, PlanungApi } from '../../api/planung-api';
import { fehlertext } from '../../api/turnier-api';
import { Info } from '../shared/info';

/**
 * Limitrechner der höheren Meisterschaft in W3 Schritt 1 (04_Offene_Fragen Nr. 42, 45, 46). Erscheint nur bei
 * Meisterschaften mit Meldungen, die eine Vorleistung tragen, oder wenn schon Scheiben eingegeben sind.
 * Die Rechnung macht der Server, hier wird nur eingegeben und bestätigt.
 */
@Component({
  selector: 'app-limitrechner',
  imports: [Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (sichtbar(); as r) {
      <section class="eroeffnung">
        <h3>Wie viele Schützen passen in jede Klasse?
          <app-info text="Sind die Plätze schon in Station 1 auf die Klassen verteilt, gelten sie hier als Vorschlag. Sonst werden die Scheiben nach dem Anteil der Meldungen verteilt. Die Limitzahl sind die Ringe des letzten, der noch einen Platz bekommt. Wer darunter liegt, wird abgemeldet und rückt nach, wenn das Limit sinkt." />
        </h3>
        <div class="zeile">
          <span>Wie viele Scheiben gibt es für alle Meldungen, über alle Startgruppen zusammen?</span>
          <input type="number" min="0" [value]="r.scheiben ?? ''" aria-label="Scheiben gesamt"
                 (change)="planung(zahl($event), r.jeScheibe)" />
          <span>Schützen je Scheibe</span>
          <input type="number" min="1" max="6" [value]="r.jeScheibe" aria-label="Schützen je Scheibe"
                 (change)="planung(r.scheiben, zahl($event))" />
        </div>
        @if (r.ausStation1) {
          <p class="hinweis">Übernommen aus Station 1: {{ r.scheiben }} Scheiben über alle Startgruppen und {{ r.jeScheibe }} Schützen je Scheibe. Erst mit einer Änderung hier wird es gespeichert.</p>
        }
        @if (r.nachStation1) {
          <p class="hinweis">Die Plätze je Klasse sind der Vorschlag aus Station 1. Eine eigene Zahl bei den Scheiben geht vor.
            @if (r.verteiltPlaetze !== r.scheiben! * r.jeScheibe) { Verteilt sind {{ r.verteiltPlaetze }} von {{ r.scheiben! * r.jeScheibe }} Plätzen. }
            @if (eigene()) { <button type="button" class="knopf zweitrangig klein" (click)="zuruecksetzen()">Wieder die Plätze aus Station 1 nehmen</button> }
          </p>
        } @else if (r.scheiben !== null && r.verteilt !== r.scheiben) {
          <p class="hinweis warnung">Verteilt sind {{ r.verteilt }} von {{ r.scheiben }} Scheiben.
            <button type="button" class="knopf zweitrangig klein" (click)="zuruecksetzen()">Wieder nach Anteil verteilen</button>
          </p>
        }
        @if (r.ohneVorleistung) {
          <p class="hinweis">{{ r.ohneVorleistung }} Meldungen ohne Vorleistung starten immer.</p>
        }
        <table class="tabelle">
          <thead>
            <tr><th>Klasse</th><th class="zahl">Meldungen</th><th class="zahl">Anteil</th><th class="zahl">Scheiben</th>
              <th class="zahl">Plätze</th><th>Limit</th></tr>
          </thead>
          <tbody>
            @for (k of r.klassen; track k.nummer) {
              <tr>
                <td>{{ k.klasse }}</td>
                <td class="zahl">{{ k.meldungen }}</td>
                <td class="zahl">{{ k.anteil }} %</td>
                <td class="zahl">
                  @if (r.scheiben !== null) {
                    <input type="number" min="0" [value]="k.scheiben" [class.leise]="k.scheibenVorschlag"
                           [attr.aria-label]="'Scheiben ' + k.klasse" (change)="klassenScheiben(k, zahl($event))" />
                  }
                </td>
                <td class="zahl">{{ r.scheiben !== null ? k.plaetze : '' }}
                  @if (k.plaetzeAusStation1) { <br /><small class="leise">aus Station 1</small> }
                </td>
                <td>
                  @if (r.scheiben !== null) {
                    <span>{{ k.text }}</span>
                    @if (k.bestaetigt !== null) {
                      <br /><small class="leise">Bestätigt: ab {{ k.bestaetigt }} Ringen, {{ k.abgemeldet }} abgemeldet.</small>
                    }
                    <div class="knopfreihe">
                      @if (k.ringe === null) {
                        @if (k.bestaetigt !== null) {
                          <button type="button" class="knopf zweitrangig klein" (click)="bestaetigen(k, null)">Alle starten lassen</button>
                        }
                      } @else {
                        <button type="button" class="knopf zweitrangig klein" (click)="bestaetigen(k, k.ringe)">Ab {{ k.ringe }} Ringen ({{ k.zugelassen }})</button>
                        @if (k.grenzfall && k.ringeHoeher !== null) {
                          <button type="button" class="knopf zweitrangig klein" (click)="bestaetigen(k, k.ringeHoeher)">Ab {{ k.ringeHoeher }} Ringen ({{ k.zugelassenHoeher }})</button>
                        }
                      }
                    </div>
                  }
                </td>
              </tr>
            }
          </tbody>
        </table>
        @if (fehler(); as f) { <p class="hinweis fehler" role="alert">{{ f }}</p> }
      </section>
    }
  `,
})
export class LimitrechnerKarte {
  private readonly api = inject(PlanungApi);

  readonly turnier = input.required<number>();
  /** Nach dem Bestätigen haben sich Teilnehmer geändert, der Scheibenplan muss neu laden. */
  readonly geaendert = output<void>();

  protected readonly daten = signal<Limitrechner | null>(null);
  protected readonly fehler = signal<string | null>(null);

  protected readonly sichtbar = computed(() => {
    const r = this.daten();
    if (!r?.aktiv) return null;
    const mitVorleistung = r.klassen.reduce((s, k) => s + k.meldungen - k.ohneVorleistung, 0);
    return mitVorleistung > 0 || r.scheiben !== null ? r : null;
  });

  /** Mindestens eine Klasse hat eine eigene Zahl. */
  protected readonly eigene = computed(() => (this.daten()?.klassen ?? []).some((k) => !k.scheibenVorschlag));

  constructor() {
    effect(() => {
      const t = this.turnier();
      void this.laden(t);
    });
  }

  private async laden(t: number): Promise<void> {
    try {
      this.daten.set(await firstValueFrom(this.api.limit(t)));
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected zahl(ev: Event): number | null {
    const w = (ev.target as HTMLInputElement).value.trim();
    return w === '' ? null : Number(w);
  }

  protected async planung(scheiben: number | null, jeScheibe: number | null): Promise<void> {
    await this.speichern(() => this.api.limitPlanung(this.turnier(), scheiben, jeScheibe));
  }

  protected async klassenScheiben(k: KlassenLimit, scheiben: number | null): Promise<void> {
    const r = this.daten();
    if (!r) return;
    await this.speichern(() => this.api.limitPlanung(this.turnier(), r.scheiben, r.jeScheibe, { [k.nummer]: scheiben }));
  }

  protected async zuruecksetzen(): Promise<void> {
    const r = this.daten();
    if (!r) return;
    await this.speichern(() => this.api.limitPlanung(this.turnier(), r.scheiben, r.jeScheibe, {}, true));
  }

  protected async bestaetigen(k: KlassenLimit, ringe: number | null): Promise<void> {
    const text = ringe === null
      ? `Alle Meldungen in ${k.klasse} starten. Wer wegen des Limits abgemeldet war, wird wieder angemeldet. Übernehmen?`
      : `In ${k.klasse} starten alle ab ${ringe} Ringen. Wer darunter liegt, wird abgemeldet und verliert seinen Startplatz. Übernehmen?`;
    if (!confirm(text)) return;
    await this.speichern(() => this.api.limitBestaetigen(this.turnier(), k.nummer, ringe));
    this.geaendert.emit();
  }

  private async speichern(anfrage: () => ReturnType<PlanungApi['limit']>): Promise<void> {
    try {
      this.daten.set(await firstValueFrom(anfrage()));
      this.fehler.set(null);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }
}
