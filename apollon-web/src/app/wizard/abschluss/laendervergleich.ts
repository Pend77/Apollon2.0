import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { AbschlussApi, Laendervergleich } from '../../api/abschluss-api';
import { fehlertext } from '../../api/turnier-api';
import { Flagge } from '../../shared/flagge';

/** W8: Ländervergleich je Klasse (14 M16). Zeigt sich nur, wenn mindestens zwei Verbände oder Nationen da sind. */
@Component({
  selector: 'app-laendervergleich',
  imports: [Flagge],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (fehler(); as f) { <p class="hinweis fehler" role="alert">{{ f }}</p> }
    @if (mehrere()) {
      @let d = daten()!;
      <details>
        <summary>Ländervergleich: Welcher {{ d.international ? 'Staat' : 'Landesverband' }} liegt vorn?</summary>
        <label class="feld"><span>Wie viele Schützen je Klasse zählen?</span>
          <select (change)="anzahl.set($any($event.target).value)">
            <option value="">Vorschlag: so viele, wie jeder hat</option>
            @for (n of zahlen(); track n) { <option [value]="n" [selected]="anzahl() === '' + n">{{ n === 1 ? 'Der beste' : 'Die besten ' + n }}</option> }
            <option value="0" [selected]="anzahl() === '0'">Alle, wie im alten Apollon</option>
          </select></label>
        @for (k of d.klassen; track k.nummer) {
          <h3 class="unterueberschrift">{{ k.name }} <small class="leise">{{ k.gezaehlt === null ? 'alle zählen' : k.gezaehlt === 1 ? 'der beste Schütze zählt' : 'die besten ' + k.gezaehlt + ' zählen' }}</small></h3>
          <div class="tabelle-rahmen">
            <table class="tabelle">
              <thead><tr><th>Platz</th><th>{{ d.international ? 'Nation' : 'Landesverband' }}</th><th class="zahl">Schützen</th><th class="zahl">Ringe</th><th class="zahl">{{ d.zaehler1 }}</th><th class="zahl">{{ d.zaehler2 }}</th>@if (d.zaehler3) { <th class="zahl">{{ d.zaehler3 }}</th> }</tr></thead>
              <tbody>
                @for (z of k.zeilen; track z.verband) {
                  <tr [class.leise]="z.platz === null">
                    <td>{{ z.platz ?? '' }}</td><td>@if (d.international) { <app-flagge [nation]="z.verband" [flagge]="z.flagge" /> } {{ z.name }}</td>
                    <td class="zahl">{{ z.gewertet }} von {{ z.schuetzen }}</td><td class="zahl">{{ z.ringe }}</td><td class="zahl">{{ z.zaehler1 }}</td><td class="zahl">{{ z.zaehler2 }}</td>@if (d.zaehler3) { <td class="zahl">{{ z.zaehler3 }}</td> }
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
        <p class="leise">Ohne Platz bleibt, wer weniger Schützen hat, als zählen.
          @if (d.ohneVerband.length) { Nicht gezählt, {{ d.international ? 'Nation' : 'Landesverband' }} fehlt: {{ d.ohneVerband.join(', ') }}. }</p>
        <a class="knopf zweitrangig" target="_blank" rel="noopener" [href]="'/api/turnier/' + turnier() + '/pdf/LAENDERVERGLEICH' + (anzahl() ? '?anzahl=' + anzahl() : '')">Ländervergleich als PDF</a>
      </details>
    }
  `,
})
export class LaendervergleichAnzeige {
  private readonly api = inject(AbschlussApi);

  readonly turnier = input.required<number>();
  protected readonly anzahl = signal('');
  protected readonly daten = signal<Laendervergleich | null>(null);
  protected readonly fehler = signal<string | null>(null);
  protected readonly mehrere = computed(() => new Set(this.daten()?.klassen.flatMap((k) => k.zeilen.map((z) => z.verband))).size > 1);
  protected readonly zahlen = computed(() => Array.from({ length: this.daten()?.hoechstens ?? 0 }, (_, i) => i + 1));

  constructor() {
    effect(() => void this.laden(this.turnier(), this.anzahl()));
  }

  private async laden(turnier: number, anzahl: string): Promise<void> {
    try {
      const d = await firstValueFrom(this.api.laendervergleich(turnier, anzahl));
      if (anzahl === this.anzahl()) this.daten.set(d);
      this.fehler.set(null);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }
}
