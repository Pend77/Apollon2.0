import { ChangeDetectionStrategy, Component, Injector, afterNextRender, computed, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { EingabeApi, ZaehlerFeld } from '../../api/eingabe-api';
import { fehlertext } from '../../api/turnier-api';
import { Blatt, BlattDaten, Werte, ZettelApi, ZettelUebersicht, ZettelZeile } from '../../api/zettel-api';
import { Info } from '../shared/info';
import {
  Eingabe, LEER, abzutippen, codeAus, eintraegeAus, etwasEingetippt, geaenderteUnterschriften, hatWerte,
  naechsterOffener, unterschriftText,
} from './zettel-tastatur';
import { HilfeKnopf } from '../../hilfe/hilfe-knopf';
import { Zettelfoto } from '../../shared/zettelfoto';

type Feld = 'ringe' | 'zaehler1' | 'zaehler2' | 'zaehler3' | 'pfeile' | 'unterschrift';

/**
 * Zettelerfassung im Wettkampfbüro (07 D1, 09 K4 und K5). Der unterschriebene Papierzettel ist führend.
 * Erst abtippen, dann vergleichen. Weicht der Zettel ab, gilt der Zettel. Amtlich wird ein Ergebnis erst, wenn
 * Schütze und Schreiber unterschrieben haben.
 * <p>
 * Nur mit der Tastatur: je Zeile Summe, Zähler, Unterschrift (ein Zeichen). Tab und Enter springen weiter,
 * Enter im letzten Feld speichert und öffnet den nächsten offenen Zettel. P im Summenfeld oder Alt+P öffnet die
 * Pfeile. Escape schließt, mit Rückfrage, wenn schon etwas eingetippt ist.
 */
@Component({
  selector: 'app-zettel-seite',
  imports: [HilfeKnopf, RouterLink, Info, Zettelfoto],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="seite">
      <a [routerLink]="['/turnier', turnier(), 'turniertag']" class="zurueck-link">Zurück zum Turniertag</a>
      <h1>Sind alle Zettel erfasst und unterschrieben?
        <app-info text="Der unterschriebene Zettel ist das amtliche Ergebnis. Er wird hier abgetippt, ohne die Werte der Tablets zu sehen. Weicht er ab, gilt der Zettel. Erst mit beiden Unterschriften ist ein Ergebnis amtlich. Nur amtliche Ergebnisse zählen für Stechen und Finale." />
       <app-hilfe stelle="turniertag#zettel-erfassen" /></h1>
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
        } @else if (erster(); as e) {
          <button type="button" class="knopf haupt" (click)="oeffnen(e)">Zettel abtippen ({{ u.scheibenwort }} {{ e.scheibe }}, {{ e.durchgang }}. Durchgang)</button>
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
        <div class="dialog-hintergrund" (click)="schliessenFragen()"></div>
        <section class="dialog breit zettel-dialog" role="dialog" aria-modal="true" aria-labelledby="zettel-titel"
                 (keydown.escape)="schliessenFragen()">
          <h2 id="zettel-titel">{{ u()?.scheibenwort }} {{ b.scheibe }}, {{ b.durchgang }}. Durchgang
            @if ((u()?.startgruppen ?? 1) > 1) { <small class="leise">{{ b.startgruppe }}. Startgruppe</small> }
          </h2>
          <p class="zettel-legende leise">Unterschrift: <strong>2</strong> oder <strong>J</strong> beide,
            <strong>S</strong> nur der Schütze, <strong>R</strong> nur der Schreiber, <strong>0</strong> oder <strong>N</strong> keine.
            Stimmt die Summe nicht, öffnet <strong>P</strong> im Summenfeld die Pfeile. Enter im letzten Feld speichert.</p>
          <table class="zettel-tabelle">
            <thead>
              <tr>
                <th class="sp-pos"></th><th class="sp-name">Name</th><th class="sp-klasse">Klasse</th>
                <th class="sp-zahl">Summe</th>
                @for (f of zaehlerFelder(); track f.feld) { <th class="sp-zahl">{{ f.name }}</th> }
                <th class="sp-unterschrift">Unterschrift</th>
              </tr>
            </thead>
            <tbody>
              @for (z of b.zeilen; track z.teilnehmerId) {
                <tr class="zettel-zeile" [class.fehlerhaft]="z.status === 'BEANSTANDET' || !!zeilenFehler()[z.teilnehmerId]">
                  <td class="sp-pos"><span class="pos">{{ z.position }}</span></td>
                  <td class="sp-name"><strong>{{ z.name }}</strong>
                    @if (z.statusText) {
                      <span class="zettel-status" [class.amtlich]="z.status === 'AMTLICH'" [class.beanstandet]="z.status === 'BEANSTANDET'">{{ z.statusText }}</span>
                    }
                  </td>
                  <td class="sp-klasse leise">{{ z.klasse }}@if (!z.tabletFertig && z.status === 'VORLAEUFIG') {, Tablet nicht fertig}</td>
                  @if (abzutippen(z)) {
                    <td class="sp-zahl"><input class="zettelfeld" type="text" inputmode="numeric" maxlength="3" aria-label="Summe"
                               [class.unplausibel]="!!plausi()[z.teilnehmerId]?.length"
                               [value]="wert(z, 'ringe')" (input)="setze(z, 'ringe', $any($event.target).value)"
                               (keydown)="taste($event, z, 'ringe')" /></td>
                    @for (f of zaehlerFelder(); track f.feld) {
                      <td class="sp-zahl"><input class="zettelfeld" type="text" inputmode="numeric" maxlength="2" [attr.aria-label]="f.name"
                                 [class.unplausibel]="!!plausi()[z.teilnehmerId]?.length"
                                 [value]="wert(z, schluessel(f))" (input)="setze(z, schluessel(f), $any($event.target).value)"
                                 (keydown)="taste($event, z, schluessel(f))" /></td>
                    }
                    <td class="sp-unterschrift">
                      <input class="zettelfeld unterschrift-feld" type="text" maxlength="1" aria-label="Unterschrift"
                             [class.unplausibel]="!!zeilenFehler()[z.teilnehmerId] || (!!wert(z, 'unterschrift') && !gueltigeUnterschrift(z))"
                             [value]="wert(z, 'unterschrift')" (input)="setze(z, 'unterschrift', $any($event.target).value)"
                             (keydown)="taste($event, z, 'unterschrift')" />
                      <small class="unterschrift-text">{{ unterschriftText(wert(z, 'unterschrift')) }}</small>
                    </td>
                  } @else if (z.zettel) {
                    <td class="sp-zahl"><strong>{{ z.zettel.ringe }}</strong></td>
                    @for (f of zaehlerFelder(); track f.feld) { <td class="sp-zahl">{{ z.zettel[schluessel(f)] ?? 0 }}</td> }
                    <td class="sp-unterschrift">
                      <input class="zettelfeld unterschrift-feld" type="text" maxlength="1" aria-label="Unterschrift"
                             [class.unplausibel]="!!wert(z, 'unterschrift') && !gueltigeUnterschrift(z)"
                             [value]="wert(z, 'unterschrift')" (input)="setze(z, 'unterschrift', $any($event.target).value)"
                             (keydown)="taste($event, z, 'unterschrift')" />
                      <small class="unterschrift-text">{{ unterschriftText(wert(z, 'unterschrift')) }}</small>
                    </td>
                  } @else {
                    <td [attr.colspan]="zaehlerFelder().length + 2">Zettel fehlt oder ist nicht unterschrieben. Das Ergebnis zählt nicht.</td>
                  }
                </tr>
                @if (zusatz(z)) {
                  <tr class="zettel-zusatz">
                    <td></td>
                    <td [attr.colspan]="zaehlerFelder().length + 4">
                      @if (pfeileOffen()[z.teilnehmerId] && abzutippen(z)) {
                        <label class="zettelpfeile"><span class="leise">Pfeile vom Zettel (zum Beispiel X 10 9 9 8), Enter springt weiter</span>
                          <input class="zettelpfeil" type="text" tabindex="-1" [value]="wert(z, 'pfeile')"
                                 (input)="setze(z, 'pfeile', $any($event.target).value)" (keydown)="taste($event, z, 'pfeile')" /></label>
                      }
                      @for (m of plausi()[z.teilnehmerId] ?? []; track m) { <p class="eingabe-meldung">{{ m }}</p> }
                      @if (zeilenFehler()[z.teilnehmerId]; as f) { <p class="eingabe-meldung">{{ f }}</p> }
                      @if (z.zettel) {
                        <div class="vergleich">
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
                          @if (z.meldung) { <span class="leise">{{ z.meldung }}</span> }
                          <button type="button" class="knopf link" tabindex="-1" (click)="neuErfassen(z)">Zettel neu erfassen</button>
                          @if (z.status === 'ZETTEL_ERFASST') {
                            <button type="button" class="knopf link" tabindex="-1" (click)="beanstanden(z, true)">Zettel fehlt oder ist nicht unterschrieben</button>
                          }
                        </div>
                      } @else if (z.status === 'BEANSTANDET') {
                        <button type="button" class="knopf link" tabindex="-1" (click)="beanstanden(z, false)">Der Zettel ist doch da</button>
                      }
                    </td>
                  </tr>
                }
              }
            </tbody>
          </table>
          <app-zettelfoto [turnier]="turnier()" [startgruppe]="b.startgruppe" [scheibe]="b.scheibe" [distanz]="b.durchgang" [buero]="true" />
          @if (escapeGefragt()) {
            <div class="hinweis" role="alert"><p>Es ist schon etwas eingetippt. Noch einmal Escape schließt ohne Speichern, weitertippen behält alles.</p></div>
          }
          @if (dialogFehler(); as f) { <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div> }
          <div class="knopfreihe">
            <button type="button" class="knopf zweitrangig" (click)="schliessenFragen()">Schließen</button>
            <button type="button" class="knopf haupt zettel-speichern" (click)="speichern()">Speichern und weiter</button>
          </div>
        </section>
      }
    </div>
  `,
})
export class ZettelSeite {
  private readonly api = inject(ZettelApi);
  private readonly eingabeApi = inject(EingabeApi);
  private readonly injector = inject(Injector);

  readonly id = input.required<string>();
  protected readonly turnier = computed(() => Number(this.id()));
  protected readonly u = signal<ZettelUebersicht | null>(null);
  protected readonly blatt = signal<BlattDaten | null>(null);
  protected readonly eingabe = signal<Record<number, Eingabe>>({});
  /** Meldungen der Plausibilitätsprüfung des Servers je Zeile. */
  protected readonly plausi = signal<Record<number, string[]>>({});
  /** Fehler einer Zeile beim Speichern, z. B. „Unterschrift fehlt in der Eingabe.“ */
  protected readonly zeilenFehler = signal<Record<number, string>>({});
  protected readonly pfeileOffen = signal<Record<number, boolean>>({});
  protected readonly escapeGefragt = signal(false);
  protected readonly fehler = signal<string | null>(null);
  protected readonly dialogFehler = signal<string | null>(null);
  protected readonly statusText = {
    OFFEN: 'Zettel fehlt', UNTERSCHRIFT: 'Unterschrift fehlt', BEANSTANDET: 'beanstandet', AMTLICH: 'amtlich',
  };
  protected readonly abzutippen = abzutippen;
  protected readonly unterschriftText = unterschriftText;

  protected readonly startgruppen = computed(() => [...new Set((this.u()?.blaetter ?? []).map((b) => b.startgruppe))]);
  protected readonly zaehlerFelder = computed<ZaehlerFeld[]>(() => this.u()?.zaehlerFelder ?? []);
  /** Der erste offene Zettel, für den Einstieg ohne Maus. */
  protected readonly erster = computed(() => (this.u()?.blaetter ?? []).find((b) => b.status === 'OFFEN') ?? null);

  private pruefNummer = 0;
  private readonly pruefStand: Record<number, number> = {};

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
      this.zeigen(await firstValueFrom(this.api.blatt(this.turnier(), b)));
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  /** Zeigt einen Zettel. Schon erfasste Zeilen zeigen ihre Unterschriften als Zeichen, der Cursor steht im ersten Feld. */
  private zeigen(daten: BlattDaten): void {
    const vorbelegt: Record<number, Eingabe> = {};
    for (const z of daten.zeilen) {
      if (z.zettel) vorbelegt[z.teilnehmerId] = { ...LEER, unterschrift: codeAus(z.unterschriftSchuetze, z.unterschriftSchreiber) };
    }
    this.blatt.set(daten);
    this.eingabe.set(vorbelegt);
    this.plausi.set({});
    this.zeilenFehler.set({});
    this.pfeileOffen.set({});
    this.escapeGefragt.set(false);
    this.dialogFehler.set(null);
    afterNextRender(() => this.felder()[0]?.focus(), { injector: this.injector });
  }

  protected wert(z: ZettelZeile, feld: Feld): string {
    return this.eingabe()[z.teilnehmerId]?.[feld] ?? '';
  }

  protected gueltigeUnterschrift(z: ZettelZeile): boolean {
    return unterschriftText(this.wert(z, 'unterschrift')) !== '2, J, S, R, 0 oder N';
  }

  protected zusatz(z: ZettelZeile): boolean {
    return !!this.pfeileOffen()[z.teilnehmerId] || !!this.plausi()[z.teilnehmerId]?.length
      || !!this.zeilenFehler()[z.teilnehmerId] || !!z.zettel || z.status === 'BEANSTANDET';
  }

  protected setze(z: ZettelZeile, feld: Feld, wert: string): void {
    const alt = this.eingabe()[z.teilnehmerId] ?? LEER;
    const sauber = feld === 'pfeile' ? wert : feld === 'unterschrift' ? wert.trim().slice(0, 1).toUpperCase() : wert.replace(/\D/g, '');
    const neu = { ...alt, [feld]: sauber };
    this.eingabe.set({ ...this.eingabe(), [z.teilnehmerId]: neu });
    this.escapeGefragt.set(false);
    if (this.zeilenFehler()[z.teilnehmerId]) {
      const rest = { ...this.zeilenFehler() };
      delete rest[z.teilnehmerId];
      this.zeilenFehler.set(rest);
    }
    if (feld !== 'unterschrift' && feld !== 'pfeile') void this.pruefe(z, neu);
  }

  /** Plausibilität beim Tippen nach der Rundenvorgabe des Schützen, geprüft vom Server (07 B3). Blockiert den Sprung nicht. */
  private async pruefe(z: ZettelZeile, e: Eingabe): Promise<void> {
    const nummer = ++this.pruefNummer;
    this.pruefStand[z.teilnehmerId] = nummer;
    const setzen = (m: string[]) => {
      if (this.pruefStand[z.teilnehmerId] !== nummer) return;
      this.plausi.set({ ...this.plausi(), [z.teilnehmerId]: m });
    };
    if (!e.ringe) return setzen([]);
    const zahl = (s: string) => (s ? +s : null);
    try {
      const a = await firstValueFrom(this.eingabeApi.pruefenSumme(this.turnier(), z.teilnehmerId, this.blatt()!.durchgang,
        +e.ringe, [zahl(e.zaehler1), zahl(e.zaehler2), zahl(e.zaehler3)], false));
      setzen(a.meldungen);
    } catch {
      // Ohne Antwort prüft der Server beim Speichern
      setzen([]);
    }
  }

  /** Alle Felder in der Reihenfolge der Tab-Taste. Das Pfeilfeld gehört nicht dazu. */
  private felder(): HTMLInputElement[] {
    return [...document.querySelectorAll<HTMLInputElement>('.zettel-dialog input.zettelfeld')];
  }

  protected async taste(ev: KeyboardEvent, z: ZettelZeile, feld: Feld): Promise<void> {
    const pfeilTaste = ev.key === 'p' || ev.key === 'P';
    if (pfeilTaste && (ev.altKey || feld === 'ringe') && abzutippen(z)) {
      ev.preventDefault();
      this.pfeileOffen.set({ ...this.pfeileOffen(), [z.teilnehmerId]: true });
      const zeile = (ev.target as HTMLElement).closest('tr');
      afterNextRender(() => zeile?.nextElementSibling?.querySelector<HTMLInputElement>('input.zettelpfeil')?.focus(),
        { injector: this.injector });
      return;
    }
    if (ev.key !== 'Enter') return;
    ev.preventDefault();
    if (feld === 'pfeile') {
      // Zurück in die Zeile, hinter das Summenfeld
      const zeile = (ev.target as HTMLElement).closest('tr')?.previousElementSibling;
      const inZeile = [...(zeile?.querySelectorAll<HTMLInputElement>('input.zettelfeld') ?? [])];
      (inZeile[1] ?? inZeile[0])?.focus();
      return;
    }
    const felder = this.felder();
    const i = felder.indexOf(ev.target as HTMLInputElement);
    if (i >= 0 && i < felder.length - 1) felder[i + 1].focus();
    else await this.speichern();
  }

  protected schluessel(f: ZaehlerFeld): 'zaehler1' | 'zaehler2' | 'zaehler3' {
    return `zaehler${f.feld}` as 'zaehler1' | 'zaehler2' | 'zaehler3';
  }

  /** "20 10er, 8 X" mit den Zählern, die vom Zettel abgetippt werden. */
  protected zaehlerText(w: Werte | null | undefined): string {
    if (!w) return '';
    return this.zaehlerFelder().map((f) => `${w[this.schluessel(f)] ?? 0} ${f.name}`).join(', ');
  }

  /** Escape oder Schließen: Ist schon etwas eingetippt, erst beim zweiten Mal (ohne confirm, 09 K5 Punkt 8). */
  protected schliessenFragen(): void {
    const b = this.blatt();
    if (b && etwasEingetippt(b.zeilen, this.eingabe()) && !this.escapeGefragt()) {
      this.escapeGefragt.set(true);
      return;
    }
    this.blatt.set(null);
    this.escapeGefragt.set(false);
  }

  /** Speichert Zettelwerte und geänderte Unterschriften und öffnet den nächsten offenen Zettel. */
  protected async speichern(): Promise<void> {
    const b = this.blatt();
    if (!b) return;
    const { eintraege, fehler } = eintraegeAus(b.zeilen, this.eingabe());
    this.zeilenFehler.set(fehler);
    if (Object.keys(fehler).length) {
      this.dialogFehler.set('Bitte die rot markierten Zeilen ergänzen.');
      return;
    }
    const unplausibel = b.zeilen.some((z) => abzutippen(z) && hatWerte(this.eingabe()[z.teilnehmerId])
      && !!this.plausi()[z.teilnehmerId]?.length);
    if (unplausibel) {
      this.dialogFehler.set('Bitte erst die rot markierten Werte prüfen.');
      return;
    }
    const unterschriften = geaenderteUnterschriften(b.zeilen, this.eingabe());
    try {
      let neu = b;
      if (eintraege.length) neu = await firstValueFrom(this.api.speichern(this.turnier(), b, eintraege));
      if (unterschriften.length) neu = await firstValueFrom(this.api.unterschriften(this.turnier(), b, unterschriften));
      await this.laden();
      const naechster = naechsterOffener(this.u()?.blaetter ?? [], b);
      if (naechster) {
        await this.oeffnen(naechster);
      } else {
        this.zeigen(neu);
      }
    } catch (e) {
      this.dialogFehler.set(fehlertext(e));
    }
  }

  protected async neuErfassen(z: ZettelZeile): Promise<void> {
    if (!confirm(`Soll der Zettel von ${z.name} neu abgetippt werden? Die bisherigen Werte bleiben im Protokoll.`)) return;
    await this.ausfuehren(this.api.neuErfassen(this.turnier(), z.teilnehmerId, this.blatt()!.durchgang));
  }

  protected async beanstanden(z: ZettelZeile, ja: boolean): Promise<void> {
    const text = ja
      ? `Fehlt der Zettel von ${z.name} oder ist er nicht unterschrieben? Dann zählt das Ergebnis nicht. Das wird protokolliert.`
      : `Ist der Zettel von ${z.name} doch da? Dann bitte danach abtippen.`;
    if (!confirm(text)) return;
    await this.ausfuehren(this.api.beanstanden(this.turnier(), z.teilnehmerId, this.blatt()!.durchgang, ja));
  }

  private async ausfuehren(anfrage: ReturnType<ZettelApi['blatt']>): Promise<void> {
    try {
      this.zeigen(await firstValueFrom(anfrage));
      await this.laden();
    } catch (e) {
      this.dialogFehler.set(fehlertext(e));
    }
  }
}
