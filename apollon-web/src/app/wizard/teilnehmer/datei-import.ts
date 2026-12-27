import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { KiApi, KiStatus } from '../../api/ki-api';
import { fehlertext } from '../../api/turnier-api';
import { DateiImportErgebnis, ImportZeile, TeilnehmerApi } from '../../api/teilnehmer-api';
import { KI_STATUS_FEHLT, frischerStatus, kiGesperrt, zustimmungsfrage } from '../../shared/ki';
import { Info } from '../shared/info';

/**
 * W2 Einstieg 2: Teilnehmerliste aus Excel oder CSV (14 M5). Erst Vorschau, dann anlegen. Meldungen als PDF, Foto
 * oder E-Mail liest die KI (07 I2), danach geht es durch dieselbe Vorschau.
 */
@Component({
  selector: 'app-datei-import',
  imports: [Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="formular breit">
      <p>
        Eine Tabelle mit den Spalten Vorname, Nachname, Verein, Bogen, Geschlecht und Geburtsdatum.
        <app-info text="Excel (xlsx, xls) oder CSV. Über den Spaltennamen darf ein Titel stehen. Andere Spaltennamen ordnen Sie nach dem Auswählen selbst zu. Bogen als R, C, B oder L, Geschlecht als m oder w." />
      </p>
      <label class="knopf zweitrangig datei">
        Datei auswählen
        <input type="file" accept=".xlsx,.xls,.csv,.txt" (change)="gewaehlt($event)" />
      </label>
      <p><a [href]="'/api/turnier/' + turnier() + '/meldeliste.xlsx'" download>Leere Meldeliste für Vereine herunterladen</a></p>
      @if (dateiname()) { <p class="leise">{{ dateiname() }}</p> }

      <details class="ki-meldung">
        <summary>Kam die Meldung als PDF, Foto oder E-Mail?</summary>
        <p class="leise">Die KI liest die Meldung und zeigt sie hier zur Prüfung. Angelegt wird erst nach Ihrer Bestätigung.</p>
        <label class="knopf zweitrangig datei" [class.aus]="gesperrt()" [attr.title]="gesperrt()">
          Meldung mit der KI lesen
          <input type="file" accept=".pdf,.jpg,.jpeg,.png,.webp,.xlsx,.xls,.csv,.txt,.eml" [disabled]="!!gesperrt() || liest()"
                 (change)="kiDatei($event)" />
        </label>
        <label>Oder den Text der E-Mail einfügen
          <textarea #mail rows="5" [disabled]="!!gesperrt() || liest()"></textarea>
        </label>
        <p><button type="button" class="knopf zweitrangig" [disabled]="!!gesperrt() || liest()" [attr.title]="gesperrt()"
                   (click)="kiText(mail.value)">Text mit der KI lesen</button></p>
        @if (gesperrt(); as g) { <p class="leise">{{ g }}</p> }
        @if (liest()) { <p class="hinweis" role="status">Die KI liest die Meldung. Das kann eine Minute dauern.</p> }
      </details>

      @if (arbeit() === 'pruefen' && !liest()) {
        <p class="hinweis" role="status">Die Datei wird geprüft. Bei vielen Zeilen dauert das einige Sekunden.</p>
      }

      @if (fehler(); as f) { <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div> }

      @if (gelesen(); as g) {
        @if (g.herkunft && !fertig()) {
          <p class="hinweis" role="status">Das ist die Meldedatei von „{{ g.herkunft }}“. Lesen Sie sie besser oben unter „Welche Meisterschaften haben schon gemeldet?“ ein, dann erkennt Apollon später eine berichtigte Datei.</p>
        }
        @if (g.fehlt) { <p class="hinweis" role="status">{{ g.fehlt }}</p> }
        @if (!fertig()) {
          <details class="zuordnung" [open]="!!g.fehlt">
            <summary>Stimmen die Spalten?</summary>
            <p class="leise">Die Spaltennamen stehen in Zeile {{ g.kopfzeile }} der Datei.</p>
            <div class="spalten">
              @for (s of g.spaltenNamen; track s.schluessel) {
                <label>{{ s.name }}
                  <select [disabled]="beschaeftigt()" (change)="spalteWaehlen(s.schluessel, $any($event.target).value)">
                    <option value="" [selected]="g.spalten[s.schluessel] === undefined">keine</option>
                    @for (k of g.kopf; track $index) {
                      <option [value]="$index" [selected]="g.spalten[s.schluessel] === $index">{{ k || ('Spalte ' + ($index + 1)) }}</option>
                    }
                  </select>
                </label>
              }
            </div>
          </details>
          @if (g.zweistellig) {
            <div class="hinweis">
              <p>Manche Geburtsjahre haben nur zwei Ziffern. {{ g.zweistellig }}. Stimmt das?</p>
              <label class="haken"><input type="checkbox" [checked]="zweistellig()" (change)="jahreBestaetigen($any($event.target).checked)" /> Ja, die Jahre so übernehmen</label>
            </div>
          }
        }
      }

      @if (vorschau().length) {
        <p>
          <strong>{{ anzahlOk() }}</strong> {{ anzahlOk() === 1 ? 'wird' : 'werden' }} angelegt.
          @if (vorschau().length - anzahlOk()) { {{ vorschau().length - anzahlOk() === 1 ? 'Eine Zeile wird' : vorschau().length - anzahlOk() + ' Zeilen werden' }} übersprungen. }
        </p>
        <div class="tabelle-rahmen">
          <table class="tabelle">
            <thead><tr><th>Zeile</th><th>Name</th><th>Klasse</th><th>Was passiert?</th></tr></thead>
            <tbody>
              @for (z of vorschau(); track z.zeile) {
                <tr [class.zeile-fehler]="z.status !== 'OK'">
                  <td>{{ z.zeile }}</td>
                  <td>{{ z.name }} @if (z.stamm) { <br /><small class="leise">aus dem Schützenstamm</small> }</td>
                  <td>{{ z.klasse }}</td>
                  <td>{{ z.status === 'OK' ? (fertig() ? 'angelegt' : 'wird angelegt') : z.meldung }}@if (z.status === 'OK' && z.meldung) { <br /><span class="hinweistext">{{ z.meldung }}</span> }</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        @if (!fertig()) {
          <button type="button" class="knopf haupt" [disabled]="!anzahlOk() || beschaeftigt()" (click)="anlegen()">
            {{ anzahlOk() }} Teilnehmer anlegen
          </button>
          @if (arbeit() === 'anlegen') {
            <p class="hinweis" role="status">Die Teilnehmer werden angelegt. Bei vielen Zeilen dauert das einige Sekunden.</p>
          }
        }
      }
    </div>
  `,
  styles: `
    .spalten { display: grid; grid-template-columns: repeat(auto-fill, minmax(11rem, 1fr)); gap: 0.75rem; }
  `,
})
export class DateiImport implements OnInit {
  private readonly api = inject(TeilnehmerApi);
  private readonly ki = inject(KiApi);

  readonly turnier = input.required<number>();
  readonly angelegt = output<void>();

  protected readonly dateiname = signal<string | null>(null);
  protected readonly vorschau = computed<ImportZeile[]>(() => this.gelesen()?.zeilen ?? []);
  protected readonly fehler = signal<string | null>(null);
  protected readonly fertig = signal(false);
  /** Was gerade läuft. Bei 500 Zeilen dauert es einige Sekunden (14 M22 Fund P12). */
  protected readonly arbeit = signal<'pruefen' | 'anlegen' | null>(null);
  protected readonly beschaeftigt = computed(() => this.arbeit() !== null);
  protected readonly anzahlOk = computed(() => this.vorschau().filter((z) => z.status === 'OK').length);
  private readonly kiStatus = signal<KiStatus | null>(null);
  protected readonly gesperrt = computed(() => kiGesperrt(this.kiStatus()));
  protected readonly liest = signal(false);
  protected readonly gelesen = signal<DateiImportErgebnis | null>(null);
  protected readonly zweistellig = signal(false);
  private datei: File | null = null;
  private spalten: Record<string, number> = {};

  async ngOnInit(): Promise<void> {
    try {
      this.kiStatus.set(await firstValueFrom(this.ki.status()));
    } catch {
      this.kiStatus.set(KI_STATUS_FEHLT);
    }
  }

  protected async gewaehlt(ev: Event): Promise<void> {
    const input = ev.target as HTMLInputElement;
    const datei = input.files?.[0];
    // So lässt sich dieselbe Datei nach einer Korrektur noch einmal wählen
    input.value = '';
    if (!datei) return;
    this.neu(datei.name);
    this.datei = datei;
    await this.lesen(true);
  }

  protected async spalteWaehlen(schluessel: string, wert: string): Promise<void> {
    this.spalten = { ...this.gelesen()?.spalten };
    if (wert === '') delete this.spalten[schluessel];
    else this.spalten[schluessel] = Number(wert);
    await this.lesen(true);
  }

  protected async jahreBestaetigen(ja: boolean): Promise<void> {
    this.zweistellig.set(ja);
    await this.lesen(true);
  }

  private async lesen(nurPruefen: boolean): Promise<boolean> {
    if (!this.datei) return false;
    this.arbeit.set(nurPruefen ? 'pruefen' : 'anlegen');
    this.fehler.set(null);
    try {
      this.gelesen.set(await firstValueFrom(this.api.importieren(this.turnier(), this.datei, this.spalten, this.zweistellig(), nurPruefen)));
      return true;
    } catch (e) {
      this.fehler.set(fehlertext(e));
      return false;
    } finally {
      this.arbeit.set(null);
    }
  }

  protected async kiDatei(ev: Event): Promise<void> {
    const input = ev.target as HTMLInputElement;
    const datei = input.files?.[0];
    input.value = '';
    if (datei) await this.kiLesen(datei, null, datei.name);
  }

  protected async kiText(text: string): Promise<void> {
    if (!text.trim()) {
      this.fehler.set('Bitte zuerst den Text der E-Mail einfügen.');
      return;
    }
    await this.kiLesen(null, text, 'E-Mail');
  }

  /** Die Meldung enthält Namen und Geburtsdaten, darum erst fragen (07 I1). */
  private async kiLesen(datei: File | null, text: string | null, name: string): Promise<void> {
    const st = await frischerStatus(this.ki, this.kiStatus);
    if (!confirm(zustimmungsfrage('Namen und Geburtsdaten', st))) return;
    this.neu(name);
    this.liest.set(true);
    try {
      const g = await firstValueFrom(this.ki.meldung(this.turnier(), datei, text, st?.anbieter));
      // Die gelesenen Zeilen laufen als CSV durch dieselbe Vorschau wie eine Datei
      this.datei = new File([g.csv], 'ki-meldung.csv', { type: 'text/csv' });
      await this.lesen(true);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    } finally {
      this.liest.set(false);
    }
  }

  private neu(name: string): void {
    this.dateiname.set(name);
    this.fehler.set(null);
    this.fertig.set(false);
    this.gelesen.set(null);
    this.zweistellig.set(false);
    this.spalten = {};
    this.datei = null;
  }

  protected async anlegen(): Promise<void> {
    if (await this.lesen(false)) {
      this.fertig.set(true);
      this.angelegt.emit();
    }
  }
}
