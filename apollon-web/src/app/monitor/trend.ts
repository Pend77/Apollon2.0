import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { Trend } from '../api/monitor-api';

/**
 * Positionswechsel auf dem Monitor (07 C2). Form und Farbe zeigen die Richtung, damit es auch bei Farbenblindheit
 * lesbar bleibt: Dreieck nach oben grün, Dreieck nach unten rot, Strich grau. Ab zwei Plätzen steht die Zahl daneben.
 */
@Component({
  selector: 'app-trend',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { '[class]': 'klasse()', '[attr.title]': 'text()', role: 'img', '[attr.aria-label]': 'text()' },
  template: `
    @switch (trend()) {
      @case ('HOCH') { <svg viewBox="0 0 16 16" aria-hidden="true"><path d="M8 2 15 13H1z" /></svg> }
      @case ('RUNTER') { <svg viewBox="0 0 16 16" aria-hidden="true"><path d="M8 14 1 3h14z" /></svg> }
      @case ('GLEICH') { <svg viewBox="0 0 16 16" aria-hidden="true"><rect x="2" y="6.5" width="12" height="3" rx="1" /></svg> }
    }
    @if (trend() !== 'GLEICH' && plaetze() > 1) { <span aria-hidden="true">{{ plaetze() }}</span> }
  `,
})
export class TrendZeichen {
  readonly trend = input<Trend | null>(null);
  readonly plaetze = input(0);

  protected readonly klasse = computed(() => 'trend ' + (this.trend() ?? '').toLowerCase());
  protected readonly text = computed(() => {
    const p = this.plaetze();
    const plaetze = p === 1 ? 'einen Platz' : `${p} Plätze`;
    switch (this.trend()) {
      case 'HOCH': return `${plaetze} besser`;
      case 'RUNTER': return `${plaetze} schlechter`;
      case 'GLEICH': return 'Platz gehalten';
      default: return null;
    }
  });
}
