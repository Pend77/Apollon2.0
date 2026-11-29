import { ChangeDetectionStrategy, Component, inject, input, OnDestroy, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { EingabeApi, MonitorDaten } from '../api/eingabe-api';
import { fehlertext } from '../api/turnier-api';

/** Live-Anzeige für Beamer oder Fernseher. Zwischenstand, aktualisiert sich alle 10 Sekunden. */
@Component({
  selector: 'app-monitor',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="monitor">
      @if (m(); as m) {
        <header class="monitor-kopf">
          <h1>{{ m.turnier }}@if (m.durchgang) { <small>{{ m.durchgang }}. Startgruppe</small> }</h1>
          <span>{{ m.erfasst }} von {{ m.gesamt }} Ergebnissen erfasst</span>
        </header>
        @if (!m.klassen.length) { <p class="monitor-fehler">Noch keine Ergebnisse.</p> }
        <div class="monitor-klassen">
          @for (k of m.klassen; track k.klasse) {
            <section class="monitor-klasse">
              <h2>{{ k.klasse }}</h2>
              <table>
                <tbody>
                  @for (z of k.zeilen; track $index) {
                    <tr [class.offen]="!z.vollstaendig">
                      <td class="rang">{{ z.platz ?? '' }}</td>
                      <td class="name">{{ z.name }}<span>{{ z.verein ?? '' }}</span></td>
                      <td class="zahl">{{ z.distanzen.join(' + ') }}</td>
                      <td class="zahl summe">{{ z.platz ? z.ringe : '' }}</td>
                    </tr>
                  }
                </tbody>
              </table>
            </section>
          }
        </div>
      } @else if (fehler(); as f) {
        <p class="monitor-fehler">{{ f }}</p>
      }
    </div>
  `,
})
export class Monitor implements OnDestroy {
  private readonly api = inject(EingabeApi);

  readonly id = input.required<string>();
  /** ?durchgang=2 zeigt nur diesen Durchgang. */
  readonly durchgang = input<string>('');
  protected readonly m = signal<MonitorDaten | null>(null);
  protected readonly fehler = signal<string | null>(null);
  private readonly takt = setInterval(() => void this.laden(), 10000);

  /**
   * Passt nicht alles auf den Bildschirm, blättert der Monitor alle 12 Sekunden eine Bildschirmhöhe weiter
   * und beginnt am Ende wieder oben. So sieht jeder seine Klasse, ohne dass jemand bedienen muss.
   */
  private readonly blaettern = setInterval(() => {
    const unten = window.scrollY + window.innerHeight >= document.documentElement.scrollHeight - 5;
    window.scrollTo({ top: unten ? 0 : window.scrollY + window.innerHeight * 0.85, behavior: 'smooth' });
  }, 12000);

  constructor() {
    queueMicrotask(() => void this.laden());
  }

  private async laden(): Promise<void> {
    try {
      this.m.set(await firstValueFrom(this.api.monitor(Number(this.id()), Number(this.durchgang()) || null)));
      this.fehler.set(null);
    } catch (e) {
      // bei kurzer Netzstörung den letzten Stand stehen lassen
      if (!this.m()) this.fehler.set(fehlertext(e));
    }
  }

  ngOnDestroy(): void {
    clearInterval(this.takt);
    clearInterval(this.blaettern);
  }
}
