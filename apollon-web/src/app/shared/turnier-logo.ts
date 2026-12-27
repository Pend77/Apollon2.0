import { ChangeDetectionStrategy, Component, input, linkedSignal } from '@angular/core';

/** Logo eines Turniers (14 M13). Hat es keins, antwortet der Server mit 204 und hier steht nichts. */
@Component({
  selector: 'app-turnier-logo',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `@if (da()) { <img alt="" [src]="'/api/turnier/' + turnier() + '/logo'" (error)="da.set(false)" /> }`,
  styles: `
    :host { display: contents; }
    img { display: block; flex-shrink: 0; width: auto; height: auto; max-height: var(--logo-hoehe, 3rem); max-width: calc(var(--logo-hoehe, 3rem) * 2.5); object-fit: contain; }
  `,
})
export class TurnierLogo {
  readonly turnier = input.required<number | string>();
  protected readonly da = linkedSignal({ source: this.turnier, computation: () => true });
}
