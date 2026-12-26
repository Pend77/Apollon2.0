import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { SicherungApi } from '../api/sicherung-api';

/**
 * Hinweis auf Startseite und in Station 5, wenn die automatische Sicherung scheiterte (14 M2 Punkt 6). Ohne Fehler
 * zeigt er nichts. Die Eingabe läuft in jedem Fall weiter.
 */
@Component({
  selector: 'app-sicherung-hinweis',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (text(); as t) {
      <p class="hinweis warnung" role="alert">{{ t }} <a routerLink="/sicherung">Zur Sicherung</a></p>
    }
  `,
})
export class SicherungHinweis implements OnInit {
  private readonly api = inject(SicherungApi);
  protected readonly text = signal<string | null>(null);

  async ngOnInit(): Promise<void> {
    try {
      this.text.set((await firstValueFrom(this.api.hinweis())).text);
    } catch {
      // Ohne Antwort kein Hinweis, die Seite selbst meldet fehlende Verbindung
    }
  }
}
