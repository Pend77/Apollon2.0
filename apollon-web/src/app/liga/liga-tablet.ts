import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, OnDestroy, signal, untracked } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { LigaAnzeige, LigaApi, LigaSatz, LigaTabletmatch } from '../api/liga-api';
import { fehlertext } from '../api/turnier-api';
import { DsSegment } from '../design/bausteine';
import { ergebnis, nachMatch, PFEILE, pfeilsumme, ringfarbe, scheiben, STATUS } from './liga-logik';
import { LigaTabelle } from './liga-tabelle';

const ART = 'apollon.liga.eingabe';

/** Tablet: Begegnungen des laufenden Wettkampftages, eine antippen und eingeben. */
@Component({
  selector: 'app-liga-tablet',
  imports: [RouterLink, LigaTabelle],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="ds" data-thema="hell">
      <div class="ds-seite">
        @if (daten(); as d) {
          <header class="ds-seitenkopf"><h1 class="ds-titel">{{ d.liga.name }}</h1>
            <p class="ds-unterzeile">{{ d.tag ? d.tag.nummer + '. Wettkampftag. Welche Begegnung wird eingegeben?' : 'Es gibt noch keinen Spielplan. Diese Seite zeigt ihn, sobald er da ist.' }}</p></header>
          @for (m of matches(); track m.match) {
            <section class="ds-gruppe">
              <h2 class="ds-gruppe-titel">Match {{ m.match }}@if (d.aktuellesMatch === m.match) {, läuft gerade}</h2>
              <ul class="ds-liste">
                @for (b of m.begegnungen; track b.id) {
                  <li><a class="ds-zeile" [routerLink]="['/eingabe/liga', id(), b.id]">
                    <span class="ds-zeile-text"><span class="ds-ueberschrift">{{ b.a?.name }} gegen {{ b.b?.name }}</span><span class="ds-unterzeile">Scheiben {{ scheiben(b) }}</span></span>
                    <strong>{{ ergebnis(b) }}</strong><span [class]="'ds-plakette ' + status[b.status].farbe">{{ status[b.status].text }}</span>
                  </a></li>
                }
              </ul>
            </section>
          }
          @if (d.tag) { <section class="ds-gruppe"><h2 class="ds-gruppe-titel">Tabelle</h2><app-liga-tabelle [zeilen]="d.tabelle" /></section> }
        } @else if (fehler(); as f) { <div class="ds-hinweis fehler" role="alert"><p>{{ f }}</p></div> }
      </div>
    </div>
  `,
  styles: `.ds { min-height: 100vh; }`,
})
export class LigaTablet implements OnDestroy {
  private readonly api = inject(LigaApi);
  readonly id = input.required<string>();
  protected readonly daten = signal<LigaAnzeige | null>(null);
  protected readonly fehler = signal<string | null>(null);
  protected readonly status = STATUS;
  protected readonly scheiben = scheiben;
  protected readonly ergebnis = ergebnis;
  protected readonly matches = computed(() => nachMatch((this.daten()?.begegnungen ?? []).filter((b) => b.status !== 'SPIELFREI' && b.status !== 'GESTRICHEN')));
  private readonly abfrage = setInterval(() => void this.laden(), 10_000);

  constructor() {
    queueMicrotask(() => void this.laden());
  }

  ngOnDestroy(): void {
    clearInterval(this.abfrage);
  }

  private async laden(): Promise<void> {
    try {
      this.daten.set(await firstValueFrom(this.api.anzeige(Number(this.id()))));
      this.fehler.set(null);
    } catch (e) {
      if (!this.daten()) this.fehler.set(fehlertext(e));
    }
  }
}

type Art = 'SUMME' | 'PFEILE';

function gemerkteArt(): Art {
  try {
    return localStorage.getItem(ART) === 'PFEILE' ? 'PFEILE' : 'SUMME';
  } catch {
    return 'SUMME';
  }
}

/** Tablet an der Scheibe: Satz für Satz, als Summe oder Pfeil für Pfeil. Vorläufig, bis das Büro den Zettel erfasst. */
@Component({
  selector: 'app-liga-tablet-match',
  imports: [RouterLink, DsSegment],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="ds" data-thema="hell">
      <div class="ds-seite">
        <a [routerLink]="['/eingabe/liga', id()]" class="ds-zurueck"><span class="ds-icon i-zurueck" aria-hidden="true"></span>Alle Begegnungen</a>
        @if (daten(); as d) {
          @let b = d.begegnung;
          <header class="ds-seitenkopf">
            <p class="ds-unterzeile">Match {{ b.match }}, Scheiben {{ scheiben(b) }}</p>
            <div class="liga-stand" role="status">
              <div><strong>{{ b.a?.name }}</strong><span class="ds-fussnote">{{ d.namenA.join(', ') }}</span></div>
              <span class="liga-punkte">{{ b.stand.satzpunkteA }} : {{ b.stand.satzpunkteB }}</span>
              <div class="rechts"><strong>{{ b.b?.name }}</strong><span class="ds-fussnote">{{ d.namenB.join(', ') }}</span></div>
            </div>
          </header>
          @if (fehler(); as f) { <div class="ds-hinweis fehler ds-gruppe" role="alert"><span class="ds-icon i-info" aria-hidden="true"></span><p>{{ f }}</p></div> }
          @if (d.gesperrt; as g) { <div class="ds-hinweis ds-gruppe"><span class="ds-icon i-info" aria-hidden="true"></span><p>{{ g }}</p></div> }
          @else if (b.stand.fertig && satz() === null) {
            <div class="ds-hinweis ds-gruppe"><span class="ds-icon i-haken" aria-hidden="true"></span><p>Das Match ist zu Ende. Bitte den Zettel unterschreiben und im Büro abgeben. Erst dann gilt das Ergebnis.</p></div>
          }

          @if (b.saetze.length) {
            <section class="ds-gruppe">
              <ul class="ds-liste">
                @for (s of b.saetze; track $index; let i = $index) {
                  <li><button type="button" class="ds-zeile" [disabled]="!!d.gesperrt" [attr.aria-label]="'Satz ' + (i + 1) + ' ändern'" (click)="bearbeiten(i)">
                    <span class="ds-unterzeile">Satz {{ i + 1 }}</span><span class="ds-zeile-text liga-mitte">{{ s.ringeA }}@if (s.abzugA) { (−{{ s.abzugA }})} : {{ s.ringeB }}@if (s.abzugB) { (−{{ s.abzugB }})}</span>
                    <strong>{{ b.standJeSatz[i] }}</strong>@if (!d.gesperrt) { <span class="ds-fussnote">ändern</span> }</button></li>
                }
              </ul>
            </section>
          }

          @if (!d.gesperrt && satz() !== null) {
            <section class="ds-karte ds-stapel">
              <div class="ds-reihe"><h2 class="ds-titel-2 ds-raum">Satz {{ satz()! + 1 }}</h2>
                <ds-segment [optionen]="arten" beschriftung="Wie wird eingegeben?" [wert]="art()" (wertChange)="artSetzen($event)" /></div>
              @if (art() === 'SUMME') {
                <div class="liga-zwei">
                  <label class="ds-feld"><span>{{ b.a?.name }}, Ringe</span><input class="ds-eingabe liga-gross" inputmode="numeric" maxlength="2" [value]="summeA()" (input)="summeA.set($any($event.target).value)" /></label>
                  <label class="ds-feld"><span>{{ b.b?.name }}, Ringe</span><input class="ds-eingabe liga-gross" inputmode="numeric" maxlength="2" [value]="summeB()" (input)="summeB.set($any($event.target).value)" (keydown.enter)="speichern()" /></label>
                </div>
              } @else {
                @for (s of pfeilseiten(); track s.seite) {
                  <div class="liga-pfeilreihe"><span class="liga-reihenkopf"><span>{{ s.name }}</span><strong class="ds-pfeil-summe">{{ s.summe }}</strong></span>
                    @for (w of s.felder; track $index) { <button type="button" class="ds-pfeil" [class.cursor]="cursor() === s.ab + $index" [attr.aria-label]="s.name + ', Pfeil ' + ($index + 1)" (click)="cursor.set(s.ab + $index)">{{ w }}</button> }
                  </div>
                }
                <div class="ds-tastatur liga-tasten" [class.viele]="tasten().length > 7">
                  @for (t of tasten(); track t) { <button type="button" [class]="'ds-taste ' + farbe(t)" (click)="taste(t)">{{ t }}</button> }
                </div>
              }
              <div class="ds-wizard-fuss liga-fuss">
                @if (b.saetze.length > satz()!) { <button type="button" class="ds-knopf schlicht" (click)="offenenSatz()">Abbrechen</button> }
                <button type="button" class="ds-knopf gefuellt gross" [disabled]="!voll() || speichert()" (click)="speichern()">Satz speichern</button>
              </div>
            </section>
          }
        } @else if (fehler(); as f) { <div class="ds-hinweis fehler" role="alert"><p>{{ f }}</p></div> }
      </div>
    </div>
  `,
  styles: `.ds { min-height: 100vh; } .liga-stand { display: grid; grid-template-columns: 1fr auto 1fr; gap: var(--ds-4); align-items: center; margin-top: var(--ds-3); }
    .liga-stand > div { display: flex; flex-direction: column; } .liga-stand strong { font: var(--ds-titel-2); } .rechts { text-align: right; } .liga-punkte { font: var(--ds-grosser-titel); white-space: nowrap; font-variant-numeric: tabular-nums; }
    .liga-zwei { display: grid; grid-template-columns: 1fr 1fr; gap: var(--ds-4); } .liga-gross { font: var(--ds-titel); min-height: 64px; text-align: center; }
    .liga-pfeilreihe { display: grid; grid-template-columns: repeat(6, 1fr); gap: var(--ds-2); } .liga-reihenkopf { grid-column: 1 / -1; display: flex; justify-content: space-between; } .liga-pfeilreihe .ds-pfeil { min-width: 0; padding: 0; }
    .liga-tasten { position: static; margin: 0; padding: 0; box-shadow: none; background: none; } .liga-tasten.viele { grid-template-columns: repeat(6, 1fr); } .liga-fuss { margin-top: 0; } .liga-mitte { text-align: center; font-variant-numeric: tabular-nums; }`,
})
export class LigaTabletMatch {
  private readonly api = inject(LigaApi);
  readonly id = input.required<string>();
  readonly match = input.required<string>();

  protected readonly daten = signal<LigaTabletmatch | null>(null);
  protected readonly fehler = signal<string | null>(null);
  protected readonly speichert = signal(false);
  protected readonly art = signal<Art>(gemerkteArt());
  /** Satz in Bearbeitung ab 0, null = keiner mehr offen. */
  protected readonly satz = signal<number | null>(null);
  protected readonly summeA = signal('');
  protected readonly summeB = signal('');
  /** Zwölf Felder: 0 bis 5 sind A, 6 bis 11 sind B. */
  private readonly pfeile = signal<string[]>(Array(2 * PFEILE).fill(''));
  protected readonly cursor = signal(0);

  /** Der Blankbogen schießt auf Vollauflagen und hat mehr Tasten, das sagt der Server. */
  protected readonly tasten = computed(() => this.daten()?.pfeilwerte ?? []);
  protected readonly farbe = ringfarbe;
  protected readonly scheiben = scheiben;
  protected readonly arten = [{ wert: 'SUMME' as Art, text: 'Summe' }, { wert: 'PFEILE' as Art, text: 'Pfeile' }];
  protected readonly pfeilseiten = computed(() => {
    const b = this.daten()?.begegnung;
    const p = this.pfeile();
    return [{ seite: 'A', name: b?.a?.name, ab: 0 }, { seite: 'B', name: b?.b?.name, ab: PFEILE }].map((s) => {
      const felder = p.slice(s.ab, s.ab + PFEILE);
      return { ...s, felder, summe: pfeilsumme(felder.filter((w) => w)) };
    });
  });
  protected readonly voll = computed(() => (this.art() === 'SUMME'
    ? [this.summeA(), this.summeB()].every((s) => /^\d{1,2}$/.test(s.trim())) : this.pfeile().every((w) => w)));

  constructor() {
    effect(() => {
      const id = Number(this.id());
      const match = Number(this.match());
      untracked(() => void this.laden(id, match));
    });
  }

  private async laden(id: number, match: number): Promise<void> {
    try {
      this.daten.set(await firstValueFrom(this.api.tablet(id, match)));
      this.fehler.set(null);
      this.offenenSatz();
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  /** Der nächste Satz, solange das Match nicht zu Ende ist. */
  protected offenenSatz(): void {
    const b = this.daten()?.begegnung;
    this.satz.set(!b || b.stand.fertig ? null : b.saetze.length);
    this.art.set(gemerkteArt());
    this.fuellen(null);
  }

  protected bearbeiten(i: number): void {
    const s = this.daten()?.begegnung.saetze[i] ?? null;
    this.satz.set(i);
    // Der Satz öffnet sich so, wie er eingegeben wurde
    this.art.set(s?.pfeileA && s.pfeileB ? 'PFEILE' : 'SUMME');
    this.fuellen(s);
  }

  private fuellen(s: LigaSatz | null): void {
    this.summeA.set(s ? String(s.ringeA) : '');
    this.summeB.set(s ? String(s.ringeB) : '');
    const leer = Array<string>(PFEILE).fill('');
    this.pfeile.set([...(s?.pfeileA ?? leer), ...(s?.pfeileB ?? leer)]);
    this.cursor.set(0);
  }

  protected artSetzen(a: Art): void {
    this.art.set(a);
    try {
      localStorage.setItem(ART, a);
    } catch {
      // ohne Speicher gilt die Wahl nur jetzt
    }
  }

  protected taste(w: string): void {
    const c = this.cursor();
    this.pfeile.update((l) => l.map((x, i) => (i === c ? w : x)));
    const leer = this.pfeile().findIndex((x, i) => i > c && !x);
    this.cursor.set(leer >= 0 ? leer : Math.min(c + 1, 2 * PFEILE - 1));
  }

  protected async speichern(): Promise<void> {
    const d = this.daten();
    const n = this.satz();
    if (!d || n === null || !this.voll() || this.speichert()) return;
    const alt = d.begegnung.saetze[n];
    const p = this.pfeile();
    const mitPfeilen = this.art() === 'PFEILE';
    const satz: LigaSatz = {
      ringeA: mitPfeilen ? 0 : Number(this.summeA()), ringeB: mitPfeilen ? 0 : Number(this.summeB()), abzugA: alt?.abzugA ?? 0, abzugB: alt?.abzugB ?? 0,
      pfeileA: mitPfeilen ? p.slice(0, PFEILE) : null, pfeileB: mitPfeilen ? p.slice(PFEILE) : null,
    };
    const saetze = [...d.begegnung.saetze];
    saetze[n] = satz;
    this.speichert.set(true);
    try {
      this.daten.set(await firstValueFrom(this.api.tabletSpeichern(Number(this.id()), d.begegnung.id, saetze, d.begegnung.version)));
      this.fehler.set(null);
      this.offenenSatz();
    } catch (e) {
      if (e instanceof HttpErrorResponse && e.status === 409) {
        await this.laden(Number(this.id()), d.begegnung.id);
        this.fehler.set('Ein anderes Gerät hat dieses Match inzwischen geändert. Bitte den letzten Satz prüfen.');
      } else this.fehler.set(fehlertext(e));
    } finally {
      this.speichert.set(false);
    }
  }
}
