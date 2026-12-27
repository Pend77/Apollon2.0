import { ChangeDetectionStrategy, Component, computed, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { fehlertext } from '../../api/turnier-api';
import { istDublette, TeilnehmerApi, TeilnehmerListe } from '../../api/teilnehmer-api';

interface Zeile {
  vorname: string;
  nachname: string;
  geburtsdatum: string;
  passnummer: string;
  geschlecht: 'MAENNLICH' | 'WEIBLICH' | null;
}

const LEER: Zeile = { vorname: '', nachname: '', geburtsdatum: '', passnummer: '', geschlecht: null };

/**
 * Mannschaft mit neuen Schützen in einem Schritt anmelden (07 H2, 04 Nr. 69). Bogen und Geschlecht kommen aus der Klasse.
 * Geht etwas nicht, legt der Server niemanden an.
 */
@Component({
  selector: 'app-mannschaft-anmelden',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <button type="button" class="knopf haupt" (click)="oeffnen()">Mannschaft anmelden</button>
    @if (meldung(); as m) { <p class="hinweis erfolg" role="status">{{ m }}</p> }
    @if (offen()) {
      <div class="dialog-hintergrund"></div>
      <section class="dialog breit" role="dialog" aria-modal="true" aria-labelledby="anmelden-titel" (keydown.escape)="schliessen()">
        <h2 id="anmelden-titel">Wer schießt in der Mannschaft?</h2>
        <div class="formular breit">
          <div class="zweispaltig">
            <label class="feld"><span>Für welchen Verein?</span>
              <input type="text" list="anmelden-vereine" autocomplete="off" [value]="verein()" (input)="vereinTippen(text($event))" />
              <datalist id="anmelden-vereine">@for (v of vereine(); track v) { <option [value]="v"></option> }</datalist>
            </label>
            <label class="feld"><span>Wie heißt die Mannschaft? <small>leer = wie der Verein</small></span>
              <input type="text" [value]="name()" (input)="name.set(text($event))" />
            </label>
          </div>
          <div class="zweispaltig">
            <label class="feld"><span>In welcher Klasse?</span>
              <select (change)="klasse.set(+text($event) || null)">
                <option value="" [selected]="!klasse()">Bitte wählen</option>
                @for (k of liste().klassen; track k.nummer) { <option [value]="k.nummer" [selected]="k.nummer === klasse()">{{ k.name }}</option> }
              </select>
            </label>
            @if (liste().durchgaenge > 1) {
              <label class="feld"><span>In welcher Startgruppe?</span>
                <select (change)="startgruppe.set(+text($event) || null)">
                  <option value="" [selected]="!startgruppe()">wie die Klasse</option>
                  @for (n of gruppen(); track n) { <option [value]="n" [selected]="n === startgruppe()">{{ n }}. Startgruppe</option> }
                </select>
              </label>
            }
          </div>
          @for (z of zeilen(); track $index) {
            <fieldset class="anmelde-zeile">
              <legend>{{ $index + 1 }}. Schütze @if ($index >= 3) { <small>freiwillig</small> }</legend>
              <input type="text" placeholder="Vorname" [attr.aria-label]="'Vorname ' + ($index + 1)" [value]="z.vorname" (input)="setze($index, { vorname: text($event) })" />
              <input type="text" placeholder="Nachname" [attr.aria-label]="'Nachname ' + ($index + 1)" [value]="z.nachname" (input)="setze($index, { nachname: text($event) })" />
              <input type="date" [attr.aria-label]="'Geburtsdatum ' + ($index + 1)" [value]="z.geburtsdatum" (input)="setze($index, { geburtsdatum: text($event) })" />
              @if (liste().meisterschaft) {
                <input type="text" placeholder="Passnummer" [attr.aria-label]="'Passnummer ' + ($index + 1)" [value]="z.passnummer" (input)="setze($index, { passnummer: text($event) })" />
              }
              @if (gemischt()) {
                <select [attr.aria-label]="'Geschlecht ' + ($index + 1)" (change)="setze($index, { geschlecht: $any(text($event)) || null })">
                  <option value="" [selected]="!z.geschlecht">Geschlecht</option>
                  <option value="WEIBLICH" [selected]="z.geschlecht === 'WEIBLICH'">weiblich</option>
                  <option value="MAENNLICH" [selected]="z.geschlecht === 'MAENNLICH'">männlich</option>
                </select>
              }
            </fieldset>
          }
          @if (fehler(); as f) { <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div> }
          <div class="knopfreihe">
            <button type="button" class="knopf zweitrangig" (click)="schliessen()">Abbrechen</button>
            <button type="button" class="knopf haupt" [disabled]="laeuft()" (click)="anmelden()">Mannschaft anmelden</button>
          </div>
        </div>
      </section>
    }
  `,
  styles: `
    .dialog.breit { width: min(860px, calc(100vw - 2rem)); }
    .anmelde-zeile { display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 0.6rem; border: 0; padding: 0; margin: 0; }
    .anmelde-zeile legend { padding: 0 0 0.3rem; }
  `,
})
export class MannschaftAnmelden {
  private readonly api = inject(TeilnehmerApi);

  readonly turnier = input.required<number>();
  readonly liste = input.required<TeilnehmerListe>();
  readonly angemeldet = output<void>();

  protected readonly offen = signal(false);
  protected readonly verein = signal('');
  protected readonly vereine = signal<string[]>([]);
  protected readonly name = signal('');
  protected readonly klasse = signal<number | null>(null);
  protected readonly startgruppe = signal<number | null>(null);
  protected readonly zeilen = signal<Zeile[]>([]);
  protected readonly fehler = signal<string | null>(null);
  protected readonly meldung = signal<string | null>(null);
  protected readonly laeuft = signal(false);

  protected readonly gruppen = computed(() => Array.from({ length: this.liste().durchgaenge }, (_, i) => i + 1));
  protected readonly gemischt = computed(() => !!this.liste().klassen.find((k) => k.nummer === this.klasse())?.gemischt);

  protected text(ev: Event): string {
    return (ev.target as HTMLInputElement | HTMLSelectElement).value;
  }

  /** Klasse und Startgruppe bleiben stehen, das hilft beim Eingeben mehrerer Mannschaften. */
  protected oeffnen(): void {
    // Nach Sportordnung sind es genau 3 Schützen (SpO 0.7.2.2), sonst bis zu 4
    this.zeilen.set(Array.from({ length: this.liste().mannschaftsregel === 'SPO' ? 3 : 4 }, () => ({ ...LEER })));
    this.name.set('');
    this.verein.set('');
    this.fehler.set(null);
    this.meldung.set(null);
    this.offen.set(true);
  }

  protected schliessen(): void {
    if (this.zeilen().some((z) => z.vorname || z.nachname) && !confirm('Sollen die eingegebenen Schützen verworfen werden?')) return;
    this.offen.set(false);
  }

  protected setze(i: number, teil: Partial<Zeile>): void {
    this.zeilen.update((l) => l.map((z, n) => (n === i ? { ...z, ...teil } : z)));
  }

  protected async vereinTippen(t: string): Promise<void> {
    this.verein.set(t);
    if (t.trim().length < 2) return;
    try {
      this.vereine.set(await firstValueFrom(this.api.vereine(t)));
    } catch {
      this.vereine.set([]);
    }
  }

  protected async anmelden(trotzDublette = false): Promise<void> {
    this.fehler.set(null);
    this.laeuft.set(true);
    try {
      const m = await firstValueFrom(this.api.mannschaftAnmelden(this.turnier(), {
        name: this.name(), verein: this.verein(), klasseNummer: this.klasse(), startgruppe: this.startgruppe(),
        schuetzen: this.zeilen().filter((z) => z.vorname.trim() || z.nachname.trim()).map((z) => ({
          vorname: z.vorname, nachname: z.nachname, geburtsdatum: z.geburtsdatum || null, passnummer: z.passnummer || null,
          geschlecht: z.geschlecht,
        })),
      }, trotzDublette));
      this.offen.set(false);
      this.meldung.set(`Die Mannschaft ${m.name} ist angemeldet: ${m.namen.join(', ')}.`);
      this.angemeldet.emit();
    } catch (e) {
      if (istDublette(e) && !trotzDublette && confirm(`${fehlertext(e)}\n\nTrotzdem noch einmal anlegen?`)) {
        await this.anmelden(true);
        return;
      }
      this.fehler.set(fehlertext(e));
    } finally {
      this.laeuft.set(false);
    }
  }
}
