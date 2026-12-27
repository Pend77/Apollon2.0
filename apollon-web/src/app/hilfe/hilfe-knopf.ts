import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/** „?“ neben einer Überschrift. Öffnet die passende Stelle der Hilfe in einem neuen Fenster, damit keine Eingabe verloren geht (07 J1). */
@Component({
  selector: 'app-hilfe',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<a class="hilfe-knopf druck-aus" [href]="'/hilfe/' + stelle()" target="_blank" rel="noopener" aria-label="Hilfe zu dieser Seite öffnen" title="Hilfe zu dieser Seite">?</a>`,
})
export class HilfeKnopf {
  /** Thema mit Sprungziel, z. B. „turnier#name-und-tag“ */
  readonly stelle = input.required<string>();
}
