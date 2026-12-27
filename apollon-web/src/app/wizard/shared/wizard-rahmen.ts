import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { HilfeKnopf } from '../../hilfe/hilfe-knopf';

/**
 * Rahmen für alle Wizards: Schrittanzeige, Frage als Überschrift, Zurück und Weiter.
 * Der Inhalt des Schritts wird hineinprojiziert.
 */
@Component({
  selector: 'app-wizard-rahmen',
  imports: [HilfeKnopf],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="wizard">
      <header class="wizard-kopf">
        <span class="wizard-titel">{{ titel() }}</span>
        <ol class="schrittpunkte" aria-label="Fortschritt">
          @for (n of schritte(); track n; let i = $index) {
            <li [class.erledigt]="i < position()" [class.aktiv]="i === position()">
              <span class="sr-only">Frage {{ i + 1 }}</span>
            </li>
          }
        </ol>
        <span class="schritt-zaehler">Frage {{ position() + 1 }} von {{ schritte().length }}</span>
      </header>

      <h1 class="frage">{{ frage() }} @if (hilfe(); as h) { <app-hilfe [stelle]="h" /> }</h1>

      <div class="wizard-inhalt">
        <ng-content />
      </div>

      @if (fehler().length) {
        <div class="hinweis fehler" role="alert">
          @for (f of fehler(); track f) {
            <p>{{ f }}</p>
          }
        </div>
      }

      <footer class="wizard-fuss">
        <button type="button" class="knopf zweitrangig" (click)="zurueck.emit()" [disabled]="position() === 0">
          Zurück
        </button>
        <button type="button" class="knopf zweitrangig" (click)="verlassen.emit()">{{ verlassenText() }}</button>
        <button type="button" class="knopf haupt" (click)="weiter.emit()" [disabled]="beschaeftigt()">
          {{ letzter() ? abschlussText() : 'Weiter' }}
        </button>
      </footer>
    </div>
  `,
})
export class WizardRahmen {
  readonly titel = input.required<string>();
  readonly frage = input.required<string>();
  /** Nummern der sichtbaren Schritte. */
  readonly schritte = input.required<number[]>();
  readonly aktuell = input.required<number>();
  readonly fehler = input<string[]>([]);
  readonly abschlussText = input('Fertig');
  /** Stelle in der Hilfe zu dieser Frage, z. B. „turnier#ablauf“ */
  readonly hilfe = input<string>();
  readonly verlassenText = input('Später weitermachen');
  readonly beschaeftigt = input(false);

  readonly zurueck = output<void>();
  readonly weiter = output<void>();
  readonly verlassen = output<void>();

  protected readonly position = computed(() => Math.max(0, this.schritte().indexOf(this.aktuell())));
  protected readonly letzter = computed(() => this.position() === this.schritte().length - 1);
}
