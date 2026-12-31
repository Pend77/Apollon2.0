import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import {
  LoeschVorschau, SchuetzeAngaben, SchuetzeFilter, SchuetzePaar, SchuetzeVorschau, SchuetzeZeile, StammpflegeApi, VereinZeile,
} from '../api/stammpflege-api';
import { fehlertext } from '../api/turnier-api';
import { Info } from '../wizard/shared/info';
import { HilfeKnopf } from '../hilfe/hilfe-knopf';

/** „01.02.1990“ aus „1990-02-01“. */
export function tag(iso: string | null): string {
  return iso ? iso.split('-').reverse().join('.') : '';
}

/** Stammdaten „Schützen“ (14 M4): suchen, ändern, ausblenden, zusammenführen, Auskunft und Löschen (04 Nr. 67). */
@Component({
  selector: 'app-schuetzen-seite',
  imports: [HilfeKnopf, RouterLink, Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="seite">
      <a routerLink="/" class="zurueck-link">Zur Startseite</a>
      <h1>Schützen <app-hilfe stelle="stammdaten#schuetzen" /></h1>
      <p class="leise">Abgeschlossene Turniere behalten Namen und Verein von damals.</p>
      @if (fehler()) { <p class="hinweis fehler" role="alert">{{ fehler() }}</p> }
      @if (meldung()) { <p class="hinweis erfolg">{{ meldung() }}</p> }

      @if (vorschau(); as v) {
        <section class="karte">
          <h2>Sind das dieselben Personen?</h2>
          <table class="tabelle">
            <thead><tr><th></th><th>Bleibt</th><th>Geht darin auf</th></tr></thead>
            <tbody>
              <tr><th>Name</th><td>{{ v.bleibt.vorname }} {{ v.bleibt.nachname }}</td><td>{{ v.weg.vorname }} {{ v.weg.nachname }}</td></tr>
              <tr><th>Geburtsdatum</th><td>{{ tag(v.bleibt.geburtsdatum) }}</td><td>{{ tag(v.weg.geburtsdatum) }}</td></tr>
              <tr><th>Verein</th><td>{{ v.bleibt.verein }}</td><td>{{ v.weg.verein }}</td></tr>
              <tr><th>Passnummer</th><td>{{ v.bleibt.passnummer }}</td><td>{{ v.weg.passnummer }}</td></tr>
              <tr><th>Teilnahmen</th><td>{{ v.bleibt.teilnahmen }}</td><td>{{ v.weg.teilnahmen }}</td></tr>
            </tbody>
          </table>
          @if (v.teilnahmen.length) {
            <p>Diese Teilnahmen wechseln:</p>
            <ul>@for (t of v.teilnahmen; track $index) { <li>{{ t }}</li> }</ul>
          }
          @if (v.hoehermeldungen) { <p>Dazu {{ v.hoehermeldungen === 1 ? 'eine Höhermeldung' : v.hoehermeldungen + ' Höhermeldungen' }}.</p> }
          @for (h of v.hinweise; track h) { <p class="hinweis warnung">{{ h }}</p> }
          @if (v.hindernis) { <p class="hinweis fehler">{{ v.hindernis }}</p> }
          @else { <p class="leise">Das lässt sich nicht rückgängig machen. Apollon sichert vorher die ganze Datenbank.</p> }
          <p class="knopfreihe">
            @if (!v.hindernis) {
              <button type="button" class="knopf haupt" [disabled]="laeuft()" (click)="zusammenfuehren(v)">Ja, zusammenführen</button>
              <button type="button" class="knopf zweitrangig" [disabled]="laeuft()" (click)="vorschauHolen(v.weg.id, v.bleibt.id)">Umgekehrt</button>
            }
            <button type="button" class="knopf zweitrangig" (click)="vorschau.set(null)">Abbrechen</button>
          </p>
        </section>
      }

      @if (loeschen(); as d) {
        <section class="karte">
          <h2>Soll {{ d.schuetze.vorname }} {{ d.schuetze.nachname }} ganz gelöscht werden?</h2>
          @if (d.hindernis) { <p class="hinweis fehler">{{ d.hindernis }}</p> }
          @else {
            <p>Name, Geburtsdatum, Passnummer, Verein und Höhermeldungen werden gelöscht, auch im Änderungsprotokoll.</p>
            @if (d.teilnahmen.length) {
              <p>In diesen Turnieren steht danach „{{ d.schuetze.geschlecht === 'WEIBLICH' ? 'Gelöschte Schützin' : 'Gelöschter Schütze' }}“.
                Ringe, Platz und Verein bleiben dort, damit die Wertung stimmt:</p>
              <ul>@for (t of d.teilnahmen; track $index) { <li>{{ t }}</li> }</ul>
            }
            @if (d.rekorde.length) {
              <p>Unter diesem Namen {{ d.rekorde.length === 1 ? 'steht ein Rekord' : 'stehen Rekorde' }}:</p>
              <ul>@for (r of d.rekorde; track $index) { <li>{{ r }}</li> }</ul>
              <label class="haken"><input type="checkbox" [checked]="mitRekorden()" (change)="mitRekorden.set(!mitRekorden())" />
                Sie gehören dieser Person. Auch dort den Namen löschen.</label>
            }
            @if (d.zettelfotos) {
              <p>{{ d.zettelfotos === 1 ? 'Ein Foto eines Schießzettels wird' : d.zettelfotos + ' Fotos von Schießzetteln werden' }} mit gelöscht. Dort stehen auch andere Schützen.</p>
            }
            <p class="hinweis warnung">Das lässt sich nicht rückgängig machen. Frühere Sicherungen, ausgedruckte Listen und gespeicherte
              PDF-Dateien enthalten den Namen weiter. Automatische Sicherungen löscht Apollon nach 30 Tagen, die übrigen bitte selbst löschen.</p>
          }
          <p class="knopfreihe">
            @if (!d.hindernis) { <button type="button" class="knopf haupt" [disabled]="laeuft()" (click)="endgueltigLoeschen(d)">Ja, endgültig löschen</button> }
            <button type="button" class="knopf zweitrangig" (click)="loeschen.set(null)">Abbrechen</button>
          </p>
        </section>
      }

      @if (paare().length) {
        <section class="karte">
          <h2>Sind das dieselben Personen?</h2>
          @for (p of paare(); track p.a.id + '-' + p.b.id) {
            <p>{{ p.a.vorname }} {{ p.a.nachname }}{{ p.a.verein ? ', ' + p.a.verein : '' }} und {{ p.b.vorname }} {{ p.b.nachname }}{{ p.b.verein ? ', ' + p.b.verein : '' }}
              <span class="leise">({{ p.grund }})</span>
              <button type="button" class="knopf link" (click)="vorschauHolen(p.a.id, p.b.id)">Ansehen</button></p>
          }
        </section>
      }

      <section class="karte">
        <h2>Welcher Schütze soll geändert werden?</h2>
        <div class="formular">
          <label class="feld"><span>Suchen</span>
            <input type="search" [value]="f().suche" (input)="filtern({ suche: wert($event) })" placeholder="Name, Verein oder Passnummer" /></label>
          <label class="feld"><span>Verein</span>
            <select (change)="filtern({ verein: zahl($event) })">
              <option value="">alle</option>
              @for (v of vereine(); track v.id) { <option [value]="v.id">{{ v.name }}</option> }
            </select></label>
          <label class="feld"><span>Länger nicht gestartet</span>
            <select (change)="filtern({ seitJahren: zahl($event) })">
              <option value="">egal</option>
              @for (n of [1, 2, 3, 5, 10]; track n) { <option [value]="n">seit {{ n }} {{ n === 1 ? 'Jahr' : 'Jahren' }}</option> }
            </select></label>
          <label class="haken"><input type="checkbox" [checked]="f().ausgeblendete" (change)="filtern({ ausgeblendete: !f().ausgeblendete })" />
            Auch ausgeblendete zeigen
            <app-info text="Ausgeblendete Schützen schlägt Station 2 nicht mehr vor. Startet jemand wieder, erscheint er von selbst." /></label>
        </div>
        <p class="leise">{{ gesamt() }} gefunden{{ gesamt() > liste().length ? ', die ersten ' + liste().length + ' sind zu sehen' : '' }}.
          @if (gemerkt(); as g) { {{ g.vorname }} {{ g.nachname }} ist zum Zusammenführen gemerkt.
            <button type="button" class="knopf link" (click)="gemerkt.set(null)">Nicht mehr merken</button> }</p>
        <table class="tabelle">
          <thead><tr><th>Name</th><th>Verein</th><th>Geboren</th><th>Passnummer</th><th>Zuletzt</th><th></th></tr></thead>
          <tbody>
            @for (s of liste(); track s.id) {
              @if (bearbeitet() === s.id) {
                <tr>
                  <td colspan="6">
                    <div class="formular">
                      <label class="feld"><span>Vorname</span><input #vn type="text" [value]="s.vorname" maxlength="80" /></label>
                      <label class="feld"><span>Nachname</span><input #nn type="text" [value]="s.nachname" maxlength="80" /></label>
                      <label class="feld"><span>Geschlecht</span>
                        <select #ge><option value="MAENNLICH" [selected]="s.geschlecht === 'MAENNLICH'">männlich</option>
                          <option value="WEIBLICH" [selected]="s.geschlecht === 'WEIBLICH'">weiblich</option></select></label>
                      <label class="feld"><span>Geburtsdatum</span><input #gd type="date" [value]="s.geburtsdatum ?? ''" /></label>
                      <label class="feld"><span>Verein</span>
                        <select #ve><option value="">kein Verein</option>
                          @for (v of vereine(); track v.id) { <option [value]="v.id" [selected]="v.id === s.vereinId">{{ v.name }}</option> }</select></label>
                      <label class="feld"><span>Passnummer</span><input #pn type="text" [value]="s.passnummer ?? ''" maxlength="30" /></label>
                      <label class="feld"><span>Land (GER, AUT, SUI)</span><input #na type="text" [value]="s.nation ?? ''" maxlength="3" /></label>
                      <p class="knopfreihe">
                        <button type="button" class="knopf haupt" [disabled]="laeuft()"
                                (click)="speichern(s, { vorname: vn.value, nachname: nn.value, geschlecht: $any(ge.value), geburtsdatum: gd.value || null,
                                  vereinId: +ve.value || null, passnummer: pn.value || null, nation: na.value || null })">Speichern</button>
                        <button type="button" class="knopf zweitrangig" (click)="bearbeitet.set(null)">Abbrechen</button>
                      </p>
                      <p class="knopfreihe">
                        @if (gemerkt(); as g) {
                          @if (g.id !== s.id) { <button type="button" class="knopf link" (click)="vorschauHolen(g.id, s.id)">Mit {{ g.vorname }} {{ g.nachname }} zusammenführen</button> }
                        } @else { <button type="button" class="knopf link" (click)="gemerkt.set(s); bearbeitet.set(null)">Zum Zusammenführen merken</button> }
                        <button type="button" class="knopf link" (click)="ausblenden(s)">{{ s.ausgeblendet ? 'Wieder vorschlagen' : 'Ausblenden' }}</button>
                        <a class="knopf link" [href]="auskunft(s.id)" download>Auskunft als Datei</a>
                        <button type="button" class="knopf link gefahr" (click)="loeschVorschau(s.id)">Ganz löschen</button>
                      </p>
                    </div>
                  </td>
                </tr>
              } @else {
                <tr [class.leise]="s.ausgeblendet">
                  <td>{{ s.nachname }}, {{ s.vorname }}@if (s.ausgeblendet) { (ausgeblendet) }</td><td>{{ s.verein }}</td>
                  <td>{{ tag(s.geburtsdatum) }}</td><td>{{ s.passnummer }}</td><td>{{ tag(s.zuletztAm) }}</td>
                  <td><button type="button" class="knopf link" (click)="bearbeitet.set(s.id)" [attr.aria-label]="s.vorname + ' ' + s.nachname + ' ändern'">Ändern</button></td>
                </tr>
              }
            } @empty { <tr><td colspan="6" class="leise">Niemand gefunden.</td></tr> }
          </tbody>
        </table>
      </section>
    </div>
  `,
})
export class SchuetzenSeite implements OnInit {
  private readonly api = inject(StammpflegeApi);

  protected readonly f = signal<SchuetzeFilter>({ suche: '', verein: null, seitJahren: null, ausgeblendete: false });
  protected readonly liste = signal<SchuetzeZeile[]>([]);
  protected readonly gesamt = signal(0);
  protected readonly paare = signal<SchuetzePaar[]>([]);
  protected readonly vereine = signal<VereinZeile[]>([]);
  protected readonly bearbeitet = signal<number | null>(null);
  protected readonly gemerkt = signal<SchuetzeZeile | null>(null);
  protected readonly vorschau = signal<SchuetzeVorschau | null>(null);
  protected readonly loeschen = signal<LoeschVorschau | null>(null);
  protected readonly mitRekorden = signal(false);
  protected readonly fehler = signal<string | null>(null);
  protected readonly meldung = signal<string | null>(null);
  protected readonly laeuft = signal(false);
  protected readonly tag = tag;
  private anfrage = 0;
  private warten?: ReturnType<typeof setTimeout>;

  ngOnInit(): void {
    void this.tun(null, async () => this.vereine.set((await firstValueFrom(this.api.vereine())).vereine));
  }

  protected wert(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected zahl(e: Event): number | null {
    return Number(this.wert(e)) || null;
  }

  /** Beim Tippen kurz warten, nur die letzte Antwort zählt. */
  protected filtern(neu: Partial<SchuetzeFilter>): void {
    this.f.update((f) => ({ ...f, ...neu }));
    clearTimeout(this.warten);
    this.warten = setTimeout(() => void this.laden().catch((err) => this.fehler.set(fehlertext(err))), 250);
  }

  protected auskunft(id: number): string {
    return this.api.auskunft(id);
  }

  protected async vorschauHolen(bleibt: number, weg: number): Promise<void> {
    await this.zeigen(async () => this.vorschau.set(await firstValueFrom(this.api.schuetzeVorschau(bleibt, weg))));
  }

  protected async loeschVorschau(id: number): Promise<void> {
    this.mitRekorden.set(false);
    await this.zeigen(async () => this.loeschen.set(await firstValueFrom(this.api.loeschVorschau(id))));
  }

  protected speichern(s: SchuetzeZeile, a: SchuetzeAngaben): Promise<void> {
    return this.tun(`${a.vorname} ${a.nachname} ist gespeichert.`, () => firstValueFrom(this.api.schuetzeAendern(s.id, a)));
  }

  protected ausblenden(s: SchuetzeZeile): Promise<void> {
    return this.tun(s.ausgeblendet ? `${s.vorname} ${s.nachname} wird wieder vorgeschlagen.` : `${s.vorname} ${s.nachname} ist ausgeblendet.`,
      () => firstValueFrom(this.api.ausblenden(s.id, !s.ausgeblendet)));
  }

  protected zusammenfuehren(v: SchuetzeVorschau): Promise<void> {
    return this.tun('Die Schützen sind zusammengeführt.', () => firstValueFrom(this.api.schuetzenZusammenfuehren(v.bleibt.id, v.weg.id)));
  }

  protected endgueltigLoeschen(d: LoeschVorschau): Promise<void> {
    return this.tun('Der Schütze ist gelöscht.', () => firstValueFrom(this.api.schuetzeLoeschen(d.schuetze.id, this.mitRekorden())));
  }

  private async zeigen(was: () => Promise<void>): Promise<void> {
    this.fehler.set(null);
    this.meldung.set(null);
    this.vorschau.set(null);
    this.loeschen.set(null);
    try {
      await was();
    } catch (err) {
      this.fehler.set(fehlertext(err));
    }
    scrollTo({ top: 0 });
  }

  private async laden(): Promise<void> {
    const n = ++this.anfrage;
    const r = await firstValueFrom(this.api.schuetzen(this.f()));
    if (n !== this.anfrage) return;
    this.liste.set(r.schuetzen);
    this.gesamt.set(r.gesamt);
  }

  private async tun(erfolg: string | null, was: () => Promise<unknown>): Promise<void> {
    this.fehler.set(null);
    this.meldung.set(null);
    this.laeuft.set(true);
    try {
      await was();
      this.vorschau.set(null);
      this.loeschen.set(null);
      this.gemerkt.set(null);
      this.bearbeitet.set(null);
      await this.laden();
      this.paare.set(await firstValueFrom(this.api.vorschlaege()));
      this.meldung.set(erfolg);
    } catch (err) {
      this.fehler.set(fehlertext(err));
      scrollTo({ top: 0 });
    } finally {
      this.laeuft.set(false);
    }
  }
}
