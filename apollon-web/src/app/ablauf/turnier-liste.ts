import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { fehlertext, TurnierApi, TurnierDaten } from '../api/turnier-api';
import { AbschlussApi } from '../api/abschluss-api';
import { DsRing } from '../design/bausteine';
import { TurnierLogo } from '../shared/turnier-logo';
import { SicherungHinweis } from '../shared/sicherung-hinweis';
import { entwurfLaden } from '../wizard/turnier-anlegen/entwurf';

type Stand = { fertig: number; gesamt: number; naechster: string | null };
type Zustand = { turniere: TurnierDaten[] | null; fehler: string | null };

/** Startseite des Programms: offene Turniere und der Weg zu einem neuen. */
@Component({
  selector: 'app-turnier-liste',
  imports: [DsRing, SicherungHinweis, RouterLink, TurnierLogo],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="ds" data-thema="hell">
      <div class="ds-seite">
        <p class="ds-unterzeile">Apollon Neu</p>
        <h1 class="ds-grosser-titel start-titel">Welches Turnier soll es sein?</h1>
        <app-sicherung-hinweis />

        @if (entwurf; as e) {
          <div class="ds-karte betont ds-stapel start-neu">
            <div>
              <h2 class="ds-titel-2">{{ e.name || 'Turnier ohne Namen' }}</h2>
              <p class="ds-unterzeile">Dieses Turnier ist noch nicht fertig angelegt.</p>
            </div>
            <div><a class="ds-knopf gefuellt gross" routerLink="/turnier/neu">Weitermachen</a></div>
          </div>
        } @else {
          <div class="ds-karte betont ds-stapel start-neu">
            <div>
              <h2 class="ds-titel-2">Neues Turnier</h2>
              <p class="ds-unterzeile">Apollon fragt Schritt für Schritt alles Nötige ab.</p>
            </div>
            <div><a class="ds-knopf gefuellt gross" routerLink="/turnier/neu"><span class="ds-icon i-plus" aria-hidden="true"></span>Neues Turnier anlegen</a></div>
          </div>
        }

        @if (zustand().fehler; as f) {
          <div class="ds-hinweis fehler start-fehler" role="alert"><span class="ds-icon i-info" aria-hidden="true"></span><p>{{ f }}</p></div>
        }

        @if (offene().length) {
          <section class="ds-gruppe">
            <h2 class="ds-gruppe-titel">Offene Turniere</h2>
            <ul class="ds-liste">
              @for (t of offene(); track t.id) {
                <li>
                  <a class="ds-zeile" [routerLink]="['/turnier', t.id]">
                    @if (t.logo) { <app-turnier-logo [turnier]="t.id" /> }
                    <span class="ds-zeile-text">
                      <span class="ds-ueberschrift">{{ t.name }}</span>
                      <span class="ds-unterzeile">{{ t.typBezeichnung }}, {{ datumLesbar(t.datum) }}@if (t.ort) {, {{ t.ort }}}</span>
                      @if (staende()[t.id]?.naechster; as n) { <span class="ds-fussnote">Als Nächstes: {{ n }}</span> }
                    </span>
                    @if (staende()[t.id]; as s) {
                      <ds-ring [ampel]="s.fertig === s.gesamt ? 'GRUEN' : s.fertig ? 'GELB' : 'GRAU'" [erledigt]="s.fertig" [gesamt]="s.gesamt"
                               [text]="s.fertig + ' von ' + s.gesamt + ' Stationen erledigt'" />
                    }
                    <span class="ds-icon i-weiter" aria-hidden="true"></span>
                  </a>
                </li>
              }
            </ul>
          </section>
        }

        @if (abgeschlossene().length) {
          <section class="ds-gruppe">
            <h2 class="ds-gruppe-titel">Abgeschlossen</h2>
            <ul class="ds-liste">
              @for (t of abgeschlossene(); track t.id) {
                <li>
                  <div class="ds-zeile-mit-knopf">
                    <a class="ds-zeile" [routerLink]="['/turnier', t.id]">
                      @if (t.logo) { <app-turnier-logo [turnier]="t.id" /> }
                      <span class="ds-zeile-text">
                        <span class="ds-ueberschrift">{{ t.name }}</span>
                        <span class="ds-unterzeile">{{ t.typBezeichnung }}, {{ datumLesbar(t.datum) }}@if (t.ort) {, {{ t.ort }}}</span>
                      </span>
                    </a>
                    <button type="button" class="ds-knopf gefahr" [attr.aria-label]="t.name + ' löschen'" (click)="loeschen(t)">Löschen</button>
                  </div>
                </li>
              }
            </ul>
            <p class="ds-gruppe-fuss">Beim Löschen bleiben Schützen und Vereine erhalten.</p>
          </section>
        }

        <section class="ds-gruppe">
          <h2 class="ds-gruppe-titel">Stammdaten und Programm</h2>
          <ul class="ds-liste mit-icon">
            @for (s of stammdaten; track s.ziel) {
              <li>
                <a class="ds-zeile" [routerLink]="s.ziel">
                  <span class="ds-zeile-icon"><span [class]="'ds-icon i-' + s.icon" aria-hidden="true"></span></span>
                  <span class="ds-zeile-text">
                    <span class="ds-ueberschrift">{{ s.name }}</span>
                    <span class="ds-unterzeile">{{ s.text }}</span>
                  </span>
                  <span class="ds-icon i-weiter" aria-hidden="true"></span>
                </a>
              </li>
            }
          </ul>
        </section>
      </div>
    </div>
  `,
  styles: `
    .ds { min-height: 100vh; }
    .start-titel, .start-neu, .start-fehler { margin-bottom: var(--ds-8); }
    .start-titel { margin-bottom: var(--ds-6); }
    .start-fehler p { margin: 0; }
    app-turnier-logo { --logo-hoehe: 40px; }
  `,
})
export class TurnierListe {
  private readonly api = inject(TurnierApi);

  protected readonly entwurf = entwurfLaden();

  private readonly abschluss = inject(AbschlussApi);
  protected readonly zustand = signal<Zustand>({ turniere: null, fehler: null });

  protected readonly offene = computed(() => (this.zustand().turniere ?? []).filter((t) => !t.abgeschlossen));
  protected readonly abgeschlossene = computed(() => (this.zustand().turniere ?? []).filter((t) => t.abgeschlossen));
  /** Stand der Ablaufleiste je offenem Turnier. Kommt nach und nach, die Liste wartet nicht darauf. */
  protected readonly staende = signal<Record<number, Stand>>({});

  protected readonly stammdaten = [
    { ziel: '/liga', icon: 'liga', name: 'Liga', text: 'Mannschaften, Wettkampftage und Tabelle' },
    { ziel: '/schuetzen', icon: 'teilnehmer', name: 'Schützen', text: 'Suchen, ändern, zusammenführen' },
    { ziel: '/vereine', icon: 'verein', name: 'Vereine', text: 'Vereinsnummer und Landesverband' },
    { ziel: '/urkunden', icon: 'drucken', name: 'Urkunden', text: 'Vorlagen, Hintergrund, Unterschriften' },
    { ziel: '/logos', icon: 'bild', name: 'Logos', text: 'Wappen für Listen und Monitor' },
    { ziel: '/stil', icon: 'stil', name: 'Stil', text: 'Farben und Schrift für Programm und Monitor' },
    { ziel: '/rekorde', icon: 'rekord', name: 'Rekorde', text: 'Eintragen, einlesen und nachsehen' },
    { ziel: '/vorlagen', icon: 'vorlage', name: 'Vorlagen', text: 'Einstellungen für das nächste Turnier' },
    { ziel: '/sicherung', icon: 'sicherung', name: 'Sicherung', text: 'Daten sichern und zurückspielen' },
    { ziel: '/altes-apollon', icon: 'einlesen', name: 'Altes Apollon', text: 'Rekorde, Namen und Turniere einlesen' },
    { ziel: '/einstellungen', icon: 'einstellungen', name: 'Einstellungen', text: 'KI und Internetseite' },
    { ziel: '/hilfe', icon: 'info', name: 'Hilfe', text: 'Schnellstart, Stationen, Laptop fällt aus' },
    { ziel: '/ueber', icon: 'turnier', name: 'Über Apollon', text: 'Version, Ort der Daten, Lizenzen' },
  ];

  constructor() {
    void this.laden();
  }

  private async laden(): Promise<void> {
    try {
      this.zustand.set({ turniere: await firstValueFrom(this.api.liste()), fehler: null });
      this.offene().forEach((t) => void this.standLaden(t.id));
    } catch (err) {
      this.zustand.set({ turniere: null, fehler: fehlertext(err) });
    }
  }

  private async standLaden(id: number): Promise<void> {
    try {
      const a = await firstValueFrom(this.api.ablauf(id));
      const stand = { fertig: a.stationen.filter((s) => s.ampel === 'GRUEN').length, gesamt: a.stationen.length, naechster: a.naechster?.text ?? null };
      this.staende.update((alle) => ({ ...alle, [id]: stand }));
    } catch {
      // Ohne Stand bleibt nur der Ring weg, das Turnier lässt sich trotzdem öffnen
    }
  }

  /** Nur abgeschlossene Turniere. Die Schützen bleiben im Schützenstamm. */
  protected async loeschen(t: TurnierDaten): Promise<void> {
    if (!confirm(`Soll das abgeschlossene Turnier "${t.name}" endgültig gelöscht werden? Teilnahmen, Ergebnisse und Finals gehen verloren, die Schützen bleiben im Schützenstamm.`)) return;
    try {
      await firstValueFrom(this.abschluss.loeschen(t.id));
      await this.laden();
    } catch (err) {
      this.zustand.set({ ...this.zustand(), fehler: fehlertext(err) });
    }
  }

  protected datumLesbar(iso: string): string {
    const [j, m, t] = iso.split('-');
    return `${t}.${m}.${j}`;
  }
}
