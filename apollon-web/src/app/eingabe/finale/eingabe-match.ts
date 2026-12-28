import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { FinaleApi, MatchEingabe, MatchPfeile } from '../../api/finale-api';
import { fehlertext } from '../../api/turnier-api';
import { MatchPfeileEingabe } from './match-pfeile';
import { dritter, wirdGeschossen } from '../../finale/ohne-gegner';
import { HilfeKnopf } from '../../hilfe/hilfe-knopf';

/**
 * Eingabe eines Finalmatches auf dem Tablet an der Scheibe (07 D3), erreichbar über den QR-Code auf dem Finalzettel.
 * Satz für Satz, nach jedem Satz zeigt die Seite den Stand. Das Ergebnis bleibt vorläufig, bis der unterschriebene
 * Zettel im Büro erfasst ist.
 */
@Component({
  selector: 'app-eingabe-match',
  imports: [HilfeKnopf, RouterLink, MatchPfeileEingabe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="eingabe-seite">
      <a [routerLink]="['/eingabe', id()]" class="zurueck-link">Zur Übersicht</a>
      @if (daten(); as d) {
        <h1>{{ d.runde }} <small class="leise">{{ d.klasse }}@if (d.scheibe && wirdGeschossen(d)) {, Scheibe {{ d.scheibe }}}</small> <app-hilfe stelle="tablets#finale" /></h1>
        @if (d.freilos || d.entfallen) {
          @if (d.freilos) {
            <p class="match-standanzeige" role="status">{{ d.runde === 'Bronze' ? 'Platz 3 ohne Gegner' : 'Freilos' }}</p>
            <p class="match-kopf"><strong>{{ dritter(d) }}</strong></p>
          }
        } @else {
          <p class="match-kopf">
            <strong>{{ d.a?.name ?? 'offen' }}</strong> gegen <strong>{{ d.b?.name ?? 'offen' }}</strong>
          </p>
          @if (!d.nichtAngetreten) { <p class="match-standanzeige" role="status">{{ stand() }}</p> }
        }
        @if (d.gesperrt; as g) { <p class="hinweis warnung">{{ g }}</p> }
        @if (fehler(); as f) { <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div> }
        @if (wirdGeschossen(d)) {
          <app-match-pfeile [daten]="d" modus="TABLET" [gesperrt]="!!d.gesperrt || speichert()" (speichern)="speichern($event)" />
          @if (d.sieger) {
            <p class="hinweis erfolg">Das Match ist entschieden. Bitte den Zettel unterschreiben und im Büro abgeben. Erst dann gilt das Ergebnis.</p>
          }
        }
      } @else {
        @if (fehler(); as f) { <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div> } @else { <p class="leise">Wird geladen ...</p> }
      }
    </div>
  `,
})
export class EingabeMatch {
  private readonly api = inject(FinaleApi);

  readonly id = input.required<string>();
  readonly match = input.required<string>();

  protected readonly daten = signal<MatchEingabe | null>(null);
  protected readonly fehler = signal<string | null>(null);
  protected readonly speichert = signal(false);
  protected readonly wirdGeschossen = wirdGeschossen;
  protected readonly dritter = dritter;

  /** „Satz 3, Stand 4 : 2“, „Sieger: …“ oder „Stechen“. */
  protected readonly stand = computed(() => {
    const d = this.daten();
    if (!d) return '';
    const name = d.sieger === 'A' ? d.a?.name : d.b?.name;
    if (d.sieger) return `${name} gewinnt ${d.punkteA} : ${d.punkteB}`;
    if (d.stechenNoetig) return `Gleichstand ${d.punkteA} : ${d.punkteB}. Jetzt wird gestochen.`;
    const satz = Math.min(d.saetze, d.summenA.length + 1);
    return `${d.wort} ${satz}, Stand ${d.punkteA} : ${d.punkteB}`;
  });

  constructor() {
    effect(() => {
      void this.laden(Number(this.id()), Number(this.match()));
    });
  }

  private async laden(turnier: number, match: number): Promise<void> {
    try {
      this.daten.set(await firstValueFrom(this.api.tablet(turnier, match)));
      this.fehler.set(null);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected async speichern(pfeile: MatchPfeile): Promise<void> {
    const d = this.daten();
    if (!d) return;
    this.speichert.set(true);
    try {
      this.daten.set(await firstValueFrom(this.api.tabletSpeichern(Number(this.id()), d.id, pfeile, d.version)));
      this.fehler.set(null);
    } catch (e) {
      // Ein anderes Gerät hat inzwischen gespeichert: neu laden, damit nichts überschrieben wird
      if (e instanceof HttpErrorResponse && e.status === 409) {
        await this.laden(Number(this.id()), d.id);
        this.fehler.set('Ein anderes Gerät hat dieses Match inzwischen geändert. Bitte den letzten Satz prüfen.');
      } else {
        this.fehler.set(fehlertext(e));
        // Eingabe auf den Stand des Servers zurücksetzen
        this.daten.set({ ...d });
      }
    } finally {
      this.speichert.set(false);
    }
  }
}
