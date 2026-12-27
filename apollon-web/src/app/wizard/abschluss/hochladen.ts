import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AbschlussApi } from '../../api/abschluss-api';
import { fehlertext } from '../../api/turnier-api';
import { UploadApi, UploadEinstellung } from '../../api/upload-api';
import { ergebnisHtml } from './ergebnis-html';

/** W8: dieselbe HTML-Datei wie „HTML-Datei speichern“ auf die Internetseite legen (14 M16). */
@Component({
  selector: 'app-hochladen',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (e(); as e) {
      @if (e.bereit) {
        <div class="zweispaltig">
          <label class="feld"><span>Wie soll die Datei auf {{ e.server }} heißen?</span>
            <input type="text" maxlength="95" [value]="datei()" (input)="eigener.set($any($event.target).value)" /></label>
        </div>
        <button type="button" class="knopf zweitrangig" [disabled]="laeuft()" (click)="hochladen()">{{ laeuft() ? 'Wird hochgeladen ...' : 'Ins Internet hochladen' }}</button>
      } @else {
        <p class="leise">Sollen die Ergebnisse auf die Internetseite des Vereins? <a routerLink="/einstellungen">Zugang in den Einstellungen eintragen</a></p>
      }
    }
    @if (fehler()) { <p class="hinweis fehler" role="alert">{{ fehler() }}</p> }
    @if (fertig(); as f) {
      <p class="hinweis erfolg" role="status">{{ f.datei }} ist hochgeladen.
        @if (f.adresse) { <a [href]="f.adresse" target="_blank" rel="noopener">{{ f.adresse }}</a> }</p>
    }
  `,
})
export class Hochladen implements OnInit {
  private readonly api = inject(UploadApi);
  private readonly abschluss = inject(AbschlussApi);

  readonly turnier = input.required<number>();
  readonly datum = input.required<string>();

  protected readonly e = signal<UploadEinstellung | null>(null);
  protected readonly eigener = signal<string | null>(null);
  protected readonly datei = computed(() => this.eigener() ?? `ergebnisse-${this.datum()}.html`);
  protected readonly laeuft = signal(false);
  protected readonly fehler = signal<string | null>(null);
  protected readonly fertig = signal<{ datei: string; adresse: string | null } | null>(null);

  async ngOnInit(): Promise<void> {
    try {
      this.e.set(await firstValueFrom(this.api.lesen()));
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected async hochladen(): Promise<void> {
    const name = this.datei().trim();
    if (!confirm(`Sollen Namen, Vereine und Ergebnisse als ${name} auf ${this.e()!.server} für alle sichtbar werden? Eine Datei mit diesem Namen wird ersetzt.`)) return;
    this.laeuft.set(true);
    this.fehler.set(null);
    this.fertig.set(null);
    try {
      const html = ergebnisHtml(await firstValueFrom(this.abschluss.ergebnisse(this.turnier())));
      this.fertig.set(await firstValueFrom(this.api.hochladen(name, html)));
    } catch (e) {
      this.fehler.set(fehlertext(e));
    } finally {
      this.laeuft.set(false);
    }
  }
}
