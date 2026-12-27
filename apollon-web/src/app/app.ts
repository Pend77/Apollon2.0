import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { BegruendungDialog } from './wizard/shared/begruendung';

/** Jede Seite bringt ihren Kopf und den Weg zurück selbst mit, die Seiten eines Turniers liegen im TurnierRahmen (14 M17). */
@Component({
  selector: 'app-root',
  imports: [RouterOutlet, BegruendungDialog],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main>
      <router-outlet />
    </main>
    <app-begruendung-dialog />
  `,
})
export class App {}
