import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { markdownZuHtml, teilBis } from '../shared/markdown';

/**
 * Anleitung zur KI für Anwender (11 L6): Teil 1 von docs/12_KI_Anbindung.md, beim Bau ins Programm kopiert und
 * offline ausgeliefert. Teil 2 für Entwickler bleibt weg.
 */
@Component({
  selector: 'app-anleitung-seite',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    .anleitung { max-width: 60rem; }
    .anleitung :is(table) { border-collapse: collapse; margin: 0.6rem 0 1rem; }
    .anleitung :is(th, td) { border: 1px solid #c8cdd3; padding: 0.3rem 0.5rem; text-align: left; vertical-align: top; }
    .anleitung pre { background: #f2f4f6; padding: 0.6rem; overflow-x: auto; }
  `,
  template: `
    <div class="seite">
      <a routerLink="/einstellungen" class="zurueck-link">Zurück zu den Einstellungen</a>
      @if (fehler()) {
        <p class="hinweis fehler" role="alert">{{ fehler() }}</p>
      }
      <article class="anleitung" [innerHTML]="html()"></article>
    </div>
  `,
})
export class AnleitungSeite implements OnInit {
  private readonly http = inject(HttpClient);
  protected readonly html = signal('');
  protected readonly fehler = signal<string | null>(null);

  async ngOnInit(): Promise<void> {
    try {
      const md = await firstValueFrom(this.http.get('/anleitung/12_KI_Anbindung.md', { responseType: 'text' }));
      this.html.set(markdownZuHtml(teilBis(md, '# Teil 2')));
    } catch {
      this.fehler.set('Die Anleitung ist in diesem Programm nicht enthalten. Sie steht auch im Ordner docs als 12_KI_Anbindung.md.');
    }
  }
}
