import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom, Observable } from 'rxjs';
import { AbschlussApi, Druckdaten } from '../../api/abschluss-api';
import { EingabeApi } from '../../api/eingabe-api';
import { fehlertext } from '../../api/turnier-api';
import { Info } from '../shared/info';
import { adresseMerken, gemerkteAdresse } from '../../shared/qr-adresse';

/** Wizard 4 "Drucken vor dem Turnier": Checkliste mit Häkchen und Vollständigkeitsampel (docs/02_Wizards.md W4). */
@Component({
  selector: 'app-drucken-seite',
  imports: [RouterLink, Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="seite">
      <a [routerLink]="['/turnier', turnier()]" class="zurueck-link">Zurück zur Übersicht</a>
      <h1>Was muss vor dem Turnier gedruckt werden?</h1>
      @if (fehler(); as f) { <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div> }

      @if (d(); as d) {
        @if (d.warnungen.length) {
          <div class="hinweis warnung">
            <p><strong>Bitte vorher prüfen:</strong></p>
            @for (w of d.warnungen; track w) { <p>{{ w }}</p> }
          </div>
        } @else {
          <p class="hinweis erfolg">Alle Angaben sind vollständig.</p>
        }

        <p><a class="knopf zweitrangig" [routerLink]="['/turnier', turnier(), 'ausschreibung']">Ausschreibung für die Vereine</a></p>
        <ul class="checkliste">
          @for (dok of d.dokumente; track dok.schluessel) {
            <li [class.erledigt]="dok.gedruckt">
              <label class="haken">
                <input type="checkbox" [checked]="dok.gedruckt" (change)="abhaken(dok.schluessel, $any($event.target).checked)" />
                <span><strong>{{ dok.titel }}</strong>@if (dok.pflicht) { <small class="leise">wird gebraucht</small> }</span>
              </label>
              <span class="checkliste-aktion">
                @if (dok.schluessel === 'SCHIESSZETTEL') {
                  <label class="haken klein">
                    <input type="checkbox" [checked]="elektronisch()" (change)="elektronisch.set($any($event.target).checked)" />
                    Ergebnisse werden elektronisch erfasst
                    <app-info text="Je Scheibe und Durchgang ein A4-Blatt mit allen Schützen. Auf Papier schreiben zwei Schreiber mit (Gruppe AB und CD), also zwei Blätter. Bei Eingabe am Tablet reicht ein Blatt zur Kontrolle." />
                  </label>
                }
                @if ((dok.schluessel === 'QRCODES' || dok.schluessel === 'SCHIESSZETTEL') && adressen().length > 1) {
                  <select class="klein" aria-label="Adresse des Laptops" (change)="adresseWaehlen($any($event.target).value)">
                    @for (a of adressen(); track a) { <option [value]="a" [selected]="a === adresse()">{{ a }}</option> }
                  </select>
                }
                <a class="knopf zweitrangig klein" target="_blank" rel="noopener" [href]="link(dok.schluessel)">Öffnen</a>
              </span>
            </li>
          }
        </ul>
        <p class="leise">
          Jede Liste öffnet sich in einem neuen Fenster. Dort lässt sie sich drucken oder als PDF speichern.
          Gedruckte Listen hier abhaken. Die Station ist fertig, wenn Startliste und Schießzettel abgehakt sind.
        </p>
        <a class="knopf haupt gross" [routerLink]="['/turnier', turnier()]">Zurück zur Übersicht</a>
      } @else if (!fehler()) {
        <p class="leise">Wird geladen ...</p>
      }
    </div>
  `,
})
export class DruckenSeite {
  private readonly api = inject(AbschlussApi);

  readonly id = input.required<string>();
  protected readonly turnier = computed(() => Number(this.id()));
  protected readonly d = signal<Druckdaten | null>(null);
  protected readonly fehler = signal<string | null>(null);
  /** Elektronische Erfassung: ein Schießzettel je Scheibe und Distanz statt zwei. */
  protected readonly elektronisch = signal(true);

  constructor() {
    effect(() => {
      this.turnier();
      void this.ausfuehren(this.api.druck(this.turnier()));
    });
    void firstValueFrom(this.eingabeApi.adressen()).then((a) => this.adressen.set(a)).catch(() => undefined);
  }

  private async ausfuehren(aufruf: Observable<Druckdaten>): Promise<void> {
    try {
      this.d.set(await firstValueFrom(aufruf));
      this.fehler.set(null);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  /** Adressen des Laptops im WLAN. Die QR-Codes müssen auf eine Adresse zeigen, die die Tablets erreichen. */
  protected readonly adressen = signal<string[]>([]);
  protected readonly adresse = signal(gemerkteAdresse());

  /** Gilt auch für die QR-Codes auf Schießzetteln und Finalzetteln (07 D5). */
  protected adresseWaehlen(a: string): void {
    this.adresse.set(a);
    adresseMerken(a);
  }
  private readonly eingabeApi = inject(EingabeApi);

  protected link(dokument: string): string {
    const basis = '/druck/' + this.turnier() + '/' + dokument;
    // Eine gemerkte Adresse, die es nicht mehr gibt (anderes WLAN), gilt nicht mehr
    const gueltig = !this.adressen().length || this.adressen().includes(this.adresse()) ? this.adresse() : '';
    const adresse = encodeURIComponent(gueltig || this.adressen()[0] || location.origin);
    if (dokument === 'SCHIESSZETTEL') return basis + '?adresse=' + adresse + (this.elektronisch() ? '' : '&papier=1');
    if (dokument === 'QRCODES') return basis + '?adresse=' + adresse;
    return basis;
  }

  protected abhaken(dokument: string, erledigt: boolean): void {
    void this.ausfuehren(this.api.abhaken(this.turnier(), dokument, erledigt));
  }
}
