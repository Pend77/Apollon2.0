import { ChangeDetectionStrategy, Component, computed, effect, inject, input, OnDestroy, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom, Observable } from 'rxjs';
import { datumLesbar } from '../ablauf/stationen';
import { LigaApi, LigaDokument, LigaWettkampftag } from '../api/liga-api';
import { fehlertext } from '../api/turnier-api';
import { gemerkteAdresse } from '../shared/qr-adresse';
import { ergebnis, nachMatch, scheiben, STATUS } from './liga-logik';
import { HilfeKnopf } from '../hilfe/hilfe-knopf';

const ABFRAGE_MS = 10_000;

/** Ein Wettkampftag: Setzliste, Spielplan, Begegnungen und Drucksachen (14 M21). */
@Component({
  selector: 'app-liga-tag',
  imports: [HilfeKnopf, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="ds" data-thema="hell">
      <div class="ds-seite breit">
        <a [routerLink]="['/liga', id()]" class="ds-zurueck"><span class="ds-icon i-zurueck" aria-hidden="true"></span>{{ daten()?.liga?.name ?? 'Liga' }}</a>
        @if (daten(); as d) {
          <header class="ds-seitenkopf">
            <h1 class="ds-grosser-titel">{{ d.tag.nummer }}. Wettkampftag <app-hilfe stelle="liga#ein-wettkampftag" /></h1>
            <p class="ds-unterzeile">{{ d.tag.datum ? datum(d.tag.datum) : 'Datum noch offen' }}@if (d.tag.ort) {, {{ d.tag.ort }}}@if (d.tag.ausrichter) {, Ausrichter {{ d.tag.ausrichter }}}</p>
          </header>
          @if (fehler(); as f) { <div class="ds-hinweis fehler ds-gruppe" role="alert"><span class="ds-icon i-info" aria-hidden="true"></span><p>{{ f }}</p></div> }

          @for (h of d.hinweise; track h) { <div class="ds-hinweis ds-gruppe"><span class="ds-icon i-info" aria-hidden="true"></span><p>{{ h }}</p></div> }

          @if (!d.tag.gesetzt) {
            <section class="ds-karte ds-stapel ds-gruppe">
              <h2 class="ds-titel-2">Soll der Spielplan so entstehen?</h2>
              <p class="ds-unterzeile">{{ d.tag.nummer === 1 ? 'Gesetzt wird nach der Reihenfolge beim Anlegen der Liga.' : 'Gesetzt wird nach der Tabelle des letzten Wettkampftages.' }} Jede Mannschaft trifft einmal auf jede andere.</p>
              <ol class="liga-setzliste">@for (s of d.setzliste; track s.id) { <li>{{ s.name }}</li> }</ol>
              <div><button type="button" class="ds-knopf gefuellt gross" (click)="tun(api.spielplan(+id(), d.tag.nummer))">Spielplan erstellen</button></div>
            </section>
          } @else {
            @if (d.tag.fertig) {
              <div class="ds-hinweis ds-gruppe"><span class="ds-icon i-haken" aria-hidden="true"></span><p>Alle Begegnungen sind amtlich.</p></div>
            } @else if (naechste(); as n) {
              <div class="ds-karte betont ds-stapel ds-gruppe">
                <div><h2 class="ds-titel-2">Match {{ n.match }}, Scheiben {{ scheiben(n) }}</h2><p class="ds-unterzeile">{{ n.a?.name }} gegen {{ n.b?.name }}</p></div>
                <div><a class="ds-knopf gefuellt gross" [routerLink]="['/liga', id(), 'match', n.id]">Nächsten Zettel erfassen</a></div>
              </div>
            }
            @for (m of matches(); track m.match) {
              <section class="ds-gruppe">
                <h2 class="ds-gruppe-titel">Match {{ m.match }}@if (d.aktuellesMatch === m.match) {, läuft gerade}</h2>
                <ul class="ds-liste">
                  @for (b of m.begegnungen; track b.id) {
                    <li>
                      @if (b.status === 'SPIELFREI' || b.status === 'GESTRICHEN') {
                        <div class="ds-zeile"><span class="ds-zeile-text ds-unterzeile">{{ b.a?.name ?? b.b?.name }}@if (b.a && b.b) { gegen {{ b.b.name }}}</span><span class="ds-plakette">{{ status[b.status].text }}</span></div>
                      } @else {
                        <a class="ds-zeile" [routerLink]="['/liga', id(), 'match', b.id]">
                          <span class="ds-fussnote liga-scheibe">Scheiben {{ scheiben(b) }}</span>
                          <span class="ds-zeile-text">{{ b.a?.name }} gegen {{ b.b?.name }}</span>
                          <strong class="liga-ergebnis">{{ ergebnis(b) }}</strong>
                          <span [class]="'ds-plakette ' + status[b.status].farbe">{{ status[b.status].text }}</span>
                          <span class="ds-icon i-weiter" aria-hidden="true"></span>
                        </a>
                      }
                    </li>
                  }
                </ul>
              </section>
            }

            <section class="ds-gruppe">
              <h2 class="ds-gruppe-titel">Drucken und zeigen</h2>
              <ul class="ds-liste">
                <li><div class="ds-zeile">
                  <span class="ds-zeile-text"><span>Für wen werden die Zettel gedruckt?</span><span class="ds-unterzeile">Gilt für Meldezettel und Matchzettel</span></span>
                  <select class="ds-eingabe liga-feld" aria-label="Für welchen Verein?" (change)="verein.set(+$any($event.target).value || null)"><option value="">alle Vereine</option>@for (s of d.setzliste; track s.id) { <option [value]="s.id">{{ s.name }}</option> }</select>
                  <select class="ds-eingabe liga-feld" aria-label="Welches Match? Nur für Matchzettel" (change)="match.set(+$any($event.target).value || null)"><option value="">alle Matches</option>@for (m of matches(); track m.match) { <option [value]="m.match">nur Match {{ m.match }}</option> }</select>
                </div></li>
                @for (p of drucke; track p.dokument) {
                  <li><a class="ds-zeile" [href]="druck(p.dokument, d.tag.nummer)" target="_blank"><span class="ds-zeile-text"><span>{{ p.name }}</span><span class="ds-unterzeile">{{ p.text }}</span></span><span class="ds-icon i-weiter" aria-hidden="true"></span></a></li>
                }
                <li><a class="ds-zeile" [routerLink]="['/monitor/liga', id()]" target="_blank"><span class="ds-zeile-text"><span>Anzeige für den Fernseher</span><span class="ds-unterzeile">Tabelle und laufende Matches</span></span><span class="ds-icon i-weiter" aria-hidden="true"></span></a></li>
              </ul>
            </section>

            @if (!d.liga.abschluss) {
              <section class="ds-gruppe">
                <h2 class="ds-gruppe-titel">Abzug und Spielplan</h2>
                <ul class="ds-liste">
                  <li><div class="ds-zeile">
                    <span class="ds-zeile-text"><span>Abzug durch den Kampfrichter</span><span class="ds-unterzeile">Satzpunkte, die am Ende des Tages abgehen. 0 nimmt den Abzug zurück.</span></span>
                    <select #m class="ds-eingabe liga-feld" aria-label="Welche Mannschaft?">@for (s of d.setzliste; track s.id) { <option [value]="s.id">{{ s.name }}</option> }</select>
                    <input #p class="ds-eingabe liga-zahl" type="number" min="0" max="50" value="1" aria-label="Wie viele Satzpunkte?" />
                    <button type="button" class="ds-knopf getoent" (click)="abzug(+m.value, +p.value)">Eintragen</button>
                  </div></li>
                  @if (leer()) { <li><button type="button" class="ds-zeile" (click)="verwerfen()"><span class="ds-zeile-text liga-rot">Spielplan verwerfen</span></button></li> }
                </ul>
                @if (meldung(); as x) { <p class="ds-gruppe-fuss" role="status">{{ x }}</p> }
              </section>
            }
          }
        } @else if (fehler(); as f) { <div class="ds-hinweis fehler" role="alert"><p>{{ f }}</p></div> }
      </div>
    </div>
  `,
  styles: `.ds { min-height: 100vh; } .liga-setzliste { margin: 0; padding-left: var(--ds-8); line-height: 1.7; } .liga-scheibe { width: 120px; } .liga-ergebnis { font-variant-numeric: tabular-nums; }
    .liga-rot { color: var(--ds-rot); } .liga-feld { width: auto; max-width: 240px; } .liga-zahl { width: 84px; } .ds-zeile { flex-wrap: wrap; } .ds-zeile-text { min-width: 200px; }`,
})
export class LigaTagSeite implements OnDestroy {
  protected readonly api = inject(LigaApi);

  readonly id = input.required<string>();
  readonly tag = input.required<string>();

  protected readonly daten = signal<LigaWettkampftag | null>(null);
  protected readonly fehler = signal<string | null>(null);
  protected readonly meldung = signal<string | null>(null);
  protected readonly adresse = gemerkteAdresse();
  /** Auswahl für den Druck, null = alle. */
  protected readonly verein = signal<number | null>(null);
  protected readonly match = signal<number | null>(null);
  protected readonly datum = datumLesbar;
  protected readonly status = STATUS;
  protected readonly scheiben = scheiben;
  protected readonly ergebnis = ergebnis;
  protected readonly matches = computed(() => nachMatch(this.daten()?.begegnungen ?? []));
  /** Zuerst die fertig geschossenen, dann das nächste offene. */
  protected readonly naechste = computed(() => {
    const b = this.daten()?.begegnungen ?? [];
    return b.find((x) => x.status === 'VORLAEUFIG') ?? b.find((x) => x.status === 'OFFEN' || x.status === 'LAEUFT') ?? null;
  });
  protected readonly leer = computed(() => (this.daten()?.begegnungen ?? []).every((b) => ['OFFEN', 'SPIELFREI', 'GESTRICHEN'].includes(b.status)));
  protected readonly drucke = [
    { dokument: 'SPIELPLAN' as const, name: 'Spielplan', text: 'Alle Matches mit Scheiben, zum Aushängen' },
    { dokument: 'MELDEZETTEL' as const, name: 'Meldezettel', text: 'Eine Seite je Verein mit allen Matches zum Ausschneiden, für die Aufstellung' },
    { dokument: 'MATCHZETTEL' as const, name: 'Matchzettel', text: 'Je Verein ein eigenes Exemplar, nach Verein und Match sortiert, mit Code für das Tablet' },
    { dokument: 'WETTKAMPFTAG' as const, name: 'Ergebnis des Wettkampftages', text: 'Alle Begegnungen und die Tabelle' },
  ];

  private readonly abfrage = setInterval(() => {
    if (this.daten()?.tag.gesetzt && !this.daten()?.tag.fertig) void this.laden(true);
  }, ABFRAGE_MS);

  constructor() {
    effect(() => {
      this.id();
      this.tag();
      void this.laden(false);
    });
  }

  ngOnDestroy(): void {
    clearInterval(this.abfrage);
  }

  /** @param still bei kurzer Netzstörung bleibt der letzte Stand stehen */
  private async laden(still: boolean): Promise<void> {
    try {
      this.daten.set(await firstValueFrom(this.api.tag(Number(this.id()), Number(this.tag()))));
    } catch (e) {
      if (!still) this.fehler.set(fehlertext(e));
    }
  }

  protected async tun(a: Observable<LigaWettkampftag>): Promise<void> {
    try {
      this.daten.set(await firstValueFrom(a));
      this.fehler.set(null);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected druck(dokument: LigaDokument, tag: number): string {
    const zettel = dokument === 'MATCHZETTEL';
    return this.api.pdf(Number(this.id()), dokument, { tag, adresse: this.adresse, mannschaft: zettel || dokument === 'MELDEZETTEL' ? this.verein() : null, match: zettel ? this.match() : null });
  }

  protected verwerfen(): void {
    if (confirm('Soll der Spielplan dieses Wettkampftages verworfen werden? Es gibt noch keine Ergebnisse.')) void this.tun(this.api.spielplanVerwerfen(Number(this.id()), Number(this.tag())));
  }

  protected async abzug(mannschaft: number, punkte: number): Promise<void> {
    try {
      await firstValueFrom(this.api.abzug(Number(this.id()), Number(this.tag()), mannschaft, punkte));
      this.fehler.set(null);
      const name = this.daten()?.setzliste.find((s) => s.id === mannschaft)?.name;
      this.meldung.set(`Eingetragen: ${name}, ${punkte} ${punkte === 1 ? 'Satzpunkt' : 'Satzpunkte'} Abzug.`);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }
}
