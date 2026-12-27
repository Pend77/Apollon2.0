import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { StammpflegeApi, VereinListe, VereinVorschau, VereinZeile } from '../api/stammpflege-api';
import { fehlertext } from '../api/turnier-api';
import { Info } from '../wizard/shared/info';
import { HilfeKnopf } from '../hilfe/hilfe-knopf';

/** Stammdaten „Vereine“ (14 M4): Name, Vereinsnummer und Landesverband ändern, zusammenführen, löschen. */
@Component({
  selector: 'app-vereine-seite',
  imports: [HilfeKnopf, RouterLink, Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="seite">
      <a routerLink="/" class="zurueck-link">Zur Startseite</a>
      <h1>Vereine <app-hilfe stelle="stammdaten#vereine" /></h1>
      <p class="leise">Abgeschlossene Turniere behalten den Namen, der damals galt.</p>
      @if (fehler()) { <p class="hinweis fehler" role="alert">{{ fehler() }}</p> }
      @if (meldung()) { <p class="hinweis erfolg">{{ meldung() }}</p> }

      @if (vorschau(); as v) {
        <section class="karte">
          <h2>Soll „{{ v.p.weg }}“ in „{{ v.p.bleibt }}“ aufgehen?</h2>
          <p>Es wechseln {{ v.p.schuetzen }} Schützen und {{ v.p.mannschaften }} Mannschaften.
            Danach gibt es „{{ v.p.weg }}“ nicht mehr.</p>
          @for (h of v.p.hinweise; track h) { <p class="hinweis warnung">{{ h }}</p> }
          <p class="leise">Das lässt sich nicht rückgängig machen. Apollon sichert vorher die ganze Datenbank.</p>
          <p class="knopfreihe">
            <button type="button" class="knopf haupt" [disabled]="laeuft()" (click)="zusammenfuehren(v.bleibt, v.weg)">Ja, zusammenführen</button>
            <button type="button" class="knopf zweitrangig" [disabled]="laeuft()" (click)="vorschauHolen(v.weg, v.bleibt)">Umgekehrt</button>
            <button type="button" class="knopf zweitrangig" (click)="vorschau.set(null)">Abbrechen</button>
          </p>
        </section>
      }

      @if (l()?.vorschlaege?.length) {
        <section class="karte">
          <h2>Sind das dieselben Vereine?</h2>
          @for (p of l()!.vorschlaege; track p.b.id) {
            <p>{{ p.a.name }} ({{ p.a.schuetzen }}) und {{ p.b.name }} ({{ p.b.schuetzen }})
              <button type="button" class="knopf link" (click)="vorschauHolen(p.a.id, p.b.id)">Zusammenführen</button></p>
          }
        </section>
      }

      <section class="karte">
        <h2>Welcher Verein soll geändert werden?</h2>
        <div class="formular">
          <label class="feld"><span>Suchen</span>
            <input type="search" [value]="suche()" (input)="suche.set(wert($event))" placeholder="Name oder Vereinsnummer" /></label>
        </div>
        <table class="tabelle">
          <thead><tr><th>Verein</th><th>Vereinsnummer</th><th>Landesverband
            <app-info text="Vereinsnummer und Landesverband stehen im Export der Ergebnisse." /></th><th>Schützen</th><th></th></tr></thead>
          <tbody>
            @for (v of gefiltert(); track v.id) {
              @if (bearbeitet() === v.id) {
                <tr>
                  <td colspan="5">
                    <div class="formular">
                      <label class="feld"><span>Wie heißt der Verein?</span><input #name type="text" [value]="v.name" maxlength="150" /></label>
                      <label class="feld"><span>Welche Vereinsnummer hat er?</span><input #nr type="text" [value]="v.vereinsnummer ?? ''" maxlength="30" /></label>
                      <label class="feld"><span>Zu welchem Landesverband gehört er?</span>
                        <select #lv>
                          <option value="">nicht angegeben</option>
                          @for (x of l()!.landesverbaende; track x.kuerzel) {
                            <option [value]="x.kuerzel" [selected]="x.kuerzel === v.landesverband">{{ x.name }} ({{ x.kuerzel }})</option>
                          }
                        </select></label>
                      <label class="feld"><span>Oder mit welchem Verein zusammenführen?</span>
                        <select (change)="mitAnderem(v.id, $event)">
                          <option value="">nicht zusammenführen</option>
                          @for (x of l()!.vereine; track x.id) { @if (x.id !== v.id) { <option [value]="x.id">{{ x.name }}</option> } }
                        </select></label>
                      <p class="knopfreihe">
                        <button type="button" class="knopf haupt" [disabled]="laeuft()" (click)="speichern(v, name.value, nr.value, lv.value)">Speichern</button>
                        <button type="button" class="knopf zweitrangig" (click)="bearbeitet.set(null)">Abbrechen</button>
                        @if (!v.schuetzen) { <button type="button" class="knopf link gefahr" (click)="loeschen(v)">Verein löschen</button> }
                      </p>
                    </div>
                  </td>
                </tr>
              } @else {
                <tr>
                  <td>{{ v.name }}</td><td>{{ v.vereinsnummer }}</td><td>{{ v.landesverband }}</td><td>{{ v.schuetzen }}</td>
                  <td><button type="button" class="knopf link" (click)="bearbeitet.set(v.id)" [attr.aria-label]="v.name + ' ändern'">Ändern</button></td>
                </tr>
              }
            } @empty { <tr><td colspan="5" class="leise">Kein Verein gefunden.</td></tr> }
          </tbody>
        </table>
      </section>
    </div>
  `,
})
export class VereineSeite implements OnInit {
  private readonly api = inject(StammpflegeApi);

  protected readonly l = signal<VereinListe | null>(null);
  protected readonly suche = signal('');
  protected readonly bearbeitet = signal<number | null>(null);
  protected readonly vorschau = signal<{ bleibt: number; weg: number; p: VereinVorschau } | null>(null);
  protected readonly fehler = signal<string | null>(null);
  protected readonly meldung = signal<string | null>(null);
  protected readonly laeuft = signal(false);

  protected readonly gefiltert = computed(() => {
    const s = this.suche().trim().toLowerCase();
    return (this.l()?.vereine ?? []).filter((v) => !s || v.name.toLowerCase().includes(s) || (v.vereinsnummer ?? '').toLowerCase().includes(s));
  });

  ngOnInit(): void {
    void this.tun(null, async () => undefined);
  }

  protected wert(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected mitAnderem(weg: number, e: Event): void {
    const bleibt = Number((e.target as HTMLSelectElement).value);
    if (bleibt) void this.vorschauHolen(bleibt, weg);
  }

  protected async vorschauHolen(bleibt: number, weg: number): Promise<void> {
    this.fehler.set(null);
    try {
      this.vorschau.set({ bleibt, weg, p: await firstValueFrom(this.api.vereinVorschau(bleibt, weg)) });
      scrollTo({ top: 0 });
    } catch (err) {
      this.fehler.set(fehlertext(err));
    }
  }

  protected speichern(v: VereinZeile, name: string, vereinsnummer: string, landesverband: string): Promise<void> {
    return this.tun(`${name} ist gespeichert.`, () =>
      firstValueFrom(this.api.vereinAendern(v.id, { name, vereinsnummer: vereinsnummer || null, landesverband: landesverband || null })));
  }

  protected zusammenfuehren(bleibt: number, weg: number): Promise<void> {
    return this.tun('Die Vereine sind zusammengeführt.', () => firstValueFrom(this.api.vereineZusammenfuehren(bleibt, weg)));
  }

  protected async loeschen(v: VereinZeile): Promise<void> {
    if (!confirm(`Soll ${v.name} gelöscht werden?`)) return;
    await this.tun(`${v.name} ist gelöscht.`, () => firstValueFrom(this.api.vereinLoeschen(v.id)));
  }

  /** Führt eine Änderung aus und lädt die Liste neu. */
  private async tun(erfolg: string | null, was: () => Promise<unknown>): Promise<void> {
    this.fehler.set(null);
    this.meldung.set(null);
    this.laeuft.set(true);
    try {
      await was();
      this.vorschau.set(null);
      this.bearbeitet.set(null);
      this.l.set(await firstValueFrom(this.api.vereine()));
      this.meldung.set(erfolg);
    } catch (err) {
      this.fehler.set(fehlertext(err));
      scrollTo({ top: 0 });
    } finally {
      this.laeuft.set(false);
    }
  }
}
