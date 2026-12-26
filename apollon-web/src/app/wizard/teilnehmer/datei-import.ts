import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { KiApi, KiStatus } from '../../api/ki-api';
import { fehlertext } from '../../api/turnier-api';
import { ImportZeile, TeilnehmerApi } from '../../api/teilnehmer-api';
import { KI_STATUS_FEHLT, frischerStatus, kiGesperrt, zustimmungsfrage } from '../../shared/ki';
import { Info } from '../shared/info';

/** Liest die Datei als UTF-8, sonst als Windows-Zeichensatz (Excel speichert CSV meist so). */
export function dateiText(bytes: ArrayBuffer): string {
  try {
    return new TextDecoder('utf-8', { fatal: true }).decode(bytes).replace(/^﻿/, '');
  } catch {
    return new TextDecoder('windows-1252').decode(bytes);
  }
}

/**
 * W2 Einstieg 2: Teilnehmerliste aus einer CSV-Datei. Erst Vorschau, dann anlegen. Meldungen als PDF, Foto, Excel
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
        <app-info text="In Excel über Datei, Speichern unter, CSV (Trennzeichen-getrennt) speichern. Die erste Zeile enthält die Spaltennamen. Bogen als R, C, B oder L, Geschlecht als m oder w." />
      </p>
      <label class="knopf zweitrangig datei">
        Datei auswählen
        <input type="file" accept=".csv,.txt" (change)="gewaehlt($event)" />
      </label>
      @if (dateiname()) { <p class="leise">{{ dateiname() }}</p> }

      <details class="ki-meldung">
        <summary>Kam die Meldung als PDF, Foto, Excel oder E-Mail?</summary>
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

      @if (fehler(); as f) { <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div> }

      @if (vorschau().length) {
        <p>
          <strong>{{ anzahlOk() }}</strong> werden angelegt.
          @if (vorschau().length - anzahlOk()) { {{ vorschau().length - anzahlOk() }} Zeilen werden übersprungen. }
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
                  <td>{{ z.status === 'OK' ? (fertig() ? 'angelegt' : 'wird angelegt') : z.meldung }}</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        @if (!fertig()) {
          <button type="button" class="knopf haupt" [disabled]="!anzahlOk() || beschaeftigt()" (click)="anlegen()">
            {{ anzahlOk() }} Teilnehmer anlegen
          </button>
        }
      }
    </div>
  `,
})
export class DateiImport implements OnInit {
  private readonly api = inject(TeilnehmerApi);
  private readonly ki = inject(KiApi);

  readonly turnier = input.required<number>();
  readonly angelegt = output<void>();

  protected readonly dateiname = signal<string | null>(null);
  protected readonly vorschau = signal<ImportZeile[]>([]);
  protected readonly fehler = signal<string | null>(null);
  protected readonly fertig = signal(false);
  protected readonly beschaeftigt = signal(false);
  protected readonly anzahlOk = computed(() => this.vorschau().filter((z) => z.status === 'OK').length);
  private readonly kiStatus = signal<KiStatus | null>(null);
  protected readonly gesperrt = computed(() => kiGesperrt(this.kiStatus()));
  protected readonly liest = signal(false);
  private text = '';

  async ngOnInit(): Promise<void> {
    try {
      this.kiStatus.set(await firstValueFrom(this.ki.status()));
    } catch {
      this.kiStatus.set(KI_STATUS_FEHLT);
    }
  }

  protected async gewaehlt(ev: Event): Promise<void> {
    const datei = (ev.target as HTMLInputElement).files?.[0];
    if (!datei) return;
    this.neu(datei.name);
    try {
      this.text = dateiText(await datei.arrayBuffer());
      this.vorschau.set(await firstValueFrom(this.api.importieren(this.turnier(), this.text, true)));
    } catch (e) {
      this.fehler.set(fehlertext(e));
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
      this.text = g.csv;
      this.vorschau.set(g.vorschau);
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
    this.vorschau.set([]);
  }

  protected async anlegen(): Promise<void> {
    this.beschaeftigt.set(true);
    try {
      this.vorschau.set(await firstValueFrom(this.api.importieren(this.turnier(), this.text, false)));
      this.fertig.set(true);
      this.angelegt.emit();
    } catch (e) {
      this.fehler.set(fehlertext(e));
    } finally {
      this.beschaeftigt.set(false);
    }
  }
}
