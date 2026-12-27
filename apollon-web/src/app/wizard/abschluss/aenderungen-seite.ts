import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AbschlussApi, Aenderungseintrag, Protokoll } from '../../api/abschluss-api';
import { fehlertext } from '../../api/turnier-api';
import { Info } from '../shared/info';
import { HilfeKnopf } from '../../hilfe/hilfe-knopf';

/** Filter für die Liste und das PDF. Leer heißt alle. */
export interface Filter {
  art: string;
  person: string;
}

/** Wählbare Arten in der Reihenfolge des ersten Auftretens, ohne Doppelte. */
export function arten(eintraege: Aenderungseintrag[]): { art: string; bezeichnung: string }[] {
  const gesehen = new Map<string, string>();
  for (const e of eintraege) if (!gesehen.has(e.art)) gesehen.set(e.art, e.artBezeichnung);
  return [...gesehen].map(([art, bezeichnung]) => ({ art, bezeichnung }));
}

/** Betroffene Schützen und Mannschaften, alphabetisch (04 Nr. 35). */
export function personen(eintraege: Aenderungseintrag[]): string[] {
  return [...new Set(eintraege.map((e) => e.betrifft).filter((b): b is string => !!b))].sort((a, b) => a.localeCompare(b, 'de'));
}

export function gefiltert(eintraege: Aenderungseintrag[], f: Filter): Aenderungseintrag[] {
  return eintraege.filter((e) => (!f.art || e.art === f.art) && (!f.person || e.betrifft === f.person));
}

/** Adresse des PDFs mit denselben Filtern wie die Liste. */
export function pdfAdresse(turnier: number, f: Filter): string {
  const q = new URLSearchParams();
  if (f.art) q.set('art', f.art);
  if (f.person) q.set('person', f.person);
  const s = q.toString();
  return `/api/turnier/${turnier}/pdf/AENDERUNGEN${s ? '?' + s : ''}`;
}

/** Änderungsprotokoll eines Turniers (07 A2). Nur lesen, ändern oder löschen geht nicht. */
@Component({
  selector: 'app-aenderungen-seite',
  imports: [HilfeKnopf, RouterLink, Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="seite">
      <a [routerLink]="['/turnier', turnier(), 'abschluss']" class="zurueck-link">Zurück zum Abschluss</a>
      <h1>Was wurde geändert?
        <app-info text="Ab dem ersten Ergebnis merkt sich Apollon jede Änderung mit Zeitpunkt, Gerät, vorher und nachher. Einträge lassen sich nicht ändern oder löschen." />
       <app-hilfe stelle="fragen#warum-fragt-apollon-nach-einer-begruendung" /></h1>
      @if (fehler(); as f) { <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div> }

      @if (p(); as p) {
        <p class="hinweis" [class.fehler]="!p.pruefung.unveraendert" [class.erfolg]="p.pruefung.unveraendert && p.pruefung.eintraege > 0">
          {{ p.pruefung.text }}
        </p>
        @if (p.aushaenge.length) {
          <p class="leise">Ausgehängt:
            @for (a of p.aushaenge; track $index) {
              {{ a.durchgang ? a.durchgang + '. Startgruppe' : 'Gesamtliste' }} am {{ zeit(a.zeitpunkt) }}@if (!$last) {, }
            }
          </p>
        }

        <div class="filterzeile">
          <select aria-label="Welche Art von Änderung?" (change)="art.set(wert($event))">
            <option value="">Alle Arten</option>
            @for (a of artenListe(); track a.art) { <option [value]="a.art">{{ a.bezeichnung }}</option> }
          </select>
          <select aria-label="Welcher Schütze?" (change)="person.set(wert($event))">
            <option value="">Alle Schützen</option>
            @for (n of personenListe(); track n) { <option [value]="n">{{ n }}</option> }
          </select>
          <a class="knopf zweitrangig" target="_blank" rel="noopener" [href]="pdf()">Als PDF-Datei öffnen</a>
        </div>

        <div class="tabelle-rahmen">
          <table class="tabelle">
            <thead>
              <tr><th>Wann</th><th>Gerät</th><th>Art</th><th>Betrifft</th><th>Was</th><th>Vorher</th><th>Nachher</th><th>Begründung</th></tr>
            </thead>
            <tbody>
              @for (e of liste(); track e.id) {
                <tr [class.gebrochen]="p.pruefung.ersterBruch !== null && e.id >= p.pruefung.ersterBruch">
                  <td>{{ zeit(e.zeitpunkt) }}</td><td>{{ e.geraet }}</td><td>{{ e.artBezeichnung }}</td>
                  <td>{{ e.betrifft }}</td><td>{{ e.feld }}</td>
                  <td>{{ e.alt ?? 'leer' }}</td><td>{{ e.neu ?? 'leer' }}</td><td>{{ e.grund }}</td>
                </tr>
              } @empty {
                <tr><td colspan="8" class="leise">Keine Änderungen.</td></tr>
              }
            </tbody>
          </table>
        </div>
      } @else if (!fehler()) {
        <p class="leise">Wird geladen ...</p>
      }
    </div>
  `,
})
export class AenderungenSeite {
  private readonly api = inject(AbschlussApi);

  readonly id = input.required<string>();
  protected readonly turnier = computed(() => Number(this.id()));
  protected readonly p = signal<Protokoll | null>(null);
  protected readonly fehler = signal<string | null>(null);
  protected readonly art = signal('');
  protected readonly person = signal('');

  private readonly filter = computed<Filter>(() => ({ art: this.art(), person: this.person() }));
  protected readonly artenListe = computed(() => arten(this.p()?.eintraege ?? []));
  protected readonly personenListe = computed(() => personen(this.p()?.eintraege ?? []));
  /** Neueste zuerst. */
  protected readonly liste = computed(() => gefiltert(this.p()?.eintraege ?? [], this.filter()).slice().reverse());
  protected readonly pdf = computed(() => pdfAdresse(this.turnier(), this.filter()));

  constructor() {
    effect(() => void this.laden(this.turnier()));
  }

  private async laden(t: number): Promise<void> {
    try {
      this.p.set(await firstValueFrom(this.api.aenderungen(t)));
      this.fehler.set(null);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected zeit(iso: string): string {
    return new Date(iso).toLocaleString('de-DE', { dateStyle: 'short', timeStyle: 'medium' });
  }

  protected wert(ev: Event): string {
    return (ev.target as HTMLSelectElement).value;
  }
}
