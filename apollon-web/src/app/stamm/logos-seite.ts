import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { LOGO_ARTEN, Logo, LogoApi, LogoArt, logoBild } from '../api/logo-api';
import { fehlertext } from '../api/turnier-api';
import { Info } from '../wizard/shared/info';
import { HilfeKnopf } from '../hilfe/hilfe-knopf';

/** Stammdaten „Logos und Wappen“ (14 M13): hochladen, umbenennen, löschen. Gewählt wird das Logo in W1 Schritt 2. */
@Component({
  selector: 'app-logos-seite',
  imports: [HilfeKnopf, RouterLink, Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="seite">
      <a routerLink="/" class="zurueck-link">Zur Startseite</a>
      <h1>Logos und Wappen <app-hilfe stelle="stammdaten#logos" /></h1>
      <p class="leise">Beim Anlegen eines Turniers wird eins davon gewählt. Es steht dann auf den Listen, auf der Startseite und auf dem Monitor.</p>
      @if (fehler()) { <p class="hinweis fehler" role="alert">{{ fehler() }}</p> }
      @if (meldung()) { <p class="hinweis erfolg" role="status">{{ meldung() }}</p> }

      <section class="karte">
        <h2>Welches Logo soll dazukommen?
          <app-info text="Apollon nimmt PNG und JPEG und verkleinert große Bilder selbst. Durchsichtige Stellen in PNG-Dateien bleiben durchsichtig." />
        </h2>
        <div class="formular">
          <label class="feld"><span>Wem gehört es?</span>
            <select #art>@for (a of arten; track a.wert) { <option [value]="a.wert">{{ a.text }}</option> }</select></label>
          <label class="feld"><span>Wie heißt es?</span>
            <input #name type="text" maxlength="100" placeholder="Zum Beispiel der Name des Vereins" /></label>
          <label class="knopf haupt datei" [class.aus]="laeuft()">Bild auswählen und hochladen
            <input type="file" accept="image/png,image/jpeg" [disabled]="laeuft()" (change)="hochladen($event, name, $any(art.value))" /></label>
          <p class="leise">Bitte nur Logos verwenden, die der Verein oder Verband dafür freigegeben hat.</p>
        </div>
      </section>

      <section class="karte">
        <h2>Welche Logos gibt es?</h2>
        @for (l of logos() ?? []; track l.id) {
          <div class="logozeile">
            <img [src]="bild(l.id)" alt="" />
            <label class="feld"><span>Name</span><input #n type="text" maxlength="100" [value]="l.name" (change)="aendern(l, n.value, l.art)" /></label>
            <label class="feld"><span>Gehört zu</span>
              <select (change)="aendern(l, l.name, $any($event.target).value)">
                @for (a of arten; track a.wert) { <option [value]="a.wert" [selected]="a.wert === l.art">{{ a.text }}</option> }
              </select></label>
            <button type="button" class="knopf link gefahr" [attr.aria-label]="l.name + ' löschen'" (click)="loeschen(l)">Löschen</button>
          </div>
        } @empty {
          @if (logos()) { <p class="leise">Noch kein Logo hochgeladen.</p> }
        }
      </section>
    </div>
  `,
  styles: `
    .logozeile { display: flex; flex-wrap: wrap; gap: 1rem; align-items: center; padding: 0.75rem 0; border-top: 1px solid var(--farbe-rand); }
    .logozeile img { width: 96px; height: 72px; object-fit: contain; background: #fff; }
    .logozeile .feld { flex: 1 1 200px; }
  `,
})
export class LogosSeite implements OnInit {
  private readonly api = inject(LogoApi);

  protected readonly logos = signal<Logo[] | null>(null);
  protected readonly fehler = signal<string | null>(null);
  protected readonly meldung = signal<string | null>(null);
  protected readonly laeuft = signal(false);
  protected readonly arten = LOGO_ARTEN;
  protected readonly bild = logoBild;

  ngOnInit(): void {
    void this.tun(null, async () => undefined);
  }

  protected async hochladen(ev: Event, name: HTMLInputElement, art: LogoArt): Promise<void> {
    const feld = ev.target as HTMLInputElement;
    const datei = feld.files?.[0];
    if (!datei) return;
    // Ohne Namen gilt der Dateiname ohne Endung, das spart Anfängern einen Fehlversuch
    const n = name.value.trim() || datei.name.replace(/\.[^.]+$/, '');
    if (await this.tun(`${n} ist gespeichert.`, () => firstValueFrom(this.api.hochladen(datei, n, art)))) name.value = '';
    feld.value = '';
  }

  protected aendern(l: Logo, name: string, art: LogoArt): Promise<boolean> {
    return this.tun(`${name} ist gespeichert.`, () => firstValueFrom(this.api.aendern(l.id, name, art)));
  }

  protected async loeschen(l: Logo): Promise<void> {
    const folge = l.turniere ? ` ${l.turniere === 1 ? 'Ein Turnier zeigt' : l.turniere + ' Turniere zeigen'} es und haben danach kein Logo mehr.`.replace('Ein Turnier zeigt es und haben', 'Ein Turnier zeigt es und hat') : '';
    if (!confirm(`Soll das Logo ${l.name} gelöscht werden?${folge}`)) return;
    await this.tun(`${l.name} ist gelöscht.`, () => firstValueFrom(this.api.loeschen(l.id)));
  }

  /** Führt eine Änderung aus und lädt die Liste neu. */
  private async tun(erfolg: string | null, was: () => Promise<unknown>): Promise<boolean> {
    this.fehler.set(null);
    this.meldung.set(null);
    this.laeuft.set(true);
    try {
      await was();
      this.logos.set(await firstValueFrom(this.api.liste()));
      this.meldung.set(erfolg);
      return true;
    } catch (err) {
      this.fehler.set(fehlertext(err));
      return false;
    } finally {
      this.laeuft.set(false);
    }
  }
}
