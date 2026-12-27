import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Herkunft, MeldeketteApi, MeldungArt, MeldungVorschau, MeldungZeile, MeldungenUebersicht } from '../../api/meldekette-api';
import { fehlertext } from '../../api/turnier-api';
import { Info } from '../shared/info';

const GRUPPEN: { art: MeldungArt; titel: string; haken: string }[] = [
  { art: 'DOPPELT', titel: 'Zweimal gemeldet. Welche Meldung gilt?', haken: 'Meldung aus dieser Datei nehmen' },
  { art: 'NEU', titel: 'Neu', haken: 'aufnehmen' },
  { art: 'GEAENDERT', titel: 'Geändert', haken: 'übernehmen' },
  { art: 'VON_HAND', titel: 'Von Hand geändert. Soll die Datei gelten?', haken: 'Datei nehmen' },
  { art: 'ENTFAELLT', titel: 'Fällt weg. Soll der Teilnehmer gelöscht werden?', haken: 'löschen' },
  { art: 'FEHLER', titel: 'Lässt sich nicht einlesen', haken: '' },
];

/** Was der Knopf tut, in Worten. */
export function uebernahmeText(zeilen: MeldungZeile[], gewaehlt: ReadonlySet<string>): string {
  const n = zeilen.filter((z) => gewaehlt.has(z.id)).length;
  if (!n) return 'Datei als gelesen merken, nichts ändern';
  return n === 1 ? '1 Änderung übernehmen' : `${n} Änderungen übernehmen`;
}

/** Rückfrage, bevor eine Herkunft mit ihren Schützen verschwindet. */
export function entfernenFrage(h: Herkunft): string {
  const n = h.gemeldet - h.woanders;
  const wer = n === 1 ? '1 Schütze wird' : `${n} Schützen werden`;
  return `Die Meldungen von „${h.name}“ entfernen? ${wer} aus dem Turnier gelöscht. Wer auch woanders gemeldet ist oder schon ein Ergebnis hat, bleibt.`;
}

/**
 * W2 „Meldungen der unteren Meisterschaften“ (14 Aufgabe M9). Nur bei Meisterschaften über der Vereinsebene. Erneutes
 * Einlesen zeigt nur den Unterschied, das Büro hakt an, was gelten soll.
 */
@Component({
  selector: 'app-untere-meldungen',
  imports: [DatePipe, Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (stand()?.aktiv) {
      <section class="karte">
        <h2>Welche Meisterschaften haben schon gemeldet?
          <app-info text="Die untere Meisterschaft lädt ihre Meldedatei in der Station Abschluss herunter. Hier lesen Sie die Dateien aller Kreise oder Bezirke nacheinander ein. Kommt später eine berichtigte Datei, zeigt Apollon nur den Unterschied." />
        </h2>
        @if (stand()!.herkuenfte.length) {
          <div class="tabelle-rahmen">
            <table class="tabelle">
              <thead><tr><th>Herkunft</th><th>Stand der Datei</th><th class="zahl">Gemeldet</th><th class="zahl">Davon nicht gestartet</th><th></th></tr></thead>
              <tbody>
                @for (h of stand()!.herkuenfte; track h.id) {
                  <tr>
                    <td>{{ h.name }}
                      @if (h.woanders) { <br /><small class="leise">bei {{ h.woanders }} gilt die Meldung einer anderen Meisterschaft</small> }
                    </td>
                    <td>@if (h.stand) { {{ h.stand | date: 'dd.MM.yyyy, HH:mm' }} } @else { <span class="leise">eingelesen {{ h.eingelesenAm | date: 'dd.MM.yyyy, HH:mm' }}</span> }</td>
                    <td class="zahl">{{ h.gemeldet }}</td>
                    <td class="zahl">{{ h.nichtGestartet }}</td>
                    <td>
                      <div class="knopfreihe">
                        <label class="knopf zweitrangig klein datei">Neue Datei einlesen
                          <input type="file" accept=".csv,.txt,.xlsx,.xls" [disabled]="arbeitet()" (change)="gewaehlt($event, h.name)" />
                        </label>
                        <button type="button" class="knopf link gefahr" [disabled]="arbeitet()" (click)="entfernen(h)">Entfernen</button>
                      </div>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        } @else {
          <p class="leise">Noch keine Meldedatei eingelesen.</p>
        }
        <label class="knopf zweitrangig datei">Meldedatei einer weiteren Meisterschaft einlesen
          <input type="file" accept=".csv,.txt,.xlsx,.xls" [disabled]="arbeitet()" (change)="gewaehlt($event, null)" />
        </label>

        @if (arbeitet()) { <p class="hinweis" role="status">Einen Moment, die Meldungen werden verglichen.</p> }
        @if (fehler(); as f) { <p class="hinweis fehler" role="alert">{{ f }}</p> }
        @if (fertig(); as f) { <p class="hinweis" role="status">{{ f }}</p> }

        @if (vorschau(); as v) {
          <div class="vorschau">
            <h3>Was ändert sich mit {{ dateiname() }}?</h3>
            @if (!v.bekannt) {
              <label class="feld">
                <span>Von welcher Meisterschaft kommt diese Datei?</span>
                <input type="text" [value]="herkunft()" (change)="herkunftAendern($any($event.target).value)" maxlength="200" />
              </label>
            }
            @if (v.aelter) { <p class="hinweis warnung">{{ v.aelter }}</p> }
            @if (v.zweistellig) {
              <label class="haken"><input type="checkbox" [checked]="zweistellig()" (change)="jahre($any($event.target).checked)" />
                Manche Geburtsjahre haben nur zwei Ziffern. {{ v.zweistellig }}. Stimmt das?</label>
            }
            @if (v.gleich) { <p class="leise">{{ v.gleich === 1 ? '1 Schütze ist' : v.gleich + ' Schützen sind' }} unverändert.</p> }
            @for (g of gruppen(); track g.art) {
              <h4>{{ g.titel }} <small class="leise">{{ g.zeilen.length }}</small></h4>
              <div class="tabelle-rahmen">
                <table class="tabelle">
                  <thead><tr><th>Schütze</th><th>Klasse</th>@if (g.art !== 'NEU' && g.art !== 'FEHLER') {<th>Vorher</th>}@if (g.art !== 'FEHLER') {<th>Nachher</th><th></th>}</tr></thead>
                  <tbody>
                    @for (z of g.zeilen; track z.id) {
                      <tr>
                        <td>{{ z.name }} @if (z.hinweis) { <br /><span class="hinweistext">{{ z.hinweis }}</span> }</td>
                        <td>{{ z.klasse }}</td>
                        @if (g.art !== 'NEU' && g.art !== 'FEHLER') { <td>{{ z.vorher }}</td> }
                        @if (g.art !== 'FEHLER') {
                          <td>{{ z.nachher }}</td>
                          <td>
                            @if (z.waehlbar) {
                              <label class="haken"><input type="checkbox" [checked]="wahl().has(z.id)" (change)="umschalten(z.id)"
                                     [attr.aria-label]="z.name + ': ' + g.haken" /> {{ g.haken }}</label>
                            }
                          </td>
                        }
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            }
            @if (!v.zeilen.length) { <p>In der Datei steht nichts Neues.</p> }
            <div class="knopfreihe">
              <button type="button" class="knopf haupt" [disabled]="arbeitet() || !herkunft().trim()" (click)="uebernehmen()">{{ knopf() }}</button>
              <button type="button" class="knopf link" (click)="vorschau.set(null)">Abbrechen</button>
            </div>
          </div>
        }
      </section>
    }
  `,
  styles: `
    .vorschau { margin-top: 1.25rem; border-top: 1px solid var(--linie, #d5dbe3); padding-top: 0.75rem; }
    h4 { margin: 1rem 0 0.25rem; }
  `,
})
export class UntereMeldungen {
  private readonly api = inject(MeldeketteApi);

  readonly turnier = input.required<number>();
  readonly geaendert = output<void>();

  protected readonly stand = signal<MeldungenUebersicht | null>(null);
  protected readonly vorschau = signal<MeldungVorschau | null>(null);
  protected readonly wahl = signal<ReadonlySet<string>>(new Set());
  protected readonly herkunft = signal('');
  protected readonly dateiname = signal('');
  protected readonly zweistellig = signal(false);
  protected readonly fehler = signal<string | null>(null);
  protected readonly fertig = signal<string | null>(null);
  protected readonly arbeitet = signal(false);
  protected readonly gruppen = computed(() => GRUPPEN
    .map((g) => ({ ...g, zeilen: (this.vorschau()?.zeilen ?? []).filter((z) => z.art === g.art) }))
    .filter((g) => g.zeilen.length));
  protected readonly knopf = computed(() => uebernahmeText(this.vorschau()?.zeilen ?? [], this.wahl()));
  private datei: File | null = null;

  constructor() {
    effect(() => void this.laden(this.turnier()));
  }

  private async laden(t: number): Promise<void> {
    try {
      this.stand.set(await firstValueFrom(this.api.uebersicht(t)));
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected async gewaehlt(ev: Event, herkunft: string | null): Promise<void> {
    const feld = ev.target as HTMLInputElement;
    const datei = feld.files?.[0];
    feld.value = '';
    if (!datei) return;
    this.datei = datei;
    this.dateiname.set(datei.name);
    this.zweistellig.set(false);
    this.fertig.set(null);
    await this.pruefen(herkunft);
  }

  protected async herkunftAendern(name: string): Promise<void> {
    this.herkunft.set(name);
    // Heißt sie wie eine schon eingelesene, ändert sich der Vergleich
    if (name.trim()) await this.pruefen(name);
  }

  protected async jahre(ja: boolean): Promise<void> {
    this.zweistellig.set(ja);
    await this.pruefen(this.herkunft() || null);
  }

  private async pruefen(herkunft: string | null): Promise<void> {
    if (!this.datei) return;
    await this.tun(async () => {
      this.vorschau.set(null);
      const v = await firstValueFrom(this.api.pruefen(this.turnier(), this.datei!, herkunft, this.zweistellig()));
      this.herkunft.set(v.herkunft ?? '');
      this.wahl.set(new Set(v.zeilen.filter((z) => z.vorgewaehlt).map((z) => z.id)));
      this.vorschau.set(v);
    });
  }

  protected umschalten(id: string): void {
    const w = new Set(this.wahl());
    if (!w.delete(id)) w.add(id);
    this.wahl.set(w);
  }

  protected async uebernehmen(): Promise<void> {
    const v = this.vorschau();
    if (!v || !this.datei) return;
    const name = this.herkunft().trim();
    // Ohne Herkunft in der Datei kennt die Vorschau den Namen noch nicht, die Kennung gilt aber für ihn
    if (name !== (v.herkunft ?? '')) {
      await this.pruefen(name);
      return;
    }
    await this.tun(async () => {
      this.stand.set(await firstValueFrom(this.api.uebernehmen(this.turnier(), this.datei!, name, this.zweistellig(), [...this.wahl()], v.kennung)));
      this.vorschau.set(null);
      this.fertig.set(`Die Meldungen von „${name}“ sind eingelesen.`);
      this.geaendert.emit();
    });
  }

  protected async entfernen(h: Herkunft): Promise<void> {
    if (!confirm(entfernenFrage(h))) return;
    await this.tun(async () => {
      this.stand.set(await firstValueFrom(this.api.entfernen(this.turnier(), h.id)));
      this.vorschau.set(null);
      this.fertig.set(null);
      this.geaendert.emit();
    });
  }

  private async tun(arbeit: () => Promise<void>): Promise<void> {
    this.arbeitet.set(true);
    this.fehler.set(null);
    try {
      await arbeit();
    } catch (e) {
      this.fehler.set(fehlertext(e));
    } finally {
      this.arbeitet.set(false);
    }
  }
}
