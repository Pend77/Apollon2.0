import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import {
  AbschlussApi,
  Klassenzahl,
  LimitSpalte,
  LimitUebernahme,
  LimitVorschau,
  LimitVorschauzeile,
} from '../../api/abschluss-api';
import { KiApi, KiStatus } from '../../api/ki-api';
import { fehlertext } from '../../api/turnier-api';
import { KI_STATUS_FEHLT, kiGesperrt } from '../../shared/ki';
import { Info } from '../shared/info';

/** Wahl je Vorschauzeile: Klassennummer, 0 = gehört nicht dazu, null = offen. */
type Wahl = number | null;

/**
 * W8 „Limitzahlen der nächsten Meisterschaft“ (07 Aufgabe E2, 04_Offene_Fragen Nr. 44): Tabelle aller Klassen zum
 * direkten Ändern und Einlesen aus CSV oder Excel mit Vorschau. Gespeichert wird erst nach Bestätigung.
 */
@Component({
  selector: 'app-limitzahlen',
  imports: [Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h3>Limitzahlen der nächsten Meisterschaft
      <app-info text="Die höhere Meisterschaft legt die Limitzahl fest, wenn alle Meldungen da sind. Ohne Limitzahl werden alle gemeldet, die nicht verzichten." />
    </h3>
    <table class="tabelle">
      <thead><tr><th>Klasse</th><th class="zahl">Limitzahl</th><th class="zahl">Plätze</th></tr></thead>
      <tbody>
        @for (k of klassen(); track k.nummer) {
          <tr>
            <td>{{ k.name }} @if (k.kuerzel) { <small class="leise">{{ k.kuerzel }}</small> }</td>
            <td class="zahl"><input type="number" min="0" class="schmal" [value]="k.ringe ?? ''" [attr.aria-label]="'Limitzahl ' + k.name"
                                    (change)="aendern(k, { ringe: zahl($event) })" /></td>
            <td class="zahl"><input type="number" min="0" class="schmal" [value]="k.plaetze ?? ''" [attr.aria-label]="'Plätze ' + k.name"
                                    (change)="aendern(k, { plaetze: zahl($event) })" /></td>
          </tr>
        }
      </tbody>
    </table>

    <div class="knopfreihe">
      <label class="knopf zweitrangig">
        Aus Datei einlesen (CSV oder Excel)
        <input type="file" accept=".csv,.txt,.xlsx,.xls" hidden (change)="dateiGewaehlt($event)" />
      </label>
      <label class="knopf zweitrangig datei" [class.aus]="gesperrt()" [attr.title]="gesperrt()">
        PDF oder Foto mit der KI lesen
        <input type="file" accept=".pdf,.jpg,.jpeg,.png,.webp" hidden [disabled]="!!gesperrt() || liest()" (change)="kiGewaehlt($event)" />
      </label>
    </div>
    @if (gesperrt(); as g) { <p class="leise">PDF oder Foto: {{ g }}</p> }
    @if (liest()) { <p class="hinweis" role="status">Die KI liest die Limitliste. Das kann eine Minute dauern.</p> }

    @if (vorschau(); as v) {
      <div class="karte innen">
        <h4>Passt die Zuordnung?</h4>
        <div class="zeile">
          @for (s of spaltenNamen; track s.schluessel) {
            <label class="feld">
              <span>{{ s.text }}</span>
              <select (change)="spalteWaehlen(s.schluessel, $any($event.target).value)">
                <option value="" [selected]="v.spalten[s.schluessel] === undefined">keine</option>
                @for (k of v.kopf; track $index) {
                  <option [value]="$index" [selected]="v.spalten[s.schluessel] === $index">{{ k || ('Spalte ' + ($index + 1)) }}</option>
                }
              </select>
            </label>
          }
        </div>
        <table class="tabelle">
          <thead><tr><th>Zeile</th><th>In der Datei</th><th class="zahl">Limitzahl</th><th class="zahl">Plätze</th><th>Klasse im Turnier</th></tr></thead>
          <tbody>
            @for (z of v.zeilen; track z.zeile; let i = $index) {
              <tr [class.zeile-fehler]="wahl()[i] === null || z.fehler || z.doppelt">
                <td>{{ z.zeile }}</td>
                <td>{{ z.text }}
                  @if (z.fehler) { <br /><small class="fehler">{{ z.fehler }}</small> }
                </td>
                <td class="zahl">{{ z.ringe ?? '' }}
                  @if (z.abweichung) { <br /><small class="leise">bisher {{ z.bisher }}</small> }
                </td>
                <td class="zahl">{{ z.plaetze ?? '' }}</td>
                <td>
                  <select [attr.aria-label]="'Klasse für ' + z.text" (change)="waehlen(i, $any($event.target).value)">
                    <option value="" [selected]="wahl()[i] === null">Zu welcher Klasse gehört das?</option>
                    @for (k of v.klassen; track k.nummer) {
                      <option [value]="k.nummer" [selected]="wahl()[i] === k.nummer">{{ k.name }}</option>
                    }
                    <option value="0" [selected]="wahl()[i] === 0">gehört nicht dazu</option>
                  </select>
                  @if (z.klasse !== null && wahl()[i] === z.klasse) { <br /><small class="leise">{{ z.grundText }}</small> }
                  @if (z.doppelt) { <br /><small class="fehler">Diese Klasse steht in mehreren Zeilen.</small> }
                </td>
              </tr>
            }
          </tbody>
        </table>
        <div class="knopfreihe">
          <button type="button" class="knopf link" (click)="vorschau.set(null)">Abbrechen</button>
          <button type="button" class="knopf haupt" (click)="uebernehmen()">Limitzahlen übernehmen</button>
        </div>
      </div>
    }
    @if (fehler(); as f) { <p class="hinweis fehler" role="alert">{{ f }}</p> }
  `,
})
export class Limitzahlen {
  private readonly api = inject(AbschlussApi);
  private readonly ki = inject(KiApi);

  readonly turnier = input.required<number>();
  /** Limitzahlen haben sich geändert, die Liste der Gemeldeten muss neu laden. */
  readonly geaendert = output<void>();

  protected readonly klassen = signal<Klassenzahl[]>([]);
  protected readonly vorschau = signal<LimitVorschau | null>(null);
  /** Wahl je Zeile der Vorschau. */
  protected readonly wahl = signal<Wahl[]>([]);
  protected readonly fehler = signal<string | null>(null);
  private datei: File | null = null;
  private readonly kiStatus = signal<KiStatus | null>(null);
  /** Warum die KI nicht hilft, null = sie hilft (07 I1). */
  protected readonly gesperrt = computed(() => kiGesperrt(this.kiStatus()));
  protected readonly liest = signal(false);

  protected readonly spaltenNamen: { schluessel: LimitSpalte; text: string }[] = [
    { schluessel: 'KLASSE', text: 'Klasse' },
    { schluessel: 'KUERZEL', text: 'Kürzel oder Nummer' },
    { schluessel: 'RINGE', text: 'Limitzahl' },
    { schluessel: 'PLAETZE', text: 'Plätze' },
  ];

  constructor() {
    effect(() => {
      const t = this.turnier();
      void this.laden(t);
    });
    void firstValueFrom(this.ki.status()).then((s) => this.kiStatus.set(s), () => this.kiStatus.set(KI_STATUS_FEHLT));
  }

  /**
   * PDF oder Foto der Limitliste (07 I2). Die KI liest die Zeilen, die Vorschau ordnet sie zu wie bei einer Datei.
   * Die gelesenen Zeilen bleiben als CSV, so lassen sich Spalten neu wählen, ohne die KI noch einmal zu fragen.
   */
  protected async kiGewaehlt(ev: Event): Promise<void> {
    const input = ev.target as HTMLInputElement;
    const datei = input.files?.[0];
    input.value = '';
    if (!datei) return;
    this.liest.set(true);
    try {
      const g = await firstValueFrom(this.ki.limitzahlen(this.turnier(), datei));
      this.datei = new File([g.csv], 'ki-limitliste.csv', { type: 'text/csv' });
      this.vorschau.set(g.vorschau);
      this.wahl.set(g.vorschau.zeilen.map((z) => z.klasse));
      this.fehler.set(null);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    } finally {
      this.liest.set(false);
    }
  }

  private async laden(t: number): Promise<void> {
    try {
      this.klassen.set(await firstValueFrom(this.api.limitzahlen(t)));
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected zahl(ev: Event): number | null {
    const w = (ev.target as HTMLInputElement).value.trim();
    return w === '' ? null : Number(w);
  }

  protected async aendern(k: Klassenzahl, neu: Partial<Klassenzahl>): Promise<void> {
    try {
      this.klassen.set(await firstValueFrom(this.api.limitzahlenSpeichern(this.turnier(), [{ ...k, ...neu }])));
      this.fehler.set(null);
      this.geaendert.emit();
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected async dateiGewaehlt(ev: Event): Promise<void> {
    const input = ev.target as HTMLInputElement;
    this.datei = input.files?.[0] ?? null;
    input.value = '';
    if (this.datei) await this.lesen({});
  }

  protected async spalteWaehlen(s: LimitSpalte, wert: string): Promise<void> {
    const v = this.vorschau();
    if (!v) return;
    const spalten: Partial<Record<LimitSpalte, number>> = { ...v.spalten };
    if (wert === '') delete spalten[s];
    else spalten[s] = Number(wert);
    await this.lesen(spalten);
  }

  private async lesen(spalten: Partial<Record<LimitSpalte, number>>): Promise<void> {
    if (!this.datei) return;
    try {
      const v = await firstValueFrom(this.api.limitVorschau(this.turnier(), this.datei, spalten));
      this.vorschau.set(v);
      this.wahl.set(v.zeilen.map((z) => z.klasse));
      this.fehler.set(null);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected waehlen(i: number, wert: string): void {
    const neu = [...this.wahl()];
    neu[i] = wert === '' ? null : Number(wert);
    this.wahl.set(neu);
  }

  protected async uebernehmen(): Promise<void> {
    const v = this.vorschau();
    if (!v) return;
    const zeilen: LimitUebernahme[] = v.zeilen.map((z: LimitVorschauzeile, i) => {
      const w = this.wahl()[i];
      return {
        text: z.text,
        klasse: w === 0 ? null : w,
        ringe: z.ringe,
        plaetze: z.plaetze,
        ignorieren: w === 0 || !!z.fehler,
        vonHand: w !== null && w !== 0 && w !== z.klasse,
      };
    });
    try {
      this.klassen.set(await firstValueFrom(this.api.limitUebernehmen(this.turnier(), zeilen)));
      this.vorschau.set(null);
      this.fehler.set(null);
      this.geaendert.emit();
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }
}
