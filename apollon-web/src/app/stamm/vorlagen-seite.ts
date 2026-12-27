import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { fehlertext } from '../api/turnier-api';
import { VorlageApi, VorlageQuelle, VorlageQuellen, istNameVergeben, vorlageDatei } from '../api/vorlage-api';
import { Info } from '../wizard/shared/info';
import { HilfeKnopf } from '../hilfe/hilfe-knopf';

/** Nummer aus „turnier:5“ oder „vorlage:3“. */
export function quellenId(quelle: string): number {
  return Number(quelle.slice(quelle.indexOf(':') + 1));
}

/**
 * Stammdaten „Vorlagen“ (07 Aufgabe G1): Einstellungen eines Turniers unter einem Namen speichern, als Datei an
 * andere Vereine geben und Dateien anderer Vereine einlesen. Verwendet werden Vorlagen in W1 Schritt 1.
 */
@Component({
  selector: 'app-vorlagen-seite',
  imports: [HilfeKnopf, RouterLink, Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="seite">
      <a routerLink="/" class="zurueck-link">Zur Startseite</a>
      <h1>Vorlagen <app-hilfe stelle="stammdaten#vorlagen" /></h1>
      <p class="leise">Eine Vorlage enthält alle Einstellungen eines Turniers, aber keine Teilnehmer und Ergebnisse.
        Beim nächsten Turnier bietet Schritt 1 des Wizards sie zuerst an.</p>
      @if (fehler()) { <p class="hinweis fehler">{{ fehler() }}</p> }
      @if (meldung()) { <p class="hinweis erfolg">{{ meldung() }}</p> }

      <section class="karte">
        <h2>Welche Vorlagen gibt es?</h2>
        @if (q()?.vorlagen?.length) {
          <table class="tabelle">
            <thead><tr><th>Name</th><th>Inhalt</th><th></th></tr></thead>
            <tbody>
              @for (v of q()!.vorlagen; track v.quelle) {
                <tr>
                  <td>{{ v.name }}</td>
                  <td class="leise">{{ v.beschreibung }}</td>
                  <td class="knopfreihe">
                    <a class="knopf zweitrangig" [href]="datei(v.quelle)" download>Als Datei speichern</a>
                    <button type="button" class="knopf link gefahr" (click)="loeschen(v)">Löschen</button>
                  </td>
                </tr>
              }
            </tbody>
          </table>
        } @else {
          <p class="leise">Noch keine Vorlage gespeichert.</p>
        }
      </section>

      <section class="karte">
        <h2>Welches Turnier soll zur Vorlage werden?</h2>
        <div class="vorlage-wahl">
          <label>Turnier
            <select #turnier>
              @for (t of q()?.turniere ?? []; track t.quelle) { <option [value]="t.quelle">{{ t.name }} ({{ t.beschreibung }})</option> }
            </select>
          </label>
          <label>Unter welchem Namen?
            <input #name type="text" placeholder="Zum Beispiel Kreismeisterschaft Halle" />
          </label>
          <p><button type="button" class="knopf haupt" [disabled]="!q()?.turniere?.length" (click)="speichern(turnier.value, name.value)">Als Vorlage speichern</button></p>
        </div>
      </section>

      <section class="karte">
        <h2>Vorlage eines anderen Vereins einlesen?
          <app-info text="Die Datei entsteht hier mit „Als Datei speichern“. Klassen, die es in der Runde nicht gibt, lässt Schritt 1 weg und sagt es." />
        </h2>
        <input type="file" accept=".json,application/json" (change)="einlesen($event)" aria-label="Vorlage-Datei" />
      </section>
    </div>
  `,
})
export class VorlagenSeite implements OnInit {
  private readonly api = inject(VorlageApi);

  protected readonly q = signal<VorlageQuellen | null>(null);
  protected readonly fehler = signal<string | null>(null);
  protected readonly meldung = signal<string | null>(null);
  protected readonly datei = vorlageDatei;

  async ngOnInit(): Promise<void> {
    await this.laden();
  }

  private async laden(): Promise<void> {
    try {
      this.q.set(await firstValueFrom(this.api.quellen()));
    } catch (err) {
      this.fehler.set(fehlertext(err));
    }
  }

  protected async speichern(quelle: string, name: string): Promise<void> {
    if (!quelle) return;
    await this.ausfuehren((ersetzen) => this.api.speichern(quellenId(quelle), name, ersetzen), 'gespeichert');
  }

  protected async einlesen(ev: Event): Promise<void> {
    const input = ev.target as HTMLInputElement;
    const datei = input.files?.[0];
    if (!datei) return;
    await this.ausfuehren((ersetzen) => this.api.importieren(datei, ersetzen), 'eingelesen');
    input.value = '';
  }

  /** Gibt es den Namen schon, fragt die Seite und versucht es mit Ersetzen noch einmal. */
  private async ausfuehren(aufruf: (ersetzen: boolean) => import('rxjs').Observable<VorlageQuelle>, was: string): Promise<void> {
    this.fehler.set(null);
    this.meldung.set(null);
    try {
      let v: VorlageQuelle;
      try {
        v = await firstValueFrom(aufruf(false));
      } catch (err) {
        if (!istNameVergeben(err) || !confirm(fehlertext(err))) throw err;
        v = await firstValueFrom(aufruf(true));
      }
      this.meldung.set(`Die Vorlage „${v.name}“ ist ${was}.`);
      await this.laden();
    } catch (err) {
      if (!istNameVergeben(err)) this.fehler.set(fehlertext(err));
    }
  }

  protected async loeschen(v: VorlageQuelle): Promise<void> {
    if (!confirm(`Soll die Vorlage „${v.name}“ gelöscht werden? Turniere, die aus ihr entstanden sind, bleiben.`)) return;
    try {
      await firstValueFrom(this.api.loeschen(quellenId(v.quelle)));
      this.meldung.set(`Die Vorlage „${v.name}“ ist gelöscht.`);
      await this.laden();
    } catch (err) {
      this.fehler.set(fehlertext(err));
    }
  }
}
