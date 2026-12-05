import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { Baum, BaumMatch, BaumSeite } from '../api/finalbaum-api';
import { Flagge } from '../shared/flagge';
import { spalten, titel, verlauf } from './finalbaum-logik';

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
              <h3>{{ r.name }}</h3>
              <div class="finalbaum-matches">
                @for (m of r.matches; track m.id) {
                  <article class="finalbaum-match" [class.laeuft]="m.laeuft" [class.vorlaeufig]="m.vorlaeufig"
                           [class.freilos]="m.freilos" [attr.aria-label]="beschreibung(m)">
                    @if (m.laeuft) { <span class="finalbaum-marke">läuft@if (m.scheibe) {, Scheibe {{ m.scheibe }}}</span> }
                    @else if (m.vorlaeufig) { <span class="finalbaum-marke">vorläufig</span> }
                    @for (s of seiten; track s) {
                      @let x = s === 'A' ? m.a : m.b;
                      <div class="finalbaum-zeile" [class.sieger]="m.sieger === s" [class.verlierer]="!!m.sieger && m.sieger !== s">
                        <span class="setz">{{ x?.setz ?? '' }}</span>
                        <span class="name">
                          @if (x) {
                            {{ x.name }}@if (x.nation) { <app-flagge [nation]="x.nation" [flagge]="x.flagge" /> }
                          } @else if (m.freilos) { <span class="leer">Freilos</span> }
                          @else { <span class="leer">offen</span> }
                          @if (zeitVerlauf(m, s); as v) { <small>{{ v }}</small> }
                        </span>
                        <span class="punkte">{{ punkte(m, s) }}</span>
                      </div>
                    }
                  </article>
                }
              </div>
            }
          </div>
        }
      </div>
      @if (baum().platzierung.length) {
        <ol class="finalbaum-plaetze">
          @for (p of baum().platzierung.slice(0, 4); track $index) {
            <li><span class="platz">{{ p.platz }}.</span> {{ p.name }}</li>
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

  protected punkte(m: BaumMatch, s: 'A' | 'B'): string {
    if (m.freilos || (!m.saetzeA.length && !m.saetzeB.length)) return '';
    return String(s === 'A' ? m.punkteA : m.punkteB);
  }

  protected zeitVerlauf(m: BaumMatch, s: 'A' | 'B'): string {
    return verlauf(m, s);
  }

  protected beschreibung(m: BaumMatch): string {
    const n = (x: BaumSeite | null) => x?.name ?? 'offen';
    const zustand = m.laeuft ? ', läuft' : m.vorlaeufig ? ', vorläufig' : '';
    const stand = m.saetzeA.length || m.saetzeB.length ? `, ${m.punkteA} zu ${m.punkteB}` : '';
    return `${n(m.a)} gegen ${n(m.b)}${stand}${zustand}`;
  }
}
