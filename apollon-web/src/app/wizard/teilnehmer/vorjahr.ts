import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { fehlertext } from '../../api/turnier-api';
import { Vorjahresmeldung, Vorjahresstart, Vorjahresvorschlag, VorlageApi } from '../../api/vorlage-api';

/** Schlüssel eines Starts: derselbe Schütze kann mit zwei Bögen dabei gewesen sein. */
export function startSchluessel(s: Vorjahresstart): string {
  return `${s.schuetzeId}|${s.bogen}`;
}

/** „Diese 34 Schützen waren letztes Jahr dabei.“ Nur wer noch nicht gemeldet ist. */
export function vorjahrFrage(v: Vorjahresvorschlag): string {
  const offen = v.schuetzen.filter((s) => !s.gemeldet).length;
  if (!offen) return 'Alle Schützen des Vorjahres sind gemeldet.';
  return offen === 1 ? 'Dieser Schütze war letztes Jahr dabei. Ist er wieder gemeldet?'
    : `Diese ${offen} Schützen waren letztes Jahr dabei. Wer ist wieder gemeldet?`;
}

/**
 * W2: Teilnehmer des Vorjahres als Vorschlag (07 Aufgabe G1 Punkt 4). Erscheint nur, wenn das Turnier aus einem
 * früheren angelegt wurde. Klasse und Startgruppe ermittelt der Server wie bei jeder Meldung.
 */
@Component({
  selector: 'app-vorjahr',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (v(); as v) {
      @if (v.vorjahr && v.schuetzen.length) {
        <details class="karte" [open]="offen().length > 0">
          <summary><strong>{{ frage() }}</strong>&ngsp;<span class="leise">aus {{ v.vorjahr }}</span></summary>
          @if (offen().length) {
            <p class="knopfreihe">
              <button type="button" class="knopf zweitrangig klein" (click)="alle(true)">Alle wählen</button>
              <button type="button" class="knopf zweitrangig klein" (click)="alle(false)">Keinen wählen</button>
            </p>
            <table class="tabelle vorjahr-liste">
              <tbody>
                @for (s of offen(); track key(s)) {
                  <tr>
                    <td><input type="checkbox" [checked]="gewaehlt().has(key(s))" (change)="umschalten(s)"
                               [attr.aria-label]="s.name + ' wieder melden'" /></td>
                    <td>{{ s.name }}</td>
                    <td class="leise">{{ s.verein ?? 'ohne Verein' }}</td>
                    <td>{{ s.bogenName }}</td>
                  </tr>
                }
              </tbody>
            </table>
            <button type="button" class="knopf haupt" [disabled]="!gewaehlt().size || beschaeftigt()" (click)="melden()">
              {{ gewaehlt().size === 1 ? '1 Schützen' : gewaehlt().size + ' Schützen' }} melden
            </button>
          }
          @for (m of fehlerhaft(); track $index) {
            <p class="hinweis warnung">{{ m.name }}: {{ m.fehler }}</p>
          }
          @if (fehler()) { <p class="hinweis fehler">{{ fehler() }}</p> }
        </details>
      }
    }
  `,
})
export class Vorjahr {
  private readonly api = inject(VorlageApi);

  readonly turnier = input.required<number>();
  /** Zahl der Teilnehmer, damit die Liste nach jeder Meldung neu geladen wird. */
  readonly anzahl = input(0);
  readonly angelegt = output<void>();

  protected readonly v = signal<Vorjahresvorschlag | null>(null);
  protected readonly gewaehlt = signal<Set<string>>(new Set());
  protected readonly fehlerhaft = signal<Vorjahresmeldung[]>([]);
  protected readonly fehler = signal<string | null>(null);
  protected readonly beschaeftigt = signal(false);
  protected readonly offen = computed(() => (this.v()?.schuetzen ?? []).filter((s) => !s.gemeldet));
  protected readonly frage = computed(() => (this.v() ? vorjahrFrage(this.v()!) : ''));
  protected readonly key = startSchluessel;

  constructor() {
    effect(() => {
      const t = this.turnier();
      this.anzahl();
      void this.laden(t);
    });
  }

  private async laden(t: number): Promise<void> {
    try {
      this.v.set(await firstValueFrom(this.api.vorjahr(t)));
    } catch (err) {
      this.fehler.set(fehlertext(err));
    }
  }

  protected umschalten(s: Vorjahresstart): void {
    const neu = new Set(this.gewaehlt());
    const k = startSchluessel(s);
    if (neu.has(k)) neu.delete(k);
    else neu.add(k);
    this.gewaehlt.set(neu);
  }

  protected alle(an: boolean): void {
    this.gewaehlt.set(an ? new Set(this.offen().map(startSchluessel)) : new Set());
  }

  protected async melden(): Promise<void> {
    const wahl = this.offen().filter((s) => this.gewaehlt().has(startSchluessel(s)))
      .map((s) => ({ schuetzeId: s.schuetzeId, bogen: s.bogen }));
    this.beschaeftigt.set(true);
    this.fehler.set(null);
    try {
      const ergebnis = await firstValueFrom(this.api.vorjahrMelden(this.turnier(), wahl));
      this.fehlerhaft.set(ergebnis.filter((m) => m.fehler));
      this.gewaehlt.set(new Set());
      this.angelegt.emit();
    } catch (err) {
      this.fehler.set(fehlertext(err));
    } finally {
      this.beschaeftigt.set(false);
    }
  }
}
