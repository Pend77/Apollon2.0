import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { fehlertext } from '../api/turnier-api';

interface Foto {
  id: number;
  startgruppe: number;
  scheibe: number;
  distanz: number;
  geraet: string;
  zeit: string;
}

/** Zielgröße mit höchstens `kante` Punkten an der langen Seite, nie vergrößert. */
export function zielgroesse(breite: number, hoehe: number, kante: number): { breite: number; hoehe: number } {
  const f = Math.min(1, kante / Math.max(breite, hoehe));
  return { breite: Math.round(breite * f), hoehe: Math.round(hoehe * f) };
}

/** Verkleinert im Browser, damit das WLAN nicht leidet. Dreht nach den Angaben der Kamera, Ort und Kamera fallen weg. */
async function verkleinert(datei: File): Promise<Blob> {
  const bild = await createImageBitmap(datei, { imageOrientation: 'from-image' });
  const z = zielgroesse(bild.width, bild.height, 1600);
  const flaeche = document.createElement('canvas');
  flaeche.width = z.breite;
  flaeche.height = z.hoehe;
  flaeche.getContext('2d')!.drawImage(bild, 0, 0, z.breite, z.hoehe);
  bild.close();
  return new Promise((ok, fehler) => flaeche.toBlob((b) => (b ? ok(b) : fehler(new Error('Kein Bild'))), 'image/jpeg', 0.8));
}

/**
 * Foto des Papierzettels (13 B9). Auf dem Tablet nur aufnehmen, im Büro auch ansehen und löschen. Das Foto ist ein
 * Beleg, es ändert kein Ergebnis.
 */
@Component({
  selector: 'app-zettelfoto',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="zettelfoto">
      <label class="knopf zweitrangig" [class.inaktiv]="laeuft()">
        {{ laeuft() ? 'Foto wird gespeichert ...' : 'Zettel fotografieren' }}
        <input type="file" class="sr-only" accept="image/*" capture="environment" [attr.tabindex]="buero() ? -1 : null" [disabled]="laeuft()" (change)="aufnehmen($event)" />
      </label>
      @for (f of hier(); track f.id) {
        <span class="foto">
          <a tabindex="-1" [href]="adresse(f)" target="_blank" rel="noopener"><img [src]="adresse(f)" [alt]="'Zettel, aufgenommen um ' + f.zeit.slice(11, 16) + ' Uhr'" /></a>
          <button type="button" class="knopf link" tabindex="-1" (click)="loeschen(f)">Löschen</button>
        </span>
      }
      @if (meldung(); as m) { <span class="leise" role="status">{{ m }}</span> }
      @if (fehler(); as f) { <p class="hinweis fehler" role="alert">{{ f }}</p> }
    </div>
  `,
  styles: `
    .zettelfoto { display: flex; flex-wrap: wrap; align-items: center; gap: 12px; margin: 12px 0; }
    .foto { display: inline-flex; flex-direction: column; align-items: center; }
    .foto img { height: 90px; border-radius: 8px; display: block; }
    label:focus-within { outline: 3px solid var(--ds-akzent); outline-offset: 2px; }
    .inaktiv { opacity: 0.6; }
    .zettelfoto .fehler { flex-basis: 100%; }
  `,
})
export class Zettelfoto {
  private readonly http = inject(HttpClient);

  readonly turnier = input.required<number>();
  readonly startgruppe = input.required<number>();
  readonly scheibe = input.required<number>();
  readonly distanz = input.required<number>();
  /** Im Büro: vorhandene Fotos zeigen und löschen. Nicht in der Tab-Reihenfolge, dort zählt das Abtippen (09 K5). */
  readonly buero = input(false);

  private readonly fotos = signal<Foto[]>([]);
  protected readonly hier = computed(() => this.fotos().filter((f) =>
    f.startgruppe === this.startgruppe() && f.scheibe === this.scheibe() && f.distanz === this.distanz()));
  protected readonly laeuft = signal(false);
  protected readonly meldung = signal<string | null>(null);
  protected readonly fehler = signal<string | null>(null);

  constructor() {
    effect(() => {
      this.startgruppe();
      this.scheibe();
      this.distanz();
      this.meldung.set(null);
      this.fehler.set(null);
      if (this.buero()) void this.laden();
    });
  }

  private get basis(): string {
    return `/api/turnier/${this.turnier()}/zettelfoto`;
  }

  protected adresse(f: Foto): string {
    return `${this.basis}/${f.id}/bild`;
  }

  private async laden(): Promise<void> {
    try {
      this.fotos.set(await firstValueFrom(this.http.get<Foto[]>(this.basis)));
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected async aufnehmen(ev: Event): Promise<void> {
    const feld = ev.target as HTMLInputElement;
    const datei = feld.files?.[0];
    feld.value = '';
    if (!datei) return;
    this.laeuft.set(true);
    this.fehler.set(null);
    // Ziel festhalten, falls währenddessen weitergeblättert wird
    const ziel = `${this.basis}/${this.startgruppe()}/${this.scheibe()}/${this.distanz()}`;
    try {
      let bild: Blob;
      try {
        bild = await verkleinert(datei);
      } catch {
        this.fehler.set('Das Foto lässt sich nicht lesen. Bitte noch einmal aufnehmen.');
        return;
      }
      const form = new FormData();
      form.append('datei', bild, 'zettel.jpg');
      const { anzahl } = await firstValueFrom(this.http.post<{ anzahl: number }>(ziel, form));
      this.meldung.set(anzahl === 1 ? 'Foto gespeichert.' : `Foto gespeichert, ${anzahl} Fotos zu diesem Zettel.`);
      if (this.buero()) await this.laden();
    } catch (e) {
      this.fehler.set(fehlertext(e));
    } finally {
      this.laeuft.set(false);
    }
  }

  protected async loeschen(f: Foto): Promise<void> {
    if (!confirm('Soll dieses Foto gelöscht werden?')) return;
    try {
      await firstValueFrom(this.http.delete<void>(`${this.basis}/${f.id}`));
      this.meldung.set(null);
      await this.laden();
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }
}
