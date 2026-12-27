import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { BegruendungDialog } from './wizard/shared/begruendung';

/**
 * Helfer-Eingabe und Monitor zeigen keine Kopfleiste, damit niemand versehentlich in die Verwaltung gerät.
 * Seiten im neuen Design (14 M17) bringen ihren Kopf selbst mit, bisher die Startseite.
 */
const OHNE_KOPF = /^\/([?#]|$|(eingabe|monitor|liga|finale|druck|entwurf|nur-laptop)(\/|$))/;

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, BegruendungDialog],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (mitKopf()) {
      <header class="kopfleiste">
        <a routerLink="/" class="marke">Apollon Neu</a>
      </header>
    }
    <main>
      <router-outlet />
    </main>
    <app-begruendung-dialog />
  `,
})
export class App {
  private readonly router = inject(Router);

  protected readonly mitKopf = toSignal(
    this.router.events.pipe(
      filter((e) => e instanceof NavigationEnd),
      map((e) => !OHNE_KOPF.test((e as NavigationEnd).urlAfterRedirects)),
    ),
    { initialValue: !OHNE_KOPF.test(location.pathname) },
  );
}
