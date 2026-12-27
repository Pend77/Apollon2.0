import { ChangeDetectionStrategy, Component, computed, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { fehlertext } from '../../api/turnier-api';
import { TeilnehmerApi, TeilnehmerListe, TeilnehmerZeile } from '../../api/teilnehmer-api';

/**
 * W2: Mixed Mannschaft des DFBV (SpO 7.1.2, 14 M19), 5 Schützen aus verschiedenen Klassen und Vereinen. Ob die Stilarten
 * passen, prüft der Server.
 */
@Component({
  selector: 'app-mixed-fuenfer',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h3>Welche Mixed Mannschaften gibt es?</h3>
    <p class="leise">
      5 Schützen aus mindestens 3 Stilarten, mit und ohne Visier. Sie dürfen aus verschiedenen Vereinen kommen. Schüler und Junioren
      bilden eigene Mannschaften. Jedes Ergebnis wird nach der Stärke der Klasse gewichtet, das rechnet Apollon.
    </p>
    @if (liste().fuenfer!.teams.length) {
      <ul class="mannschaftsliste">
        @for (m of liste().fuenfer!.teams; track m.id) {
          <li>
            <span><strong>{{ m.name }}</strong><br />{{ m.namen.join(', ') }}</span>
            <button type="button" class="knopf zweitrangig klein" (click)="loeschen(m.id, m.name)">Auflösen</button>
          </li>
        }
      </ul>
    }
    @if (!offen()) {
      <button type="button" class="knopf zweitrangig" (click)="offen.set(true)">Neue Mixed Mannschaft</button>
    } @else {
      <div class="formular breit">
        <label class="feld">
          <span>Welche 5 gehören dazu? <small>{{ gewaehlt().length }} von 5 gewählt</small></span>
          <input type="search" placeholder="Name, Verein oder Klasse" [value]="filter()" (input)="filter.set($any($event.target).value)" />
        </label>
        <ul class="auswahlliste">
          @for (t of kandidaten(); track t.id) {
            <li>
              <label class="haken">
                <input type="checkbox" [checked]="gewaehlt().includes(t.id)" [disabled]="gewaehlt().length >= 5 && !gewaehlt().includes(t.id)"
                       (change)="umschalten(t)" />
                <span>{{ t.vorname }} {{ t.nachname }} <span class="leise">{{ t.verein ?? 'ohne Verein' }}, {{ t.klasse }}</span></span>
              </label>
            </li>
          }
        </ul>
        <label class="feld">
          <span>Wie heißt die Mannschaft?</span>
          <input type="text" [value]="name()" (input)="name.set($any($event.target).value)" />
        </label>
        <div class="knopfreihe">
          <button type="button" class="knopf zweitrangig" (click)="abbrechen()">Abbrechen</button>
          <button type="button" class="knopf haupt" [disabled]="gewaehlt().length !== 5" (click)="anlegen()">Mixed Mannschaft anlegen</button>
        </div>
      </div>
    }
    @if (fehler(); as f) { <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div> }
  `,
})
export class MixedFuenfer {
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
    const vergeben = new Set(this.liste().fuenfer!.teams.flatMap((t) => t.mitglieder));
    const f = this.filter().toLowerCase();
    return this.liste().teilnehmer.filter((t) => !t.abmeldungMannschaft && !vergeben.has(t.id)
      && (this.gewaehlt().includes(t.id) || !f || `${t.vorname} ${t.nachname} ${t.verein ?? ''} ${t.klasse}`.toLowerCase().includes(f)));
  });

  protected umschalten(t: TeilnehmerZeile): void {
    const g = this.gewaehlt();
    this.gewaehlt.set(g.includes(t.id) ? g.filter((x) => x !== t.id) : [...g, t.id]);
    this.fehler.set(null);
  }

  protected async anlegen(): Promise<void> {
    try {
      await firstValueFrom(this.api.fuenferAnlegen(this.turnier(), this.name(), this.gewaehlt()));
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
    if (!confirm(`Soll die Mixed Mannschaft ${name} aufgelöst werden? Die Schützen bleiben gemeldet.`)) return;
    try {
      await firstValueFrom(this.api.mannschaftLoeschen(this.turnier(), id));
      this.fehler.set(null);
      this.geaendert.emit();
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }
}
