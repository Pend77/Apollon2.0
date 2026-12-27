import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, ViewEncapsulation, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { fehlertext } from '../api/turnier-api';
import { markdownZuHtml } from '../shared/markdown';

type Programm = { version: string; datenverzeichnis: string; sicherungen: string; java: string; datenbankstand: string };

/** Über Apollon (07 J1): Version, Ort der Daten und Lizenzen von Apollon und der eingebundenen Bibliotheken. */
@Component({
  selector: 'app-ueber-seite',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  // Die Tabelle kommt als HTML herein, gekapselte Regeln griffen dort nicht
  encapsulation: ViewEncapsulation.None,
  template: `
    <div class="ds" data-thema="hell">
      <div class="ds-seite ueber">
        <a routerLink="/" class="ds-zurueck"><span class="ds-icon i-zurueck" aria-hidden="true"></span>Zur Startseite</a>
        <header class="ds-seitenkopf"><img class="programm-logo" src="/apollon-logo.svg" alt="Logo von Apollon Neu" width="96" height="96"><h1 class="ds-grosser-titel">Über Apollon</h1>
          <p class="ds-unterzeile">Auswertung von Bogenturnieren, läuft ohne Internet auf diesem Laptop.</p></header>
        @if (fehler(); as f) { <div class="ds-hinweis fehler" role="alert"><span class="ds-icon i-info" aria-hidden="true"></span><span>{{ f }}</span></div> }
        @if (programm(); as p) {
          <section class="ds-gruppe"><h2 class="ds-gruppe-titel">Dieses Programm</h2>
            <div class="ds-karte"><dl class="zusammenfassung">
              <dt>Version</dt><dd>{{ p.version }}, Datenbank Stand {{ p.datenbankstand }}</dd>
              <dt>Deine Daten</dt><dd class="pfad">{{ p.datenverzeichnis }}</dd>
              <dt>Sicherungen</dt><dd class="pfad">{{ p.sicherungen }}</dd>
              <dt>Java</dt><dd>{{ p.java }}</dd>
            </dl></div>
            <p class="ds-gruppe-fuss">Bei einer Frage zu einem Fehler bitte die Version nennen.</p></section>
        }
        <section class="ds-gruppe"><h2 class="ds-gruppe-titel">Weiter</h2>
          <ul class="ds-liste">
            <li><a class="ds-zeile" routerLink="/hilfe"><span class="ds-zeile-text">Hilfe</span><span class="ds-icon i-weiter" aria-hidden="true"></span></a></li>
            <li><a class="ds-zeile" routerLink="/sicherung"><span class="ds-zeile-text">Sicherung</span><span class="ds-icon i-weiter" aria-hidden="true"></span></a></li>
            <li><a class="ds-zeile" href="/3rdpartylicenses.txt" target="_blank" rel="noopener"><span class="ds-zeile-text">Lizenztexte der Oberfläche</span><span class="ds-icon i-weiter" aria-hidden="true"></span></a></li>
            <li><a class="ds-zeile" href="/flaggen/LIZENZ.txt" target="_blank" rel="noopener"><span class="ds-zeile-text">Lizenz der Flaggen</span><span class="ds-icon i-weiter" aria-hidden="true"></span></a></li>
          </ul></section>
        <section class="ds-gruppe"><h2 class="ds-gruppe-titel">Lizenz von Apollon Neu</h2>
          <div class="ds-karte"><p>Jeder darf Apollon Neu nutzen, ändern und weitergeben, ohne Gewähr. Es gilt die Lizenz MIT-0.</p>
            @if (lizenz(); as l) { <details><summary>Lizenztext zeigen</summary><pre class="lizenztext">{{ l }}</pre></details> }</div></section>
        <section class="ds-gruppe"><h2 class="ds-gruppe-titel">Lizenzen der fremden Teile</h2>
          <div class="ds-karte lizenzen" [innerHTML]="lizenzen()"></div></section>
      </div>
    </div>
  `,
  styles: `
    .ueber .programm-logo { display: block; margin-bottom: var(--ds-3); }
    .ueber .zusammenfassung { margin: 0; }
    .ueber .pfad { overflow-wrap: anywhere; }
    .ueber .lizenztext { white-space: pre-wrap; font: var(--ds-unterzeile); }
    .ueber .lizenzen { overflow-x: auto; font: var(--ds-unterzeile); }
    .ueber .lizenzen { p { margin: 0 0 var(--ds-4); } table { border-collapse: collapse; width: 100%; } th, td { text-align: left; vertical-align: top; padding: var(--ds-2) var(--ds-3) var(--ds-2) 0; border-bottom: 1px solid var(--ds-trenner); } }
  `,
})
export class UeberSeite {
  private readonly http = inject(HttpClient);
  protected readonly programm = signal<Programm | null>(null);
  protected readonly lizenzen = signal('');
  protected readonly lizenz = signal('');
  protected readonly fehler = signal<string | null>(null);

  constructor() {
    void this.laden();
  }

  private async laden(): Promise<void> {
    try {
      this.programm.set(await firstValueFrom(this.http.get<Programm>('/api/system/programm')));
      this.lizenzen.set(markdownZuHtml(await firstValueFrom(this.http.get('/anleitung/lizenzen.md', { responseType: 'text' }))));
      this.lizenz.set(await firstValueFrom(this.http.get('/anleitung/LICENSE', { responseType: 'text' })));
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }
}
