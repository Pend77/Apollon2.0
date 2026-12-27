import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { LigaApi, LigaAngaben, LigaAusschreibung, LigaBogen, LigaStartnummern, MannschaftAngabe, TagAngabe } from '../api/liga-api';
import { StammpflegeApi } from '../api/stammpflege-api';
import { fehlertext } from '../api/turnier-api';
import { DsSegment } from '../design/bausteine';
import { mannschaftenFuerServer, saisonVorschlag, tageAuf, verschiebe } from './liga-logik';
import { HilfeKnopf } from '../hilfe/hilfe-knopf';

const LEER = (): MannschaftAngabe => ({ id: null, name: '', vereinId: null, verein: null, setzplatz: 0 });

/**
 * Liga anlegen in drei Schritten, auch als neue Saison aus der letzten (?von=3) und zum Ändern der Einstellungen
 * (/liga/3/einstellungen).
 */
@Component({
  selector: 'app-liga-anlegen',
  imports: [HilfeKnopf, RouterLink, DsSegment],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="ds" data-thema="hell">
      <div class="ds-seite">
        <a [routerLink]="id() ? ['/liga', id()] : ['/liga']" class="ds-zurueck"><span class="ds-icon i-zurueck" aria-hidden="true"></span>Zurück</a>
        <header class="ds-seitenkopf ds-stapel">
          <ol class="ds-schritte" [attr.aria-label]="'Schritt ' + schritt() + ' von 3'">
            @for (n of [1, 2, 3]; track n) { <li [class.erledigt]="n < schritt()" [class.aktiv]="n === schritt()"></li> }
          </ol>
          <h1 class="ds-titel">{{ titel() }} <app-hilfe stelle="liga#liga-anlegen" /></h1>
        </header>

        @switch (schritt()) {
          @case (1) {
            <div class="ds-stapel">
              <label class="ds-feld"><span>Name der Liga</span>
                <input class="ds-eingabe" type="text" [value]="name()" (input)="name.set($any($event.target).value)" placeholder="z. B. Rheinlandliga Recurve 2026/27" /></label>
              <label class="ds-feld"><span>In welchem Jahr beginnt die Saison?</span>
                <input class="ds-eingabe" type="number" min="2000" max="2100" [value]="saison()" [disabled]="fest()" (input)="saison.set(+$any($event.target).value)" /></label>
              <label class="ds-feld"><span>Welche Stufe? (kann leer bleiben)</span>
                <input class="ds-eingabe" type="text" list="liga-stufen" [value]="stufe()" (input)="stufe.set($any($event.target).value)" />
                <datalist id="liga-stufen"><option value="Rheinlandliga"></option><option value="Landesoberliga"></option><option value="Landesliga"></option></datalist></label>
              <div class="ds-feld"><span>Nach welcher Ausschreibung?</span>
                <div><ds-segment [optionen]="ausschreibungen" beschriftung="Ausschreibung" [gross]="true" [(wert)]="ausschreibung" /></div>
                <span class="ds-fussnote">{{ ausschreibung() === 'RSB' ? 'Für Rheinlandliga, Landesoberliga und Landesliga. Im direkten Vergleich zählt nur der aktuelle Wettkampftag, am letzten zählen alle.'
                  : 'Für Bundesliga und Regionalliga. Im direkten Vergleich zählen immer alle bisherigen Wettkampftage.' }}</span></div>
              @if (!fest()) {
                <div class="ds-feld"><span>Womit wird geschossen?</span>
                  <div><ds-segment [optionen]="bogenarten" beschriftung="Bogenart" [gross]="true" [(wert)]="bogen" /></div></div>
              }
              @if (!id()) {
                <div class="ds-feld"><span>Wie werden die Startnummern vergeben?</span>
                  <div><ds-segment [optionen]="nummernarten" beschriftung="Startnummern" [gross]="true" [(wert)]="startnummern" /></div>
                  <span class="ds-fussnote">{{ startnummern() === 'BEREICH' ? 'Die erste Mannschaft bekommt 101, 102 und so weiter, die achte 801, 802.' : 'Jede Mannschaft zählt 1, 2, 3 und so weiter.' }}</span></div>
              }
              @if (bogen() !== 'RECURVE' && ausschreibung() === 'DSB') {
                <div class="ds-hinweis"><span class="ds-icon i-info" aria-hidden="true"></span>
                  <p>Apollon wertet hier wie bei Recurve in Sätzen. Ob das in dieser Liga so gilt, steht in ihrer Ausschreibung.</p></div>
              }
            </div>
          }
          @case (2) {
            <p class="ds-unterzeile">{{ fest() ? 'Es gibt schon einen Spielplan. Die Namen lassen sich noch ändern, die Mannschaften selbst nicht.' : 'Oben steht der beste der letzten Saison. Danach richtet sich der Spielplan am ersten Wettkampftag. Mit weniger als 8 Mannschaften ist je Match eine spielfrei.' }}</p>
            <datalist id="liga-vereine">@for (v of vereine(); track v) { <option [value]="v"></option> }</datalist>
            <ul class="ds-liste liga-mannschaften">
              @for (m of mannschaften(); track $index; let i = $index) {
                <li>
                  <div class="ds-zeile">
                    <span class="ds-pos">{{ i + 1 }}</span>
                    <input class="ds-eingabe" type="text" list="liga-vereine" [value]="m.verein ?? ''" [attr.aria-label]="'Verein auf Setzplatz ' + (i + 1)" placeholder="Verein"
                           (change)="mannschaft(i, { verein: $any($event.target).value, vereinId: null })" />
                    <input class="ds-eingabe" type="text" [value]="m.name" [attr.aria-label]="'Name der Mannschaft auf Setzplatz ' + (i + 1)" [placeholder]="m.verein || 'Name der Mannschaft'"
                           (change)="mannschaft(i, { name: $any($event.target).value })" />
                    @if (!fest()) {
                      <button type="button" class="ds-knopf schlicht rund" [disabled]="i === 0" [attr.aria-label]="'Setzplatz ' + (i + 1) + ' nach oben'" (click)="schieben(i, -1)">↑</button>
                      <button type="button" class="ds-knopf schlicht rund" [disabled]="i === mannschaften().length - 1" [attr.aria-label]="'Setzplatz ' + (i + 1) + ' nach unten'" (click)="schieben(i, 1)">↓</button>
                    }
                  </div>
                </li>
              }
            </ul>
            <p class="ds-gruppe-fuss">Ohne eigenen Namen heißt die Mannschaft wie ihr Verein. Zwei Mannschaften brauchen verschiedene Namen. Leere Zeilen zählen nicht.</p>
          }
          @case (3) {
            <div class="ds-stapel">
              <label class="ds-feld"><span>Wie viele Wettkampftage?</span>
                <input class="ds-eingabe" type="number" min="1" max="10" [value]="tage().length" (change)="tageZahl(+$any($event.target).value)" /></label>
              <div class="ds-tabellenrahmen">
                <table class="ds-tabelle">
                  <thead><tr><th>Tag</th><th>Datum</th><th>Ort</th><th>Ausrichter</th></tr></thead>
                  <tbody>
                    @for (t of tage(); track $index; let i = $index) {
                      <tr>
                        <td>{{ i + 1 }}</td>
                        <td><input class="ds-eingabe" type="date" [value]="t.datum ?? ''" [attr.aria-label]="'Datum Wettkampftag ' + (i + 1)" (change)="tag(i, { datum: $any($event.target).value || null })" /></td>
                        <td><input class="ds-eingabe" type="text" [value]="t.ort ?? ''" [attr.aria-label]="'Ort Wettkampftag ' + (i + 1)" (change)="tag(i, { ort: $any($event.target).value || null })" /></td>
                        <td><input class="ds-eingabe" type="text" [value]="t.ausrichter ?? ''" [attr.aria-label]="'Ausrichter Wettkampftag ' + (i + 1)" (change)="tag(i, { ausrichter: $any($event.target).value || null })" /></td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
              <p class="ds-gruppe-fuss">Termine, die noch nicht feststehen, können leer bleiben.</p>
            </div>
          }
        }
        @if (fehler(); as f) { <div class="ds-hinweis fehler liga-fehler" role="alert"><span class="ds-icon i-info" aria-hidden="true"></span><p>{{ f }}</p></div> }
        <div class="ds-wizard-fuss">
          @if (schritt() > 1) { <button type="button" class="ds-knopf schlicht" (click)="schritt.set(schritt() - 1)">Zurück</button> }
          @if (schritt() < 3) { <button type="button" class="ds-knopf gefuellt gross" (click)="weiter()">Weiter</button> }
          @else { <button type="button" class="ds-knopf gefuellt gross" [disabled]="speichert()" (click)="speichern()">{{ id() ? 'Speichern' : 'Liga anlegen' }}</button> }
        </div>
      </div>
    </div>
  `,
  styles: `.ds { min-height: 100vh; } .liga-mannschaften { margin-top: var(--ds-4); } .liga-fehler { margin-top: var(--ds-4); }
    .liga-mannschaften .ds-eingabe { flex: 1; min-width: 0; } .liga-mannschaften .rund { flex: none; width: 36px; }`,
})
export class LigaAnlegen {
  private readonly api = inject(LigaApi);
  private readonly stamm = inject(StammpflegeApi);
  private readonly router = inject(Router);

  /** Gesetzt beim Ändern der Einstellungen. */
  readonly id = input<string>();
  /** Liga der letzten Saison. */
  readonly von = input<string>();

  protected readonly schritt = signal(1);
  protected readonly name = signal('');
  protected readonly saison = signal(saisonVorschlag(new Date()));
  protected readonly stufe = signal('');
  protected readonly bogen = signal<LigaBogen>('RECURVE');
  protected readonly ausschreibung = signal<LigaAusschreibung>('RSB');
  protected readonly startnummern = signal<LigaStartnummern>('BEREICH');
  protected readonly ausschreibungen: { wert: LigaAusschreibung; text: string }[] = [{ wert: 'RSB', text: 'RSB' }, { wert: 'DSB', text: 'DSB' }];
  protected readonly nummernarten: { wert: LigaStartnummern; text: string }[] = [
    { wert: 'BEREICH', text: '100er Bereich je Mannschaft' }, { wert: 'FORTLAUFEND', text: 'je Mannschaft ab 1' },
  ];
  protected readonly mannschaften = signal<MannschaftAngabe[]>(Array.from({ length: 8 }, LEER));
  protected readonly tage = signal<TagAngabe[]>(tageAuf([], 4));
  protected readonly vereine = signal<string[]>([]);
  /** Es gibt schon einen Spielplan. */
  protected readonly fest = signal(false);
  protected readonly fehler = signal<string | null>(null);
  protected readonly speichert = signal(false);
  private vorige: number | null = null;

  protected readonly bogenarten: { wert: LigaBogen; text: string }[] = [
    { wert: 'RECURVE', text: 'Recurve' }, { wert: 'BLANKBOGEN', text: 'Blankbogen' }, { wert: 'COMPOUND', text: 'Compound' },
  ];
  protected readonly titel = computed(() => ['Welche Liga ist es?', 'Welche Mannschaften schießen mit?', 'Wann und wo wird geschossen?'][this.schritt() - 1]);

  constructor() {
    queueMicrotask(() => void this.laden());
  }

  private async laden(): Promise<void> {
    try {
      this.vereine.set((await firstValueFrom(this.stamm.vereine())).vereine.map((v) => v.name));
      if (this.id()) {
        const u = await firstValueFrom(this.api.lesen(Number(this.id())));
        this.fuelle({ ...u.liga, vorigeId: null, mannschaften: u.mannschaften, tage: u.tage });
        this.fest.set(u.tage.some((t) => t.gesetzt));
      } else if (this.von()) {
        this.fuelle(await firstValueFrom(this.api.neueSaison(Number(this.von()))));
      }
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  private fuelle(a: LigaAngaben): void {
    this.name.set(a.name);
    this.saison.set(a.saison);
    this.stufe.set(a.stufe ?? '');
    this.bogen.set(a.bogenklasse);
    this.ausschreibung.set(a.ausschreibung);
    this.startnummern.set(a.startnummern);
    this.vorige = a.vorigeId;
    const m = a.mannschaften.map((x) => ({ id: x.id, name: x.name, vereinId: x.vereinId, verein: x.verein, setzplatz: x.setzplatz }));
    if (!this.id() || m.length < 8) while (m.length < 8) m.push(LEER());
    this.mannschaften.set(m);
    this.tage.set(a.tage.map((t) => ({ datum: t.datum, ort: t.ort, ausrichter: t.ausrichter })));
  }

  protected mannschaft(i: number, a: Partial<MannschaftAngabe>): void {
    this.mannschaften.update((l) => l.map((m, n) => (n === i ? { ...m, ...a } : m)));
  }

  protected schieben(i: number, um: number): void {
    this.mannschaften.update((l) => verschiebe(l, i, um));
  }

  protected tag(i: number, a: Partial<TagAngabe>): void {
    this.tage.update((l) => l.map((t, n) => (n === i ? { ...t, ...a } : t)));
  }

  protected tageZahl(n: number): void {
    if (n >= 1 && n <= 10) this.tage.update((l) => tageAuf(l, n));
  }

  protected weiter(): void {
    this.fehler.set(null);
    if (this.schritt() === 1 && !this.name().trim()) return this.fehler.set('Wie heißt die Liga?');
    if (this.schritt() === 2 && mannschaftenFuerServer(this.mannschaften()).length < 2) return this.fehler.set('Es braucht mindestens zwei Mannschaften.');
    this.schritt.update((s) => s + 1);
  }

  protected async speichern(): Promise<void> {
    const a: LigaAngaben = {
      name: this.name().trim(), saison: this.saison(), stufe: this.stufe().trim() || null, ausschreibung: this.ausschreibung(), startnummern: this.startnummern(), bogenklasse: this.bogen(), vorigeId: this.vorige,
      mannschaften: mannschaftenFuerServer(this.mannschaften()), tage: this.tage(),
    };
    this.speichert.set(true);
    try {
      const id = this.id() ? Number(this.id()) : (await firstValueFrom(this.api.anlegen(a))).id;
      if (this.id()) await firstValueFrom(this.api.aendern(id, a));
      await this.router.navigate(['/liga', id]);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    } finally {
      this.speichert.set(false);
    }
  }
}
