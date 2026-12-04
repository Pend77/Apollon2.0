import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { fehlertext } from '../../api/turnier-api';
import { Blatt, BlattDaten, Werte, ZettelApi, ZettelUebersicht, ZettelZeile } from '../../api/zettel-api';
import { ZaehlerFeld } from '../../api/eingabe-api';
import { Info } from '../shared/info';

interface Eingabe {
  ringe: string;
  zaehler1: string;
  zaehler2: string;
  zaehler3: string;
}

type Zaehlerschluessel = 'zaehler1' | 'zaehler2' | 'zaehler3';

/**
 * Zettelkontrolle im Wettkampfbüro: Auch bei elektronischer Erfassung wird jeder Kontroll-Zettel am Laptop erfasst.
 * Erst eingeben, dann vergleichen. So bleibt die Kontrolle unabhängig vom Tablet.
 */
@Component({
  selector: 'app-zettel-seite',
  imports: [RouterLink, Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="seite">
      <a [routerLink]="['/turnier', turnier(), 'turniertag']" class="zurueck-link">Zurück zum Turniertag</a>
      <h1>Stimmen die Zettel mit den Tablets überein?
        <app-info text="Bei elektronischer Erfassung wird je Scheibe ein Zettel mitgeschrieben. Hier wird er abgetippt, ohne die Tablet-Werte zu sehen. Danach vergleicht das Programm." />
      </h1>
      @if (fehler(); as f) { <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div> }

      @if (u(); as u) {
        <div class="zaehlerleiste">
          <span class="zaehler" [class.warnung]="u.offen"><strong>{{ u.offen }}</strong> Zettel offen</span>
          <span class="zaehler" [class.warnung]="u.abweichungen"><strong>{{ u.abweichungen }}</strong> mit Abweichung</span>
          <span class="zaehler"><strong>{{ u.ok }}</strong> geprüft</span>
        </div>
        @if (!u.blaetter.length) {
          <p class="hinweis">Noch keine elektronische Eingabe. Sobald an den Tablets Pfeile eingegeben werden, erscheinen hier die Zettel.</p>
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
            <div class="eingabezeile" [class.fehlerhaft]="z.gleich === false">
              <div class="eingabe-name">
                <span class="pos">{{ z.position }}</span>
                <span><strong>{{ z.name }}</strong><span class="leise">{{ z.klasse }}@if (!z.tabletFertig) {, am Tablet noch nicht fertig}</span></span>
              </div>
              @if (z.zettel && !bearbeiten()[z.teilnehmerId]) {
                <div class="vergleich">
                  <span>Zettel: <strong>{{ z.zettel.ringe }}</strong> ({{ zaehlerText(z.zettel) }})</span>
                  <span>Tablet: <strong>{{ z.tablet?.ringe }}</strong> ({{ zaehlerText(z.tablet) }})</span>
                  @if (z.gleich) {
                    <span class="stimmt">stimmt</span>
                  } @else {
                    <span class="knopfgruppe">
                      <button type="button" class="knopf zweitrangig klein" (click)="entscheiden(z, 'ZETTEL')">Zettel gilt</button>
                      <button type="button" class="knopf zweitrangig klein" (click)="entscheiden(z, 'TABLET')">Tablet gilt</button>
                      <button type="button" class="knopf link" (click)="neuEingeben(z)">Zettel neu abtippen</button>
                    </span>
                  }
                </div>
              } @else {
                <div class="eingabe-werte">
                  <label><span>Ringe</span>
                    <input class="zettelfeld" type="text" inputmode="numeric" maxlength="3" [value]="eingabe()[z.teilnehmerId]?.ringe ?? ''"
                           (input)="setze(z, 'ringe', $any($event.target).value)" (keydown.enter)="naechstesFeld($event)" /></label>
                  @for (f of u()?.zaehlerFelder ?? []; track f.feld) {
                    <label><span>{{ f.name }}</span>
                      <input class="zettelfeld" type="text" inputmode="numeric" maxlength="2" [value]="eingabe()[z.teilnehmerId]?.[schluessel(f)] ?? ''"
                             (input)="setze(z, schluessel(f), $any($event.target).value)" (keydown.enter)="naechstesFeld($event)" /></label>
                  }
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
  protected readonly bearbeiten = signal<Record<number, boolean>>({});
  protected readonly fehler = signal<string | null>(null);
  protected readonly dialogFehler = signal<string | null>(null);
  protected readonly statusText = { OFFEN: 'Zettel fehlt', OK: 'stimmt', ABWEICHUNG: 'Abweichung' };

  protected readonly startgruppen = computed(() => [...new Set((this.u()?.blaetter ?? []).map((b) => b.startgruppe))]);
  /** Zeilen, die noch abgetippt werden müssen. */
  protected readonly offeneZeilen = computed(() =>
    (this.blatt()?.zeilen ?? []).filter((z) => !z.zettel || this.bearbeiten()[z.teilnehmerId]).length);

  constructor() {
    effect(() => {
      this.turnier();
      void this.laden();
    });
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
      this.bearbeiten.set({});
      this.dialogFehler.set(null);
      queueMicrotask(() => (document.querySelector('.zettelfeld') as HTMLInputElement | null)?.focus());
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected setze(z: ZettelZeile, feld: keyof Eingabe, wert: string): void {
    const alt = this.eingabe()[z.teilnehmerId] ?? { ringe: '', zaehler1: '', zaehler2: '', zaehler3: '' };
    this.eingabe.set({ ...this.eingabe(), [z.teilnehmerId]: { ...alt, [feld]: wert.replace(/\D/g, '') } });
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

  protected neuEingeben(z: ZettelZeile): void {
    this.bearbeiten.set({ ...this.bearbeiten(), [z.teilnehmerId]: true });
  }

  protected async speichern(): Promise<void> {
    const b = this.blatt();
    if (!b) return;
    const eintraege = b.zeilen.filter((z) => !z.zettel || this.bearbeiten()[z.teilnehmerId]).map((z) => {
      const e = this.eingabe()[z.teilnehmerId];
      return { teilnehmerId: z.teilnehmerId, ringe: e?.ringe ? +e.ringe : null,
        zaehler1: e?.zaehler1 ? +e.zaehler1 : 0, zaehler2: e?.zaehler2 ? +e.zaehler2 : 0, zaehler3: e?.zaehler3 ? +e.zaehler3 : 0 };
    });
    try {
      this.blatt.set(await firstValueFrom(this.api.speichern(this.turnier(), b, eintraege)));
      this.bearbeiten.set({});
      this.dialogFehler.set(null);
      await this.laden();
    } catch (e) {
      this.dialogFehler.set(fehlertext(e));
    }
  }

  protected async entscheiden(z: ZettelZeile, gilt: 'ZETTEL' | 'TABLET'): Promise<void> {
    const text = gilt === 'ZETTEL'
      ? `Das Ergebnis von ${z.name} wird auf die Zettelwerte gesetzt (${z.zettel?.ringe} Ringe). Die Änderung wird protokolliert.`
      : `Der Zettel von ${z.name} gilt als falsch abgeschrieben, das Tablet-Ergebnis (${z.tablet?.ringe} Ringe) bleibt.`;
    if (!confirm(text)) return;
    try {
      this.blatt.set(await firstValueFrom(this.api.entscheiden(this.turnier(), z.teilnehmerId, this.blatt()!.durchgang, gilt)));
      await this.laden();
    } catch (e) {
      this.dialogFehler.set(fehlertext(e));
    }
  }
}
