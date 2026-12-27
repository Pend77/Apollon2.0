import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { fehlertext, TurnierApi, TurnierDaten } from '../api/turnier-api';
import { AbschlussApi } from '../api/abschluss-api';
import { TurnierLogo } from '../shared/turnier-logo';
import { SicherungHinweis } from '../shared/sicherung-hinweis';
import { entwurfLaden } from '../wizard/turnier-anlegen/entwurf';

type Zustand = { turniere: TurnierDaten[] | null; fehler: string | null };

/** Startseite des Programms: offene Turniere und der Weg zu einem neuen. */
@Component({
  selector: 'app-turnier-liste',
  imports: [SicherungHinweis, RouterLink, TurnierLogo],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="seite">
      <h1>Welches Turnier soll es sein?</h1>
      <app-sicherung-hinweis />

      @if (entwurf; as e) {
        <div class="hinweis">
          <p>Das Turnier <strong>{{ e.name || 'ohne Namen' }}</strong> ist noch nicht fertig angelegt.</p>
          <a class="knopf haupt" routerLink="/turnier/neu">Weitermachen</a>
        </div>
      } @else {
        <a class="knopf haupt gross" routerLink="/turnier/neu">Neues Turnier anlegen</a>
      }

      @if (zustand().fehler; as f) {
        <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div>
      } @else if (zustand().turniere; as liste) {
        @if (liste.length) {
          <ul class="turnierliste">
            @for (t of liste; track t.id) {
              <li>
                <div class="turnierzeile">
                  @if (t.logo) { <app-turnier-logo [turnier]="t.id" /> }
                  <a class="karte" [routerLink]="['/turnier', t.id]">
                    <strong>{{ t.name }} @if (t.abgeschlossen) { <small class="abgeschlossen">abgeschlossen</small> }</strong>
                    <span class="leise">{{ t.typBezeichnung }}, {{ datumLesbar(t.datum) }}@if (t.ort) {, {{ t.ort }}}</span>
                  </a>
                  @if (t.abgeschlossen) {
                    <button type="button" class="knopf link" (click)="loeschen(t)">Löschen</button>
                  }
                </div>
              </li>
            }
          </ul>
        } @else {
          <p class="leise">Es gibt noch kein Turnier. Der Wizard führt Schritt für Schritt durch die Anlage.</p>
        }
      }

      <h2>Stammdaten</h2>
      <p><a class="knopf zweitrangig" routerLink="/schuetzen">Schützen</a> <a class="knopf zweitrangig" routerLink="/vereine">Vereine</a> <a class="knopf zweitrangig" routerLink="/logos">Logos</a> <a class="knopf zweitrangig" routerLink="/rekorde">Rekorde</a> <a class="knopf zweitrangig" routerLink="/vorlagen">Vorlagen</a> <a class="knopf zweitrangig" routerLink="/einstellungen">Einstellungen</a> <a class="knopf zweitrangig" routerLink="/sicherung">Sicherung</a></p>
    </div>
  `,
})
export class TurnierListe {
  private readonly api = inject(TurnierApi);

  protected readonly entwurf = entwurfLaden();

  private readonly abschluss = inject(AbschlussApi);
  protected readonly zustand = signal<Zustand>({ turniere: null, fehler: null });

  constructor() {
    void this.laden();
  }

  private async laden(): Promise<void> {
    try {
      this.zustand.set({ turniere: await firstValueFrom(this.api.liste()), fehler: null });
    } catch (err) {
      this.zustand.set({ turniere: null, fehler: fehlertext(err) });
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
