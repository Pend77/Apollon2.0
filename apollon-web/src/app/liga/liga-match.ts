import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { LigaApi, LigaMatch, LigaMeldung, MatchGrund, MatchWertung } from '../api/liga-api';
import { fehlertext } from '../api/turnier-api';
import { GRUENDE, leereZeile, meldungText, saetzeAus, SatzZeile, scheiben, STATUS, zeilenAus } from './liga-logik';
import { HilfeKnopf } from '../hilfe/hilfe-knopf';

/**
 * Büro: Zettel einer Begegnung erfassen. Der Zettel führt, was am Tablet eingegeben wurde, steht schon in den Feldern.
 * Enter geht von Feld zu Feld, im letzten Feld speichert es und öffnet die nächste Begegnung.
 */
@Component({
  selector: 'app-liga-match',
  imports: [HilfeKnopf, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="ds" data-thema="hell">
      <div class="ds-seite breit">
        @if (daten(); as d) {
          @let b = d.begegnung;
          <a [routerLink]="['/liga', id(), 'tag', b.tag]" class="ds-zurueck"><span class="ds-icon i-zurueck" aria-hidden="true"></span>{{ b.tag }}. Wettkampftag</a>
          <header class="ds-seitenkopf">
            <h1 class="ds-titel">{{ b.a?.name }} gegen {{ b.b?.name }} <app-hilfe stelle="liga#ein-wettkampftag" /></h1>
            <div class="ds-reihe"><span class="ds-unterzeile">Match {{ b.match }}, Scheiben {{ scheiben(b) }}</span><span [class]="'ds-plakette ' + status[b.status].farbe">{{ status[b.status].text }}</span>
              @if (b.saetze.length || b.wertung !== 'GESCHOSSEN') { <strong>Stand {{ b.stand.satzpunkteA }} : {{ b.stand.satzpunkteB }}</strong> }</div>
          </header>
          @if (fehler(); as f) { <div class="ds-hinweis fehler ds-gruppe" role="alert"><span class="ds-icon i-info" aria-hidden="true"></span><p>{{ f }}</p></div> }
          @if (b.status === 'VORLAEUFIG') { <div class="ds-hinweis ds-gruppe"><span class="ds-icon i-info" aria-hidden="true"></span><p>Die Werte kommen vom Tablet. Bitte mit dem unterschriebenen Zettel vergleichen.</p></div> }

          <section class="ds-gruppe">
            <h2 class="ds-gruppe-titel">Wie ging das Match aus?</h2>
            <div class="ds-wahl">
              @for (w of wertungen(); track w.wert) { <button type="button" [attr.aria-pressed]="wertung() === w.wert" (click)="wertungSetzen(w.wert)">{{ w.text }}</button> }
            </div>
            @if (wertung() !== 'GESCHOSSEN') {
              <h3 class="ds-gruppe-titel liga-grund">Warum?</h3>
              <div class="ds-wahl">@for (g of gruende; track g.wert) { <button type="button" [attr.aria-pressed]="grund() === g.wert" (click)="grund.set(g.wert)">{{ g.text }}</button> }</div>
            }
          </section>

          @if (wertung() !== 'BEIDE_VERLIEREN') {
            <section class="ds-gruppe">
              <h2 class="ds-gruppe-titel">{{ allein() ? 'Ringe der Mannschaft, die allein schießt (kann leer bleiben)' : 'Ringe je Satz vom Zettel' }}</h2>
              <div class="ds-tabellenrahmen">
                <table class="ds-tabelle">
                  <thead><tr><th>Satz</th>@if (allein() !== 'B') { <th>{{ b.a?.name }}</th><th>Abzug</th> }@if (allein() !== 'A') { <th>{{ b.b?.name }}</th><th>Abzug</th> }@if (!allein()) { <th class="zahl">Stand</th> }</tr></thead>
                  <tbody>
                    @for (z of zeilen(); track $index; let i = $index) {
                      <tr>
                        <td>{{ i + 1 }}</td>
                        @if (allein() !== 'B') {
                        <td><input class="ds-eingabe liga-ringe" inputmode="numeric" maxlength="2" [value]="z.a" [attr.aria-label]="'Satz ' + (i + 1) + ', Ringe ' + b.a?.name" (input)="zeile(i, { a: $any($event.target).value })" (keydown.enter)="enter($event)" /></td>
                        <td><button type="button" class="ds-knopf schlicht" [attr.aria-label]="'Satz ' + (i + 1) + ', Abzug ' + b.a?.name" (click)="zeile(i, { abzugA: naechsterAbzug(z.abzugA) })">{{ z.abzugA ? '−' + z.abzugA : '0' }}</button></td>
                        }
                        @if (allein() !== 'A') {
                        <td><input class="ds-eingabe liga-ringe" inputmode="numeric" maxlength="2" [value]="z.b" [attr.aria-label]="'Satz ' + (i + 1) + ', Ringe ' + b.b?.name" (input)="zeile(i, { b: $any($event.target).value })" (keydown.enter)="enter($event)" /></td>
                        <td><button type="button" class="ds-knopf schlicht" [attr.aria-label]="'Satz ' + (i + 1) + ', Abzug ' + b.b?.name" (click)="zeile(i, { abzugB: naechsterAbzug(z.abzugB) })">{{ z.abzugB ? '−' + z.abzugB : '0' }}</button></td>
                        }
                        @if (!allein()) { <td class="zahl">{{ geaendert() ? '' : b.standJeSatz[i] }}</td> }
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
              <p class="ds-gruppe-fuss">{{ allein() ? 'Die Ringe stehen im Ergebnis. An 2 : 0 Matchpunkten und 6 : 0 Satzpunkten ändern sie nichts.' : 'Nach 6 Satzpunkten ist Schluss, die übrigen Zeilen bleiben leer.' }} Ein Tipp auf den Abzug zieht je Verstoß 10 Ringe ab.</p>
            </section>
          }

          <section class="ds-gruppe liga-aufstellung">
            @for (s of seiten(); track s.seite) {
              <div>
                <h2 class="ds-gruppe-titel">Wer schoss für {{ s.name }}?</h2>
                @if (s.liste.length) {
                  <div class="ds-wahl">@for (m of s.liste; track m.id) { <button type="button" [attr.aria-pressed]="s.gewaehlt.includes(m.id)" (click)="waehlen(s.seite, m)">{{ meldungText(m) }}</button> }</div>
                } @else { <p class="ds-unterzeile">Die Meldeliste ist leer. <a [routerLink]="['/liga', id(), 'mannschaft', s.mannschaft]">Jetzt ausfüllen</a></p> }
                @for (h of s.hinweise; track h) { <p class="ds-fussnote liga-warnung">{{ h }}</p> }
              </div>
            }
          </section>

          <div class="ds-wizard-fuss">
            <button type="button" class="ds-knopf schlicht" [disabled]="speichert()" (click)="speichern(false)">{{ b.status === 'AMTLICH' ? 'Zurück auf vorläufig' : 'Nur zwischenspeichern' }}</button>
            <button type="button" class="ds-knopf gefuellt gross" [disabled]="speichert()" (click)="speichern(true)">{{ d.naechstes ? 'Amtlich, nächster Zettel' : 'Amtlich' }}</button>
          </div>
        } @else if (fehler(); as f) { <div class="ds-hinweis fehler" role="alert"><p>{{ f }}</p></div> }
      </div>
    </div>
  `,
  styles: `.ds { min-height: 100vh; } .liga-ringe { max-width: 96px; font-variant-numeric: tabular-nums; } .liga-warnung { color: var(--ds-orange); margin-top: var(--ds-2); } .liga-grund { margin-top: var(--ds-4); }
    .liga-aufstellung { display: grid; grid-template-columns: repeat(auto-fit, minmax(300px, 1fr)); gap: var(--ds-6); }`,
})
export class LigaMatchSeite {
  private readonly api = inject(LigaApi);
  private readonly router = inject(Router);

  readonly id = input.required<string>();
  readonly match = input.required<string>();

  protected readonly daten = signal<LigaMatch | null>(null);
  protected readonly fehler = signal<string | null>(null);
  protected readonly speichert = signal(false);
  protected readonly geaendert = signal(false);
  protected readonly wertung = signal<MatchWertung>('GESCHOSSEN');
  protected readonly grund = signal<MatchGrund | null>(null);
  protected readonly zeilen = signal<SatzZeile[]>([]);
  private readonly a = signal<number[]>([]);
  private readonly b = signal<number[]>([]);

  protected readonly status = STATUS;
  protected readonly gruende = GRUENDE;
  protected readonly scheiben = scheiben;
  protected readonly meldungText = meldungText;
  /** Bei einem kampflosen Sieg die Mannschaft, die angetreten ist. */
  protected readonly allein = computed(() => (this.wertung() === 'A_VERLIERT' ? 'B' : this.wertung() === 'B_VERLIERT' ? 'A' : null));
  protected readonly wertungen = computed<{ wert: MatchWertung; text: string }[]>(() => {
    const m = this.daten()?.begegnung;
    return [
      { wert: 'GESCHOSSEN', text: 'Beide haben geschossen' }, { wert: 'A_VERLIERT', text: `${m?.a?.name} verliert kampflos` },
      { wert: 'B_VERLIERT', text: `${m?.b?.name} verliert kampflos` }, { wert: 'BEIDE_VERLIEREN', text: 'Beide verlieren kampflos' },
    ];
  });
  protected readonly seiten = computed(() => {
    const d = this.daten();
    if (!d) return [];
    return [
      { seite: 'A' as const, name: d.begegnung.a?.name, mannschaft: d.begegnung.a?.id, liste: d.meldelisteA, gewaehlt: this.a(), hinweise: d.hinweiseA },
      { seite: 'B' as const, name: d.begegnung.b?.name, mannschaft: d.begegnung.b?.id, liste: d.meldelisteB, gewaehlt: this.b(), hinweise: d.hinweiseB },
    ];
  });

  constructor() {
    effect(() => {
      const id = Number(this.id());
      const match = Number(this.match());
      untracked(() => void this.laden(id, match));
    });
  }

  private async laden(id: number, match: number): Promise<void> {
    try {
      this.zeigen(await firstValueFrom(this.api.match(id, match)));
      this.fehler.set(null);
      setTimeout(() => document.querySelector<HTMLInputElement>('.liga-ringe')?.focus());
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  private zeigen(d: LigaMatch): void {
    this.daten.set(d);
    this.wertung.set(d.begegnung.wertung);
    this.grund.set(d.begegnung.grund);
    this.zeilen.set(zeilenAus(d.begegnung.saetze));
    this.a.set(d.aufstellungA);
    this.b.set(d.aufstellungB);
    this.geaendert.set(false);
  }

  protected wertungSetzen(w: MatchWertung): void {
    const d = this.daten();
    // War das Match kampflos, stehen beide Seiten nur noch in den Werten vom Tablet
    if (w === 'GESCHOSSEN' && d && d.begegnung.wertung !== 'GESCHOSSEN' && this.wertung() !== w) this.zeilen.set(zeilenAus(d.tablet));
    this.wertung.set(w);
    if (w === 'GESCHOSSEN') this.grund.set(null);
    if (!this.zeilen().length) this.zeilen.set(Array.from({ length: 5 }, leereZeile));
  }

  protected zeile(i: number, a: Partial<SatzZeile>): void {
    this.zeilen.update((l) => l.map((z, n) => (n === i ? { ...z, ...a } : z)));
    this.geaendert.set(true);
  }

  protected naechsterAbzug(n: number): number {
    return n >= 30 ? 0 : n + 10;
  }

  protected waehlen(seite: 'A' | 'B', m: LigaMeldung): void {
    (seite === 'A' ? this.a : this.b).update((l) => (l.includes(m.id) ? l.filter((x) => x !== m.id) : [...l, m.id]));
  }

  /** Weiter zum nächsten Feld. Ist das nächste leer, obwohl die Zeile voll ist, bleibt es dem Menschen überlassen. */
  protected enter(e: Event): void {
    e.preventDefault();
    const felder = [...document.querySelectorAll<HTMLInputElement>('.liga-ringe')];
    const i = felder.indexOf(e.target as HTMLInputElement);
    // Enter in einer leeren Zeile oder im letzten Feld heißt: fertig
    if (i === felder.length - 1 || ((this.allein() || i % 2 === 0) && !felder[i].value.trim())) void this.speichern(true);
    else felder[i + 1].select();
  }

  protected async speichern(amtlich: boolean): Promise<void> {
    const d = this.daten();
    if (!d || this.speichert()) return;
    const { saetze, fehler } = this.wertung() === 'BEIDE_VERLIEREN' ? { saetze: [], fehler: null } : saetzeAus(this.zeilen(), this.allein());
    if (fehler) return this.fehler.set(fehler);
    this.speichert.set(true);
    try {
      const neu = await firstValueFrom(this.api.matchSpeichern(Number(this.id()), d.begegnung.id, {
        wertung: this.wertung(), grund: this.grund(), saetze, aufstellungA: this.a(), aufstellungB: this.b(), amtlich, version: d.begegnung.version,
      }));
      this.fehler.set(null);
      this.zeigen(neu);
      // Hinweise zur Aufstellung soll das Büro erst lesen
      if (amtlich && !neu.hinweiseA.length && !neu.hinweiseB.length) {
        await this.router.navigate(neu.naechstes ? ['/liga', this.id(), 'match', neu.naechstes] : ['/liga', this.id(), 'tag', neu.begegnung.tag]);
      }
    } catch (e) {
      if (e instanceof HttpErrorResponse && e.status === 409) {
        await this.laden(Number(this.id()), d.begegnung.id);
        this.fehler.set('Ein anderes Gerät hat dieses Match inzwischen geändert. Hier steht jetzt der neue Stand, bitte noch einmal prüfen.');
      } else this.fehler.set(fehlertext(e));
    } finally {
      this.speichert.set(false);
    }
  }
}
