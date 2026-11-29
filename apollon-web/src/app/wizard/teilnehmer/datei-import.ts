import { ChangeDetectionStrategy, Component, computed, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { fehlertext } from '../../api/turnier-api';
import { ImportZeile, TeilnehmerApi } from '../../api/teilnehmer-api';
import { Info } from '../shared/info';

/** Liest die Datei als UTF-8, sonst als Windows-Zeichensatz (Excel speichert CSV meist so). */
export function dateiText(bytes: ArrayBuffer): string {
  try {
    return new TextDecoder('utf-8', { fatal: true }).decode(bytes).replace(/^﻿/, '');
  } catch {
    return new TextDecoder('windows-1252').decode(bytes);
  }
}

/** W2 Einstieg 2: Teilnehmerliste aus einer CSV-Datei. Erst Vorschau, dann anlegen. */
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
                  <td>{{ z.name }}</td>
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
export class DateiImport {
  private readonly api = inject(TeilnehmerApi);

  readonly turnier = input.required<number>();
  readonly angelegt = output<void>();

  protected readonly dateiname = signal<string | null>(null);
  protected readonly vorschau = signal<ImportZeile[]>([]);
  protected readonly fehler = signal<string | null>(null);
  protected readonly fertig = signal(false);
  protected readonly beschaeftigt = signal(false);
  protected readonly anzahlOk = computed(() => this.vorschau().filter((z) => z.status === 'OK').length);
  private text = '';

  protected async gewaehlt(ev: Event): Promise<void> {
    const datei = (ev.target as HTMLInputElement).files?.[0];
    if (!datei) return;
    this.dateiname.set(datei.name);
    this.fehler.set(null);
    this.fertig.set(false);
    this.vorschau.set([]);
    try {
      this.text = dateiText(await datei.arrayBuffer());
      this.vorschau.set(await firstValueFrom(this.api.importieren(this.turnier(), this.text, true)));
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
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
