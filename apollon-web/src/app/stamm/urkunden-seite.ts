import { ChangeDetectionStrategy, Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { DomSanitizer, SafeResourceUrl } from '@angular/platform-browser';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { fehlertext } from '../api/turnier-api';
import { UrkundeApi, UrkundeEintrag, Urkundenbild, Urkundenuebersicht, Urkundenvorlage, Urkundenzeile } from '../api/urkunde-api';
import { Info } from '../wizard/shared/info';
import { HilfeKnopf } from '../hilfe/hilfe-knopf';

/** Fehlertext, auch wenn die Antwort als Blob kommt (Vorschau). */
async function text(e: unknown): Promise<string> {
  const b = (e as { error?: unknown })?.error;
  if (b instanceof Blob) {
    try {
      return JSON.parse(await b.text()).detail ?? fehlertext(e);
    } catch {
      return fehlertext(e);
    }
  }
  return fehlertext(e);
}

/** Vorlagen für Urkunden (14 M14): ansehen, kopieren, Texte, Abstände, Hintergrund und Unterzeichner ändern. */
@Component({
  selector: 'app-urkunden-seite',
  imports: [HilfeKnopf, RouterLink, Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="seite">
      <a routerLink="/" class="zurueck-link">Zur Startseite</a>
      <h1>Wie sollen die Urkunden aussehen? <app-hilfe stelle="stammdaten#urkunden" /></h1>
      <p class="leise">Gedruckt werden sie in Station 8. „Vordruck“ setzt nur den Text, für Papier, auf dem Rahmen und Wappen schon stehen.</p>
      @if (fehler()) { <p class="hinweis fehler" role="alert">{{ fehler() }}</p> }
      @if (meldung()) { <p class="hinweis erfolg" role="status">{{ meldung() }}</p> }

      @if (u(); as u) {
        <section class="karte">
          <label class="feld"><span>Welche Vorlage?</span>
            <select (change)="waehlen($any($event.target).value)">
              @for (v of u.vorlagen; track v.schluessel) { <option [value]="v.schluessel" [selected]="v.schluessel === gewaehlt()?.schluessel">{{ v.name }}{{ v.eigene ? '' : ' (mitgeliefert)' }}</option> }
            </select></label>
          <div class="knopfreihe">
            <button type="button" class="knopf zweitrangig" (click)="kopieren()" [disabled]="laeuft()">Als eigene Vorlage kopieren</button>
            @if (gewaehlt()?.eigene) { <button type="button" class="knopf link gefahr" (click)="loeschen()">Vorlage löschen</button> }
          </div>
          @if (!gewaehlt()?.eigene) { <p class="leise">Mitgelieferte Vorlagen lassen sich nicht ändern. Zum Ändern zuerst kopieren.</p> }
        </section>

        <div class="urkunde-spalten">
          @if (gewaehlt()?.eigene && entwurf(); as v) {
            <section class="karte">
              <h2>Was soll auf der Urkunde stehen?
                <app-info text="Wörter in geschweiften Klammern ersetzt Apollon, zum Beispiel {Name}. Was in eckigen Klammern steht, erscheint nur, wenn der Wert da ist. Zeilen ohne Wert fallen weg." />
              </h2>
              <label class="feld"><span>Name der Vorlage</span><input type="text" maxlength="100" [value]="name()" (input)="name.set($any($event.target).value)" /></label>
              @for (z of v.zeilen; track $index; let i = $index) {
                <fieldset class="urkunde-zeile">
                  <legend>Zeile {{ i + 1 }}</legend>
                  <label class="feld breit"><span>Text</span><input type="text" maxlength="500" [value]="z.text" (input)="zeile(i, { text: $any($event.target).value })" /></label>
                  <label class="feld"><span>Größe</span><input type="number" min="6" max="80" [value]="z.groesse" (input)="zeile(i, { groesse: +$any($event.target).value })" /></label>
                  <label class="feld"><span>Abstand darüber (mm)</span><input type="number" min="0" max="150" [value]="z.abstandMm" (input)="zeile(i, { abstandMm: +$any($event.target).value })" /></label>
                  <label class="haken klein"><input type="checkbox" [checked]="z.fett" (change)="zeile(i, { fett: $any($event.target).checked })" /> fett</label>
                  <button type="button" class="knopf link gefahr" [attr.aria-label]="'Zeile ' + (i + 1) + ' entfernen'" (click)="entfernen(i)">Entfernen</button>
                </fieldset>
              }
              <button type="button" class="knopf zweitrangig klein" (click)="hinzu()">Zeile hinzufügen</button>
              <details><summary>Welche Platzhalter gibt es?</summary>
                <ul>@for (p of u.platzhalter; track p.wort) { <li><strong>{{ '{' + p.wort + '}' }}</strong> {{ p.bedeutung }}</li> }</ul>
              </details>

              <h2>Wo steht der Text?</h2>
              <div class="zweispaltig">
                <label class="feld"><span>Abstand von oben in Millimetern</span><input type="number" min="0" max="250" [value]="v.obenMm" (input)="setze({ obenMm: +$any($event.target).value })" /></label>
                <label class="feld"><span>Breite des Textes in Millimetern</span><input type="number" min="50" max="200" [value]="v.breiteMm" (input)="setze({ breiteMm: +$any($event.target).value })" /></label>
              </div>
              <label class="haken"><input type="checkbox" [checked]="v.mittig" (change)="setze({ mittig: $any($event.target).checked })" /> Text in die Mitte setzen</label>
              <label class="haken"><input type="checkbox" [checked]="v.logo" (change)="setze({ logo: $any($event.target).checked })" /> Logo des Turniers über dem Text zeigen</label>

              <h2>Wer unterschreibt?</h2>
              @for (n of [0, 1]; track n) {
                <div class="zweispaltig">
                  <label class="feld"><span>Name {{ n + 1 }}</span><input type="text" maxlength="100" [value]="v.unterzeichner[n]?.name ?? ''" (input)="unterzeichner(n, 'name', $any($event.target).value)" /></label>
                  <label class="feld"><span>Funktion {{ n + 1 }}</span><input type="text" maxlength="100" [value]="v.unterzeichner[n]?.funktion ?? ''" (input)="unterzeichner(n, 'funktion', $any($event.target).value)" /></label>
                </div>
              }

              <h2>Welche Bilder gehören dazu?</h2>
              <p class="leise">PNG oder JPEG. Der Hintergrund füllt das ganze Blatt im Hochformat. Unterschriften bitte nur mit dem Einverständnis der Person verwenden.</p>
              @for (b of bildarten; track b.art) {
                <p class="knopfreihe">
                  <label class="knopf zweitrangig klein datei" [class.aus]="laeuft()">{{ hat(b.art) ? b.name + ' ersetzen' : b.name + ' hochladen' }}
                    <input type="file" accept="image/png,image/jpeg" [disabled]="laeuft()" (change)="bild(b.art, $event)" /></label>
                  @if (hat(b.art)) { <button type="button" class="knopf link gefahr" (click)="bildWeg(b.art)">{{ b.name }} entfernen</button> }
                </p>
              }
              <div class="knopfreihe">
                <button type="button" class="knopf haupt" (click)="speichern()" [disabled]="laeuft()">Vorlage speichern</button>
              </div>
            </section>
          }
          <section class="karte">
            <h2>Vorschau</h2>
            <button type="button" class="knopf zweitrangig" (click)="vorschauHolen()">Vorschau erneuern</button>
            <p class="leise">Mit erfundenen Angaben. Änderungen links erscheinen nach „Vorschau erneuern“.</p>
            @if (vorschau(); as v) { <iframe [src]="v" title="Vorschau der Urkunde"></iframe> }
          </section>
        </div>
      } @else if (!fehler()) { <p class="leise">Wird geladen ...</p> }
    </div>
  `,
  styles: `
    .urkunde-spalten { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 26rem), 1fr)); gap: 1rem; align-items: start; }
    .urkunde-zeile { display: grid; grid-template-columns: 1fr 1fr auto auto; gap: 0.5rem; align-items: end; border: 0; border-top: 1px solid var(--farbe-rand); padding: 0.5rem 0; margin: 0; min-width: 0; }
    .urkunde-zeile .breit { grid-column: 1 / -1; }
    .urkunde-zeile input { min-width: 0; width: 100%; }
    .urkunde-zeile input[type='checkbox'] { width: auto; }
    iframe { width: 100%; height: 40rem; border: 1px solid var(--farbe-rand); background: #fff; }
  `,
})
export class UrkundenSeite implements OnInit, OnDestroy {
  private readonly api = inject(UrkundeApi);
  private readonly sicher = inject(DomSanitizer);

  protected readonly u = signal<Urkundenuebersicht | null>(null);
  private readonly schluessel = signal('SCHLICHT');
  protected readonly gewaehlt = computed<UrkundeEintrag | null>(() => this.u()?.vorlagen.find((v) => v.schluessel === this.schluessel()) ?? null);
  protected readonly entwurf = signal<Urkundenvorlage | null>(null);
  protected readonly name = signal('');
  protected readonly fehler = signal<string | null>(null);
  protected readonly meldung = signal<string | null>(null);
  protected readonly laeuft = signal(false);
  protected readonly vorschau = signal<SafeResourceUrl | null>(null);
  private url: string | null = null;
  protected readonly bildarten: { art: Urkundenbild; name: string }[] = [
    { art: 'HINTERGRUND', name: 'Hintergrund' }, { art: 'UNTERSCHRIFT_1', name: 'Unterschrift 1' }, { art: 'UNTERSCHRIFT_2', name: 'Unterschrift 2' },
  ];

  ngOnInit(): void {
    void this.laden('SCHLICHT');
  }

  ngOnDestroy(): void {
    if (this.url) URL.revokeObjectURL(this.url);
  }

  private async laden(schluessel: string): Promise<void> {
    try {
      this.u.set(await firstValueFrom(this.api.liste()));
      this.oeffnen(schluessel);
    } catch (e) {
      this.fehler.set(await text(e));
    }
  }

  private oeffnen(schluessel: string): void {
    this.schluessel.set(schluessel);
    const g = this.gewaehlt();
    this.name.set(g?.name ?? '');
    this.entwurf.set(g ? structuredClone(g.vorlage) : null);
    void this.vorschauHolen();
  }

  private geaendert(): boolean {
    const g = this.gewaehlt();
    return !!g?.eigene && (g.name !== this.name() || JSON.stringify(g.vorlage) !== JSON.stringify(this.entwurf()));
  }

  protected waehlen(schluessel: string): void {
    if (this.geaendert() && !confirm('Die Änderungen sind noch nicht gespeichert. Trotzdem wechseln?')) {
      // Die Auswahl springt sonst um, obwohl die Vorlage bleibt
      this.u.update((x) => (x ? { ...x, vorlagen: [...x.vorlagen] } : x));
      return;
    }
    this.meldung.set(null);
    this.fehler.set(null);
    this.oeffnen(schluessel);
  }

  protected async vorschauHolen(): Promise<void> {
    const v = this.entwurf();
    if (!v) return;
    try {
      const blob = await firstValueFrom(this.api.vorschau(this.schluessel(), v));
      if (this.url) URL.revokeObjectURL(this.url);
      this.url = URL.createObjectURL(blob);
      // Die Adresse stammt aus createObjectURL, nie aus einer Eingabe
      this.vorschau.set(this.sicher.bypassSecurityTrustResourceUrl(this.url));
      this.fehler.set(null);
    } catch (e) {
      this.fehler.set(await text(e));
    }
  }

  protected setze(teil: Partial<Urkundenvorlage>): void {
    this.entwurf.update((v) => (v ? { ...v, ...teil } : v));
  }

  protected zeile(i: number, teil: Partial<Urkundenzeile>): void {
    this.setze({ zeilen: this.entwurf()!.zeilen.map((z, n) => (n === i ? { ...z, ...teil } : z)) });
  }

  protected entfernen(i: number): void {
    this.setze({ zeilen: this.entwurf()!.zeilen.filter((_, n) => n !== i) });
  }

  protected hinzu(): void {
    this.setze({ zeilen: [...this.entwurf()!.zeilen, { text: '', groesse: 12, fett: false, abstandMm: 3 }] });
  }

  protected unterzeichner(n: number, feld: 'name' | 'funktion', wert: string): void {
    const alle = [0, 1].map((i) => this.entwurf()!.unterzeichner[i] ?? { name: '', funktion: '' });
    alle[n] = { ...alle[n], [feld]: wert };
    this.setze({ unterzeichner: alle });
  }

  protected hat(art: Urkundenbild): boolean {
    return !!this.gewaehlt()?.bilder.includes(art);
  }

  protected async kopieren(): Promise<void> {
    if (this.geaendert() && !confirm('Die Änderungen sind noch nicht gespeichert und kommen nicht in die Kopie. Trotzdem kopieren?')) return;
    const name = prompt('Wie soll die neue Vorlage heißen?')?.trim();
    if (!name) return;
    await this.tun(`${name} ist angelegt.`, async () => (await firstValueFrom(this.api.kopieren(this.schluessel(), name))).schluessel);
  }

  protected async speichern(): Promise<void> {
    await this.tun(`${this.name()} ist gespeichert.`, async () => (await firstValueFrom(this.api.aendern(this.schluessel(), this.name(), this.entwurf()!))).schluessel);
  }

  protected async loeschen(): Promise<void> {
    if (!confirm(`Soll die Vorlage ${this.gewaehlt()!.name} gelöscht werden?`)) return;
    await this.tun('Die Vorlage ist gelöscht.', async () => {
      await firstValueFrom(this.api.loeschen(this.schluessel()));
      return 'SCHLICHT';
    });
  }

  /** Bilder speichert Apollon sofort, der Text im Entwurf bleibt dabei stehen. */
  protected async bild(art: Urkundenbild, ev: Event): Promise<void> {
    const feld = ev.target as HTMLInputElement;
    const datei = feld.files?.[0];
    feld.value = '';
    if (datei) await this.bildTun(() => firstValueFrom(this.api.bildSetzen(this.schluessel(), art, datei)));
  }

  protected bildWeg(art: Urkundenbild): Promise<void> {
    return this.bildTun(() => firstValueFrom(this.api.bildEntfernen(this.schluessel(), art)));
  }

  private async bildTun(was: () => Promise<UrkundeEintrag>): Promise<void> {
    this.laeuft.set(true);
    try {
      const neu = await was();
      this.u.update((x) => (x ? { ...x, vorlagen: x.vorlagen.map((v) => (v.schluessel === neu.schluessel ? neu : v)) } : x));
      await this.vorschauHolen();
    } catch (e) {
      this.fehler.set(await text(e));
    } finally {
      this.laeuft.set(false);
    }
  }

  private async tun(erfolg: string, was: () => Promise<string>): Promise<void> {
    this.laeuft.set(true);
    this.fehler.set(null);
    this.meldung.set(null);
    try {
      const s = await was();
      await this.laden(s);
      this.meldung.set(erfolg);
    } catch (e) {
      this.fehler.set(await text(e));
    } finally {
      this.laeuft.set(false);
    }
  }
}
