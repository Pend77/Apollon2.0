import { ChangeDetectionStrategy, Component, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { fehlertext } from '../../api/turnier-api';
import { Bogenart, BogenWahl, istDublette, SchuetzeTreffer, TeilnehmerApi } from '../../api/teilnehmer-api';
import { datumLesbar } from '../../ablauf/stationen';

/** W2 Einstieg 1: frühere Teilnehmer aus dem Schützenstamm übernehmen. */
@Component({
  selector: 'app-stamm-uebernehmen',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="formular breit">
      <label class="feld">
        <span>Wen suchen? <small>Name oder Verein</small></span>
        <input type="search" [value]="suche()" (input)="tippen($event)" placeholder="z. B. Müller oder BSC" autocomplete="off" />
      </label>
      @if (treffer().length) {
        <ul class="auswahlliste">
          @for (s of treffer(); track s.id) {
            <li>
              <label class="haken">
                <input type="checkbox" [checked]="gewaehlt().has(s.id)" (change)="umschalten(s.id)" />
                <span>
                  <strong>{{ s.vorname }} {{ s.nachname }}</strong>
                  <span class="leise">{{ s.verein ?? 'ohne Verein' }}@if (s.geburtsdatum) {, {{ datum(s.geburtsdatum) }}}@if (s.bogen) {, {{ bogenText(s.bogen) }}}</span>
                </span>
              </label>
            </li>
          }
        </ul>
      } @else if (suche().length >= 2) {
        <p class="leise">Niemand gefunden. Neue Schützen über "Neu eingeben" anlegen.</p>
      }
      <div class="zweispaltig">
        <label class="feld">
          <span>Mit welchem Bogen?</span>
          <select (change)="bogen.set($any($event.target).value || null)">
            <option value="">wie zuletzt</option>
            @for (b of boegen(); track b.wert) { <option [value]="b.wert">{{ b.text }}</option> }
          </select>
        </label>
        @if (durchgaenge() > 1) {
          <label class="feld">
            <span>In welcher Startgruppe?</span>
            <select (change)="durchgang.set(+$any($event.target).value || null)">
              <option value="">wie die Klasse</option>
              @for (n of durchgangNummern(); track n) { <option [value]="n">{{ n }}. Startgruppe</option> }
            </select>
          </label>
        }
      </div>
      <p class="leise">Ein Schütze darf mit mehreren Bögen starten. Dafür einfach noch einmal mit dem anderen Bogen übernehmen.</p>
      @if (ergebnis().length) {
        <div class="hinweis" role="status">
          @for (z of ergebnis(); track $index) { <p>{{ z }}</p> }
        </div>
      }
      <button type="button" class="knopf haupt" [disabled]="!gewaehlt().size || beschaeftigt()" (click)="uebernehmen()">
        {{ gewaehlt().size }} übernehmen
      </button>
    </div>
  `,
})
export class StammUebernehmen {
  private readonly api = inject(TeilnehmerApi);

  readonly turnier = input.required<number>();
  readonly boegen = input.required<BogenWahl[]>();
  readonly durchgaenge = input(1);
  readonly angelegt = output<void>();

  /** Der Stamm merkt sich den letzten Bogen, vielleicht aus einem anderen Regelwerk. */
  protected bogenText(b: string): string {
    return this.boegen().find((x) => x.wert === b)?.text ?? b.toLowerCase();
  }

  protected readonly suche = signal('');
  protected readonly treffer = signal<SchuetzeTreffer[]>([]);
  protected readonly gewaehlt = signal(new Set<number>());
  protected readonly durchgang = signal<number | null>(null);
  protected readonly bogen = signal<Bogenart | null>(null);
  protected readonly ergebnis = signal<string[]>([]);
  protected readonly beschaeftigt = signal(false);
  protected readonly datum = datumLesbar;
  private zeitgeber: ReturnType<typeof setTimeout> | undefined;

  protected durchgangNummern(): number[] {
    return Array.from({ length: this.durchgaenge() }, (_, i) => i + 1);
  }

  protected tippen(ev: Event): void {
    const s = (ev.target as HTMLInputElement).value;
    this.suche.set(s);
    clearTimeout(this.zeitgeber);
    this.zeitgeber = setTimeout(async () => {
      this.treffer.set(s.trim().length >= 2 ? await firstValueFrom(this.api.schuetzen(s)).catch(() => []) : []);
    }, 250);
  }

  protected umschalten(id: number): void {
    const neu = new Set(this.gewaehlt());
    if (neu.has(id)) neu.delete(id);
    else neu.add(id);
    this.gewaehlt.set(neu);
  }

  protected async uebernehmen(): Promise<void> {
    this.beschaeftigt.set(true);
    const zeilen: string[] = [];
    for (const id of this.gewaehlt()) {
      const s = this.treffer().find((t) => t.id === id);
      const name = s ? `${s.vorname} ${s.nachname}` : `Schütze ${id}`;
      try {
        const t = await firstValueFrom(this.api.anlegen(this.turnier(), { schuetzeId: id, durchgang: this.durchgang(), bogen: this.bogen() }));
        zeilen.push(`${name}: angelegt in ${t.klasse}, ${t.durchgang}. Startgruppe.`);
      } catch (e) {
        zeilen.push(istDublette(e) ? `${name}: ist in dieser Klasse schon gemeldet.` : `${name}: ${fehlertext(e)}`);
      }
    }
    this.ergebnis.set(zeilen);
    this.gewaehlt.set(new Set());
    this.beschaeftigt.set(false);
    this.angelegt.emit();
  }
}
