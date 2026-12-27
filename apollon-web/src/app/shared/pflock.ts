import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

export type PflockFarbe = 'GELB' | 'WEISS' | 'BLAU' | 'ROT' | 'SCHWARZ';

export const PFLOCK_NAMEN: Record<PflockFarbe, string> = {
  GELB: 'Gelb', WEISS: 'Weiß', BLAU: 'Blau', ROT: 'Rot', SCHWARZ: 'Schwarz',
};

const FARBEN: Record<PflockFarbe, string> = {
  GELB: '#ffd400', WEISS: '#ffffff', BLAU: '#1565c0', ROT: '#c62828', SCHWARZ: '#111111',
};

/** Pflock im Feld und im 3D, immer Farbe und Wort, damit es auch in Graustufen lesbar bleibt (14 M6). */
@Component({
  selector: 'app-pflock',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<i [style.background]="farbe()"></i>{{ mitWort() ? 'Pflock ' : '' }}{{ name() }}`,
  styles: `
    :host { white-space: nowrap; }
    i {
      display: inline-block; width: 0.8em; height: 0.8em; margin-right: 0.35em; border: 1px solid #444; border-radius: 50%;
      vertical-align: -0.05em; print-color-adjust: exact; -webkit-print-color-adjust: exact;
    }
  `,
})
export class Pflock {
  readonly pflock = input.required<PflockFarbe>();
  readonly mitWort = input(true);
  protected readonly name = computed(() => PFLOCK_NAMEN[this.pflock()]);
  protected readonly farbe = computed(() => FARBEN[this.pflock()]);
}
