import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { Baum, BaumMatch, BaumSeite } from '../api/finalbaum-api';
import { Flagge } from '../shared/flagge';
import { spalten, titel, verlauf } from './finalbaum-logik';
import { dritter, platzDreiOhneGegner, seitenname } from './ohne-gegner';

/**
 * Ein Finalbaum zum Lesen (07 D4), auf der Seite /finale/:id und im Monitor in der Ansicht Finale.
 * Je Runde eine Spalte, je Match beide Seiten mit Satzpunkten (oder Ringen) und den Summen je Satz.
 * Laufende Matches sind hervorgehoben, vorläufige (ohne unterschriebenen Zettel) kursiv.
 */
@Component({
  selector: 'app-finalbaum-anzeige',
  imports: [Flagge],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="finalbaum">
      @if (mitTitel()) { <h2>{{ name() }}</h2> }
      <div class="finalbaum-spalten" [style.--spalten]="spalten().length">
        @for (sp of spalten(); track sp.name) {
          <div class="finalbaum-spalte">
            @for (r of sp.runden; track r.runde) {
              <h3>{{ r.name }}@if (r.uhrzeit) {, {{ r.uhrzeit }} Uhr}</h3>
              <div class="finalbaum-matches">
                @for (m of r.matches; track m.id) {
                  @if (platzDreiOhneGegner(r.runde, m)) {
                    <article class="finalbaum-match" [class.vorlaeufig]="m.vorlaeufig">
                      @if (m.vorlaeufig) { <span class="finalbaum-marke">vorläufig</span> }
                      <div class="finalbaum-zeile" [class.sieger]="!!m.sieger">
                        <span class="setz">{{ (m.a ?? m.b)?.setz ?? '' }}</span>
                        <span class="name">
                          @if (m.a ?? m.b; as x) {
                            {{ x.name }}@if (x.nation) { <app-flagge [nation]="x.nation" [flagge]="x.flagge" /> }
                          } @else { <span class="leer">{{ dritter(m) }}</span> }
                          @if ((m.a ?? m.b)?.vereinszusatz; as v) { <small>{{ v }}</small> }
                          <small>Platz 3 ohne Gegner</small>
                        </span>
                        <span class="punkte"></span>
                      </div>
                    </article>
                  } @else {
                  <article class="finalbaum-match" [class.laeuft]="m.laeuft" [class.vorlaeufig]="m.vorlaeufig"
                           [class.freilos]="m.freilos || m.entfallen" [attr.aria-label]="beschreibung(m)">
                    @if (m.laeuft) { <span class="finalbaum-marke">läuft@if (m.scheibe) {, Scheibe {{ m.scheibe }}}</span> }
                    @else if (m.vorlaeufig) { <span class="finalbaum-marke">vorläufig</span> }
                    @for (s of seiten; track s) {
                      @let x = s === 'A' ? m.a : m.b;
                      <div class="finalbaum-zeile" [class.sieger]="m.sieger === s" [class.verlierer]="!!m.sieger && m.sieger !== s">
                        <span class="setz">{{ x?.setz ?? '' }}</span>
                        <span class="name">
                          @if (x) {
                            {{ x.name }}@if (x.nation) { <app-flagge [nation]="x.nation" [flagge]="x.flagge" /> }
                          } @else { <span class="leer">{{ seitenname(m, s) }}</span> }
                          @if (x?.vereinszusatz; as v) { <small>{{ v }}</small> }
                          @if (m.nichtAngetreten === s) { <small>nicht angetreten</small> }
                          @if (zeitVerlauf(m, s); as v) { <small>{{ v }}</small> }
                        </span>
                        <span class="punkte">{{ punkte(m, s) }}</span>
                      </div>
                    }
                  </article>
                  }
                }
              </div>
            }
          </div>
        }
      </div>
      @if (baum().platzierung.length) {
        <ol class="finalbaum-plaetze">
          @for (p of baum().platzierung.slice(0, 4); track $index) {
            <li><span class="rang">{{ p.platz }}.</span> {{ p.name }}@if (p.vereinszusatz) {, {{ p.vereinszusatz }}}</li>
          }
        </ol>
      }
    </section>
  `,
})
export class FinalbaumAnzeige {
  readonly baum = input.required<Baum>();
  /** Im Monitor stehen mehrere Bäume untereinander, jeder mit Überschrift. */
  readonly mitTitel = input(false);

  protected readonly seiten = ['A', 'B'] as const;
  protected readonly spalten = computed(() => spalten(this.baum()));
  protected readonly name = computed(() => titel(this.baum()));

  protected readonly platzDreiOhneGegner = platzDreiOhneGegner;
  protected readonly seitenname = seitenname;
  protected readonly dritter = dritter;

  protected punkte(m: BaumMatch, s: 'A' | 'B'): string {
    if (m.freilos || (!m.saetzeA.length && !m.saetzeB.length)) return '';
    return String(s === 'A' ? m.punkteA : m.punkteB);
  }

  protected zeitVerlauf(m: BaumMatch, s: 'A' | 'B'): string {
    return verlauf(m, s);
  }

  protected beschreibung(m: BaumMatch): string {
    if (m.entfallen) return 'Match entfällt';
    const allein = m.freilos ? m.a ?? m.b : null;
    if (allein) return `${allein.name} hat ein Freilos`;
    if (m.nichtAngetreten) return `${(m.nichtAngetreten === 'A' ? m.a : m.b)?.name} ist nicht angetreten, ${(m.nichtAngetreten === 'A' ? m.b : m.a)?.name} gewinnt`;
    const n = (x: BaumSeite | null) => x?.name ?? 'offen';
    const zustand = m.laeuft ? ', läuft' : m.vorlaeufig ? ', vorläufig' : '';
    const stand = m.saetzeA.length || m.saetzeB.length ? `, ${m.punkteA} zu ${m.punkteB}` : '';
    return `${n(m.a)} gegen ${n(m.b)}${stand}${zustand}`;
  }
}
