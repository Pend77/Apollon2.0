import { ChangeDetectionStrategy, Component, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AutoSicherungStand, SicherungApi, SicherungPruefung } from '../api/sicherung-api';
import { fehlertext } from '../api/turnier-api';
import { Info } from '../wizard/shared/info';
import { neustartErgebnis, zeitText, zusammenfassung } from './sicherung-logik';
import { HilfeKnopf } from '../hilfe/hilfe-knopf';

/** So lange wartet die Seite höchstens auf den Neustart. */
const NEUSTART_HOECHSTENS_MS = 180_000;
const ABFRAGE_MS = 2_000;

/**
 * Sicherung herunterladen und zurückspielen (14 M1). Auch ohne Turnier erreichbar, denn ein neuer Laptop hat keines.
 * Zurückgespielt wird immer alles, ein einzelnes Turnier lässt sich nicht zurückholen.
 */
@Component({
  selector: 'app-sicherung-seite',
  imports: [HilfeKnopf, RouterLink, Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="seite">
      <a routerLink="/" class="zurueck-link">Zur Startseite</a>
      <h1>Sicherung <app-hilfe stelle="sicherung" /></h1>
      @if (fehler()) { <p class="hinweis fehler" role="alert">{{ fehler() }}</p> }
      @if (meldung()) { <p class="hinweis erfolg" role="status">{{ meldung() }}</p> }

      <section class="karte">
        <h2>Soll der heutige Stand gesichert werden?
          <app-info text="Die Sicherung enthält alle Turniere, den Schützenstamm, Rekorde, Vorlagen und Einstellungen. Am besten auf einen USB-Stick speichern." />
        </h2>
        <p class="knopfreihe"><a class="knopf haupt" [href]="api.herunterladenAdresse" download>Sicherung herunterladen</a></p>
      </section>

      <section class="karte">
        <h2>Wohin sichert Apollon von selbst?
          <app-info text="Alle 5 Minuten, wenn sich etwas geändert hat, und beim Beenden. Aufbewahrt werden die letzten 20 und je Tag eine für 30 Tage." />
        </h2>
        @if (auto(); as a) {
          <p>Im Datenordner unter <code>{{ a.ordner }}</code>. Letzte Sicherung: <strong>{{ a.letzte ? zeit(a.letzte) : 'noch keine seit dem Start' }}</strong>.</p>
          @if (a.fehler) { <p class="hinweis warnung">{{ a.fehler }}</p> }
          @if (a.fehlerZweitordner) { <p class="hinweis warnung">{{ a.fehlerZweitordner }}</p> }
          <div class="vorlage-wahl">
            <label>Soll zusätzlich in einen zweiten Ordner gesichert werden, zum Beispiel auf einen USB-Stick? (leer lassen, wenn nicht)
              <input #zweit type="text" placeholder="E:\\Sicherungen" [value]="a.zweitordner ?? ''" />
            </label>
            <p class="knopfreihe"><button type="button" class="knopf" (click)="zweitordnerSpeichern(zweit.value)">Speichern</button></p>
          </div>
        }
      </section>

      <section class="karte">
        <h2>Soll eine Sicherung zurückgespielt werden?
          <app-info text="Zum Beispiel, wenn der Laptop ausgefallen ist und das Turnier auf einem anderen weiterläuft. Vorher sichert Apollon den heutigen Stand, er geht also nicht verloren." />
        </h2>
        <p class="hinweis warnung"><strong>Es wird immer alles ersetzt.</strong> Alle Turniere und der Schützenstamm auf diesem Laptop werden durch den Stand der Sicherung ersetzt. Ein einzelnes Turnier lässt sich nicht zurückholen.</p>

        @if (!pruefung() && !neustart()) {
          <p class="knopfreihe">
            <label class="knopf datei" [class.aus]="prueft()">
              {{ prueft() ? 'Die Sicherung wird geprüft …' : 'Sicherung wählen' }}
              <input type="file" accept=".zip" hidden [disabled]="prueft()" (change)="gewaehlt($event)" />
            </label>
          </p>
          <p class="leise">Gemeint ist die ZIP-Datei, die Apollon beim Sichern erzeugt, zum Beispiel apollon-sicherung-2027-01-16.zip.</p>
          @if (auto()?.sicherungen?.length) {
            <h3>Oder eine automatische Sicherung von diesem Laptop?</h3>
            <div class="tabelle-rahmen">
              <table class="tabelle">
                <thead><tr><th>Stand</th><th>Größe</th><th></th></tr></thead>
                <tbody>
                  @for (s of auto()!.sicherungen; track s.name) {
                    <tr>
                      <td>{{ zeit(s.zeit) }}</td><td>{{ groesse(s.groesse) }}</td>
                      <td><button type="button" class="knopf link" [disabled]="prueft()" (click)="vorhandeneWaehlen(s.name)">Diese zurückspielen</button></td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          }
        }

        @if (pruefung(); as p) {
          <h3>Ist das die richtige Sicherung?</h3>
          <p>Stand der Sicherung: <strong>{{ zeit(p.stand) }}</strong>. {{ text(p) }}</p>
          @if (p.angehoben) {
            <p class="leise">Die Sicherung stammt aus einer älteren Version von Apollon und wurde auf den heutigen Stand gebracht.</p>
          }
          @if (p.turniere.length) {
            <div class="tabelle-rahmen">
              <table class="tabelle">
                <thead><tr><th>Turnier</th><th>Datum</th><th>Teilnehmer</th><th>Stand</th></tr></thead>
                <tbody>
                  @for (t of p.turniere; track t.id) {
                    <tr><td>{{ t.name }}</td><td>{{ datum(t.datum) }}</td><td>{{ t.teilnehmer }}</td><td>{{ t.abgeschlossen ? 'abgeschlossen' : 'offen' }}</td></tr>
                  }
                </tbody>
              </table>
            </div>
          }
          <label class="bestaetigung">
            <input type="checkbox" [checked]="bestaetigt()" (change)="bestaetigt.set($any($event.target).checked)" />
            Alle Daten auf diesem Laptop sollen durch diese Sicherung ersetzt werden.
          </label>
          <p class="leise">Apollon startet dabei neu. Tablets und Monitor warten etwa eine halbe Minute und machen dann von selbst weiter.</p>
          <p class="knopfreihe">
            <button type="button" class="knopf link" (click)="abbrechen()">Abbrechen</button>
            <button type="button" class="knopf haupt" [disabled]="!bestaetigt() || spielt()" (click)="zurueckspielen(p)">
              {{ spielt() ? 'Wird vorbereitet …' : 'Jetzt zurückspielen und neu starten' }}
            </button>
          </p>
        }

        @if (neustart()) {
          <p class="hinweis" role="status">Apollon startet neu und spielt die Sicherung zurück. Bitte warten, die Seite meldet sich von selbst.</p>
        }
      </section>
    </div>
  `,
})
export class SicherungSeite implements OnInit, OnDestroy {
  protected readonly api = inject(SicherungApi);

  protected readonly fehler = signal<string | null>(null);
  protected readonly meldung = signal<string | null>(null);
  protected readonly pruefung = signal<SicherungPruefung | null>(null);
  protected readonly prueft = signal(false);
  protected readonly spielt = signal(false);
  protected readonly bestaetigt = signal(false);
  protected readonly neustart = signal(false);
  protected readonly auto = signal<AutoSicherungStand | null>(null);

  private abfrage: ReturnType<typeof setTimeout> | null = null;

  async ngOnInit(): Promise<void> {
    void this.autoLaden();
    // Nach einem Neustart ohne diese Seite (oder einem Neuladen) trotzdem melden, was passiert ist
    try {
      const s = await firstValueFrom(this.api.status());
      const e = neustartErgebnis(s);
      if (e) (e.ok ? this.meldung : this.fehler).set(e.text);
    } catch {
      // Ohne Status bleibt die Seite einfach leer
    }
  }

  ngOnDestroy(): void {
    if (this.abfrage) clearTimeout(this.abfrage);
  }

  protected zeit = zeitText;
  protected text = zusammenfassung;

  protected datum(iso: string): string {
    const [j, m, t] = iso.split('-');
    return t && m && j ? `${t}.${m}.${j}` : iso;
  }

  protected async gewaehlt(ev: Event): Promise<void> {
    const input = ev.target as HTMLInputElement;
    const datei = input.files?.[0];
    input.value = '';
    if (!datei) return;
    this.fehler.set(null);
    this.meldung.set(null);
    this.prueft.set(true);
    try {
      this.pruefung.set(await firstValueFrom(this.api.pruefen(datei)));
      this.bestaetigt.set(false);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    } finally {
      this.prueft.set(false);
    }
  }

  private async autoLaden(): Promise<void> {
    try {
      this.auto.set(await firstValueFrom(this.api.automatisch()));
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected groesse(bytes: number): string {
    return bytes >= 1024 * 1024 ? `${(bytes / 1024 / 1024).toFixed(1).replace('.', ',')} MB` : `${Math.max(1, Math.round(bytes / 1024))} KB`;
  }

  protected async zweitordnerSpeichern(pfad: string): Promise<void> {
    this.fehler.set(null);
    try {
      this.auto.set(await firstValueFrom(this.api.zweitordner(pfad)));
      this.meldung.set(pfad.trim() ? 'Der zweite Ordner ist gespeichert. Ab der nächsten Sicherung liegt dort eine Kopie.' : 'Es wird nur noch im Datenordner gesichert.');
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected async vorhandeneWaehlen(name: string): Promise<void> {
    this.fehler.set(null);
    this.meldung.set(null);
    this.prueft.set(true);
    try {
      this.pruefung.set(await firstValueFrom(this.api.pruefenVorhandene(name)));
      this.bestaetigt.set(false);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    } finally {
      this.prueft.set(false);
    }
  }

  protected abbrechen(): void {
    this.pruefung.set(null);
    this.bestaetigt.set(false);
  }

  protected async zurueckspielen(p: SicherungPruefung): Promise<void> {
    this.fehler.set(null);
    this.spielt.set(true);
    try {
      const a = await firstValueFrom(this.api.zurueckspielen(p.kennung));
      this.pruefung.set(null);
      if (a.neustart) {
        this.neustart.set(true);
        this.warten(Date.now());
      } else {
        this.meldung.set(a.text);
      }
    } catch (e) {
      this.fehler.set(fehlertext(e));
    } finally {
      this.spielt.set(false);
    }
  }

  /** Fragt den Status ab, bis Apollon wieder da ist. Fehler während des Neustarts sind erwartet. */
  private warten(beginn: number): void {
    this.abfrage = setTimeout(async () => {
      try {
        const e = neustartErgebnis(await firstValueFrom(this.api.status()));
        if (e) {
          this.neustart.set(false);
          (e.ok ? this.meldung : this.fehler).set(e.text);
          return;
        }
      } catch {
        // Apollon startet gerade neu
      }
      if (Date.now() - beginn > NEUSTART_HOECHSTENS_MS) {
        this.neustart.set(false);
        this.fehler.set('Apollon meldet sich nicht zurück. Bitte im Fenster von Apollon nachsehen und Apollon von Hand neu starten. Der heutige Stand liegt als ZIP im Unterordner sicherungen.');
        return;
      }
      this.warten(beginn);
    }, ABFRAGE_MS);
  }
}
