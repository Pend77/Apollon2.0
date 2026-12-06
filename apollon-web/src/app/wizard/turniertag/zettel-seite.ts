import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { fehlertext } from '../../api/turnier-api';
import { Blatt, BlattDaten, Werte, ZettelApi, ZettelEintrag, ZettelUebersicht, ZettelZeile } from '../../api/zettel-api';
import { ZaehlerFeld } from '../../api/eingabe-api';
import { Info } from '../shared/info';

interface Eingabe {
  ringe: string;
  zaehler1: string;
  zaehler2: string;
  zaehler3: string;
  pfeile: string;
  schuetze: boolean;
  schreiber: boolean;
}

type Zaehlerschluessel = 'zaehler1' | 'zaehler2' | 'zaehler3';

const LEER: Eingabe = { ringe: '', zaehler1: '', zaehler2: '', zaehler3: '', pfeile: '', schuetze: false, schreiber: false };

/**
 * Zettelerfassung im Wettkampfbüro (07_Neue_Anforderungen D1). Der unterschriebene Papierzettel ist führend.
 * Erst abtippen, dann vergleichen. Weicht der Zettel ab, gilt der Zettel. Amtlich wird ein Ergebnis erst, wenn
 * Schütze und Schreiber unterschrieben haben.
 */
@Component({
  selector: 'app-zettel-seite',
  imports: [RouterLink, Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="seite">
      <a [routerLink]="['/turnier', turnier(), 'turniertag']" class="zurueck-link">Zurück zum Turniertag</a>
      <h1>Sind alle Zettel erfasst und unterschrieben?
        <app-info text="Der unterschriebene Zettel ist das amtliche Ergebnis. Er wird hier abgetippt, ohne die Werte der Tablets zu sehen. Weicht er ab, gilt der Zettel. Erst mit beiden Unterschriften ist ein Ergebnis amtlich. Nur amtliche Ergebnisse zählen für Stechen und Finale." />
      </h1>
      @if (fehler(); as f) { <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div> }

      @if (u(); as u) {
        <div class="zaehlerleiste">
          <span class="zaehler" [class.warnung]="u.offen"><strong>{{ u.offen }}</strong> Zettel noch nicht erfasst</span>
          <span class="zaehler" [class.warnung]="u.unterschrift"><strong>{{ u.unterschrift }}</strong> ohne Unterschrift</span>
          @if (u.beanstandet) { <span class="zaehler warnung"><strong>{{ u.beanstandet }}</strong> beanstandet</span> }
          <span class="zaehler"><strong>{{ u.amtlich }}</strong> amtlich</span>
          @if (u.abweichungen) { <span class="zaehler"><strong>{{ u.abweichungen }}</strong> Zettel weichen vom Tablet ab</span> }
        </div>
        @if (!u.blaetter.length) {
          <p class="hinweis">Noch niemand hat einen Platz auf einer {{ u.scheibenwort }}. Die Zettel erscheinen hier, sobald der Scheibenplan steht.</p>
        }
        @for (sg of startgruppen(); track sg) {
          @if (u.startgruppen > 1) { <h2 class="unterueberschrift">{{ sg }}. Startgruppe</h2> }
          <div class="zettelkacheln">
            @for (b of blaetterIn(sg); track b.scheibe + '|' + b.durchgang) {
              <button type="button" [class]="'zettelkachel status-' + b.status.toLowerCase()" [class.gewaehlt]="istGewaehlt(b)" (click)="oeffnen(b)">
                <strong>{{ u.scheibenwort }} {{ b.scheibe }}</strong>
                <span>{{ b.durchgang }}. Durchgang</span>
                <small>{{ statusText[b.status] }}</small>
              </button>
            }
          </div>
        }
      }

      @if (blatt(); as b) {
        <div class="dialog-hintergrund" (click)="blatt.set(null)"></div>
        <section class="dialog breit" role="dialog" aria-modal="true" aria-labelledby="zettel-titel">
          <h2 id="zettel-titel">{{ u()?.scheibenwort }} {{ b.scheibe }}, {{ b.durchgang }}. Durchgang
            @if ((u()?.startgruppen ?? 1) > 1) { <small class="leise">{{ b.startgruppe }}. Startgruppe</small> }
          </h2>
          @for (z of b.zeilen; track z.teilnehmerId) {
            <div class="eingabezeile" [class.fehlerhaft]="z.status === 'BEANSTANDET'">
              <div class="eingabe-name">
                <span class="pos">{{ z.position }}</span>
                <span><strong>{{ z.name }}</strong><span class="leise">{{ z.klasse }}@if (!z.tabletFertig && z.status) {, noch nicht fertig}</span></span>
                @if (z.statusText) {
                  <span class="zettel-status" [class.amtlich]="z.status === 'AMTLICH'" [class.beanstandet]="z.status === 'BEANSTANDET'">{{ z.statusText }}</span>
                }
              </div>
              @if (z.zettel) {
                <div>
                  <div class="vergleich">
                    <span>Zettel: <strong>{{ z.zettel.ringe }}</strong> ({{ zaehlerText(z.zettel) }})</span>
                    @if (z.zettelSumme !== null && z.zettelSumme !== z.zettel.ringe) {
                      <span>Auf dem Zettel steht {{ z.zettelSumme }}. Nach den Pfeilwerten gilt {{ z.zettel.ringe }}.</span>
                    }
                    @if (z.ohneTablet) {
                      <span class="leise">ohne Tablet erfasst</span>
                    } @else if (z.gleich) {
                      <span class="stimmt">stimmt mit dem Tablet</span>
                    } @else {
                      <span>Tablet: <strong>{{ z.tablet?.ringe }}</strong> ({{ zaehlerText(z.tablet) }}). Es gilt der Zettel.</span>
                    }
                  </div>
                  <div class="unterschriften">
                    <label><input type="checkbox" [checked]="z.unterschriftSchuetze" (change)="unterschrift(z, 'schuetze', $any($event.target).checked)" />
                      Schütze hat unterschrieben</label>
                    <label><input type="checkbox" [checked]="z.unterschriftSchreiber" (change)="unterschrift(z, 'schreiber', $any($event.target).checked)" />
                      Schreiber hat unterschrieben</label>
                  </div>
                  @if (z.meldung) { <p class="hinweis">{{ z.meldung }}</p> }
                  <div class="knopfgruppe">
                    <button type="button" class="knopf link" (click)="neuErfassen(z)">Zettel neu erfassen</button>
                    @if (z.status === 'ZETTEL_ERFASST') {
                      <button type="button" class="knopf link" (click)="beanstanden(z, true)">Zettel fehlt oder ist nicht unterschrieben</button>
                    }
                  </div>
                </div>
              } @else if (z.status === 'BEANSTANDET') {
                <div>
                  <p class="hinweis">Zettel fehlt oder ist nicht unterschrieben. Das Ergebnis zählt nicht.</p>
                  <button type="button" class="knopf link" (click)="beanstanden(z, false)">Der Zettel ist doch da</button>
                </div>
              } @else {
                <div>
                  <div class="eingabe-werte">
                    <label><span>Summe auf dem Zettel</span>
                      <input class="zettelfeld" type="text" inputmode="numeric" maxlength="3" [value]="eingabe()[z.teilnehmerId]?.ringe ?? ''"
                             (input)="setze(z, 'ringe', $any($event.target).value)" (keydown.enter)="naechstesFeld($event)" /></label>
                    @for (f of u()?.zaehlerFelder ?? []; track f.feld) {
                      <label><span>{{ f.name }}</span>
                        <input class="zettelfeld" type="text" inputmode="numeric" maxlength="2" [value]="eingabe()[z.teilnehmerId]?.[schluessel(f)] ?? ''"
                               (input)="setze(z, schluessel(f), $any($event.target).value)" (keydown.enter)="naechstesFeld($event)" /></label>
                    }
                  </div>
                  <label class="zettelpfeile"><span class="leise">Pfeile vom Zettel, wenn die Summe nicht stimmt (zum Beispiel X 10 9 9 8)</span>
                    <input class="zettelfeld" type="text" [value]="eingabe()[z.teilnehmerId]?.pfeile ?? ''"
                           (input)="setze(z, 'pfeile', $any($event.target).value)" (keydown.enter)="naechstesFeld($event)" /></label>
                  <div class="unterschriften">
                    <label><input type="checkbox" [checked]="eingabe()[z.teilnehmerId]?.schuetze ?? false"
                                  (change)="setzeHaken(z, 'schuetze', $any($event.target).checked)" /> Schütze hat unterschrieben</label>
                    <label><input type="checkbox" [checked]="eingabe()[z.teilnehmerId]?.schreiber ?? false"
                                  (change)="setzeHaken(z, 'schreiber', $any($event.target).checked)" /> Schreiber hat unterschrieben</label>
                  </div>
                </div>
              }
            </div>
          }
          @if (dialogFehler(); as f) { <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div> }
          <div class="knopfreihe">
            <button type="button" class="knopf zweitrangig" (click)="blatt.set(null)">Schließen</button>
            @if (offeneZeilen()) {
              <button type="button" class="knopf haupt zettel-speichern" (click)="speichern()">Speichern und vergleichen</button>
            } @else if (b.naechstesOffenes; as n) {
              <button type="button" class="knopf haupt" (click)="oeffnen(n)">Nächster Zettel ({{ u()?.scheibenwort }} {{ n.scheibe }}, {{ n.durchgang }}. Durchgang)</button>
            }
          </div>
        </section>
      }
    </div>
  `,
})
export class ZettelSeite {
  private readonly api = inject(ZettelApi);

  readonly id = input.required<string>();
  protected readonly turnier = computed(() => Number(this.id()));
  protected readonly u = signal<ZettelUebersicht | null>(null);
  protected readonly blatt = signal<BlattDaten | null>(null);
  protected readonly eingabe = signal<Record<number, Eingabe>>({});
  protected readonly fehler = signal<string | null>(null);
  protected readonly dialogFehler = signal<string | null>(null);
  protected readonly statusText = {
    OFFEN: 'Zettel fehlt', UNTERSCHRIFT: 'Unterschrift fehlt', BEANSTANDET: 'beanstandet', AMTLICH: 'amtlich',
  };

  protected readonly startgruppen = computed(() => [...new Set((this.u()?.blaetter ?? []).map((b) => b.startgruppe))]);
  /** Zeilen, die noch abgetippt werden müssen: ohne Zettel und nicht beanstandet, mit oder ohne Tablet (09 K4). */
  protected readonly offeneZeilen = computed(() =>
    (this.blatt()?.zeilen ?? []).filter((z) => this.abzutippen(z)).length);

  constructor() {
    effect(() => {
      this.turnier();
      void this.laden();
    });
  }

  private abzutippen(z: ZettelZeile): boolean {
    return z.status === 'VORLAEUFIG' || z.status === null;
  }

  private async laden(): Promise<void> {
    try {
      this.u.set(await firstValueFrom(this.api.uebersicht(this.turnier())));
      this.fehler.set(null);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected blaetterIn(sg: number): Blatt[] {
    return (this.u()?.blaetter ?? []).filter((b) => b.startgruppe === sg);
  }

  protected istGewaehlt(b: Blatt): boolean {
    const g = this.blatt();
    return !!g && g.startgruppe === b.startgruppe && g.scheibe === b.scheibe && g.durchgang === b.durchgang;
  }

  protected async oeffnen(b: Blatt): Promise<void> {
    try {
      this.blatt.set(await firstValueFrom(this.api.blatt(this.turnier(), b)));
      this.eingabe.set({});
      this.dialogFehler.set(null);
      queueMicrotask(() => (document.querySelector('.zettelfeld') as HTMLInputElement | null)?.focus());
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected setze(z: ZettelZeile, feld: 'ringe' | Zaehlerschluessel | 'pfeile', wert: string): void {
    const alt = this.eingabe()[z.teilnehmerId] ?? LEER;
    const sauber = feld === 'pfeile' ? wert : wert.replace(/\D/g, '');
    this.eingabe.set({ ...this.eingabe(), [z.teilnehmerId]: { ...alt, [feld]: sauber } });
  }

  protected setzeHaken(z: ZettelZeile, feld: 'schuetze' | 'schreiber', wert: boolean): void {
    const alt = this.eingabe()[z.teilnehmerId] ?? LEER;
    this.eingabe.set({ ...this.eingabe(), [z.teilnehmerId]: { ...alt, [feld]: wert } });
  }

  protected naechstesFeld(ev: Event): void {
    ev.preventDefault();
    const felder = [...document.querySelectorAll<HTMLInputElement>('.zettelfeld')];
    const i = felder.indexOf(ev.target as HTMLInputElement);
    if (i >= 0 && i < felder.length - 1) felder[i + 1].focus();
    else (document.querySelector('.zettel-speichern') as HTMLButtonElement | null)?.focus();
  }

  protected schluessel(f: ZaehlerFeld): Zaehlerschluessel {
    return `zaehler${f.feld}`;
  }

  /** "20 10er, 8 X" mit den Zählern, die vom Zettel abgetippt werden. */
  protected zaehlerText(w: Werte | null | undefined): string {
    if (!w) return '';
    return (this.u()?.zaehlerFelder ?? []).map((f) => `${w[this.schluessel(f)]} ${f.name}`).join(', ');
  }

  protected async speichern(): Promise<void> {
    const b = this.blatt();
    if (!b) return;
    const eintraege: ZettelEintrag[] = b.zeilen.filter((z) => this.abzutippen(z)).map((z) => {
      const e = this.eingabe()[z.teilnehmerId] ?? LEER;
      const pfeile = e.pfeile.split(/[\s,;]+/).map((p) => p.trim()).filter((p) => p);
      return {
        teilnehmerId: z.teilnehmerId, ringe: e.ringe ? +e.ringe : null,
        zaehler1: e.zaehler1 ? +e.zaehler1 : 0, zaehler2: e.zaehler2 ? +e.zaehler2 : 0, zaehler3: e.zaehler3 ? +e.zaehler3 : 0,
        pfeile: pfeile.length ? pfeile : null, unterschriftSchuetze: e.schuetze, unterschriftSchreiber: e.schreiber,
      };
    });
    try {
      this.blatt.set(await firstValueFrom(this.api.speichern(this.turnier(), b, eintraege)));
      this.eingabe.set({});
      this.dialogFehler.set(null);
      await this.laden();
    } catch (e) {
      this.dialogFehler.set(fehlertext(e));
    }
  }

  /** Haken für eine Unterschrift auf einem schon erfassten Zettel, sofort gespeichert. */
  protected async unterschrift(z: ZettelZeile, feld: 'schuetze' | 'schreiber', wert: boolean): Promise<void> {
    const b = this.blatt();
    if (!b) return;
    const schuetze = feld === 'schuetze' ? wert : z.unterschriftSchuetze;
    const schreiber = feld === 'schreiber' ? wert : z.unterschriftSchreiber;
    await this.ausfuehren(this.api.unterschriften(this.turnier(), b, [{ teilnehmerId: z.teilnehmerId, schuetze, schreiber }]));
  }

  protected async neuErfassen(z: ZettelZeile): Promise<void> {
    if (!confirm(`Soll der Zettel von ${z.name} neu abgetippt werden? Die bisherigen Werte bleiben im Protokoll.`)) return;
    await this.ausfuehren(this.api.neuErfassen(this.turnier(), z.teilnehmerId, this.blatt()!.durchgang));
  }

  protected async beanstanden(z: ZettelZeile, ja: boolean): Promise<void> {
    const text = ja
      ? `Fehlt der Zettel von ${z.name} oder ist er nicht unterschrieben? Dann zählt das Ergebnis nicht. Das wird protokolliert.`
      : `Ist der Zettel von ${z.name} doch da? Dann bitte danach abtippen und die Unterschriften abhaken.`;
    if (!confirm(text)) return;
    await this.ausfuehren(this.api.beanstanden(this.turnier(), z.teilnehmerId, this.blatt()!.durchgang, ja));
  }

  private async ausfuehren(anfrage: ReturnType<ZettelApi['blatt']>): Promise<void> {
    try {
      this.blatt.set(await firstValueFrom(anfrage));
      this.dialogFehler.set(null);
      await this.laden();
    } catch (e) {
      this.dialogFehler.set(fehlertext(e));
    }
  }
}
