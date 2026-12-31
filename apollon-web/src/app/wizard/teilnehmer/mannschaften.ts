import { ChangeDetectionStrategy, Component, computed, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { fehlertext } from '../../api/turnier-api';
import { TeilnehmerApi, TeilnehmerListe, TeilnehmerZeile } from '../../api/teilnehmer-api';
import { MixedFuenfer } from './mixed-fuenfer';
import { MixedTeams } from '../shared/mixed-teams';

/**
 * W2 Unterschritt Mannschaften. Nach dem ersten gewählten Schützen werden nur noch passende angeboten:
 * gleicher Verein, bei der Regel nach Sportordnung auch die Gruppe des Regelwerks (DSB: dieselbe Klasse, SpO 0.7.2.2).
 * Die verbindliche Prüfung macht der Server.
 */
@Component({
  selector: 'app-mannschaften',
  imports: [MixedTeams, MixedFuenfer],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="karte">
      <h2>Welche Mannschaften gibt es?</h2>
      <p class="leise">
        {{ liste().mannschaftsregelText
          ? 'Nach Sportordnung: ' + liste().mannschaftsregelText
          : liste().nurMannschaften ? 'Frei: 3 bis 4 Schützen aus demselben Verein, die besten 3 zählen.'
          : 'Frei: 2 bis 4 Schützen aus demselben Verein, die besten 3 zählen.' }}
        @if (liste().nurMannschaften) { In diesem Turnier zählt nur die Mannschaft. }
      </p>
      @if (liste().ohneMannschaft?.length) {
        <div class="hinweis warnung" role="status">
          <p><strong>Ohne Mannschaft und damit ohne Wertung:</strong> {{ liste().ohneMannschaft!.join(', ') }}</p>
        </div>
      }

      @if (liste().mannschaften.length) {
        <ul class="mannschaftsliste">
          @for (m of liste().mannschaften; track m.id) {
            <li>
              <span><strong>{{ m.name }}</strong>&ngsp;<span class="leise">{{ m.klasse }}</span><br />{{ m.namen.join(', ') }}</span>
              <button type="button" class="knopf zweitrangig klein" (click)="loeschen(m.id, m.name)">Auflösen</button>
            </li>
          }
        </ul>
      } @else {
        <p class="leise">Noch keine Mannschaft gemeldet.</p>
      }

      @if (!offen()) {
        <button type="button" class="knopf zweitrangig" (click)="offen.set(true)">{{ liste().nurMannschaften ? 'Mannschaft aus gemeldeten Schützen' : 'Neue Mannschaft' }}</button>
      } @else {
        <div class="formular breit">
          <label class="feld">
            <span>Wer gehört dazu? <small>{{ gewaehlt().length }} gewählt</small></span>
            <input type="search" placeholder="Name oder Verein" [value]="filter()" (input)="filter.set($any($event.target).value)" />
          </label>
          <ul class="auswahlliste">
            @for (t of kandidaten(); track t.id) {
              <li>
                <label class="haken">
                  <input type="checkbox" [checked]="gewaehlt().includes(t.id)" (change)="umschalten(t)" />
                  <span>{{ t.vorname }} {{ t.nachname }} <span class="leise">{{ t.verein ?? 'ohne Verein' }}, {{ t.klasse }}</span></span>
                </label>
              </li>
            }
          </ul>
          <label class="feld">
            <span>Wie heißt die Mannschaft?</span>
            <input type="text" [value]="name()" (input)="name.set($any($event.target).value)" />
          </label>
          @if (fehler(); as f) { <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div> }
          <div class="knopfreihe">
            <button type="button" class="knopf zweitrangig" (click)="abbrechen()">Abbrechen</button>
            <button type="button" class="knopf haupt" (click)="anlegen()">Mannschaft anlegen</button>
          </div>
        </div>
      }

      @if (liste().fuenfer?.moeglich) {
        <app-mixed-fuenfer [turnier]="turnier()" [liste]="liste()" (geaendert)="geaendert.emit()" />
      }
      @if (liste().mixed?.moeglich) {
        <h3>Mixed-Teams</h3>
        <p>Mixed-Teams werden auf Antrag angelegt.</p>
        <p class="leise">Eine Frau und ein Mann mit gleichem Bogen und gleicher Altersklasse, auch aus verschiedenen Vereinen. Ab 4 Teams gibt es ein Finale.</p>
        <app-mixed-teams [turnier]="turnier()" [stand]="liste()" />
      }
    </section>
  `,
})
export class Mannschaften {
  private readonly api = inject(TeilnehmerApi);

  readonly turnier = input.required<number>();
  readonly liste = input.required<TeilnehmerListe>();
  readonly geaendert = output<void>();

  protected readonly offen = signal(false);
  protected readonly filter = signal('');
  protected readonly gewaehlt = signal<number[]>([]);
  protected readonly name = signal('');
  protected readonly fehler = signal<string | null>(null);

  protected readonly kandidaten = computed(() => {
    const alle = this.liste().teilnehmer.filter((t) => !t.abmeldungMannschaft);
    const erster = alle.find((t) => t.id === this.gewaehlt()[0]);
    const gruppe = (t: TeilnehmerZeile) => this.liste().klassen.find((k) => k.nummer === t.klasseNummer)?.mannschaftsgruppe ?? t.klasseNummer;
    const boegen = new Set(alle.filter((t) => this.gewaehlt().includes(t.id)).map((t) => t.bogen));
    const f = this.filter().toLowerCase();
    return alle.filter((t) => {
      if (this.gewaehlt().includes(t.id)) return true;
      if (erster && (t.verein ?? '') !== (erster.verein ?? '')) return false;
      if (erster && this.liste().mannschaftsregelText) {
        if (gruppe(t) !== gruppe(erster)) return false;
        if (this.liste().jeBogenEiner && boegen.has(t.bogen)) return false;
      }
      return !f || `${t.vorname} ${t.nachname} ${t.verein ?? ''}`.toLowerCase().includes(f);
    });
  });

  protected umschalten(t: TeilnehmerZeile): void {
    const g = this.gewaehlt();
    const neu = g.includes(t.id) ? g.filter((x) => x !== t.id) : [...g, t.id];
    this.gewaehlt.set(neu);
    if (!this.name() && neu.length === 1) this.name.set(t.verein ?? '');
    this.fehler.set(null);
  }

  protected async anlegen(): Promise<void> {
    try {
      await firstValueFrom(this.api.mannschaftAnlegen(this.turnier(), this.name(), this.gewaehlt()));
      this.abbrechen();
      this.geaendert.emit();
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected abbrechen(): void {
    this.offen.set(false);
    this.gewaehlt.set([]);
    this.name.set('');
    this.filter.set('');
    this.fehler.set(null);
  }

  protected async loeschen(id: number, name: string): Promise<void> {
    if (!confirm(`Soll die Mannschaft ${name} aufgelöst werden? Die Schützen bleiben gemeldet.`)) return;
    await firstValueFrom(this.api.mannschaftLoeschen(this.turnier(), id));
    this.geaendert.emit();
  }
}
