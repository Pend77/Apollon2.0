import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { KiAenderung, KiAnbieter, KiAnbieterEintrag, KiApi, KiEinstellung, KiStatus, Verbindungstest } from '../api/ki-api';
import { fehlertext } from '../api/turnier-api';
import { Info } from '../wizard/shared/info';
import { UploadEinstellungKarte } from './upload-einstellung';
import { HilfeKnopf } from '../hilfe/hilfe-knopf';

/**
 * Einstellungen am Laptop (07 Aufgabe I1 Punkt 2, 11 L5 Punkt 3): Anbieter als Kacheln, je Anbieter eigener
 * Schlüssel, Modell und bei „Andere“ die Adresse. Wechseln löscht keinen Schlüssel. Die KI ist ein Zusatz, Apollon
 * läuft ohne sie vollständig (04_Offene_Fragen Nr. 20).
 */
@Component({
  selector: 'app-einstellungen-seite',
  imports: [HilfeKnopf, RouterLink, Info, UploadEinstellungKarte],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    .kacheln { display: grid; grid-template-columns: repeat(auto-fill, minmax(12rem, 1fr)); gap: 0.6rem; margin: 0.8rem 0; }
    .kachel { text-align: left; padding: 0.7rem 0.8rem; border: 2px solid #c8cdd3; border-radius: 8px; background: #fff; cursor: pointer; font: inherit; }
    .kachel:hover { border-color: #6b7785; }
    .kachel.offen { border-color: #1f5fa8; background: #eef4fb; }
    .kachel strong { display: block; }
    .kachel span { display: block; font-size: 0.9em; color: #4a5561; }
  `,
  template: `
    <div class="seite">
      <a routerLink="/" class="zurueck-link">Zur Startseite</a>
      <h1>Einstellungen <app-hilfe stelle="ki" /></h1>
      @if (fehler()) { <p class="hinweis fehler" role="alert">{{ fehler() }}</p> }
      @if (meldung()) { <p class="hinweis erfolg">{{ meldung() }}</p> }

      <section class="karte">
        <h2>Soll die KI beim Einlesen von Dokumenten helfen?
          <app-info text="Die KI liest PDF-Dateien, Fotos und E-Mails, zum Beispiel Limitlisten, Rekordlisten, Meldungen und Ausschreibungen. Sie schlägt nur vor, gespeichert wird erst nach Ihrer Bestätigung. Sie braucht Internet und einen Schlüssel des Anbieters, nur ein Modell auf diesem Rechner geht ohne. Ohne KI geht alles von Hand." />
        </h2>
        <p class="leise">Wie richte ich die KI ein, und was tue ich, wenn sie nicht geht? <a routerLink="/hilfe/ki">Anleitung öffnen</a></p>

        @if (status(); as s) {
          @if (s.erreichbar) {
            <p class="hinweis erfolg">Die KI ist bereit ({{ gewaehltName() }}, {{ s.modell }}).</p>
          } @else {
            <p class="hinweis">{{ s.hinweis }}</p>
          }
        }

        @if (e(); as e) {
          <h3>Welcher Anbieter soll lesen?</h3>
          <div class="kacheln" role="radiogroup">
            @for (a of e.anbieterListe; track a.anbieter) {
              <button type="button" class="kachel" role="radio" [class.offen]="a.anbieter === offen()"
                      [attr.aria-checked]="a.anbieter === offen()" (click)="oeffnen(a.anbieter)">
                <strong>{{ a.name }}</strong>
                <span>{{ a.anbieter === e.anbieter ? 'Gewählt' : 'Nicht gewählt' }}</span>
                <span>{{ zustand(a) }}</span>
              </button>
            }
          </div>

          @for (a of offenerEintrag(); track a.anbieter) {
            <div class="vorlage-wahl">
              @if (a.anbieter !== e.anbieter) {
                <p class="hinweis">Gewählt ist zurzeit {{ gewaehltName() }}. „Speichern“ wählt {{ a.name }}, der Schlüssel von {{ gewaehltName() }} bleibt gespeichert.</p>
              }
              @if (a.schluesselSeite) {
                <p class="leise">Den Schlüssel gibt es bei {{ a.firma }} unter <a [href]="a.schluesselSeite" target="_blank" rel="noopener">{{ a.schluesselSeite }}</a>. Jede Auswertung kostet dort ein paar Cent.</p>
              }
              @if (a.anbieter === 'ANDERE') {
                <label>Unter welcher Adresse antwortet die KI?
                  <input type="text" placeholder="https://api.mistral.ai/v1 oder http://localhost:11434/v1" [value]="adresseFeld()" (input)="adresseFeld.set(eingabe($event))" />
                </label>
                <p class="leise">Gemeint sind Anbieter mit einer Schnittstelle wie OpenAI, zum Beispiel Mistral, oder ein Modell auf diesem Rechner (Ollama, LM Studio). Dann verlässt kein Dokument den Laptop. Andere Adressen müssen mit https:// beginnen.</p>
              }
              <label>{{ a.schluesselNoetig ? 'Wie lautet der Schlüssel?' : 'Wie lautet der Schlüssel? (leer lassen, wenn keiner nötig ist)' }}
                <input #schluessel type="password" autocomplete="off"
                       [placeholder]="a.schluesselGesetzt ? 'Ein Schlüssel ist gespeichert' : 'Schlüssel hier einfügen'" />
              </label>
              <label>Welches Modell soll lesen?
                <input #modell type="text" list="ki-modelle" [value]="a.modell ?? ''" [placeholder]="a.modellVorschlag ?? 'Name des Modells'" />
                <datalist id="ki-modelle">
                  @for (m of modelle(); track m) { <option [value]="m"></option> }
                </datalist>
              </label>
              <p class="knopfreihe">
                <button type="button" class="knopf link" [disabled]="!a.schluesselGesetzt && a.schluesselNoetig" (click)="modelleAbfragen(a.anbieter)">Welche Modelle bietet der Anbieter an?</button>
                @if (modelleHinweis()) { <span class="leise">{{ modelleHinweis() }}</span> }
              </p>
              @if (a.anbieter === 'ANTHROPIC') {
                <label>Gilt der Schlüssel für die ganze Organisation? Dann die Workspace-ID eintragen (sonst leer lassen)
                  <input type="text" placeholder="wrkspc_..." [value]="workspaceFeld()" (input)="workspaceFeld.set(eingabe($event))" />
                </label>
                <p class="leise">Die Workspace-ID steht in der Konsole des Anbieters unter Workspaces in der Spalte ID. Einfacher ist ein Schlüssel, der nur für einen Workspace gilt, dann bleibt das Feld leer.</p>
              }
              <label>Braucht der Rechner einen Proxy? (leer lassen, wenn nicht, gilt für alle Anbieter)
                <input #proxy type="text" placeholder="proxy.verein.de:8080" [value]="e.proxy ?? ''" />
              </label>
              <p class="knopfreihe">
                <button type="button" class="knopf haupt"
                        (click)="speichern(a.anbieter, schluessel, modell.value, proxy.value, workspaceFeld().trim() || null, adresseFeld().trim() || null)">
                  {{ a.anbieter === e.anbieter ? 'Speichern und prüfen' : a.name + ' wählen, speichern und prüfen' }}
                </button>
                @if (a.schluesselGesetzt) {
                  <button type="button" class="knopf link gefahr" (click)="schluesselLoeschen(a, modell.value, proxy.value, workspaceFeld().trim() || null, adresseFeld().trim() || null)">Schlüssel löschen</button>
                }
              </p>
            </div>
          }
        }

        <h3>Funktioniert die Verbindung zur KI?</h3>
        <p class="leise">Der Test prüft beim gewählten Anbieter Schritt für Schritt Internet, Schlüssel und Modell und stellt der KI eine kleine Testfrage. Die Testfrage kostet beim Anbieter weniger als einen Cent.</p>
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

      <app-upload-einstellung />
    </div>
  `,
})
export class EinstellungenSeite implements OnInit {
  private readonly api = inject(KiApi);

  protected readonly e = signal<KiEinstellung | null>(null);
  /** Kachel, deren Angaben gerade offen sind. Erst „Speichern“ wählt den Anbieter. */
  protected readonly offen = signal<KiAnbieter | null>(null);
  protected readonly status = signal<KiStatus | null>(null);
  protected readonly fehler = signal<string | null>(null);
  protected readonly meldung = signal<string | null>(null);
  protected readonly test = signal<Verbindungstest | null>(null);
  protected readonly testLaeuft = signal(false);
  protected readonly modelle = signal<string[]>([]);
  protected readonly modelleHinweis = signal<string | null>(null);
  /** Felder, die nur bei einem Anbieter da sind: Adresse bei „Andere“, Workspace bei Anthropic. */
  protected readonly adresseFeld = signal('');
  protected readonly workspaceFeld = signal('');

  /** Als Liste mit einem Eintrag, damit die Felder beim Wechsel der Kachel neu entstehen. */
  protected readonly offenerEintrag = computed(() => {
    const a = this.e()?.anbieterListe.find((x) => x.anbieter === this.offen());
    return a ? [a] : [];
  });
  protected readonly gewaehltName = computed(() => {
    const e = this.e();
    return e?.anbieterListe.find((x) => x.anbieter === e.anbieter)?.name ?? '';
  });

  async ngOnInit(): Promise<void> {
    try {
      const e = await firstValueFrom(this.api.einstellung());
      this.e.set(e);
      this.oeffnen(e.anbieter);
      await this.pruefen();
    } catch (err) {
      this.fehler.set(fehlertext(err));
    }
  }

  private async pruefen(neu = false): Promise<void> {
    this.status.set(await firstValueFrom(this.api.status(neu)));
  }

  protected oeffnen(a: KiAnbieter): void {
    this.offen.set(a);
    const eintrag = this.e()?.anbieterListe.find((x) => x.anbieter === a);
    this.adresseFeld.set(eintrag?.adresse ?? '');
    this.workspaceFeld.set(eintrag?.workspace ?? '');
    this.modelle.set([]);
    this.modelleHinweis.set(null);
    this.meldung.set(null);
  }

  protected zustand(a: KiAnbieterEintrag): string {
    if (a.anbieter === 'ANDERE') return a.adresse ? (a.lokal ? 'Auf diesem Rechner' : a.adresse) : 'Noch keine Adresse';
    return a.schluesselGesetzt ? 'Schlüssel gespeichert' : 'Ohne Schlüssel';
  }

  protected eingabe(ev: Event): string {
    return (ev.target as HTMLInputElement).value;
  }

  /** Die Liste kommt vom Anbieter (11 L5 Punkt 4). Das Feld bleibt frei, jeder Name geht. */
  protected async modelleAbfragen(a: KiAnbieter): Promise<void> {
    this.modelleHinweis.set('Der Anbieter wird gefragt …');
    try {
      const m = await firstValueFrom(this.api.modelle(a));
      this.modelle.set(m);
      this.modelleHinweis.set(m.length
        ? `${m.length} Modelle gefunden. Sie stehen beim Tippen im Feld zur Auswahl.`
        : 'Der Anbieter hat keine Liste geliefert. Der Name lässt sich trotzdem eintragen. Den Grund zeigt „Verbindung testen“.');
    } catch (err) {
      this.modelleHinweis.set(fehlertext(err));
    }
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
  protected async speichern(anbieter: KiAnbieter, feld: HTMLInputElement, modell: string, proxy: string,
                            workspace: string | null, adresse: string | null): Promise<void> {
    const schluessel = feld.value.trim();
    feld.value = '';
    await this.ausfuehren({ anbieter, schluessel: schluessel === '' ? undefined : schluessel, modell,
      proxy: proxy.trim() || null, workspace, adresse }, 'Die Einstellungen sind gespeichert.');
  }

  protected async schluesselLoeschen(a: KiAnbieterEintrag, modell: string, proxy: string, workspace: string | null,
                                     adresse: string | null): Promise<void> {
    if (!confirm(`Soll der Schlüssel für ${a.name} gelöscht werden?`)) return;
    await this.ausfuehren({ anbieter: a.anbieter, schluessel: '', modell, proxy: proxy.trim() || null, workspace, adresse },
      'Der Schlüssel ist gelöscht.');
  }

  private async ausfuehren(a: KiAenderung, text: string): Promise<void> {
    this.fehler.set(null);
    this.meldung.set(null);
    try {
      this.e.set(await firstValueFrom(this.api.speichern(a)));
      this.oeffnen(a.anbieter);
      this.meldung.set(text);
      this.test.set(null);
      await this.pruefen(true);
    } catch (err) {
      this.fehler.set(fehlertext(err));
    }
  }
}
