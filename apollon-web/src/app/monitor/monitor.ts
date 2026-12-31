import { afterNextRender, ChangeDetectionStrategy, Component, computed, effect, ElementRef, inject, input, OnDestroy, signal, untracked, viewChild } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Baum, FinalbaumApi } from '../api/finalbaum-api';
import { MonitorApi, MonitorDaten } from '../api/monitor-api';
import { FinalbaumAnzeige } from '../finale/finalbaum-anzeige';
import { ABFRAGE_MS, finaleDerKlasse, schluessel } from '../finale/finalbaum-logik';
import { Router } from '@angular/router';
import { fehlertext } from '../api/turnier-api';
import { Lauf, laufSchritt, SEITE_MS, seiteWeiter, START } from './lauf';
import { TurnierLogo } from '../shared/turnier-logo';
import { Flagge } from '../shared/flagge';
import { TrendZeichen } from './trend';
import { startanzeige } from './zeit';

/**
 * Live-Anzeige für Beamer oder Fernseher (07 Phase C). Bekommt den Stand per Server-Sent Events. Kommt 35 Sekunden
 * lang nichts (der Server schickt spätestens alle 30 Sekunden), fragt sie selbst alle 10 Sekunden ab.
 * Ansichten: Vorlauf mit Scheibenplan und Countdown, Ergebnisse, Finale.
 */
@Component({
  selector: 'app-monitor',
  imports: [TrendZeichen, Flagge, FinalbaumAnzeige, TurnierLogo],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="monitor">
      @if (m(); as m) {
        <header class="monitor-kopf">
          <app-turnier-logo [turnier]="id()" />
          <h1>{{ m.turnier }}@if (m.ansicht === 'VORLAUF' || m.durchgang) { <small>{{ m.startgruppeTitel }}</small> }</h1>
          @if (m.ansicht === 'VORLAUF') {
            @switch (start().art) {
              @case ('countdown') { <span class="monitor-countdown" aria-live="off">Beginn in {{ starttext() }}</span> }
              @case ('keine') {}
              @default { <span class="monitor-uhr">{{ starttext() }}</span> }
            }
          } @else {
            <span>{{ m.erfasst }} von {{ m.gesamt }} Ergebnissen erfasst</span>
          }
        </header>

        <div class="monitor-lauf" #lauf>

        @switch (m.ansicht) {
          @case ('VORLAUF') {
            @if (!m.vorlauf.length) { <p class="monitor-fehler">Für diese Startgruppe ist noch niemand eingeteilt.</p> }
            @if (m.schiessleitung && m.vorlauf.length) {
              <p class="schiessleitung" [class.rechts]="m.schiessleitung === 'RECHTS'">
                @if (m.schiessleitung === 'LINKS') { ◀ Schießleitung bei Scheibe 1 } @else { Schießleitung bei der letzten Scheibe ▶ }
              </p>
            }
            <table class="monitor-vorlauf">
              <thead><tr><th>Name</th><th>Verein</th><th>Klasse</th><th class="zahl">Scheibe</th></tr></thead>
              <tbody>
                @for (z of m.vorlauf; track $index) {
                  <tr>
                    <td class="name">{{ z.name }}@if (z.nation) { <app-flagge [nation]="z.nation" [flagge]="z.flagge" /> }</td>
                    <td>{{ z.verein ?? '' }}</td>
                    <td>{{ z.klasse }}</td>
                    <td class="zahl platz">{{ z.scheibe ?? '' }}{{ z.position ?? '' }}</td>
                  </tr>
                }
              </tbody>
            </table>
          }
          @case ('FINALE') {
            <!-- Derselbe Baustein wie auf /finale/:id (07 D4) -->
            @for (b of baeume(); track b.klasse + b.wettbewerb) {
              <app-finalbaum-anzeige [baum]="b" [mitTitel]="true" />
            } @empty {
              <p class="monitor-meldung">{{ m.durchgang ? 'Für diese Startgruppe gibt es noch kein Finale.' : 'Das Finale läuft.' }}</p>
            }
            @if (baeume().length) { <p class="monitor-legende">Hervorgehoben = läuft gerade. <span class="vorlaeufig">Kursiv</span> = vorläufig, der Zettel ist noch nicht unterschrieben erfasst.</p> }
          }
          @default {
            @if (!klassen().length) { <p class="monitor-fehler">Noch keine Ergebnisse.</p> }
            <div class="monitor-klassen">
              @for (k of klassen(); track k.klasse) {
                <section class="monitor-klasse">
                  <h2>{{ k.klasse }}</h2>
                  <table>
                    <tbody>
                      @for (z of k.zeilen; track $index) {
                        <tr [class.offen]="!z.vollstaendig" [class.vorlaeufig]="z.vorlaeufig">
                          <td class="rang">{{ z.platz ?? '' }}</td>
                          <td class="wechsel">@if (z.trend) { <app-trend [trend]="z.trend" [plaetze]="z.plaetzeVeraendert" /> }</td>
                          <td class="name">{{ z.name }}@if (z.nation) { <app-flagge [nation]="z.nation" [flagge]="z.flagge" /> }@if (z.rekord) { <b class="rekord-kuerzel">{{ z.rekord }}</b> }<span>{{ z.verein ?? '' }}</span></td>
                          <td class="zahl">{{ z.distanzen.join(' + ') }}</td>
                          <td class="zahl summe">{{ z.platz ? z.ringe : '' }}</td>
                        </tr>
                      }
                    </tbody>
                  </table>
                </section>
              }
            @if (vorlaeufig()) { <p class="monitor-legende"><span class="vorlaeufig">Kursiv</span> = vorläufig, der Zettel ist noch nicht unterschrieben erfasst.</p> }
            </div>
          }
        }
        </div>
        @if (leiste(); as text) {
          <div class="monitor-leiste" role="marquee" [attr.aria-label]="text">
            <span class="monitor-leiste-band" [style.animation-duration.s]="leisteDauer()">{{ text }}</span>
          </div>
        }
      } @else if (fehler(); as f) {
        <p class="monitor-fehler">{{ f }}</p>
      }
    </div>
  `,
})
export class Monitor implements OnDestroy {
  private readonly api = inject(MonitorApi);
  private readonly finalbaumApi = inject(FinalbaumApi);

  readonly id = input.required<string>();
  /** ?durchgang=2 zeigt nur diese Startgruppe. */
  readonly durchgang = input<string>('');
  /** ?klasse=3 zeigt nur diese Klasse (QR-Code auf dem Schießzettel, 07 D5). Hat sie ein Finale, geht es zum Finalbaum. */
  readonly klasse = input<string>('');
  private readonly router = inject(Router);
  /** Nur die Tabellen der gewählten Klasse. */
  protected readonly klassen = computed(() => {
    const alle = this.m()?.klassen ?? [];
    const nr = parseInt(this.klasse(), 10);
    return Number.isNaN(nr) ? alle : alle.filter((k) => k.nummer === nr);
  });
  protected readonly m = signal<MonitorDaten | null>(null);
  /** Gibt es vorläufige Ergebnisse? Dann erklärt eine Legende die kursive Schrift. */
  protected readonly vorlaeufig = computed(() => (this.m()?.klassen ?? []).some((k) => k.zeilen.some((z) => z.vorlaeufig)));
  protected readonly fehler = signal<string | null>(null);
  /** Finalbäume für die Ansicht Finale (07 D4), nur in dieser Ansicht abgefragt. */
  protected readonly baeume = signal<Baum[]>([]);
  /** Abfragen in der Ansicht Finale und auf dem Handy mit ?klasse=, um bei Finalbeginn zum Finalbaum zu wechseln. */
  private readonly finalansicht = computed(() => this.m()?.ansicht === 'FINALE' || !!this.klasse());
  private finalabfrage: ReturnType<typeof setInterval> | undefined;
  /** Uhr dieses Geräts beim letzten Empfang. Die Serverzeit gilt für genau diesen Moment. */
  private readonly empfangen = signal(Date.now());
  private readonly jetzt = signal(Date.now());
  private quelle: EventSource | null = null;

  protected readonly start = computed(() => {
    const m = this.m();
    return m ? startanzeige(m.startzeit, m.serverzeit, this.empfangen(), this.jetzt()) : ({ art: 'keine' } as const);
  });
  /** Laufleiste (07 C4): alle Einträge in einer Zeile, getrennt durch einen Punkt. Leer = ausgeblendet. */
  protected readonly leiste = computed(() => (this.m()?.laufleiste ?? []).join('   •   ') || null);
  /** Gleiches Tempo unabhängig von der Länge: etwa 6 Zeichen je Sekunde, mindestens 15 Sekunden für einen Durchlauf. */
  protected readonly leisteDauer = computed(() => Math.max(15, Math.round((this.leiste()?.length ?? 0) / 6)));
  protected readonly starttext = computed(() => {
    const s = this.start();
    return s.art === 'keine' ? '' : s.text;
  });

  private readonly sekunde = setInterval(() => this.jetzt.set(Date.now()), 1000);
  /** Rückfall: hat der Strom 35 Sekunden lang nichts geschickt, selbst abfragen. */
  private readonly rueckfall = setInterval(() => {
    if (Date.now() - this.empfangen() > 35_000) void this.laden();
  }, 10_000);

  /**
   * Passt nicht alles auf den Bildschirm, läuft die Liste gleichmäßig hoch und runter (07 C3). Kopf, Meldung und
   * Laufleiste stehen, nur der Bereich dazwischen läuft. Wer weniger Bewegung eingestellt hat, bekommt alle
   * 12 Sekunden die nächste Seite.
   */
  private readonly lauf = viewChild<ElementRef<HTMLElement>>('lauf');
  private stand: Lauf = START;
  private bild = 0;
  private zuletzt = 0;
  private seite: ReturnType<typeof setInterval> | undefined;

  constructor() {
    effect(() => {
      const an = this.finalansicht();
      untracked(() => {
        clearInterval(this.finalabfrage);
        this.finalabfrage = undefined;
        if (an) {
          void this.finalbaumLaden();
          this.finalabfrage = setInterval(() => void this.finalbaumLaden(), ABFRAGE_MS);
        }
      });
    });
    queueMicrotask(() => {
      void this.laden();
      this.verbinden();
    });
    afterNextRender(() => {
      const ruhig = typeof matchMedia === 'function' && matchMedia('(prefers-reduced-motion: reduce)').matches;
      if (ruhig) this.seite = setInterval(() => this.blaettern(), SEITE_MS);
      else this.bild = requestAnimationFrame((t) => this.laufen(t));
    });
  }

  private laufen(t: number): void {
    const el = this.lauf()?.nativeElement;
    const dt = this.zuletzt ? Math.min(t - this.zuletzt, 200) : 0;
    this.zuletzt = t;
    if (el) {
      this.stand = laufSchritt(this.stand, dt, el.scrollHeight - el.clientHeight, this.m()?.tempo || 40);
      el.scrollTop = this.stand.pos;
    }
    this.bild = requestAnimationFrame((n) => this.laufen(n));
  }

  private blaettern(): void {
    const el = this.lauf()?.nativeElement;
    if (el) el.scrollTop = seiteWeiter(el.scrollTop, el.scrollHeight - el.clientHeight, el.clientHeight);
  }

  private nummer(): number | null {
    return Number(this.durchgang()) || null;
  }

  private setzen(daten: MonitorDaten): void {
    this.m.set(daten);
    this.empfangen.set(Date.now());
    this.jetzt.set(Date.now());
    this.fehler.set(null);
  }

  private verbinden(): void {
    if (typeof EventSource === 'undefined') return;
    this.quelle = new EventSource(this.api.stromAdresse(Number(this.id()), this.nummer()));
    // EventSource verbindet sich nach einer Störung selbst neu
    this.quelle.addEventListener('monitor', (ev) => this.setzen(JSON.parse((ev as MessageEvent<string>).data) as MonitorDaten));
  }

  private async laden(): Promise<void> {
    try {
      this.setzen(await firstValueFrom(this.api.monitor(Number(this.id()), this.nummer())));
    } catch (e) {
      // bei kurzer Netzstörung den letzten Stand stehen lassen
      if (!this.m()) this.fehler.set(fehlertext(e));
    }
  }

  private async finalbaumLaden(): Promise<void> {
    try {
      const baeume = (await firstValueFrom(this.finalbaumApi.finalbaum(Number(this.id()), this.nummer()))).baeume;
      this.baeume.set(baeume);
      const eigenes = finaleDerKlasse(baeume, this.klasse());
      if (eigenes) {
        void this.router.navigate(['/finale', this.id()], { queryParams: { klasse: schluessel(eigenes) }, replaceUrl: true });
      }
    } catch {
      // letzten Stand stehen lassen, der nächste Takt versucht es wieder
    }
  }

  ngOnDestroy(): void {
    clearInterval(this.finalabfrage);
    this.quelle?.close();
    clearInterval(this.sekunde);
    clearInterval(this.rueckfall);
    clearInterval(this.seite);
    cancelAnimationFrame(this.bild);
  }
}
