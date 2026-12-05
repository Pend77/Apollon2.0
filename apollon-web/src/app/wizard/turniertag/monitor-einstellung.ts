import { ChangeDetectionStrategy, Component, inject, input, OnInit, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { MonitorApi, MonitorEinstellung, MonitorEinstellungDaten, Monitoransicht } from '../../api/monitor-api';
import { fehlertext } from '../../api/turnier-api';
import { Info } from '../shared/info';

/** Station 5: Was zeigt der Monitor, welche Meldung läuft mit? (07 C1.3, C3, C4) */
@Component({
  selector: 'app-monitor-einstellung',
  imports: [Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="karte">
      <h2>Was zeigt der Monitor?
        <app-info text="Ohne Festlegung zeigt der Monitor vor dem ersten Ergebnis den Scheibenplan mit Startzeit, danach die Ergebnisse und während eines Finales das Finale." />
      </h2>
      @if (fehler(); as f) { <div class="hinweis fehler" role="alert"><p>{{ f }}</p></div> }
      @if (d(); as d) {
        <div class="formular">
          <div class="umschalter" role="radiogroup" aria-label="Ansicht des Monitors">
            @for (a of d.ansichten; track a.wert) {
              <button type="button" role="radio" [attr.aria-checked]="e().ansicht === a.wert" [class.an]="e().ansicht === a.wert"
                      (click)="setze({ ansicht: a.wert })">{{ a.text }}</button>
            }
          </div>
          <label class="feld">
            <span>Welche Meldung soll eingeblendet werden? <small>(leer = keine)</small></span>
            <input type="text" maxlength="300" [value]="e().meldung ?? ''" placeholder="z. B. Pause bis 14:30"
                   (input)="setze({ meldung: wert($event) })" />
          </label>
          <label class="feld">
            <span>Wie schnell soll eine lange Liste laufen? <small>(Pixel je Sekunde, Vorschlag 40)</small></span>
            <input type="number" min="5" max="400" [value]="e().tempo" (input)="setze({ tempo: +wert($event) || 40 })" />
          </label>
          <label class="haken">
            <input type="checkbox" [checked]="e().naechsteStartgruppe" (change)="setze({ naechsteStartgruppe: haken($event) })" />
            Nächste Startgruppe in der Laufleiste ankündigen
          </label>
          <div class="knopfreihe">
            <button type="button" class="knopf haupt" (click)="speichern()">Für alle Monitore übernehmen</button>
            <span class="leise">{{ d.offen === 1 ? 'Ein Monitor ist' : d.offen + ' Monitore sind' }} gerade verbunden.</span>
          </div>
          @if (gespeichert()) { <p class="hinweis erfolg" role="status">Übernommen. Die Monitore zeigen es in wenigen Sekunden.</p> }
        </div>
      }
    </section>
  `,
})
export class MonitorEinstellungKarte implements OnInit {
  private readonly api = inject(MonitorApi);
  readonly turnier = input.required<number>();
  protected readonly d = signal<MonitorEinstellungDaten | null>(null);
  protected readonly e = signal<MonitorEinstellung>({ ansicht: 'AUTOMATISCH', meldung: null, tempo: 40, naechsteStartgruppe: false });
  protected readonly fehler = signal<string | null>(null);
  protected readonly gespeichert = signal(false);

  async ngOnInit(): Promise<void> {
    try {
      const d = await firstValueFrom(this.api.einstellung(this.turnier()));
      this.d.set(d);
      this.e.set(d.einstellung);
    } catch (err) {
      this.fehler.set(fehlertext(err));
    }
  }

  protected setze(teil: Partial<MonitorEinstellung> & { ansicht?: Monitoransicht }): void {
    this.e.update((x) => ({ ...x, ...teil }));
    this.gespeichert.set(false);
  }

  protected wert(ev: Event): string {
    return (ev.target as HTMLInputElement).value;
  }

  protected haken(ev: Event): boolean {
    return (ev.target as HTMLInputElement).checked;
  }

  protected async speichern(): Promise<void> {
    try {
      const d = await firstValueFrom(this.api.einstellen(this.turnier(), this.e()));
      this.d.set(d);
      this.e.set(d.einstellung);
      this.fehler.set(null);
      this.gespeichert.set(true);
    } catch (err) {
      this.fehler.set(fehlertext(err));
    }
  }
}
