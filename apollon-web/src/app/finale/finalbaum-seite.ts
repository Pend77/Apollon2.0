import { ChangeDetectionStrategy, Component, computed, inject, input, OnDestroy, signal } from '@angular/core';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Baum, Finalbaum, FinalbaumApi } from '../api/finalbaum-api';
import { fehlertext } from '../api/turnier-api';
import { FinalbaumAnzeige } from './finalbaum-anzeige';
import { ABFRAGE_MS, schluessel, titel, waehle } from './finalbaum-logik';




/**
 * Öffentlicher Finalbaum (07 D4) für Handys und Tablets im WLAN, erreichbar über den QR-Code auf den Zetteln.
 * Nur lesend, ohne Kopfleiste. Oben die Auswahl der Klasse, ?klasse=3 oder ?klasse=3-MIXED wählt vor.
 */
@Component({
  selector: 'app-finalbaum-seite',
  imports: [FinalbaumAnzeige],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="finalbaum-seite">
      @if (daten(); as d) {
        <header>
          <h1>{{ d.turnier }} <small>Finale</small></h1>
          @if (d.baeume.length > 1) {
            <nav class="finalbaum-auswahl" aria-label="Welche Klasse?">
              @for (b of d.baeume; track schluessel(b)) {
                <button type="button" class="knopf" [class.haupt]="b === gewaehlt()" [class.zweitrangig]="b !== gewaehlt()"
                        [attr.aria-pressed]="b === gewaehlt()" (click)="waehlen(b)">{{ titel(b) }}</button>
              }
            </nav>
          }
        </header>
        @if (gewaehlt(); as b) {
          <app-finalbaum-anzeige [baum]="b" [mitTitel]="d.baeume.length === 1" />
          <p class="finalbaum-legende leise">Hervorgehoben = läuft gerade. Kursiv = vorläufig, der Zettel ist noch nicht unterschrieben im Büro.</p>
        } @else {
          <p>Die Finals sind noch nicht ausgelost. Diese Seite zeigt sie, sobald es so weit ist.</p>
        }
      } @else if (fehler(); as f) {
        <p class="hinweis fehler" role="alert">{{ f }}</p>
      } @else {
        <p class="leise">Wird geladen ...</p>
      }
    </div>
  `,
})
export class FinalbaumSeite implements OnDestroy {
  private readonly api = inject(FinalbaumApi);
  private readonly router = inject(Router);

  readonly id = input.required<string>();
  /** Aus der Adresse, z. B. vom QR-Code auf dem Schießzettel. */
  readonly klasse = input<string>('');

  protected readonly daten = signal<Finalbaum | null>(null);
  protected readonly fehler = signal<string | null>(null);
  /** Auswahl auf der Seite, geht der Adresse vor. */
  private readonly auswahl = signal<string | null>(null);
  protected readonly gewaehlt = computed(() =>
    waehle(this.daten()?.baeume ?? [], this.auswahl() ?? (this.klasse() || null)));
  protected readonly schluessel = schluessel;
  protected readonly titel = titel;

  private readonly abfrage = setInterval(() => void this.laden(), ABFRAGE_MS);

  constructor() {
    queueMicrotask(() => void this.laden());
  }

  private async laden(): Promise<void> {
    try {
      this.daten.set(await firstValueFrom(this.api.finalbaum(Number(this.id()))));
      this.fehler.set(null);
    } catch (e) {
      // bei kurzer Netzstörung den letzten Stand stehen lassen
      if (!this.daten()) this.fehler.set(fehlertext(e));
    }
  }

  protected waehlen(b: Baum): void {
    const k = schluessel(b);
    this.auswahl.set(k);
    void this.router.navigate([], { queryParams: { klasse: k }, replaceUrl: true });
  }

  ngOnDestroy(): void {
    clearInterval(this.abfrage);
  }
}
