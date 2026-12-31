import { ChangeDetectionStrategy, Component, computed, effect, input, output, signal, untracked } from '@angular/core';
import { MatchEingabe, MatchPfeile, Seite } from '../../api/finale-api';
import {
  anfrage, erstesLeeres, farbe, kopie, leer, MatchCursor, Pfeilstand, satzVoll, Schuetzenstand, schuetzeAn, setze,
  setzeSchuetze, stechenVoll, summe, weiter, wertAn,
} from './match-logik';

/**
 * Pfeile eines Finalmatches eingeben (07 D3), auf dem Tablet und in der Zettelmaske des Büros.
 * Je Satz eine Zeile mit den Pfeilen beider Seiten, dazu Summe und Stand. Den Stand rechnet der Server.
 * TABLET: Ist ein Satz voll, wird gespeichert, danach bietet die Seite nur noch so viele Sätze an, wie der Server sagt.
 * ZETTEL: alle Zeilen des Zettels, gespeichert wird mit dem Knopf.
 */
@Component({
  selector: 'app-match-pfeile',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <table class="ze-tabelle match-tabelle">
      <!-- Feste Breiten für beide Seiten: ohne sie nahm die linke fast den ganzen Platz ein -->
      <colgroup>
        <col class="satz" />
        @for (seite of seiten; track seite) {
          @for (i of pfeilNummern(); track i) { <col /> }
          <col class="summe" />
        }
        @if (modus() === 'TABLET') { <col class="stand" /> }
      </colgroup>
      <thead>
        <tr>
          <th></th>
          <th [attr.colspan]="daten().pfeileJeSatz + 1">{{ daten().a?.name ?? 'A' }}</th>
          <th [attr.colspan]="daten().pfeileJeSatz + 1">{{ daten().b?.name ?? 'B' }}</th>
          @if (modus() === 'TABLET') { <th>Stand</th> }
        </tr>
      </thead>
      <tbody>
        @for (s of satzNummern(); track s) {
          <tr [class.aktiv]="cursor()?.satz === s">
            <td class="nr">{{ daten().wort }} {{ s + 1 }}</td>
            @for (seite of seiten; track seite) {
              @for (i of pfeilNummern(); track i) {
                @let w = wertVon(seite, s, i);
                <td class="zelle">
                  <button type="button" [class]="'ze-feld wert-' + farbeVon(w)" [disabled]="gesperrt()"
                          [class.cursor]="istCursor(seite, s, i)" (click)="waehlen(seite, s, i)"
                          [attr.aria-label]="name(seite) + ', ' + daten().wort + ' ' + (s + 1) + ', Pfeil ' + (i + 1) + werText(seite, s, i)">{{ w ?? '' }}@if (kuerzel(seite, s, i); as k) {<small class="kuerzel">{{ k }}</small>}</button>
                </td>
              }
              <td class="summe">{{ satzsumme(seite, s) }}</td>
            }
            @if (modus() === 'TABLET') { <td class="gesamt">{{ daten().standJeSatz[s] ?? '' }}</td> }
          </tr>
        }
        @if (mitStechen()) {
          <tr class="stechen" [class.aktiv]="cursor()?.satz === -1">
            <td class="nr">Stechen</td>
            @for (seite of seiten; track seite) {
              <td [attr.colspan]="daten().pfeileJeSatz" class="stechfelder">
                @for (i of stechNummern(); track i) {
                  @let w = wertVon(seite, -1, i);
                  <button type="button" [class]="'ze-feld wert-' + farbeVon(w)" [disabled]="gesperrt()"
                          [class.cursor]="istCursor(seite, -1, i)" (click)="waehlen(seite, -1, i)"
                          [attr.aria-label]="name(seite) + ', Stechen, Pfeil ' + (i + 1) + werText(seite, -1, i)">{{ w ?? '' }}@if (kuerzel(seite, -1, i); as k) {<small class="kuerzel">{{ k }}</small>}</button>
                }
              </td>
              <td class="summe">{{ stechsumme(seite) }}</td>
            }
            @if (modus() === 'TABLET') { <td></td> }
          </tr>
        }
      </tbody>
    </table>

    @if (naeherFrage()) {
      <fieldset class="naeher">
        <legend>Wer ist näher am Zentrum?@if (modus() === 'ZETTEL') { <span class="leise"> Nur bei gleichem Stechen.</span> }</legend>
        <div class="knopfreihe">
          @for (seite of seiten; track seite) {
            <button type="button" class="knopf" [class.haupt]="naeher() === seite" [class.zweitrangig]="naeher() !== seite"
                    [disabled]="gesperrt()" (click)="naeherWaehlen(seite)">{{ name(seite) }}</button>
          }
          @if (modus() === 'ZETTEL' && naeher()) {
            <button type="button" class="knopf zweitrangig" (click)="naeher.set(null)">Keine Angabe</button>
          }
        </div>
      </fieldset>
    }

    @if (cursor() && !gesperrt() && mannschaft().length) {
      <div class="wer-schiesst" role="group" aria-label="Wer schießt für {{ name(cursor()!.seite) }}?">
        <span>Wer schießt? <span class="leise">(freiwillig)</span></span>
        @for (m of mannschaft(); track m.id) {
          <button type="button" class="knopf" [class.haupt]="gewaehlt() === m.id" [class.zweitrangig]="gewaehlt() !== m.id"
                  [attr.aria-pressed]="gewaehlt() === m.id" (click)="schuetzeWaehlen(m.id)">{{ m.kuerzel }} <small>{{ m.name }}</small></button>
        }
      </div>
    }
    @if (cursor() && !gesperrt()) {
      <div class="tastatur" role="group" aria-label="Pfeilwert">
        @for (w of tastatur(); track w) {
          <button type="button" [class]="'taste wert-' + farbeVon(w)" (click)="tippen(w)">{{ w }}</button>
        }
        <button type="button" class="taste loeschen" (click)="loeschen()" aria-label="Pfeil löschen">⌫</button>
      </div>
    }
  `,
})
export class MatchPfeileEingabe {
  readonly daten = input.required<MatchEingabe>();
  /** TABLET speichert nach jedem vollen Satz, ZETTEL zeigt alle Zeilen und speichert mit dem Knopf der Seite. */
  readonly modus = input<'TABLET' | 'ZETTEL'>('TABLET');
  readonly gesperrt = input(false);
  /** TABLET: nach jedem vollen Satz und nach dem Stechen. */
  readonly speichern = output<MatchPfeile>();

  protected readonly seiten: Seite[] = ['A', 'B'];
  protected readonly pfeile = signal<Pfeilstand>(leer());
  protected readonly cursor = signal<MatchCursor | null>(null);
  protected readonly naeher = signal<Seite | null>(null);
  /** Team-Finale (13 B1): wer welchen Pfeil geschossen hat, und wer je Seite gerade schießt. */
  private readonly wer = signal<Schuetzenstand>({ a: [], b: [], stechenA: [], stechenB: [] });
  private readonly amSchuss = signal<Record<Seite, number | null>>({ A: null, B: null });

  /** Eingabe für den Zettel: der aktuelle Stand als Anfrage. */
  readonly stand = computed(() => this.alsAnfrage());

  /** Mitglieder der Seite, für die gerade eingegeben wird. Beim Einzel leer. */
  protected readonly mannschaft = computed(() => this.team(this.cursor()?.seite));
  /** Im gefüllten Feld der Schütze dieses Pfeils, sonst wer gerade schießt. */
  protected readonly gewaehlt = computed(() => {
    const c = this.cursor();
    if (!c) return null;
    return wertAn(this.pfeile(), c) ? schuetzeAn(this.wer(), c) : this.amSchuss()[c.seite];
  });

  constructor() {
    // Neue Daten vom Server (nach dem Speichern): Stand übernehmen, Cursor auf das erste leere Feld
    effect(() => {
      const d = this.daten();
      untracked(() => {
        this.pfeile.set(kopie(d.saetzeA, d.saetzeB, d.stechenA, d.stechenB));
        this.wer.set({ a: d.mitgliederA, b: d.mitgliederB, stechenA: d.stechenMitgliederA, stechenB: d.stechenMitgliederB });
        this.naeher.set(d.naeher);
        this.cursor.set(erstesLeeres(this.pfeile(), d.pfeileJeSatz, this.saetze(), d.stechenPfeile, this.mitStechen()));
      });
    });
  }

  /** Sichtbare Sätze. TABLET: die vollständigen und, solange das Match läuft, der nächste. */
  protected readonly saetze = computed(() => {
    const d = this.daten();
    if (this.modus() === 'ZETTEL') return d.saetze;
    const lokal = Math.max(this.pfeile().a.length, this.pfeile().b.length);
    return Math.min(d.saetze, Math.max(lokal, d.summenA.length + (d.weitererSatz ? 1 : 0)));
  });
  protected readonly satzNummern = computed(() => Array.from({ length: this.saetze() }, (_, i) => i));
  protected readonly pfeilNummern = computed(() => Array.from({ length: this.daten().pfeileJeSatz }, (_, i) => i));
  protected readonly stechNummern = computed(() => Array.from({ length: this.daten().stechenPfeile }, (_, i) => i));
  protected readonly mitStechen = computed(() => this.modus() === 'ZETTEL' || this.daten().stechenNoetig
    || this.pfeile().stechenA.some((w) => !!w) || this.pfeile().stechenB.some((w) => !!w));
  /** TABLET: erst wenn das Stechen voll ist und der Server noch Gleichstand meldet. ZETTEL: immer anbieten. */
  protected readonly naeherFrage = computed(() => this.modus() === 'ZETTEL'
    ? true
    : this.daten().stechenNoetig && stechenVoll(this.pfeile(), this.daten().stechenPfeile));
  protected readonly tastatur = computed(() => {
    const c = this.cursor();
    return c?.seite === 'B' ? this.daten().werteB : this.daten().werteA;
  });
  /** Satz und Passe auf der Scheibe mit Farben, Ziele und Stände ohne. */
  private readonly scheibe = computed(() => this.daten().wort === 'Satz' || this.daten().wort === 'Passe');

  protected name(seite: Seite): string {
    return (seite === 'A' ? this.daten().a?.name : this.daten().b?.name) ?? seite;
  }

  protected wertVon(seite: Seite, satz: number, pfeil: number): string | undefined {
    return wertAn(this.pfeile(), { seite, satz, pfeil });
  }

  protected farbeVon(w: string | undefined): string {
    return farbe(w, this.scheibe());
  }

  protected istCursor(seite: Seite, satz: number, pfeil: number): boolean {
    const c = this.cursor();
    return !!c && c.seite === seite && c.satz === satz && c.pfeil === pfeil;
  }

  protected satzsumme(seite: Seite, satz: number): string {
    const l = (seite === 'A' ? this.pfeile().a : this.pfeile().b)[satz];
    return l && l.some((w) => !!w) ? String(summe(l)) : '';
  }

  protected stechsumme(seite: Seite): string {
    const l = seite === 'A' ? this.pfeile().stechenA : this.pfeile().stechenB;
    return l.some((w) => !!w) ? String(summe(l)) : '';
  }

  private team(seite: Seite | undefined) {
    return seite === 'A' ? this.daten().teamA : seite === 'B' ? this.daten().teamB : [];
  }

  private alsAnfrage(naeher = this.naeher()): MatchPfeile {
    return anfrage(this.pfeile(), naeher, this.daten().teamA.length || this.daten().teamB.length ? this.wer() : undefined);
  }

  private schuetze(seite: Seite, satz: number, pfeil: number) {
    const id = schuetzeAn(this.wer(), { seite, satz, pfeil });
    return id === null ? undefined : this.team(seite).find((m) => m.id === id);
  }

  protected kuerzel(seite: Seite, satz: number, pfeil: number): string {
    return this.wertVon(seite, satz, pfeil) ? this.schuetze(seite, satz, pfeil)?.kuerzel ?? '' : '';
  }

  protected werText(seite: Seite, satz: number, pfeil: number): string {
    const m = this.wertVon(seite, satz, pfeil) ? this.schuetze(seite, satz, pfeil) : undefined;
    return m ? ', ' + m.name : '';
  }

  /** Noch einmal getippt heißt: doch keine Angabe. In einem gefüllten Feld ändert es nur diesen Pfeil. */
  protected schuetzeWaehlen(id: number): void {
    const c = this.cursor();
    if (!c) return;
    const neu = this.gewaehlt() === id ? null : id;
    if (!wertAn(this.pfeile(), c)) {
      this.amSchuss.update((x) => ({ ...x, [c.seite]: neu }));
      return;
    }
    this.wer.set(setzeSchuetze(this.wer(), c, neu));
    const voll = c.satz < 0 ? stechenVoll(this.pfeile(), this.daten().stechenPfeile)
      : satzVoll(this.pfeile(), c.satz, this.daten().pfeileJeSatz);
    if (this.modus() === 'TABLET' && voll) this.speichern.emit(this.alsAnfrage());
  }

  protected waehlen(seite: Seite, satz: number, pfeil: number): void {
    this.cursor.set({ seite, satz, pfeil });
  }

  protected tippen(w: string): void {
    const c = this.cursor();
    if (!c) return;
    const d = this.daten();
    // Beim Berichtigen eines Pfeils bleibt sein Schütze
    if (!wertAn(this.pfeile(), c)) this.wer.set(setzeSchuetze(this.wer(), c, this.amSchuss()[c.seite]));
    this.pfeile.set(setze(this.pfeile(), c, w));
    const naechster = weiter(c, d.pfeileJeSatz, this.saetze(), d.stechenPfeile);
    if (this.modus() === 'TABLET') {
      const satzFertig = c.satz >= 0 && satzVoll(this.pfeile(), c.satz, d.pfeileJeSatz);
      const stechenFertig = c.satz < 0 && stechenVoll(this.pfeile(), d.stechenPfeile);
      if (satzFertig || stechenFertig) {
        this.cursor.set(null);
        this.speichern.emit(this.alsAnfrage());
        return;
      }
    }
    this.cursor.set(naechster ?? erstesLeeres(this.pfeile(), d.pfeileJeSatz, this.saetze(), d.stechenPfeile, this.mitStechen()));
  }

  protected loeschen(): void {
    const c = this.cursor();
    if (!c) return;
    this.pfeile.set(setze(this.pfeile(), c, ''));
  }

  protected naeherWaehlen(seite: Seite): void {
    this.naeher.set(seite);
    if (this.modus() === 'TABLET') this.speichern.emit(this.alsAnfrage(seite));
  }
}
