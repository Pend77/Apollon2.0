import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { Figur } from '../api/planung-api';

/**
 * Schema einer Scheibe mit ihren Auflagen und den Buchstaben der Schützen (07 K2 und K3). Die Lage der Auflagen
 * rechnet der Fachkern (Auflagenschema nach SpO 6.4.1.2), hier wird nur gezeichnet. Maße in cm auf 130 × 130.
 * Die gestrichelte Linie trennt die linke Hälfte (A und C) von der rechten (B und D).
 */
@Component({
  selector: 'app-auflagen-schema',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'auflagen-schema', '[class.kompakt]': 'kompakt()' },
  template: `
    <svg viewBox="0 0 130 130" role="img" [attr.aria-label]="beschreibung()">
      <rect class="scheibe-flaeche" x="0.5" y="0.5" width="129" height="129" rx="3" />
      @if (geteilt()) { <line class="trennlinie" x1="65" y1="2" x2="65" y2="128" /> }
      @for (f of figuren(); track $index) {
        <g class="figur" [attr.data-buchstaben]="f.buchstaben">
          @for (k of f.kreise; track $index) {
            <circle class="ring" [attr.cx]="k.x" [attr.cy]="k.y" [attr.r]="k.durchmesser / 2" />
            <circle class="gold" [attr.cx]="k.x" [attr.cy]="k.y" [attr.r]="k.durchmesser / 10" />
          }
          <text class="buchstabe" [attr.x]="mitte(f).x" [attr.y]="mitte(f).y" [attr.font-size]="kompakt() ? 22 : 15">{{ f.buchstaben }}</text>
        </g>
      }
    </svg>
  `,
})
export class AuflagenSchema {
  readonly figuren = input.required<Figur[]>();
  /** Klein für W3, groß für den Auflagenplan. */
  readonly kompakt = input(false);

  /** Hälften gibt es, sobald keine Auflage die ganze Scheibe belegt. */
  protected readonly geteilt = computed(() => this.figuren().some((f) => f.haelfte !== null));

  protected readonly beschreibung = computed(() =>
    this.figuren().map((f) => `${f.kurz} für ${f.buchstaben}`).join(', ') || 'leer');

  /** Buchstaben in die Mitte der Auflage, bei mehreren Bereichen in deren Mitte. */
  protected mitte(f: Figur): { x: number; y: number } {
    const xs = f.kreise.map((k) => k.x);
    const ys = f.kreise.map((k) => k.y);
    return { x: (Math.min(...xs) + Math.max(...xs)) / 2, y: (Math.min(...ys) + Math.max(...ys)) / 2 };
  }
}
