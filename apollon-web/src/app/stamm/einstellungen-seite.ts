import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { KiApi, KiEinstellung, KiStatus, Verbindungstest } from '../api/ki-api';
import { fehlertext } from '../api/turnier-api';
import { Info } from '../wizard/shared/info';

/**
 * Einstellungen am Laptop (07 Aufgabe I1 Punkt 2): Schlüssel, Modell und Proxy für die KI. Die KI ist ein Zusatz,
 * Apollon läuft ohne sie vollständig (04_Offene_Fragen Nr. 20).
 */
@Component({
  selector: 'app-einstellungen-seite',
  imports: [RouterLink, Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="seite">
      <p><a routerLink="/">Zur Startseite</a></p>
      <h1>Einstellungen</h1>
      @if (fehler()) { <p class="hinweis fehler" role="alert">{{ fehler() }}</p> }
      @if (meldung()) { <p class="hinweis erfolg">{{ meldung() }}</p> }

      <section class="karte">
        <h2>Soll die KI beim Einlesen von Dokumenten helfen?
          <app-info text="Die KI liest PDF-Dateien, Fotos und E-Mails, zum Beispiel Limitlisten, Rekordlisten, Meldungen und Ausschreibungen. Sie schlägt nur vor, gespeichert wird erst nach Ihrer Bestätigung. Sie braucht Internet und einen Schlüssel von Anthropic. Ohne sie geht alles von Hand." />
        </h2>
        <p class="leise">Den Schlüssel gibt es in der Anthropic-Konsole unter platform.claude.com. Jede Auswertung kostet dort ein paar Cent.</p>

        @if (status(); as s) {
          @if (s.erreichbar) {
            <p class="hinweis erfolg">Die KI ist bereit ({{ s.modell }}).</p>
          } @else {
            <p class="hinweis">{{ s.hinweis }}</p>
          }
        }

        @if (e(); as e) {
          <div class="vorlage-wahl">
            <label>Wie lautet der Schlüssel?
              <input #schluessel type="password" autocomplete="off"
                     [placeholder]="e.schluesselGesetzt ? 'Ein Schlüssel ist gespeichert' : 'sk-ant-...'" />
            </label>
            <label>Welches Modell soll lesen?
              <input #modell type="text" list="ki-modelle" [value]="e.modell" />
              <datalist id="ki-modelle">
                @for (m of e.modelle; track m) { <option [value]="m"></option> }
              </datalist>
            </label>
            <label>Braucht der Rechner einen Proxy? (leer lassen, wenn nicht)
              <input #proxy type="text" placeholder="proxy.verein.de:8080" [value]="e.proxy ?? ''" />
            </label>
            <label>Gilt der Schlüssel für die ganze Organisation? Dann die Workspace-ID eintragen (sonst leer lassen)
              <input #workspace type="text" placeholder="wrkspc_..." [value]="e.workspace ?? ''" />
            </label>
            <p class="leise">Die Workspace-ID steht in der Konsole des Anbieters unter Workspaces in der Spalte ID. Einfacher ist ein Schlüssel, der nur für einen Workspace gilt, dann bleibt das Feld leer.</p>
            <p class="knopfreihe">
              <button type="button" class="knopf haupt" (click)="speichern(schluessel, modell.value, proxy.value, workspace.value)">Speichern und prüfen</button>
              @if (e.schluesselGesetzt) {
                <button type="button" class="knopf link" (click)="schluesselLoeschen(modell.value, proxy.value, workspace.value)">Schlüssel löschen</button>
              }
            </p>
          </div>
        }

        <h3>Funktioniert die Verbindung zur KI?</h3>
        <p class="leise">Der Test prüft Schritt für Schritt Internet, Schlüssel und Modell und stellt der KI eine kleine Testfrage. Die Testfrage kostet beim Anbieter weniger als einen Cent.</p>
        <p class="knopfreihe">
          <button type="button" class="knopf" [disabled]="testLaeuft()" (click)="testen()">
            {{ testLaeuft() ? 'Die Verbindung wird getestet …' : 'Verbindung testen' }}
          </button>
        </p>
        @if (test(); as t) {
          <ul class="verbindungstest">
            @for (s of t.schritte; track s.frage) {
              <li [class]="'schritt-' + s.ergebnis.toLowerCase()">
                <strong>{{ zeichen(s.ergebnis) }} {{ s.frage }}</strong>
                @if (s.text) { <br /><span>{{ s.text }}</span> }
                @if (s.ergebnis === 'AUSGELASSEN') { <br /><span class="leise">Nicht geprüft, weil ein Schritt davor nicht ging.</span> }
              </li>
            }
          </ul>
          @if (t.bereit) { <p class="hinweis erfolg">Die KI ist bereit.</p> }
        }
      </section>
    </div>
  `,
})
export class EinstellungenSeite implements OnInit {
  private readonly api = inject(KiApi);

  protected readonly e = signal<KiEinstellung | null>(null);
  protected readonly status = signal<KiStatus | null>(null);
  protected readonly fehler = signal<string | null>(null);
  protected readonly meldung = signal<string | null>(null);
  protected readonly test = signal<Verbindungstest | null>(null);
  protected readonly testLaeuft = signal(false);

  async ngOnInit(): Promise<void> {
    try {
      this.e.set(await firstValueFrom(this.api.einstellung()));
      await this.pruefen();
    } catch (err) {
      this.fehler.set(fehlertext(err));
    }
  }

  private async pruefen(neu = false): Promise<void> {
    this.status.set(await firstValueFrom(this.api.status(neu)));
  }

  /** „Verbindung testen“ fragt immer neu, auch wenn der Status eben erst geprüft wurde (11 L4 Punkt 5). */
  protected async testen(): Promise<void> {
    this.fehler.set(null);
    this.test.set(null);
    this.testLaeuft.set(true);
    try {
      this.test.set(await firstValueFrom(this.api.verbindungTesten()));
      await this.pruefen();
    } catch (err) {
      this.fehler.set(fehlertext(err));
    } finally {
      this.testLaeuft.set(false);
    }
  }

  protected zeichen(ergebnis: string): string {
    return ergebnis === 'JA' ? '✓' : ergebnis === 'NEIN' ? '✗' : '·';
  }

  /** Ein leeres Schlüsselfeld lässt den gespeicherten Schlüssel stehen. Das Feld wird danach geleert. */
  protected async speichern(feld: HTMLInputElement, modell: string, proxy: string, workspace: string): Promise<void> {
    const schluessel = feld.value.trim();
    feld.value = '';
    await this.ausfuehren({ schluessel: schluessel === '' ? undefined : schluessel, modell, proxy: proxy.trim() || null,
      workspace: workspace.trim() || null },
      'Die Einstellungen sind gespeichert.');
  }

  protected async schluesselLoeschen(modell: string, proxy: string, workspace: string): Promise<void> {
    if (!confirm('Soll der Schlüssel gelöscht werden? Danach geht alles nur noch von Hand.')) return;
    await this.ausfuehren({ schluessel: '', modell, proxy: proxy.trim() || null, workspace: workspace.trim() || null }, 'Der Schlüssel ist gelöscht.');
  }

  private async ausfuehren(a: Parameters<KiApi['speichern']>[0], text: string): Promise<void> {
    this.fehler.set(null);
    this.meldung.set(null);
    try {
      this.e.set(await firstValueFrom(this.api.speichern(a)));
      this.meldung.set(text);
      this.test.set(null);
      await this.pruefen(true);
    } catch (err) {
      this.fehler.set(fehlertext(err));
    }
  }
}
