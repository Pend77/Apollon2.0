import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, ElementRef, ViewEncapsulation, computed, effect, inject, input, signal, viewChild } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { anker, markdownZuHtml, teilBis } from '../shared/markdown';
import { istLaptop } from '../zugriff/zugriff';
import { HILFE, HILFE_SEITEN } from './hilfe-seiten';

/** Hilfe im Programm (07 J1). Ohne Thema das Inhaltsverzeichnis. Auf Tablets nur die Seiten für Helfer. */
@Component({
  selector: 'app-hilfe-seite',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  // Der Text kommt als HTML herein, gekapselte Regeln griffen dort nicht. Alle Regeln beginnen mit .hilfe
  encapsulation: ViewEncapsulation.None,
  templateUrl: './hilfe-seite.html',
  styleUrl: './hilfe-seite.css',
})
export class HilfeSeiteAnzeige {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  /** Aus der Route /hilfe/:thema */
  readonly thema = input<string>();

  protected readonly laptop = toSignal(istLaptop(this.http), { initialValue: true });
  protected readonly gruppen = computed(() =>
    HILFE.map((g) => ({ ...g, seiten: g.seiten.filter((s) => this.laptop() || s.helfer) })).filter((g) => g.seiten.length));
  protected readonly seite = computed(() => HILFE_SEITEN.find((s) => s.id === this.thema() && (this.laptop() || s.helfer)) ?? null);
  protected readonly html = signal('');
  protected readonly fehler = signal<string | null>(null);

  private readonly stelle = toSignal(inject(ActivatedRoute).fragment, { initialValue: null });
  private readonly artikel = viewChild<ElementRef<HTMLElement>>('artikel');

  constructor() {
    effect(() => void this.laden(this.seite()?.id));
    effect(() => {
      const wohin = this.stelle();
      const el = this.artikel()?.nativeElement;
      if (this.html() && wohin && el) setTimeout(() => this.springe(el, wohin));
    });
  }

  private async laden(id: string | undefined): Promise<void> {
    const s = HILFE_SEITEN.find((x) => x.id === id);
    this.html.set('');
    this.fehler.set(null);
    if (!s) return;
    try {
      const md = await firstValueFrom(this.http.get('/anleitung/' + (s.datei ?? s.id + '.md'), { responseType: 'text' }));
      if (this.seite()?.id === id) this.html.set(markdownZuHtml(teilBis(md, '# Teil 2')));
    } catch {
      this.fehler.set('Diese Hilfeseite lässt sich gerade nicht laden. Läuft Apollon auf dem Laptop noch?');
    }
  }

  private springe(el: HTMLElement, wohin: string): void {
    const ziel = [...el.querySelectorAll<HTMLElement>('h1, h2, h3')].find((h) => anker(h.textContent ?? '') === wohin);
    ziel?.scrollIntoView({ block: 'start' });
    ziel?.classList.add('gemeint');
  }

  /** Links im Text führen ohne Neuladen weiter. */
  protected klick(e: MouseEvent): void {
    const ziel = (e.target as HTMLElement).closest('a')?.getAttribute('href');
    if (!ziel?.startsWith('/') || e.ctrlKey || e.metaKey) return;
    e.preventDefault();
    void this.router.navigateByUrl(ziel);
  }

  protected drucken(): void {
    window.print();
  }
}
