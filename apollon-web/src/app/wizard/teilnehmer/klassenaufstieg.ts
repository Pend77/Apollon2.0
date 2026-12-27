import { ChangeDetectionStrategy, Component, computed, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Aufstieg, KlassenZaehler, TeilnehmerApi } from '../../api/teilnehmer-api';
import { fehlertext } from '../../api/turnier-api';

/** Beschriftung des Knopfes zum Bestätigen. */
export function umsetzenText(n: number): string {
  return n === 1 ? '1 Schützen umsetzen' : `${n} Schützen umsetzen`;
}

/**
 * Klasse unter der Mindestzahl: alle in die nächsthöhere setzen (04 Nr. 63). Erst die Vorschau, wer wohin wechselt,
 * dann die Bestätigung. Wohin es geht und wer nicht wechseln kann, sagt der Server.
 */
@Component({
  selector: 'app-klassenaufstieg',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { '(document:keydown.escape)': 'schliessen()' },
  template: `
    <button type="button" class="knopf zweitrangig klein" [disabled]="arbeitet()" (click)="oeffnen()"
            [attr.aria-label]="klasse().name + ': Alle in die nächsthöhere Klasse setzen'">Alle in die nächsthöhere Klasse setzen</button>
    @if (!vorschau() && fehler(); as f) { <p class="hinweis fehler" role="alert">{{ f }}</p> }
    @if (vorschau(); as v) {
      <div class="dialog-hintergrund" (click)="schliessen()"></div>
      <section class="dialog breit" role="dialog" aria-modal="true" aria-labelledby="aufstieg-titel">
        <h2 id="aufstieg-titel">Sollen alle aus {{ v.klasse }} wechseln?</h2>
        @if (v.hinweis) { <p class="hinweis warnung">{{ v.hinweis }}</p> }
        @if (v.wechsel.length) {
          <div class="tabelle-rahmen">
            <table class="tabelle">
              <thead><tr><th>Schütze</th><th>Verein</th><th>Neue Klasse</th></tr></thead>
              <tbody>
                @for (w of v.wechsel; track w.teilnehmerId) {
                  <tr>
                    <td>{{ w.name }}</td>
                    <td>{{ w.verein }}</td>
                    <td>@if (w.grund) { <span class="hinweistext">Bleibt. {{ w.grund }}</span> } @else { {{ w.ziel }} }</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
        @for (z of v.ziele; track z.nummer) {
          <p [class.hinweis]="z.voll" [class.warnung]="z.voll">
            {{ z.klasse }} hat danach {{ z.nachher }} {{ z.nachher === 1 ? 'Meldung' : 'Meldungen' }}{{ z.plaetze != null ? ' für ' + z.plaetze + (z.plaetze === 1 ? ' Platz' : ' Plätze') : '' }}, jetzt {{ z.vorher }}.
            @if (z.voll) { Gemeldet werden kann trotzdem. }
          </p>
        }
        @if (zahl()) { <p class="leise">Wer wechselt, verliert seinen Startplatz und braucht in Station 3 einen neuen. Abgemeldete bleiben, wo sie sind.</p> }
        @if (fehler(); as f) { <p class="hinweis fehler" role="alert">{{ f }}</p> }
        <div class="knopfreihe">
          @if (zahl()) {
            <button type="button" class="knopf haupt" [disabled]="arbeitet()" (click)="bestaetigen()">{{ knopf() }}</button>
          }
          <button type="button" class="knopf link" (click)="schliessen()">Abbrechen</button>
        </div>
      </section>
    }
  `,
  // Der Knopf steht in einem gelben Hinweis, der Dialog soll dessen Farbe nicht erben
  styles: `.dialog { color: var(--ds-text); }`,
})
export class Klassenaufstieg {
  private readonly api = inject(TeilnehmerApi);

  readonly turnier = input.required<number>();
  readonly klasse = input.required<KlassenZaehler>();
  readonly geaendert = output<void>();

  protected readonly vorschau = signal<Aufstieg | null>(null);
  protected readonly fehler = signal<string | null>(null);
  protected readonly arbeitet = signal(false);

  private readonly wechselnde = computed(() => (this.vorschau()?.wechsel ?? []).filter((w) => !w.grund));
  protected readonly zahl = computed(() => this.wechselnde().length);
  protected readonly knopf = computed(() => umsetzenText(this.zahl()));

  protected schliessen(): void {
    if (this.arbeitet()) return;
    this.vorschau.set(null);
    this.fehler.set(null);
  }

  protected async oeffnen(): Promise<void> {
    await this.mitFehler(async () => {
      this.vorschau.set(await firstValueFrom(this.api.aufstieg(this.turnier(), this.klasse().nummer)));
    });
  }

  /** Schickt genau das, was die Vorschau zeigt. Hat sich etwas geändert, lehnt der Server ab. */
  protected async bestaetigen(): Promise<void> {
    const wechsel = Object.fromEntries(this.wechselnde().map((w) => [w.teilnehmerId, w.zielNummer!]));
    await this.mitFehler(async () => {
      await firstValueFrom(this.api.aufstiegBestaetigen(this.turnier(), this.klasse().nummer, wechsel));
      this.vorschau.set(null);
      this.geaendert.emit();
    });
  }

  private async mitFehler(arbeit: () => Promise<void>): Promise<void> {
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
