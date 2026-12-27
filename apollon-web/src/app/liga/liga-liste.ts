import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { datumLesbar } from '../ablauf/stationen';
import { LigaApi, LigaKopf } from '../api/liga-api';
import { fehlertext } from '../api/turnier-api';
import { HilfeKnopf } from '../hilfe/hilfe-knopf';

/** Alle Ligen, die laufenden zuerst (14 M21). */
@Component({
  selector: 'app-liga-liste',
  imports: [HilfeKnopf, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="ds" data-thema="hell">
      <div class="ds-seite">
        <a routerLink="/" class="ds-zurueck"><span class="ds-icon i-zurueck" aria-hidden="true"></span>Startseite</a>
        <h1 class="ds-grosser-titel">Liga <app-hilfe stelle="liga" /></h1>
        <div class="ds-karte betont ds-stapel ds-gruppe">
          <div>
            <h2 class="ds-titel-2">Neue Liga</h2>
            <p class="ds-unterzeile">Bis zu 8 Mannschaften, jeder gegen jeden an mehreren Wettkampftagen.</p>
          </div>
          <div><a class="ds-knopf gefuellt gross" routerLink="/liga/neu"><span class="ds-icon i-plus" aria-hidden="true"></span>Liga anlegen</a></div>
        </div>
        @if (fehler(); as f) { <div class="ds-hinweis fehler ds-gruppe" role="alert"><span class="ds-icon i-info" aria-hidden="true"></span><p>{{ f }}</p></div> }
        @for (g of gruppen(); track g.titel) {
          <section class="ds-gruppe">
            <h2 class="ds-gruppe-titel">{{ g.titel }}</h2>
            <ul class="ds-liste">
              @for (l of g.ligen; track l.id) {
                <li>
                  <div class="ds-zeile-mit-knopf">
                    <a class="ds-zeile" [routerLink]="['/liga', l.id]">
                      <span class="ds-zeile-text">
                        <span class="ds-ueberschrift">{{ l.name }}</span>
                        <span class="ds-unterzeile">{{ l.bogen }}, Saison {{ l.saisonText }}, {{ l.tageFertig }} von {{ l.tage }} Wettkampftagen fertig</span>
                        @if (!l.abschluss && l.naechstes) { <span class="ds-fussnote">Nächster Termin: {{ datum(l.naechstes) }}</span> }
                      </span>
                      <span class="ds-icon i-weiter" aria-hidden="true"></span>
                    </a>
                    @if (l.abschluss) { <button type="button" class="ds-knopf gefahr" [attr.aria-label]="l.name + ' löschen'" (click)="loeschen(l)">Löschen</button> }
                  </div>
                </li>
              }
            </ul>
          </section>
        }
      </div>
    </div>
  `,
  styles: `.ds { min-height: 100vh; } h1 { margin-bottom: var(--ds-6); }`,
})
export class LigaListe {
  private readonly api = inject(LigaApi);
  private readonly ligen = signal<LigaKopf[]>([]);
  protected readonly fehler = signal<string | null>(null);
  protected readonly datum = datumLesbar;
  protected readonly gruppen = computed(() => [
    { titel: 'Laufende Saison', ligen: this.ligen().filter((l) => !l.abschluss) },
    { titel: 'Abgeschlossen', ligen: this.ligen().filter((l) => l.abschluss) },
  ].filter((g) => g.ligen.length));

  constructor() {
    void this.laden();
  }

  private async laden(): Promise<void> {
    try {
      this.ligen.set(await firstValueFrom(this.api.alle()));
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected async loeschen(l: LigaKopf): Promise<void> {
    if (!confirm(`Soll die Liga "${l.name}" mit allen Ergebnissen gelöscht werden? Schützen und Vereine bleiben. Vorher legt Apollon eine Sicherung an.`)) return;
    try {
      await firstValueFrom(this.api.loeschen(l.id));
      this.fehler.set(null);
      await this.laden();
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }
}
