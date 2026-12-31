import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { KlassenZaehler, TeilnehmerApi, TeilnehmerListe, TeilnehmerZeile } from '../../api/teilnehmer-api';
import { fehlertext } from '../../api/turnier-api';

/**
 * Mixed-Teams zeigen, auf Antrag zusammenstellen und auflösen (04 Nr. 89), in Station 2 und 6. Zur Frau stehen alle
 * Männer mit gleichem Bogen und gleicher Altersklasse, die aus ihrem Verein zuerst. Verbindlich prüft der Server.
 */
@Component({
  selector: 'app-mixed-teams',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (liste()?.mixed; as m) {
      @if (m.teams.length) {
        <ul class="mannschaftsliste">
          @for (t of m.teams; track t.id) {
            <li>
              <span><strong>{{ t.name }}</strong><br />{{ t.namen.join(', ') }}<br /><span class="leise">{{ t.verein ?? 'ohne Verein' }}</span>
                @if (t.hinweis) { <br /><small>{{ t.hinweis }}</small> }</span>
              <button type="button" class="knopf zweitrangig klein" (click)="loeschen(t.id, t.name)">Auflösen</button>
            </li>
          }
        </ul>
      }
      @if (!offen()) {
        <button type="button" class="knopf zweitrangig" (click)="offen.set(true)">Mixed-Team zusammenstellen</button>
      } @else {
        <div class="formular breit">
          <label class="feld"><span>Welche Frau schießt mit?</span>
            <select (change)="frau.set(zahl($event)); mann.set(null)">
              <option value="" [selected]="!frau()">Bitte wählen</option>
              @for (x of frauen(); track x.id) { <option [value]="x.id" [selected]="x.id === frau()">{{ text(x) }}</option> }
            </select>
          </label>
          @if (frau()) {
            <label class="feld"><span>Welcher Mann schießt mit?</span>
              <select (change)="mann.set(zahl($event))">
                <option value="" [selected]="!mann()">Bitte wählen</option>
                @for (g of maenner(); track g.titel) {
                  <optgroup [label]="g.titel">
                    @for (x of g.maenner; track x.id) { <option [value]="x.id" [selected]="x.id === mann()">{{ text(x) }}</option> }
                  </optgroup>
                }
              </select>
            </label>
            @if (!maenner().length) { <p class="leise">Es ist kein Mann mit diesem Bogen und dieser Altersklasse frei.</p> }
          }
          <label class="feld"><span>Wie heißt das Team? <small>leer = Vorschlag</small></span>
            <input type="text" [value]="name()" (input)="name.set($any($event.target).value)" />
          </label>
          <div class="knopfreihe">
            <button type="button" class="knopf zweitrangig" (click)="abbrechen()">Abbrechen</button>
            <button type="button" class="knopf haupt" [disabled]="!frau() || !mann()" (click)="anlegen()">Team anlegen</button>
          </div>
        </div>
      }
      @if (fehler(); as f) { <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div> }
    }
  `,
})
export class MixedTeams {
  private readonly api = inject(TeilnehmerApi);

  readonly turnier = input.required<number>();
  /** Ändert sich dieser Wert, lädt die Liste neu. */
  readonly stand = input<unknown>();
  readonly geaendert = output<void>();

  protected readonly liste = signal<TeilnehmerListe | null>(null);
  protected readonly offen = signal(false);
  protected readonly frau = signal<number | null>(null);
  protected readonly mann = signal<number | null>(null);
  protected readonly name = signal('');
  protected readonly fehler = signal<string | null>(null);

  /** Wer noch in keinem Team steht. */
  private readonly frei = computed(() => {
    const l = this.liste();
    const fest = new Set((l?.mixed?.teams ?? []).flatMap((t) => t.mitglieder));
    return (l?.teilnehmer ?? []).filter((t) => !t.abmeldungMannschaft && !fest.has(t.id))
      .sort((a, b) => a.nachname.localeCompare(b.nachname, 'de'));
  });
  protected readonly frauen = computed(() => this.frei().filter((t) => t.geschlecht === 'WEIBLICH'));
  protected readonly maenner = computed(() => {
    const f = this.frei().find((t) => t.id === this.frau());
    return f ? maennerFuer(f, this.frei(), this.liste()?.klassen ?? []) : [];
  });
  protected readonly text = (x: TeilnehmerZeile) => `${x.nachname}, ${x.vorname}, ${x.verein ?? 'ohne Verein'}, ${x.klasse}`;

  constructor() {
    effect(() => {
      this.stand();
      void this.laden(this.turnier());
    });
  }

  protected zahl(ev: Event): number | null {
    return Number((ev.target as HTMLSelectElement).value) || null;
  }

  private async laden(turnier: number): Promise<void> {
    try {
      this.liste.set(await firstValueFrom(this.api.liste(turnier)));
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected abbrechen(): void {
    this.offen.set(false);
    this.frau.set(null);
    this.mann.set(null);
    this.name.set('');
    this.fehler.set(null);
  }

  protected async anlegen(): Promise<void> {
    try {
      await firstValueFrom(this.api.mixedAnlegen(this.turnier(), this.name(), [this.frau()!, this.mann()!]));
      this.abbrechen();
      await this.laden(this.turnier());
      this.geaendert.emit();
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected async loeschen(id: number, name: string): Promise<void> {
    if (!confirm(`Soll das Mixed-Team ${name} aufgelöst werden? Die Schützen bleiben gemeldet.`)) return;
    try {
      await firstValueFrom(this.api.mannschaftLoeschen(this.turnier(), id));
      this.fehler.set(null);
      await this.laden(this.turnier());
      this.geaendert.emit();
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }
}

/** Männer mit gleichem Bogen und gleicher Altersklasse wie die Frau, zuerst die aus ihrem Verein. Leere Gruppen fallen weg. */
export function maennerFuer(frau: TeilnehmerZeile, frei: TeilnehmerZeile[], klassen: KlassenZaehler[]): { titel: string; maenner: TeilnehmerZeile[] }[] {
  const gruppe = (t: TeilnehmerZeile) => klassen.find((k) => k.nummer === t.klasseNummer)?.mixedgruppe;
  const alle = frei.filter((t) => t.geschlecht === 'MAENNLICH' && gruppe(t) === gruppe(frau));
  const eigen = (t: TeilnehmerZeile) => !!frau.verein && t.verein === frau.verein;
  return [
    { titel: 'Aus ihrem Verein', maenner: alle.filter(eigen) },
    { titel: 'Andere', maenner: alle.filter((t) => !eigen(t)) },
  ].filter((g) => g.maenner.length);
}
