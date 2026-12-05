import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/**
 * Landesflagge mit Kürzel nach IOC (07 C5). Die Flaggen liegen als SVG-Dateien aus flag-icons in /flaggen, der
 * Dateiname (ISO) kommt vom Server. Ohne Flagge (z. B. Chinesisch Taipeh) steht nur das Kürzel.
 */
@Component({
  selector: 'app-flagge',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'flagge' },
  template: `
    @if (flagge(); as f) { <img [src]="'/flaggen/' + f + '.svg'" alt="" width="20" height="15" /> }
    <span>{{ nation() }}</span>
  `,
})
export class Flagge {
  /** Kürzel nach IOC, z. B. GER. */
  readonly nation = input.required<string>();
  /** Dateiname der Flagge nach ISO, z. B. de. */
  readonly flagge = input<string | null>(null);
}
