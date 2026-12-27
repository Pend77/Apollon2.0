import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AusschreibungAngaben, AusschreibungApi, AusschreibungSeiteDaten } from '../../api/ausschreibung-api';
import { fehlertext } from '../../api/turnier-api';
import { Info } from '../shared/info';

type Zahlfeld = 'startgeld' | 'einspruchsgebuehr' | 'ummeldegebuehr';

/**
 * Ausschreibung ausfüllen, ansehen und herunterladen (11 L3). Jede Änderung wird beim Verlassen des Feldes gespeichert,
 * die Vorschau kommt vom Server und ist damit genau der Text der Dateien.
 */
@Component({
  selector: 'app-ausschreibung-seite',
  imports: [RouterLink, Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="seite">
      <a [routerLink]="['/turnier', turnier()]" class="zurueck-link">Zurück zur Übersicht</a>
      <h1>Was soll in der Ausschreibung stehen?
        <app-info text="Name, Tag, Ort, Klassen, Plätze und Finale kommen aus den Einstellungen des Turniers. Hier fehlt nur noch der Rest. Namen von Schützen stehen nie in der Ausschreibung." />
      </h1>
      @if (fehler(); as f) { <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div> }

      @if (d(); as d) {
        <div class="formular breit">
          <label class="feld"><span>Welche Anschrift hat der Ausrichter?</span>
            <textarea rows="2" [value]="d.angaben.anschrift ?? ''" (change)="text('anschrift', $event)"></textarea></label>
          <label class="feld"><span>Wen kann man fragen?</span>
            <input type="text" placeholder="Name, Telefon oder E-Mail" [value]="d.angaben.ansprechpartner ?? ''" (change)="text('ansprechpartner', $event)" /></label>
          <label class="feld"><span>Wer ist eingeladen?</span>
            <input type="text" [placeholder]="d.vorschlag.angesprochen" [value]="d.angaben.angesprochen ?? ''" (change)="text('angesprochen', $event)" /></label>
          <label class="feld"><span>Wo genau wird geschossen?</span>
            <textarea rows="2" placeholder="Name und Anschrift der Sportstätte" [value]="d.angaben.sportstaette ?? ''" (change)="text('sportstaette', $event)"></textarea></label>
          <div class="zweispaltig">
            <label class="feld"><span>Bis wann muss gemeldet werden?</span>
              <input type="date" [value]="d.angaben.meldeschluss ?? ''" (change)="text('meldeschluss', $event)" /></label>
            <label class="feld"><span>Wie wird gemeldet?</span>
              <input type="text" placeholder="Zum Beispiel per E-Mail an" [value]="d.angaben.meldeweg ?? ''" (change)="text('meldeweg', $event)" /></label>
            <label class="feld"><span>Wie hoch ist das Startgeld in Euro?</span>
              <input type="number" min="0" step="0.5" [placeholder]="d.vorschlag.startgeld ?? ''" [value]="d.angaben.startgeld ?? ''" (change)="zahl('startgeld', $event)" /></label>
            <label class="feld"><span>Was kostet eine Ummeldung in Euro?</span>
              <input type="number" min="0" step="0.5" [value]="d.angaben.ummeldegebuehr ?? ''" (change)="zahl('ummeldegebuehr', $event)" /></label>
            <label class="feld"><span>Was kostet ein Einspruch in Euro?</span>
              <input type="number" min="0" step="0.5" [placeholder]="d.vorschlag.einspruchsgebuehr ?? ''" [value]="d.angaben.einspruchsgebuehr ?? ''" (change)="zahl('einspruchsgebuehr', $event)" /></label>
            <label class="feld"><span>Wohin wird das Startgeld überwiesen?</span>
              <input type="text" [placeholder]="d.vorschlag.bankverbindung ?? 'Kontoinhaber und IBAN'" [value]="d.angaben.bankverbindung ?? ''" (change)="text('bankverbindung', $event)" /></label>
          </div>
          <label class="feld"><span>Was gibt es zu gewinnen?</span>
            <textarea rows="2" [value]="d.angaben.auszeichnung ?? ''" (change)="text('auszeichnung', $event)"></textarea></label>
          @if (!d.angaben.auszeichnung) {
            <p><button type="button" class="knopf zweitrangig klein" (click)="setzen({ auszeichnung: d.vorschlag.auszeichnung })">Vorschlag übernehmen</button>
              <span class="leise">{{ d.vorschlag.auszeichnung }}</span></p>
          }
          <label class="feld"><span>Was behält sich der Ausrichter vor?</span>
            <textarea rows="3" [placeholder]="d.vorschlag.vorbehalt" [value]="d.angaben.vorbehalt ?? ''" (change)="text('vorbehalt', $event)"></textarea></label>
          <p class="leise">Graue Texte in leeren Feldern gelten als Vorschlag, solange nichts eingetragen ist.</p>
        </div>

        @if (d.offen.length) {
          <div class="hinweis warnung" role="status">
            <p><strong>Das fehlt noch:</strong> {{ d.offen.join(', ') }}.</p>
            <p>Im Text steht dort „noch offen“. Herunterladen geht trotzdem.</p>
          </div>
        } @else {
          <p class="hinweis erfolg">Alle Angaben sind vollständig.</p>
        }
        <p class="knopfreihe">
          <a class="knopf haupt" download [href]="datei('docx')">Als Word-Datei herunterladen</a>
          <a class="knopf zweitrangig" download [href]="datei('txt')">Als Textdatei herunterladen</a>
        </p>

        <section class="karte" aria-label="Vorschau">
          <h2>{{ d.titel }}</h2>
          @for (a of d.abschnitte; track a.ueberschrift) {
            <h3>{{ a.ueberschrift }}</h3>
            @for (z of a.zeilen; track $index) { <p [style.white-space]="'pre-line'">{{ z }}</p> }
          }
        </section>
      } @else if (!fehler()) {
        <p class="leise">Wird geladen ...</p>
      }
    </div>
  `,
})
export class AusschreibungSeite {
  private readonly api = inject(AusschreibungApi);

  readonly id = input.required<string>();
  protected readonly turnier = computed(() => Number(this.id()));
  protected readonly d = signal<AusschreibungSeiteDaten | null>(null);
  protected readonly fehler = signal<string | null>(null);
  /** Speichert nacheinander, damit schnelles Tippen kein Feld mit einem alten Stand überschreibt. */
  private schlange: Promise<void> = Promise.resolve();

  constructor() {
    effect(() => void this.laden(this.turnier()));
  }

  private async laden(turnier: number): Promise<void> {
    try {
      this.d.set(await firstValueFrom(this.api.seite(turnier)));
      this.fehler.set(null);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected datei(endung: 'txt' | 'docx'): string {
    return `/api/turnier/${this.turnier()}/ausschreibung.${endung}`;
  }

  protected text(feld: Exclude<keyof AusschreibungAngaben, Zahlfeld>, ev: Event): void {
    this.setzen({ [feld]: (ev.target as HTMLInputElement).value.trim() || null });
  }

  protected zahl(feld: Zahlfeld, ev: Event): void {
    const v = (ev.target as HTMLInputElement).value;
    this.setzen({ [feld]: v === '' ? null : Number(v) });
  }

  protected setzen(neu: Partial<AusschreibungAngaben>): void {
    this.schlange = this.schlange.then(async () => {
      const d = this.d();
      if (!d) return;
      try {
        this.d.set(await firstValueFrom(this.api.speichern(this.turnier(), { ...d.angaben, ...neu })));
        this.fehler.set(null);
      } catch (e) {
        this.fehler.set(fehlertext(e));
      }
    });
  }
}
