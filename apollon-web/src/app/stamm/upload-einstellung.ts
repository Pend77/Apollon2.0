import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { fehlertext } from '../api/turnier-api';
import { UploadApi, UploadEinstellung } from '../api/upload-api';
import { Info } from '../wizard/shared/info';

/** Einstellungen: Zugang zum Webserver des Vereins (14 M16). Das Passwort bleibt auf dem Laptop. */
@Component({
  selector: 'app-upload-einstellung',
  imports: [Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="karte">
      <h2>Sollen die Ergebnisse auf die Internetseite des Vereins?
        <app-info text="Den Zugang bekommen Sie von der Person, die die Internetseite betreut, oder vom Anbieter der Seite. Hochgeladen wird erst, wenn Sie in Station 8 auf Hochladen klicken. Das Passwort liegt nur auf diesem Laptop und kommt in keine Sicherung." />
      </h2>
      @if (fehler()) { <p class="hinweis fehler" role="alert">{{ fehler() }}</p> }
      @if (meldung()) { <p class="hinweis erfolg" role="status">{{ meldung() }}</p> }
      @if (e(); as e) {
        <div class="zweispaltig">
          <label class="feld"><span>Wie heißt der Server?</span><input #server type="text" placeholder="ftp.verein.de" autocomplete="off" [value]="e.server ?? ''" /></label>
          <label class="feld"><span>Port</span><input #port type="number" min="1" max="65535" [value]="e.port" /></label>
          <label class="feld"><span>Benutzername</span><input #benutzer type="text" autocomplete="off" [value]="e.benutzer ?? ''" /></label>
          <label class="feld"><span>Passwort</span><input #passwort type="password" autocomplete="new-password" [placeholder]="e.passwortGesetzt ? 'Ein Passwort ist gespeichert' : ''" /></label>
          <label class="feld"><span>In welchen Ordner? (leer = Startordner)</span><input #ordner type="text" placeholder="/htdocs/bogen" [value]="e.ordner ?? ''" /></label>
          <label class="feld"><span>Unter welcher Adresse steht der Ordner im Internet? (darf leer bleiben)</span><input #web type="text" placeholder="https://www.verein.de/bogen" [value]="e.webadresse ?? ''" /></label>
        </div>
        <label class="haken"><input #sicher type="checkbox" [checked]="e.verschluesselt" (change)="offen.set(!sicher.checked)" /> Verschlüsselt übertragen (FTPS, empfohlen)</label>
        @if (offen()) { <p class="hinweis warnung">Ohne Verschlüsselung gehen Benutzername und Passwort lesbar durch das Netz. Nur nehmen, wenn der Server es nicht anders kann.</p> }
        <div class="knopfreihe">
          <button type="button" class="knopf haupt" [disabled]="laeuft()"
                  (click)="speichern(server.value, +port.value, sicher.checked, benutzer.value, passwort, ordner.value, web.value)">{{ laeuft() ? 'Wird geprüft ...' : 'Speichern und prüfen' }}</button>
          @if (e.server) { <button type="button" class="knopf link gefahr" (click)="loeschen()">Zugang löschen</button> }
        </div>
      }
    </section>
  `,
})
export class UploadEinstellungKarte implements OnInit {
  private readonly api = inject(UploadApi);

  protected readonly e = signal<UploadEinstellung | null>(null);
  protected readonly offen = signal(false);
  protected readonly fehler = signal<string | null>(null);
  protected readonly meldung = signal<string | null>(null);
  protected readonly laeuft = signal(false);

  async ngOnInit(): Promise<void> {
    try {
      this.setzen(await firstValueFrom(this.api.lesen()));
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  private setzen(e: UploadEinstellung): void {
    this.e.set(e);
    this.offen.set(!e.verschluesselt);
  }

  protected async speichern(server: string, port: number, verschluesselt: boolean, benutzer: string, feld: HTMLInputElement, ordner: string, webadresse: string): Promise<void> {
    this.fehler.set(null);
    this.meldung.set(null);
    this.laeuft.set(true);
    try {
      const e = await firstValueFrom(this.api.speichern({ server, port, verschluesselt, benutzer, passwort: feld.value || null, ordner, webadresse }));
      feld.value = '';
      this.setzen(e);
      if (!e.passwortGesetzt) {
        this.fehler.set('Der Zugang ist gespeichert, aber das Passwort fehlt noch.');
        return;
      }
      await firstValueFrom(this.api.testen());
      this.meldung.set('Der Zugang ist gespeichert und funktioniert.');
    } catch (e) {
      this.fehler.set(fehlertext(e));
    } finally {
      this.laeuft.set(false);
    }
  }

  protected async loeschen(): Promise<void> {
    if (!confirm('Soll Apollon den Zugang und das Passwort vergessen?')) return;
    try {
      await firstValueFrom(this.api.loeschen());
      // Kurz leeren, damit auch die Felder neu entstehen
      this.e.set(null);
      const neu = await firstValueFrom(this.api.lesen());
      this.setzen(neu);
      this.fehler.set(null);
      this.meldung.set('Der Zugang ist gelöscht.');
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }
}
