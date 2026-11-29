import { ChangeDetectionStrategy, Component, input, signal } from '@angular/core';

/** (i) neben einem Fachbegriff. Antippen zeigt einen Satz Erklärung, ohne Hover, damit es auf Tablets geht. */
@Component({
  selector: 'app-info',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <button type="button" class="info-knopf" [attr.aria-expanded]="offen()" aria-label="Erklärung anzeigen"
            (click)="offen.set(!offen())">i</button>
    @if (offen()) {
      <span class="info-text" role="note">{{ text() }}</span>
    }
  `,
})
export class Info {
  readonly text = input.required<string>();
  protected readonly offen = signal(false);
}
