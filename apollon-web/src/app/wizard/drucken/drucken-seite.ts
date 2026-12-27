import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom, Observable } from 'rxjs';
import { AbschlussApi, Druckdaten } from '../../api/abschluss-api';
import { EingabeApi } from '../../api/eingabe-api';
import { fehlertext } from '../../api/turnier-api';
import { Info } from '../shared/info';
import { adresseMerken, gemerkteAdresse } from '../../shared/qr-adresse';
import { HilfeKnopf } from '../../hilfe/hilfe-knopf';

/** Wizard 4 "Drucken vor dem Turnier": Checkliste mit Häkchen und Vollständigkeitsampel (docs/02_Wizards.md W4). */
@Component({
  selector: 'app-drucken-seite',
  imports: [HilfeKnopf, RouterLink, Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="seite">
      <h1>Was muss vor dem Turnier gedruckt werden? <app-hilfe stelle="drucken" /></h1>
      @if (fehler(); as f) { <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div> }

      @if (d(); as d) {
        @if (d.warnungen.length) {
          <div class="hinweis warnung">
            <p><strong>Bitte vorher prüfen:</strong></p>
            @for (w of d.warnungen; track w) { <p>{{ w }}</p> }
          </div>
        } @else if (!d.luecken?.length) {
          <p class="hinweis erfolg">Alle Angaben sind vollständig.</p>
        }
        @if (d.luecken?.length) {
          <details class="luecken" [open]="!d.warnungen.length">
            <summary>Wo fehlt noch etwas?</summary>
            @for (l of d.luecken; track l.text) { <p><strong>{{ l.text }}:</strong> {{ l.namen.join(', ') }}</p> }
          </details>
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
                <a class="knopf zweitrangig klein" target="_blank" rel="noopener" [href]="pdf(dok.schluessel)" [attr.aria-label]="dok.titel + ' als PDF öffnen'">PDF öffnen</a>
                @if (!nurPdf(dok.schluessel)) {
                  <a class="klein" target="_blank" rel="noopener" [href]="link(dok.schluessel)" [attr.aria-label]="dok.titel + ' im Browser ansehen'">Im Browser</a>
                }
              </span>
            </li>
          }
        </ul>
        <p class="leise">
          Jede Liste öffnet sich als PDF in einem neuen Fenster. Dort lässt sie sich drucken oder speichern.
          Klappt das nicht, hilft die Ansicht im Browser.
          Gedruckte Listen hier abhaken. Die Station ist fertig, wenn Startliste und Schießzettel abgehakt sind.
        </p>
        @if (d.teilnehmer.length) {
          <p>
            <a class="knopf zweitrangig" [href]="paket()">Alle Unterlagen als ZIP-Datei</a>
            <app-info [text]="d.turnier.meisterschaft
              ? 'Alle Listen als PDF in einer Datei. Startkarten, Einladung und Startgeld liegen je Verein einzeln darin, Verbandsliste und Abrechnung je Landesverband.'
              : 'Alle Listen als PDF in einer Datei, zum Verschicken oder für die Druckerei.'" />
          </p>
        }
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

  /** Eine gemerkte Adresse, die es nicht mehr gibt (anderes WLAN), gilt nicht mehr. */
  private qrAdresse(): string {
    const gueltig = !this.adressen().length || this.adressen().includes(this.adresse()) ? this.adresse() : '';
    return encodeURIComponent(gueltig || this.adressen()[0] || location.origin);
  }

  /** Drucksachen, die es nur als PDF gibt (14 M10). */
  protected nurPdf(dokument: string): boolean {
    return ['EINLADUNG', 'VERBANDSLISTE', 'ABRECHNUNG'].includes(dokument);
  }

  protected pdf(dokument: string): string {
    const basis = '/api/turnier/' + this.turnier() + '/pdf/' + dokument;
    if (dokument === 'SCHIESSZETTEL') return basis + '?adresse=' + this.qrAdresse() + '&papier=' + !this.elektronisch();
    return dokument === 'QRCODES' ? basis + '?adresse=' + this.qrAdresse() : basis;
  }

  protected paket(): string {
    return '/api/turnier/' + this.turnier() + '/druckpaket?adresse=' + this.qrAdresse() + '&papier=' + !this.elektronisch();
  }

  protected link(dokument: string): string {
    const basis = '/druck/' + this.turnier() + '/' + dokument;
    const adresse = this.qrAdresse();
    if (dokument === 'SCHIESSZETTEL') return basis + '?adresse=' + adresse + (this.elektronisch() ? '' : '&papier=1');
    if (dokument === 'QRCODES') return basis + '?adresse=' + adresse;
    return basis;
  }

  protected abhaken(dokument: string, erledigt: boolean): void {
    void this.ausfuehren(this.api.abhaken(this.turnier(), dokument, erledigt));
  }
}
