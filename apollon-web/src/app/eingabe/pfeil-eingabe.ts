import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { EingabeApi, EingabeUebersicht, Eintrag, geraetename, ScheibeDaten } from '../api/eingabe-api';
import { fehlertext } from '../api/turnier-api';
import { Cursor, neuGesperrt, erstesLeeres, laufendeSummen, ohneLuecken, passe, passeKomplett, passenAnzahl, summe, weiter, vorgabeFuer } from './pfeile';

/**
 * W5 elektronische Erfassung: jeder Pfeil wird eingegeben, Passensumme und Gesamtsumme rechnet das Programm.
 * Reihenfolge wie auf dem Schießzettel: Passe für A, B, C, D, dann die nächste Passe.
 * Ist eine Passe für alle komplett, wird sie automatisch gespeichert. So sehen die Live-Ergebnisse jede Passe.
 */
@Component({
  selector: 'app-pfeil-eingabe',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="zettel-eingabe" [style.--spalten]="aktive().length">
      @for (si of aktive(); track si) {
        @let s = daten().schuetzen[si];
        <div class="ze-schuetze" [class.aktiv]="cursor()?.schuetze === si">
          <div class="ze-name">
            <span class="pos">{{ s.position }}</span>
            <span><strong>{{ s.name }}</strong><span class="leise">{{ s.klasse }}@if (bisher(si)) {, vorige Durchgänge {{ bisher(si) }}}</span></span>
          </div>
          @if (gesperrt()[si] && !pfeile()[si]?.length) {
            <p class="leise">Ergebnis vom Zettel</p>
          } @else {
          <table class="ze-tabelle">
            <thead><tr><th></th>@for (x of spalten(); track x) {<th>{{ x }}</th>}<th>Σ</th><th>Ges.</th></tr></thead>
            <tbody>
              @for (p of passenNummern(); track p) {
                @if (p * proPasse() < soll()[si]) {
                  @for (r of reihen(); track r) {
                    <tr [class.aktiv]="cursor()?.schuetze === si && cursorPasse() === p" [class.passenende]="r === reihen().length - 1">
                      @if (r === 0) { <td class="nr" [attr.rowspan]="reihen().length">{{ p + 1 }}</td> }
                      @for (x of spalten(); track x; let i = $index) {
                        @let nr = p * proPasse() + r * spalten().length + i;
                        @let w = pfeile()[si]?.[nr];
                        <td class="zelle">
                          <button type="button" [class]="'ze-feld wert-' + farbe(w)"
                                  [class.cursor]="cursor()?.schuetze === si && cursor()?.pfeil === nr"
                                  [attr.data-feld]="si + '-' + nr" [disabled]="gesperrt()[si]" (click)="feldWaehlen(si, nr)"
                                  [attr.aria-label]="s.name + ' ' + passenwort() + ' ' + (p + 1) + ' Pfeil ' + (r * spalten().length + i + 1)">{{ w ?? '' }}</button>
                        </td>
                      }
                      <td class="summe">{{ reihensumme(si, p, r) }}</td>
                      <td class="gesamt">{{ laufend(si)[p * reihen().length + r] ?? '' }}</td>
                    </tr>
                  }
                }
              }
            </tbody>
          </table>
          }
          <div class="ze-fuss"><span>Ringe</span><strong>{{ gesamt(si) }}</strong></div>
        </div>
      }
    </div>

    @if (fehler(); as f) { <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div> }
    @if (meldung(); as m) { <p class="hinweis erfolg" role="status">{{ m }}</p> }

    @if (cursor()) {
      @if (zonen(); as z) {
        <!-- Treffer nach Pfeil (07 B3): erst der Pfeil, der getroffen hat, dann die Zone -->
        @if (z.werte.length > 1 && trefferPfeil() === null) {
          <p class="leise">Mit welchem Pfeil wurde das Ziel getroffen?</p>
          <div class="tastatur treffer" role="group" aria-label="Pfeil, der getroffen hat">
            @for (w of z.werte; track $index) {
              <button type="button" class="taste neutral" (click)="trefferPfeil.set($index + 1)">{{ $index + 1 }}. Pfeil</button>
            }
            <button type="button" class="taste wert-m" (click)="tippen('M')">Kein Treffer</button>
            <button type="button" class="taste loeschen" (click)="loeschen()" aria-label="Ziel löschen">⌫</button>
          </div>
        } @else {
          @let pi = (trefferPfeil() ?? 1) - 1;
          <p class="leise">Welche Zone hat der {{ pi + 1 }}. Pfeil getroffen?</p>
          <div class="tastatur treffer" role="group" aria-label="Getroffene Zone">
            @for (zone of z.zonen; track zone; let zi = $index) {
              <button type="button" class="taste neutral" (click)="treffer(z.werte[pi][zi])">{{ zone }}: {{ z.werte[pi][zi] }}</button>
            }
            @if (z.werte.length > 1) {
              <button type="button" class="taste" (click)="trefferPfeil.set(null)">Anderer Pfeil</button>
            } @else {
              <button type="button" class="taste wert-m" (click)="tippen('M')">Kein Treffer</button>
            }
            <button type="button" class="taste loeschen" (click)="loeschen()" aria-label="Ziel löschen">⌫</button>
          </div>
        }
      } @else {
        <div class="tastatur" role="group" aria-label="Pfeilwert">
          @for (w of tastatur(); track w) {
            <button type="button" [class]="'taste wert-' + farbe(w)" (click)="tippen(w)">{{ w }}</button>
          }
          <button type="button" class="taste loeschen" (click)="loeschen()" aria-label="Pfeil löschen">⌫</button>
        </div>
      }
      <div class="eingabe-knoepfe">
        <span class="leise">Volle {{ passenwort() }}n werden automatisch gespeichert.</span>
        <button type="button" class="knopf zweitrangig" [disabled]="speichert()" (click)="speichern()">Jetzt speichern</button>
      </div>
    } @else if (!allesGesperrt()) {
      <p class="hinweis erfolg">Alle Pfeile dieses Durchgangs sind eingegeben.</p>
      <div class="eingabe-knoepfe">
        <button type="button" class="knopf zweitrangig" [disabled]="speichert()" (click)="speichern()">Speichern</button>
        <button type="button" class="knopf haupt gross" [disabled]="speichert()" (click)="speichernUndWeiter()">
          Speichern und weiter
        </button>
      </div>
    }
`,
})
export class PfeilEingabe {
  private readonly api = inject(EingabeApi);

  readonly turnier = input.required<number>();
  readonly u = input.required<EingabeUebersicht>();
  readonly daten = input.required<ScheibeDaten>();
  readonly distanz = input.required<number>();
  /** Nach jedem Speichern die neuen Daten (mit neuen Versionen) an die Seite geben. */
  readonly gespeichert = output<ScheibeDaten>();
  /** Distanz fertig: zur nächsten Scheibe oder Distanz. */
  readonly fertig = output<ScheibeDaten>();

  protected readonly pfeile = signal<(string | undefined)[][]>([]);
  protected readonly cursor = signal<Cursor | null>(null);
  protected readonly fehler = signal<string | null>(null);
  protected readonly meldung = signal<string | null>(null);
  protected readonly speichert = signal(false);

  /**
   * Pfeile je Passe. Nach SpO hängt sie nur am Turniertyp, ist also auf einer Scheibe für alle gleich.
   * Die Eingabe läuft Passe für Passe über alle Schützen, deshalb ein Wert je Scheibe.
   */
  protected readonly proPasse = computed(() => (this.daten().schuetzen[0] ? vorgabeFuer(this.daten().schuetzen[0], this.distanz()).pfeileProPasse : undefined) ?? this.u().pfeileProPasse);
  /** Pfeile je Schütze in dieser Distanz aus seiner Rundenvorgabe, 0 = schießt diese Distanz nicht. */
  protected readonly soll = computed(() =>
    this.daten().schuetzen.map((s) => (s.distanzen >= this.distanz() ? vorgabeFuer(s, this.distanz()).pfeile : 0)));
  /** Der Zettel ist im Büro erfasst, dann nimmt der Server hier keine Pfeile mehr an (14 M22 P3). */
  protected readonly gesperrt = computed(() =>
    this.daten().schuetzen.map((s) => !!s.ergebnisse.find((e) => e.distanz === this.distanz())?.zettel));
  /** Wie soll, aber 0 für Schützen mit erfasstem Zettel: Dorthin springt die Eingabe nicht. */
  private readonly einzugeben = computed(() => this.soll().map((n, i) => (this.gesperrt()[i] ? 0 : n)));
  protected readonly allesGesperrt = computed(() => this.einzugeben().every((n) => n === 0));
  protected readonly passen = computed(() => passenAnzahl(Math.max(0, ...this.soll()), this.proPasse()));
  /** Tastatur mit den erlaubten Werten der Auflage des Schützen, bei dem der Cursor steht. */
  protected readonly tastatur = computed(() => {
    const c = this.cursor();
    const s = c ? this.daten().schuetzen[c.schuetze] : undefined;
    return s ? vorgabeFuer(s, this.distanz()).pfeilwerte : this.u().pfeilwerte;
  });
  /** Zonentabelle des Schützen am Cursor bei Treffer nach Pfeil, sonst null (Tastatur mit Pfeilwerten). */
  protected readonly zonen = computed(() => {
    const c = this.cursor();
    const s = c ? this.daten().schuetzen[c.schuetze] : undefined;
    return s ? vorgabeFuer(s, this.distanz()).zonen : null;
  });
  /** Gewählter Pfeil bei Treffer nach Pfeil (ab 1), null = noch nicht gewählt. */
  protected readonly trefferPfeil = signal<number | null>(null);
  protected readonly passenwort = computed(() =>
    this.u().typ === 'FELD' || this.u().typ === 'DREI_D' || this.u().eingabeart === 'TREFFER_NACH_PFEIL' ? 'Ziel' : 'Passe');

  constructor() {
    // Neue Daten oder andere Distanz: Pfeile übernehmen und an der ersten Lücke weitermachen
    effect(() => {
      const d = this.daten();
      const dist = this.distanz();
      untracked(() => {
        const gleicheDistanz = dist === this.geladeneDistanz && d.scheibe === this.geladeneScheibe;
        const lokal = this.pfeile();
        const p = d.schuetzen.map((s, si) => {
          const server = [...(s.ergebnisse.find((x) => x.distanz === dist)?.pfeile ?? [])] as (string | undefined)[];
          // Während des Speicherns weitergetippte Pfeile behalten: lokal beginnt mit dem Serverstand und ist länger
          const l = gleicheDistanz && !this.gesperrt()[si] ? lokal[si] ?? [] : [];
          const istFortsetzung = l.length > server.length && server.every((x, i) => x === l[i]);
          return istFortsetzung ? [...l] : server;
        });
        this.geladeneDistanz = dist;
        this.geladeneScheibe = d.scheibe;
        this.pfeile.set(p);
        const c = erstesLeeres(p, this.proPasse(), this.einzugeben());
        this.cursor.set(c);
        this.sichtbarMachen();
      });
    });
  }

  /** Schützen, die in diesem Durchgang schießen (Index in daten().schuetzen). */
  protected readonly aktive = computed(() => this.soll().map((s, i) => (s > 0 ? i : -1)).filter((i) => i >= 0));
  protected readonly passenNummern = computed(() => Array.from({ length: this.passen() }, (_, i) => i));
  /** Höchstens 3 Pfeile je Reihe wie auf dem Schießzettel. Im Freien (6 je Passe) zwei Reihen je Passe, jede mit eigener Summe. */
  protected readonly spalten = computed(() => Array.from({ length: Math.min(3, this.proPasse()) }, (_, i) => i + 1));
  protected readonly reihen = computed(() => Array.from({ length: Math.ceil(this.proPasse() / 3) }, (_, i) => i));
  protected readonly cursorPasse = computed(() => {
    const c = this.cursor();
    return c ? Math.floor(c.pfeil / this.proPasse()) : -1;
  });

  /** Summe einer Reihe. Im Freien hat jede der zwei Reihen einer Passe ihre eigene Summe (04_Offene_Fragen Nr. 19). */
  protected reihensumme(si: number, p: number, r: number): number | string {
    const f = passe(this.pfeile()[si] ?? [], p * this.reihen().length + r, this.spalten().length);
    return f.some((x) => x) ? summe(f) : '';
  }

  /** Laufende Gesamtsumme nach jeder Reihe. */
  protected laufend(si: number): (number | null)[] {
    return laufendeSummen(this.pfeile()[si] ?? [], this.spalten().length, this.passen() * this.reihen().length);
  }

  protected gesamt(si: number): number {
    if (this.gesperrt()[si]) return this.daten().schuetzen[si].ergebnisse.find((e) => e.distanz === this.distanz())!.ringe;
    return summe(this.pfeile()[si] ?? []);
  }

  protected bisher(si: number): number {
    return this.daten().schuetzen[si].ergebnisse.filter((e) => e.distanz !== this.distanz()).reduce((a, e) => a + e.ringe, 0);
  }

  /** Farben wie auf der Auflage (nur Halle und im Freien). */
  protected farbe(w: string | undefined): string {
    if (!w) return 'leer';
    if (w === 'M') return 'm';
    if (this.u().typ !== 'HALLE' && this.u().typ !== 'FREILUFT') return 'neutral';
    const r = w === 'X' ? 10 : Number(w);
    return r >= 9 ? 'gold' : r >= 7 ? 'rot' : r >= 5 ? 'blau' : r >= 3 ? 'schwarz' : 'weiss';
  }

  private sichtbarMachen(): void {
    const c = this.cursor();
    if (!c) return;
    setTimeout(() => document.querySelector(`[data-feld="${c.schuetze}-${c.pfeil}"]`)?.scrollIntoView({ block: 'nearest' }));
  }

  protected feldWaehlen(si: number, nr: number): void {
    if (nr >= this.einzugeben()[si]) return;
    this.cursor.set({ schuetze: si, pfeil: nr });
    this.meldung.set(null);
  }

  /** Treffer nach Pfeil: Wert aus der Tabelle eintragen, danach wieder mit der Wahl des Pfeils beginnen. */
  protected treffer(wert: string): void {
    this.tippen(wert);
  }

  protected tippen(wert: string): void {
    const c = this.cursor();
    if (!c) return;
    this.trefferPfeil.set(null);
    const p = this.pfeile().map((l) => [...l]);
    p[c.schuetze][c.pfeil] = wert;
    this.pfeile.set(p);
    this.meldung.set(null);
    const passeNr = Math.floor(c.pfeil / this.proPasse());
    // nach einer Korrektur mitten drin an der ersten Lücke weitermachen
    const naechster = weiter(c, this.proPasse(), this.einzugeben());
    const ziel = naechster && !p[naechster.schuetze][naechster.pfeil] ? naechster : erstesLeeres(p, this.proPasse(), this.einzugeben());
    this.cursor.set(ziel);
    this.sichtbarMachen();
    if (passeKomplett(p, passeNr, this.proPasse(), this.einzugeben())) void this.speichern();
  }

  protected loeschen(): void {
    const c = this.cursor();
    if (!c) return;
    const p = this.pfeile().map((l) => [...l]);
    if (p[c.schuetze][c.pfeil]) {
      p[c.schuetze][c.pfeil] = undefined;
    } else if (c.pfeil > 0) {
      p[c.schuetze][c.pfeil - 1] = undefined;
      this.cursor.set({ schuetze: c.schuetze, pfeil: c.pfeil - 1 });
    }
    // Liste hinten kürzen, damit keine leeren Plätze stehen bleiben
    while (p[c.schuetze].length && !p[c.schuetze][p[c.schuetze].length - 1]) p[c.schuetze].pop();
    this.pfeile.set(p);
  }

  private geladeneDistanz = 0;
  private geladeneScheibe = 0;
  /** Speichern der Reihe nach: Kommt während eines Speicherns ein neuer Wunsch, wird danach noch einmal gespeichert. */
  private nochmal = false;

  async speichern(): Promise<ScheibeDaten | null> {
    if (this.speichert()) {
      this.nochmal = true;
      return null;
    }
    const neu = await this.einmalSpeichern();
    if (this.nochmal) {
      this.nochmal = false;
      return this.speichern();
    }
    return neu;
  }

  private async einmalSpeichern(): Promise<ScheibeDaten | null> {
    const d = this.daten();
    const eintraege: Eintrag[] = [];
    for (let si = 0; si < d.schuetzen.length; si++) {
      const s = d.schuetzen[si];
      if (!this.einzugeben()[si]) continue;
      const liste = ohneLuecken(this.pfeile()[si] ?? []);
      if (liste === null) {
        this.fehler.set(`Bei ${s.name} fehlt ein Pfeil zwischen zwei eingegebenen.`);
        return null;
      }
      const alt = s.ergebnisse.find((e) => e.distanz === this.distanz());
      if (!liste.length && !alt) continue;
      eintraege.push({ teilnehmerId: s.teilnehmerId, ringe: null, zaehler1: null, zaehler2: null, pfeile: liste,
        version: alt ? alt.version : null });
    }
    if (!eintraege.length) return d;
    this.speichert.set(true);
    this.meldung.set(null);
    try {
      const neu = await firstValueFrom(this.api.speichern(this.turnier(), d.durchgang, d.scheibe, this.distanz(),
        eintraege, geraetename() || 'unbekannt', false));
      this.fehler.set(null);
      this.meldung.set('Gespeichert.');
      this.gespeichert.emit(neu);
      return neu;
    } catch (e) {
      this.fehler.set(fehlertext(e));
      await this.zettelNachladen(d);
      return null;
    } finally {
      this.speichert.set(false);
    }
  }

  /** Hat das Büro inzwischen einen Zettel erfasst, zeigt die Seite das statt nur einer Fehlermeldung. */
  private async zettelNachladen(alt: ScheibeDaten): Promise<void> {
    const neu = await firstValueFrom(this.api.scheibe(this.turnier(), alt.durchgang, alt.scheibe)).catch(() => null);
    if (!neu || !neuGesperrt(alt, neu, this.distanz(), 'zettel')) return;
    this.fehler.set(null);
    this.gespeichert.emit(neu);
  }

  protected async speichernUndWeiter(): Promise<void> {
    const neu = await this.speichern();
    if (neu) this.fertig.emit(neu);
  }
}
