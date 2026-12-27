import { ChangeDetectionStrategy, Component, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { AbschlussApi, Ergebnisse } from '../../api/abschluss-api';
import { fehlertext } from '../../api/turnier-api';

type Zeile = NonNullable<Ergebnisse['titellimits']>[number];

/** W8: Limit für den Meistertitel (DFBV SpO 8.1.2, 14 M19), nur für Klassen mit einem einzigen Starter. */
@Component({
  selector: 'app-titellimit',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h3>Wer bekommt allein in der Klasse den Meistertitel?</h3>
    <p class="leise">
      In diesen Klassen ist nur eine Person gestartet. Deutscher Meister wird sie nur mit dem Limit des Verbands.
      Das ist nicht die Limitzahl für die Weitermeldung.
    </p>
    <table class="tabelle">
      <thead><tr><th>Klasse</th><th>Name</th><th class="zahl">Ringe</th><th>Welches Limit gilt?</th><th>Titel</th></tr></thead>
      <tbody>
        @for (z of zeilen(); track z.nummer) {
          <tr>
            <td>{{ z.klasse }}</td><td>{{ z.name }}</td><td class="zahl">{{ z.ringe }}</td>
            <td><input type="number" min="0" inputmode="numeric" [attr.aria-label]="'Limit für ' + z.klasse" [value]="z.limit ?? ''" (change)="setzen(z, $event)" /></td>
            <td>{{ z.titel === null ? 'Limit fehlt noch' : z.titel ? 'Ja' : 'Nein, Limit nicht erreicht' }}</td>
          </tr>
        }
      </tbody>
    </table>
    <p class="leise">
      Bitte selbst prüfen: Den Titel gibt es nur für Mitglieder des DFBV. Wer in den letzten 18 Monaten international für einen
      anderen Verband gestartet ist, wird gewertet, bekommt ihn aber nicht.
    </p>
    @if (fehler(); as f) { <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div> }
  `,
})
export class Titellimit {
  private readonly api = inject(AbschlussApi);

  readonly turnier = input.required<number>();
  readonly zeilen = input.required<Zeile[]>();
  readonly geaendert = output<void>();

  protected readonly fehler = signal<string | null>(null);

  protected async setzen(z: Zeile, ev: Event): Promise<void> {
    const feld = ev.target as HTMLInputElement;
    try {
      await firstValueFrom(this.api.titellimit(this.turnier(), z.nummer, feld.value === '' ? null : Number(feld.value)));
      this.fehler.set(null);
      this.geaendert.emit();
    } catch (e) {
      feld.value = z.limit === null ? '' : String(z.limit);
      this.fehler.set(fehlertext(e));
    }
  }
}
