import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { LigaZeile } from '../api/liga-api';

/** Tabelle einer Liga, dieselbe auf der Seite der Liga, am Tablet und am Monitor. */
@Component({
  selector: 'app-liga-tabelle',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="ds-tabellenrahmen">
      <table class="ds-tabelle">
        <thead>
          <tr><th class="zahl">Platz</th><th>Mannschaft</th><th class="zahl">Matches</th><th class="zahl">Satzpunkte</th><th class="zahl">Differenz</th><th class="zahl">Matchpunkte</th></tr>
        </thead>
        <tbody>
          @for (z of zeilen(); track z.id) {
            <tr [class.leise]="z.gestrichen">
              <td class="zahl"><strong>{{ z.gestrichen || !begonnen() ? '' : z.platz }}</strong></td>
              <td>
                {{ z.name }}
                @if (z.gestrichen) { <span class="ds-plakette">gestrichen, {{ z.gestrichen }}</span> }
                @if (z.stechen) { <span class="ds-plakette orange">Stechen</span> }
              </td>
              @if (z.gestrichen) {
                <td colspan="4"></td>
              } @else {
                <td class="zahl">{{ z.matches }}</td>
                <td class="zahl">{{ z.satzpunkte }} : {{ z.gegenSatzpunkte }}</td>
                <td class="zahl">{{ z.differenz > 0 ? '+' : '' }}{{ z.differenz }}</td>
                <td class="zahl"><strong>{{ z.matchpunkte }} : {{ z.gegenMatchpunkte }}</strong></td>
              }
            </tr>
          }
        </tbody>
      </table>
    </div>
  `,
})
export class LigaTabelle {
  readonly zeilen = input.required<LigaZeile[]>();
  /** Vor dem ersten Match gibt es noch keine Plätze. */
  protected readonly begonnen = computed(() => this.zeilen().some((z) => z.matches > 0));
}
