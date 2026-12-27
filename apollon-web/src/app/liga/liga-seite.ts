import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom, Observable } from 'rxjs';
import { datumLesbar } from '../ablauf/stationen';
import { LigaApi, LigaMannschaft, LigaProtokoll, LigaTag, LigaUebersicht, LigaZeile } from '../api/liga-api';
import { fehlertext } from '../api/turnier-api';
import { stechgruppen } from './liga-logik';
import { LigaTabelle } from './liga-tabelle';
import { HilfeKnopf } from '../hilfe/hilfe-knopf';

/** Eine Liga: Tabelle, Wettkampftage, Mannschaften und Abschluss (14 M21). */
@Component({
  selector: 'app-liga-seite',
  imports: [HilfeKnopf, RouterLink, LigaTabelle, DatePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="ds" data-thema="hell">
      <div class="ds-seite breit">
        <a routerLink="/liga" class="ds-zurueck"><span class="ds-icon i-zurueck" aria-hidden="true"></span>Alle Ligen</a>
        @if (daten(); as d) {
          <header class="ds-seitenkopf">
            <h1 class="ds-grosser-titel">{{ d.liga.name }} <app-hilfe stelle="liga" /></h1>
            <p class="ds-unterzeile">@if (d.liga.stufe) {{{ d.liga.stufe }}, }{{ d.liga.bogen }}, Saison {{ d.liga.saisonText }}@switch (d.liga.abschluss) {
              @case ('REGULAER') {, abgeschlossen} @case ('ABBRUCH') {, abgebrochen, die Tabelle gilt} @case ('GESTRICHEN') {, abgebrochen und gestrichen} }</p>
          </header>
          @if (fehler(); as f) { <div class="ds-hinweis fehler ds-gruppe" role="alert"><span class="ds-icon i-info" aria-hidden="true"></span><p>{{ f }}</p></div> }
          @for (h of d.hinweise; track h) { <div class="ds-hinweis ds-gruppe"><span class="ds-icon i-info" aria-hidden="true"></span><p>{{ h }}</p></div> }

          @if (naechster(); as t) {
            <div class="ds-karte betont ds-stapel ds-gruppe">
              <div>
                <h2 class="ds-titel-2">{{ t.nummer }}. Wettkampftag</h2>
                <p class="ds-unterzeile">{{ t.gesetzt ? t.amtlich + ' von ' + t.matches + ' Begegnungen sind amtlich.' : 'Der Spielplan fehlt noch.' }}</p>
              </div>
              <div><a class="ds-knopf gefuellt gross" [routerLink]="['/liga', d.liga.id, 'tag', t.nummer]">{{ t.gesetzt ? 'Weiter erfassen' : 'Zum Spielplan' }}</a></div>
            </div>
          }

          @for (g of gruppen(); track g[0].id) {
            <section class="ds-karte ds-stapel ds-gruppe">
              <h2 class="ds-titel-2">Wie endete das Stechen um Platz {{ g[0].platz }}?</h2>
              <p class="ds-unterzeile">Bitte die Mannschaften in der Reihenfolge antippen, der Sieger zuerst.</p>
              <div class="ds-wahl">
                @for (z of g; track z.id) {
                  <button type="button" [attr.aria-pressed]="stechen().includes(z.id)" (click)="stechenWaehlen(z)">{{ platzImStechen(z, g) }}{{ z.name }}</button>
                }
              </div>
              <div><button type="button" class="ds-knopf gefuellt" [disabled]="!alleGewaehlt(g)" (click)="stechenSpeichern(g)">Stechen eintragen</button></div>
            </section>
          }

          <section class="ds-gruppe">
            <h2 class="ds-gruppe-titel">Tabelle</h2>
            <app-liga-tabelle [zeilen]="d.tabelle" />
            @if (d.vorlaeufig) { <p class="ds-gruppe-fuss">Vorläufig: Es zählen Matches mit, deren Zettel noch nicht erfasst ist.</p> }
            @if (d.aufAbstieg) { <p class="ds-gruppe-fuss">{{ d.aufAbstieg }}</p> }
          </section>

          <section class="ds-gruppe">
            <h2 class="ds-gruppe-titel">Wettkampftage</h2>
            <ul class="ds-liste">
              @for (t of d.tage; track t.nummer) {
                <li><a class="ds-zeile" [routerLink]="['/liga', d.liga.id, 'tag', t.nummer]">
                  <span class="ds-zeile-text">
                    <span class="ds-ueberschrift">{{ t.nummer }}. Wettkampftag</span>
                    <span class="ds-unterzeile">{{ t.datum ? datum(t.datum) : 'Datum noch offen' }}@if (t.ort) {, {{ t.ort }}}@if (t.ausrichter) {, Ausrichter {{ t.ausrichter }}}</span>
                  </span>
                  <span class="ds-plakette" [class.gruen]="t.fertig" [class.blau]="t.gesetzt && !t.fertig">{{ t.fertig ? 'fertig' : t.gesetzt ? t.amtlich + ' von ' + t.matches : 'offen' }}</span>
                  <span class="ds-icon i-weiter" aria-hidden="true"></span>
                </a></li>
              }
            </ul>
          </section>

          <section class="ds-gruppe">
            <h2 class="ds-gruppe-titel">Mannschaften und Meldelisten</h2>
            <ul class="ds-liste">
              @for (m of d.mannschaften; track m.id) {
                <li><a class="ds-zeile" [routerLink]="['/liga', d.liga.id, 'mannschaft', m.id]">
                  <span class="ds-zeile-text">
                    <span class="ds-ueberschrift">{{ m.name }}</span>
                    <span class="ds-unterzeile">{{ m.meldungen.length === 1 ? '1 Schütze' : m.meldungen.length + ' Schützen' }} gemeldet@if (m.verein && m.verein !== m.name) {, {{ m.verein }}}</span>
                  </span>
                  @if (m.gestrichen) { <span class="ds-plakette">gestrichen</span> } @else if (hinweise(m)) { <span class="ds-plakette orange">bitte prüfen</span> }
                  <span class="ds-icon i-weiter" aria-hidden="true"></span>
                </a></li>
              }
            </ul>
          </section>

          <section class="ds-gruppe">
            <h2 class="ds-gruppe-titel">Drucken und zeigen</h2>
            <ul class="ds-liste">
              <li><a class="ds-zeile" [href]="api.pdf(d.liga.id, 'TABELLE')" target="_blank"><span class="ds-zeile-text">Tabelle als PDF</span><span class="ds-icon i-weiter" aria-hidden="true"></span></a></li>
              @if (gemeldete()) { <li><a class="ds-zeile" [href]="api.pdf(d.liga.id, 'STARTNUMMERN')" target="_blank"><span class="ds-zeile-text"><span>Startnummern für den Köcher</span>
                <span class="ds-unterzeile">Vier auf einem Blatt zum Ausschneiden. Einzelne gibt es auf der Seite der Mannschaft.</span></span><span class="ds-icon i-weiter" aria-hidden="true"></span></a></li> }
              <li><a class="ds-zeile" [href]="api.html(d.liga.id)"><span class="ds-zeile-text">Tabelle für die Internetseite herunterladen</span><span class="ds-icon i-weiter" aria-hidden="true"></span></a></li>
              <li><a class="ds-zeile" [routerLink]="['/monitor/liga', d.liga.id]" target="_blank"><span class="ds-zeile-text">Anzeige für den Fernseher öffnen</span><span class="ds-icon i-weiter" aria-hidden="true"></span></a></li>
            </ul>
          </section>

          <section class="ds-gruppe">
            <h2 class="ds-gruppe-titel">Saison</h2>
            <ul class="ds-liste">
              @if (d.liga.abschluss) {
                <li><a class="ds-zeile" routerLink="/liga/neu" [queryParams]="{ von: d.liga.id }"><span class="ds-zeile-text"><span class="ds-ueberschrift">Neue Saison anlegen</span>
                  <span class="ds-unterzeile">Übernimmt die Mannschaften und setzt sie nach dieser Tabelle</span></span><span class="ds-icon i-weiter" aria-hidden="true"></span></a></li>
                <li><button type="button" class="ds-zeile" (click)="oeffnen()"><span class="ds-zeile-text">Saison wieder öffnen</span></button></li>
              } @else {
                <li><a class="ds-zeile" [routerLink]="['/liga', d.liga.id, 'einstellungen']"><span class="ds-zeile-text">Namen, Termine und Mannschaften ändern</span><span class="ds-icon i-weiter" aria-hidden="true"></span></a></li>
                @if (d.liga.startnummern === 'FORTLAUFEND' && !begonnen()) {
                  <li><button type="button" class="ds-zeile" (click)="neuNummerieren()"><span class="ds-zeile-text"><span>Startnummern neu nummerieren</span>
                    <span class="ds-unterzeile">Bisher zählt jede Mannschaft ab 1. Danach hat jede ihren 100er Bereich: 101, 102 für die erste</span></span></button></li>
                }
                @if (alleFertig()) {
                  <li><button type="button" class="ds-zeile" (click)="abschliessen(false)"><span class="ds-zeile-text"><span class="ds-ueberschrift">Saison abschließen</span></span></button></li>
                } @else {
                  <li><button type="button" class="ds-zeile" (click)="abschliessen(true)"><span class="ds-zeile-text"><span>Saison vorzeitig abbrechen</span>
                    <span class="ds-unterzeile">Ab zwei vollständigen Wettkampftagen gilt die Tabelle, sonst ist die Saison gestrichen</span></span></button></li>
                }
                @if (!begonnen()) { <li><button type="button" class="ds-zeile" (click)="loeschen()"><span class="ds-zeile-text liga-rot">Diese Liga löschen</span></button></li> }
              }
              <li><button type="button" class="ds-zeile" [attr.aria-expanded]="!!protokoll()" (click)="protokollZeigen()"><span class="ds-zeile-text">Was wurde geändert?</span></button></li>
            </ul>
            @if (protokoll(); as p) {
              @if (!p.length) { <p class="ds-gruppe-fuss">Bisher wurde nichts Amtliches geändert.</p> } @else {
                <div class="ds-tabellenrahmen liga-protokoll"><table class="ds-tabelle">
                  <thead><tr><th>Wann</th><th>Was</th><th>Vorher</th><th>Nachher</th><th>Warum</th></tr></thead>
                  <tbody>@for (e of p; track $index) { <tr><td>{{ e.zeitpunkt | date: 'dd.MM.yyyy HH:mm' }}</td><td>{{ e.betrifft }}, {{ e.feld }}</td><td>{{ e.alt }}</td><td>{{ e.neu }}</td><td>{{ e.grund }}</td></tr> }</tbody>
                </table></div>
              }
            }
          </section>
        } @else if (fehler(); as f) {
          <div class="ds-hinweis fehler" role="alert"><span class="ds-icon i-info" aria-hidden="true"></span><p>{{ f }}</p></div>
        } @else { <p class="ds-unterzeile">Wird geladen ...</p> }
      </div>
    </div>
  `,
  styles: `.ds { min-height: 100vh; } .liga-rot { color: var(--ds-rot); } .liga-protokoll { margin-top: var(--ds-4); }`,
})
export class LigaSeite {
  protected readonly api = inject(LigaApi);
  private readonly router = inject(Router);

  readonly id = input.required<string>();

  protected readonly daten = signal<LigaUebersicht | null>(null);
  protected readonly fehler = signal<string | null>(null);
  protected readonly protokoll = signal<LigaProtokoll[] | null>(null);
  /** Reihenfolge des Stechens, wie angetippt. */
  protected readonly stechen = signal<number[]>([]);
  protected readonly datum = datumLesbar;

  protected readonly naechster = computed<LigaTag | null>(() => {
    const d = this.daten();
    return !d || d.liga.abschluss ? null : (d.tage.find((t) => !t.fertig) ?? null);
  });
  protected readonly alleFertig = computed(() => !!this.daten()?.tage.every((t) => t.fertig));
  protected readonly begonnen = computed(() => !!this.daten()?.tage.some((t) => t.amtlich > 0));
  protected readonly gemeldete = computed(() => !!this.daten()?.mannschaften.some((m) => m.meldungen.length));
  protected readonly gruppen = computed(() => (this.daten()?.liga.abschluss ? [] : stechgruppen(this.daten()?.tabelle ?? [])));

  constructor() {
    effect(() => void this.tun(this.api.lesen(Number(this.id()))));
  }

  private async tun(a: Observable<LigaUebersicht>): Promise<void> {
    try {
      this.daten.set(await firstValueFrom(a));
      this.fehler.set(null);
      this.protokoll.set(null);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected hinweise(m: LigaMannschaft): boolean {
    return m.ausschluss || m.meldungen.some((x) => x.hinweise.length > 0);
  }

  protected stechenWaehlen(z: LigaZeile): void {
    this.stechen.update((l) => (l.includes(z.id) ? l.filter((x) => x !== z.id) : [...l, z.id]));
  }

  private reihenfolge(g: LigaZeile[]): number[] {
    return this.stechen().filter((x) => g.some((z) => z.id === x));
  }

  protected platzImStechen(z: LigaZeile, g: LigaZeile[]): string {
    const i = this.reihenfolge(g).indexOf(z.id);
    return i < 0 ? '' : `${i + 1}. `;
  }

  protected alleGewaehlt(g: LigaZeile[]): boolean {
    return this.reihenfolge(g).length === g.length;
  }

  protected async stechenSpeichern(g: LigaZeile[]): Promise<void> {
    await this.tun(this.api.stechen(Number(this.id()), this.reihenfolge(g)));
    this.stechen.set([]);
  }

  protected abschliessen(abbruch: boolean): void {
    const frage = abbruch ? 'Soll die Saison wirklich vorzeitig enden? Danach wird nichts mehr geschossen.' : this.gruppen().length
      ? 'Einige Mannschaften stehen gleich, das Stechen fehlt noch. Soll die Saison trotzdem abgeschlossen werden?' : 'Soll die Saison abgeschlossen werden?';
    if (confirm(frage)) void this.tun(this.api.abschliessen(Number(this.id()), abbruch));
  }

  protected neuNummerieren(): void {
    if (confirm('Sollen alle Schützen neue Startnummern bekommen? Schon gedruckte Nummern gelten dann nicht mehr.')) void this.tun(this.api.neuNummerieren(Number(this.id())));
  }

  protected oeffnen(): void {
    void this.tun(this.api.oeffnen(Number(this.id())));
  }

  protected async loeschen(): Promise<void> {
    if (!confirm('Soll diese Liga gelöscht werden? Schützen und Vereine bleiben.')) return;
    try {
      await firstValueFrom(this.api.loeschen(Number(this.id())));
      await this.router.navigate(['/liga']);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected async protokollZeigen(): Promise<void> {
    if (this.protokoll()) return this.protokoll.set(null);
    try {
      this.protokoll.set(await firstValueFrom(this.api.protokoll(Number(this.id()))));
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }
}
