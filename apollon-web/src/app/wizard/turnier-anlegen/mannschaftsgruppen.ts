import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { fehlertext, GruppenKlasse, TurnierApi } from '../../api/turnier-api';
import { Info } from '../shared/info';
import { eigenerSchluessel, Entwurf, gruppenAnfrage, KlassenWahl, mannschaftWaehlen } from './entwurf';

/** „Recurve Herren: Recurve Herren, Recurve Junioren“ für jede Mannschaft aus mehreren Klassen. */
export function gemeinsame(klassen: GruppenKlasse[]): { name: string; mitglieder: string[] }[] {
  return klassen
    .filter((k) => k.mannschaftIn === eigenerSchluessel(k))
    .map((k) => ({
      name: k.name,
      mitglieder: klassen.filter((x) => x.bogenklasse === k.bogenklasse && x.mannschaftIn === k.mannschaftIn).map((x) => x.name),
    }))
    .filter((g) => g.mitglieder.length > 1);
}

/** W1 Schritt 6: Welche Klassen schießen zusammen in einer Mannschaft (14 M11)? */
@Component({
  selector: 'app-mannschaftsgruppen',
  imports: [Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (fehler(); as f) { <p class="hinweis fehler" role="alert">{{ f }}</p> }
    @if (waehlbar().length) {
      <h3>Welche Klassen schießen zusammen in einer Mannschaft?
        <app-info text="In der Einzelwertung zählt jeder in seiner eigenen Klasse. Nur die Mannschaft steht in der Liste der gewählten Klasse. Den Start in einer höheren Klasse meldet der Verein (SpO 0.7.1.1)." />
      </h3>
      @if (gruppen().length) {
        <ul>
          @for (g of gruppen(); track g.name) { <li><strong>Mannschaft {{ g.name }}:</strong> {{ g.mitglieder.join(', ') }}</li> }
        </ul>
        <p class="leise">Alle anderen Klassen bilden eigene Mannschaften.</p>
      } @else {
        <p>Jede Klasse bildet eigene Mannschaften.</p>
      }
      @for (h of hinweise(); track h) { <p class="hinweis">{{ h }}</p> }
      @if (offen()) {
        <table class="tabelle">
          <thead><tr><th>Klasse</th><th>Schießt in der Mannschaft</th></tr></thead>
          <tbody>
            @for (k of waehlbar(); track k.name) {
              <tr>
                <td>{{ k.name }}</td>
                <td>
                  <select (change)="waehlen(k, $any($event.target).value)" [attr.aria-label]="k.name + ' schießt in der Mannschaft'">
                    @for (w of k.wahl; track w.schluessel) { <option [value]="w.schluessel" [selected]="w.schluessel === k.mannschaftIn">{{ w.name }}</option> }
                  </select>
                </td>
              </tr>
            }
          </tbody>
        </table>
      } @else {
        <button type="button" class="knopf zweitrangig" (click)="offen.set(true)">Zusammenstellung ändern</button>
      }
    }
  `,
})
export class Mannschaftsgruppen {
  private readonly api = inject(TurnierApi);

  readonly entwurf = input.required<Entwurf>();
  /** Die Klassen des Entwurfs mit ihrer Mannschaftsklasse. */
  readonly geaendert = output<KlassenWahl[]>();

  protected readonly klassen = signal<GruppenKlasse[]>([]);
  protected readonly offen = signal(false);
  protected readonly fehler = signal<string | null>(null);
  protected readonly waehlbar = computed(() => this.klassen().filter((k) => k.wahl.length > 1));
  protected readonly gruppen = computed(() => gemeinsame(this.klassen()));
  protected readonly hinweise = computed(() => [...new Set(this.klassen().map((k) => k.hinweis).filter((h): h is string => !!h))]);
  /** Fragt den Server nur neu, wenn sich etwas ändert, das die Gruppen betrifft. */
  private readonly anfrage = computed(() => JSON.stringify(gruppenAnfrage(this.entwurf())));

  constructor() {
    effect(() => void this.laden(this.anfrage()));
  }

  private async laden(anfrage: string): Promise<void> {
    try {
      const antwort = await firstValueFrom(this.api.mannschaftsgruppen(JSON.parse(anfrage)));
      if (anfrage !== this.anfrage()) return;
      this.fehler.set(null);
      this.klassen.set(antwort);
      const neu = this.entwurf().klassen.map((k) => {
        const g = antwort.find((x) => x.bogenklasse === k.vorschlag.bogenklasse && x.altersgruppe === k.vorschlag.altersgruppe
          && x.geschlecht === k.vorschlag.geschlecht);
        return { ...k, mannschaftIn: g?.mannschaftIn ?? null };
      });
      if (neu.some((k, i) => k.mannschaftIn !== (this.entwurf().klassen[i].mannschaftIn ?? null))) this.geaendert.emit(neu);
    } catch (err) {
      this.fehler.set(fehlertext(err));
    }
  }

  protected waehlen(k: GruppenKlasse, ziel: string): void {
    this.geaendert.emit(mannschaftWaehlen(this.entwurf().klassen, k, ziel));
  }
}
