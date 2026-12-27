import { ChangeDetectionStrategy, Component, ElementRef, computed, inject, input, output, signal, viewChild } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { fehlertext } from '../../api/turnier-api';
import {
  AUFLAGE_TEXT,
  BogenWahl,
  Geschlecht,
  istDublette,
  Klassenvorschlag,
  KlassenZaehler,
  TeilnehmerApi,
  Weitermeldungswunsch,
} from '../../api/teilnehmer-api';
import { Info } from '../shared/info';

/** W2 Einstieg 3: einen Schützen neu eingeben. Die Klasse schlägt der Server vor. */
@Component({
  selector: 'app-neu-eingeben',
  imports: [Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form class="formular breit" (submit)="$event.preventDefault(); anlegen()">
      <div class="zweispaltig">
        <label class="feld">
          <span>Vorname</span>
          <input #vornameFeld type="text" [value]="vorname()" (input)="vorname.set(text($event))" autocomplete="off" />
        </label>
        <label class="feld">
          <span>Nachname</span>
          <input type="text" [value]="nachname()" (input)="nachname.set(text($event))" autocomplete="off" />
        </label>
      </div>
      <label class="feld">
        <span>Verein</span>
        <input type="text" list="vereinsliste" [value]="verein()" (input)="vereinTippen(text($event))" autocomplete="off" />
        <datalist id="vereinsliste">
          @for (v of vereine(); track v) { <option [value]="v"></option> }
        </datalist>
      </label>
      <div class="feld">
        <span>Bogen</span>
        <div class="auswahlknoepfe">
          @for (b of boegen(); track b.wert) {
            <button type="button" [class.an]="bogen() === b.wert" (click)="bogenWahl.set(b.wert); vorschlagHolen()">{{ b.text }}</button>
          }
        </div>
      </div>
      <div class="zweispaltig">
        <div class="feld">
          <span>Geschlecht</span>
          <div class="umschalter">
            <button type="button" [class.an]="geschlecht() === 'MAENNLICH'" (click)="geschlecht.set('MAENNLICH'); vorschlagHolen()">männlich</button>
            <button type="button" [class.an]="geschlecht() === 'WEIBLICH'" (click)="geschlecht.set('WEIBLICH'); vorschlagHolen()">weiblich</button>
          </div>
        </div>
        <label class="feld">
          <span>Geburtsdatum @if (!meisterschaft()) { <small>(freiwillig)</small> }
            <app-info text="Aus dem Geburtsdatum ermittelt Apollon die Altersklasse. Das Sportjahr beginnt im Oktober." />
          </span>
          <input type="date" [value]="geburtsdatum()" (change)="geburtsdatum.set(text($event)); vorschlagHolen()" />
        </label>
      </div>
      <div class="zweispaltig">
        <label class="feld">
          <span>Passnummer <small>(freiwillig)</small></span>
          <input type="text" [value]="passnummer()" (input)="passnummer.set(text($event))" autocomplete="off" />
        </label>
        @if (durchgaenge() > 1) {
          <label class="feld">
            <span>In welcher Startgruppe?</span>
            <select (change)="durchgang.set(+text($event) || null)">
              <option value="" [selected]="durchgang() === null">wie die Klasse</option>
              @for (n of durchgangNummern(); track n) {
                <option [value]="n" [selected]="durchgang() === n">{{ n }}. Startgruppe</option>
              }
            </select>
          </label>
        }
      </div>

      <div class="feld">
        <span>Klasse</span>
        @if (vorschlag(); as v) {
          @if (v.hinweis) { <p class="hinweis warnung">{{ v.hinweis }}</p> }
        }
        <select (change)="klasseNummer.set(+text($event) || null)">
          <option value="" [selected]="klasseNummer() === null">
            {{ vorschlag()?.klasseName ? 'Vorschlag: ' + vorschlag()!.klasseName : 'Bitte Bogen und Geschlecht wählen' }}
          </option>
          @for (k of klassen(); track k.nummer) {
            <option [value]="k.nummer" [selected]="klasseNummer() === k.nummer">{{ k.name }}</option>
          }
        </select>
      </div>

      @if ((vorschlag()?.auflagen?.length ?? 0) > 1) {
        <div class="feld">
          <span>Welche Auflage?</span>
          <div class="umschalter">
            @for (a of vorschlag()!.auflagen; track a; let erste = $first) {
              <button type="button" [class.an]="(auflage() ?? vorschlag()!.auflagen[0]) === a" (click)="auflage.set(a)">
                {{ auflageText[a] ?? a }}
              </button>
            }
          </div>
        </div>
      }

      @if (weitermeldungFragen()) {
        <div class="feld">
          <span>Möchte die Person bei Qualifikation weitergemeldet werden?</span>
          <div class="umschalter">
            <button type="button" [class.an]="weitermeldung() === 'JA'" (click)="weitermeldung.set('JA')">Ja</button>
            <button type="button" [class.an]="weitermeldung() === 'NEIN'" (click)="weitermeldung.set('NEIN')">Nein, verzichtet</button>
          </div>
        </div>
      }

      @if (fehler(); as f) { <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div> }
      @if (meldung(); as m) { <p class="hinweis erfolg" role="status">{{ m }}</p> }

      <button type="submit" class="knopf haupt" [disabled]="beschaeftigt()">Teilnehmer anlegen</button>
    </form>
  `,
})
export class NeuEingeben {
  private readonly api = inject(TeilnehmerApi);

  readonly turnier = input.required<number>();
  readonly klassen = input.required<KlassenZaehler[]>();
  readonly boegen = input.required<BogenWahl[]>();
  readonly durchgaenge = input(1);
  readonly meisterschaft = input(false);
  /** Nur bei Meisterschaften mit Weitermeldung (07 E1). */
  readonly weitermeldungFragen = input(false);
  readonly angelegt = output<void>();

  private readonly vornameFeld = viewChild<ElementRef<HTMLInputElement>>('vornameFeld');

  protected readonly vorname = signal('');
  protected readonly nachname = signal('');
  protected readonly verein = signal('');
  protected readonly bogenWahl = signal<string | null>(null);
  /** Ohne Wahl der erste Bogen des Turniers. */
  protected readonly bogen = computed(() => this.bogenWahl() ?? this.boegen()[0]?.wert ?? '');
  protected readonly geschlecht = signal<Geschlecht | null>(null);
  protected readonly geburtsdatum = signal('');
  protected readonly passnummer = signal('');
  /** null = der Durchgang, in dem die Klasse schießt */
  protected readonly durchgang = signal<number | null>(null);
  protected readonly klasseNummer = signal<number | null>(null);
  protected readonly vorschlag = signal<Klassenvorschlag | null>(null);
  protected readonly vereine = signal<string[]>([]);
  /** null = Vorschlag (erste wählbare Auflage). */
  protected readonly auflage = signal<string | null>(null);
  protected readonly auflageText = AUFLAGE_TEXT;
  /** Vorschlag Ja (07 E1 Punkt 1). */
  protected readonly weitermeldung = signal<Weitermeldungswunsch>('JA');
  protected readonly fehler = signal<string | null>(null);
  protected readonly meldung = signal<string | null>(null);
  protected readonly beschaeftigt = signal(false);

  protected durchgangNummern(): number[] {
    return Array.from({ length: this.durchgaenge() }, (_, i) => i + 1);
  }

  protected text(ev: Event): string {
    return (ev.target as HTMLInputElement).value;
  }

  protected async vereinTippen(v: string): Promise<void> {
    this.verein.set(v);
    if (v.length >= 2) this.vereine.set(await firstValueFrom(this.api.vereine(v)).catch(() => []));
  }

  protected async vorschlagHolen(): Promise<void> {
    const g = this.geschlecht();
    if (!g) return;
    this.klasseNummer.set(null);
    this.auflage.set(null);
    try {
      this.vorschlag.set(await firstValueFrom(
        this.api.klassenvorschlag(this.turnier(), this.bogen(), g, this.geburtsdatum() || null)));
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected async anlegen(trotzDublette = false): Promise<void> {
    this.fehler.set(null);
    this.meldung.set(null);
    if (!this.vorname().trim() || !this.nachname().trim()) {
      this.fehler.set('Wie heißt der Schütze mit Vor- und Nachnamen?');
      return;
    }
    if (!this.geschlecht()) {
      this.fehler.set('Ist der Schütze männlich oder weiblich?');
      return;
    }
    this.beschaeftigt.set(true);
    try {
      const t = await firstValueFrom(this.api.anlegen(this.turnier(), {
        vorname: this.vorname(),
        nachname: this.nachname(),
        verein: this.verein() || null,
        bogen: this.bogen(),
        geschlecht: this.geschlecht(),
        geburtsdatum: this.geburtsdatum() || null,
        passnummer: this.passnummer() || null,
        klasseNummer: this.klasseNummer(),
        durchgang: this.durchgang(),
        auflage: this.auflage(),
        weitermeldung: this.weitermeldungFragen() ? this.weitermeldung() : null,
      }, trotzDublette));
      this.meldung.set(`${t.vorname} ${t.nachname} ist angelegt (${t.klasse}${t.auflage ? ', ' + t.auflage : ''}, ${t.durchgang}. Startgruppe).`);
      // Verein, Bogen und Durchgang bleiben stehen, das beschleunigt Vereinslisten
      this.vorname.set('');
      this.nachname.set('');
      this.geburtsdatum.set('');
      this.passnummer.set('');
      this.geschlecht.set(null);
      this.klasseNummer.set(null);
      this.vorschlag.set(null);
      this.weitermeldung.set('JA');
      this.angelegt.emit();
      this.vornameFeld()?.nativeElement.focus();
    } catch (e) {
      if (istDublette(e) && !trotzDublette && confirm(`${fehlertext(e)}\n\nTrotzdem noch einmal anlegen?`)) {
        await this.anlegen(true);
        return;
      }
      this.fehler.set(fehlertext(e));
    } finally {
      this.beschaeftigt.set(false);
    }
  }
}
