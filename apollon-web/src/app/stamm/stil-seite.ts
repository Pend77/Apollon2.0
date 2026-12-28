import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Stil, StilAngebot, StilApi, StilMonitor, StilOberflaeche, StilPruefung } from '../api/stil-api';
import { fehlertext } from '../api/turnier-api';
import { DsSegment, SegmentWahl } from '../design/bausteine';
import { HilfeKnopf } from '../hilfe/hilfe-knopf';

type Farbfeld<T> = { feld: keyof T; text: string };

/** Stammdaten „Stil“ (22 N1): Farben und Schrift für Oberfläche und Monitor, je Karte Standard oder eigener Stil. */
@Component({
  selector: 'app-stil-seite',
  imports: [HilfeKnopf, RouterLink, DsSegment],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './stil-seite.html',
  styleUrl: './stil-seite.css',
})
export class StilSeite implements OnInit {
  private readonly api = inject(StilApi);

  protected readonly angebot = signal<StilAngebot | null>(null);
  protected readonly stil = signal<Stil | null>(null);
  protected readonly pruefung = signal<StilPruefung | null>(null);
  protected readonly fehler = signal<string | null>(null);
  protected readonly gespeichert = signal(false);
  protected readonly laeuft = signal(false);
  /** Nur die letzte Prüfung zählt, der Farbwähler schickt beim Ziehen viele. */
  private lauf = 0;

  protected readonly arten: SegmentWahl<boolean>[] = [{ wert: false, text: 'Standard' }, { wert: true, text: 'Eigener Stil' }];
  protected readonly farbenOberflaeche: Farbfeld<StilOberflaeche>[] = [
    { feld: 'akzent', text: 'Knöpfe und Links' },
    { feld: 'grund', text: 'Hintergrund, nur helle Töne' },
  ];
  protected readonly farbenMonitor: Farbfeld<StilMonitor>[] = [
    { feld: 'grund', text: 'Hintergrund' },
    { feld: 'karte', text: 'Karten' },
    { feld: 'text', text: 'Text' },
    { feld: 'ueberschrift', text: 'Überschriften' },
    { feld: 'hervorhebung', text: 'Hervorhebung' },
  ];

  /** Probleme zählen nur, wo der eigene Stil gilt. */
  protected readonly problemeOberflaeche = computed(() => (this.stil()?.oberflaeche.eigen ? this.pruefung()?.oberflaeche.probleme ?? [] : []));
  protected readonly problemeMonitor = computed(() => (this.stil()?.monitor.eigen ? this.pruefung()?.monitor.probleme ?? [] : []));
  protected readonly lesbar = computed(() => !!this.pruefung() && !this.problemeOberflaeche().length && !this.problemeMonitor().length);

  ngOnInit(): void {
    void this.laden();
  }

  private async laden(): Promise<void> {
    try {
      const a = await firstValueFrom(this.api.angebot());
      this.angebot.set(a);
      await this.setzen(a.stil);
    } catch (err) {
      this.fehler.set(fehlertext(err));
    }
  }

  protected oberflaeche(teil: Partial<StilOberflaeche>): void {
    const s = this.stil();
    if (s) void this.aendern({ ...s, oberflaeche: { ...s.oberflaeche, ...teil } });
  }

  protected monitor(teil: Partial<StilMonitor>): void {
    const s = this.stil();
    if (s) void this.aendern({ ...s, monitor: { ...s.monitor, ...teil } });
  }

  protected farbeOberflaeche(feld: keyof StilOberflaeche, ev: Event): void {
    this.oberflaeche({ [feld]: (ev.target as HTMLInputElement).value });
  }

  protected farbeMonitor(feld: keyof StilMonitor, ev: Event): void {
    this.monitor({ [feld]: (ev.target as HTMLInputElement).value });
  }

  /** Füllt nur die Werte, die Wahl „Eigener Stil“ bleibt. */
  protected zuruecksetzen(karte: 'oberflaeche' | 'monitor'): void {
    const standard = this.angebot()!.standard;
    if (karte === 'oberflaeche') this.oberflaeche({ ...standard.oberflaeche, eigen: this.stil()!.oberflaeche.eigen });
    else this.monitor({ ...standard.monitor, eigen: this.stil()!.monitor.eigen });
  }

  private aendern(s: Stil): Promise<void> {
    this.gespeichert.set(false);
    return this.setzen(s);
  }

  /** Farben, Lesbarkeit und Vorschau rechnet der Server, hier steht keine Regel. */
  private async setzen(s: Stil): Promise<void> {
    this.stil.set(s);
    const nr = ++this.lauf;
    try {
      const { oberflaeche, monitor } = this.angebot()!.standard;
      // „Standard“ zeigt in der Vorschau den Standard, auch wenn eigene Werte gemerkt sind
      const [eigen, fest] = await Promise.all([firstValueFrom(this.api.pruefen(s)), firstValueFrom(this.api.pruefen({ oberflaeche, monitor }))]);
      if (nr !== this.lauf) return;
      this.pruefung.set({ oberflaeche: s.oberflaeche.eigen ? eigen.oberflaeche : fest.oberflaeche, monitor: s.monitor.eigen ? eigen.monitor : fest.monitor });
      this.fehler.set(null);
    } catch (err) {
      if (nr === this.lauf) this.fehler.set(fehlertext(err));
    }
  }

  protected async speichern(): Promise<void> {
    this.laeuft.set(true);
    this.fehler.set(null);
    try {
      this.stil.set(await firstValueFrom(this.api.speichern(this.stil()!)));
      this.gespeichert.set(true);
      neuLaden();
    } catch (err) {
      this.fehler.set(fehlertext(err));
    } finally {
      this.laeuft.set(false);
    }
  }
}

/** Der Laptop zeigt den neuen Stil sofort, alle anderen Geräte nach dem nächsten Laden. */
function neuLaden(): void {
  const link = document.querySelector<HTMLLinkElement>('link[href^="/stil.css"]');
  if (link) link.href = '/stil.css?neu=' + Date.now();
}
