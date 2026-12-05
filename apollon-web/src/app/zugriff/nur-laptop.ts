import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink } from '@angular/router';

/** Hinweis für Tablets und Handys, die eine Seite der Turnierleitung aufrufen. */
@Component({
  selector: 'app-nur-laptop',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main class="seite nur-laptop">
      <h1>Diese Seite gibt es nur am Laptop der Turnierleitung</h1>
      <p>Auf Tablets und Handys lassen sich Ergebnisse eingeben und der Monitor anzeigen.</p>
      <a class="knopf haupt gross" routerLink="/eingabe">Ergebnisse eingeben</a>
    </main>
  `,
})
export class NurLaptop {}
