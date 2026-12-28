import { ChangeDetectionStrategy, Component, computed, inject, input, OnDestroy, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { LigaAnzeige, LigaApi } from '../api/liga-api';
import { ergebnis, STATUS } from './liga-logik';
import { LigaTabelle } from './liga-tabelle';

const ABFRAGE_MS = 5_000;

/** Fernseher und Handys: laufendes Match und Tabelle der Liga. */
@Component({
  selector: 'app-liga-monitor',
  imports: [LigaTabelle],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="ds ds-monitor liga-monitor">
      @if (daten(); as d) {
        <header class="ds-monitor-kopf"><div><h1>{{ d.liga.name }}</h1><p>{{ d.tag ? d.tag.nummer + '. Wettkampftag' : 'Noch kein Spielplan' }}@if (d.tag?.ort; as o) {, {{ o }}}</p></div></header>
        <div class="liga-spalten">
          @if (laufend().length) {
            <section>
              <h2>Match {{ d.aktuellesMatch }}</h2>
              @for (b of laufend(); track b.id) {
                <div class="liga-paar"><span>{{ b.a?.name }}</span><strong>{{ ergebnis(b) || '0 : 0' }}</strong><span class="rechts">{{ b.b?.name }}</span></div>
              }
            </section>
          }
          <section><h2>Tabelle</h2><app-liga-tabelle [zeilen]="d.tabelle" />
            @if (d.vorlaeufig) { <p class="liga-leise">Vorläufig, es fehlen noch Zettel.</p> }</section>
        </div>
      } @else { <p>{{ fehler() ? 'Der Laptop mit Apollon ist gerade nicht erreichbar.' : 'Wird geladen ...' }}</p> }
    </div>
  `,
  styles: `.liga-spalten { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 640px), 1fr)); gap: var(--ds-10); align-items: start; }
    h2 { font-size: calc(32px * var(--mo-stufe)); color: var(--mo-ueberschrift-liga, inherit); margin: 0 0 var(--ds-4); } .liga-paar { display: grid; grid-template-columns: 1fr auto 1fr; gap: var(--ds-4); align-items: center; padding: var(--ds-4) var(--ds-5); background: var(--ds-flaeche); border-radius: var(--ds-radius); margin-bottom: var(--ds-3); }
    .liga-paar strong { font-size: calc(40px * var(--mo-stufe)); font-variant-numeric: tabular-nums; } .rechts { text-align: right; } .liga-leise { color: var(--ds-text-2); }
    .liga-monitor ::ng-deep .ds-tabelle th { font-size: calc(20px * var(--mo-stufe)); line-height: 1.3; }
    @media (max-width: 700px) { .liga-monitor { padding: var(--ds-4); font-size: calc(17px * var(--mo-stufe)); } .liga-monitor h1 { font-size: calc(28px * var(--mo-stufe)); } h2 { font-size: calc(22px * var(--mo-stufe)); } .liga-paar strong { font-size: calc(26px * var(--mo-stufe)); } .liga-monitor ::ng-deep .ds-tabelle th { font-size: calc(13px * var(--mo-stufe)); } }`,
})
export class LigaMonitor implements OnDestroy {
  private readonly api = inject(LigaApi);
  readonly id = input.required<string>();
  protected readonly daten = signal<LigaAnzeige | null>(null);
  protected readonly fehler = signal(false);
  protected readonly ergebnis = ergebnis;
  protected readonly status = STATUS;
  protected readonly laufend = computed(() => {
    const d = this.daten();
    return (d?.begegnungen ?? []).filter((b) => b.match === d?.aktuellesMatch && b.status !== 'SPIELFREI' && b.status !== 'GESTRICHEN');
  });
  private readonly abfrage = setInterval(() => void this.laden(), ABFRAGE_MS);

  constructor() {
    queueMicrotask(() => void this.laden());
  }

  ngOnDestroy(): void {
    clearInterval(this.abfrage);
  }

  private async laden(): Promise<void> {
    try {
      this.daten.set(await firstValueFrom(this.api.anzeige(Number(this.id()))));
      this.fehler.set(false);
    } catch {
      this.fehler.set(true);
    }
  }
}
