import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom, Observable } from 'rxjs';
import { FinaleApi, KlassenFinale, MatchDaten, Seite } from '../../api/finale-api';
import { fehlertext } from '../../api/turnier-api';
import { Info } from '../shared/info';

interface Bearbeitung {
  klasse: KlassenFinale;
  match: MatchDaten;
  a: string[];
  b: string[];
}

/** Wizard 7 "Finale" (docs/02_Wizards.md W7). Ersetzt das separate Final Apollon. */
@Component({
  selector: 'app-finale-seite',
  imports: [RouterLink, Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './finale-seite.html',
})
export class FinaleSeite {
  private readonly api = inject(FinaleApi);

  readonly id = input.required<string>();
  protected readonly turnier = computed(() => Number(this.id()));
  protected readonly klassen = signal<KlassenFinale[] | null>(null);
  protected readonly fehler = signal<string | null>(null);
  protected readonly dialogFehler = signal<string | null>(null);
  protected readonly bearbeitung = signal<Bearbeitung | null>(null);
  protected readonly druck = signal<number | null>(null);

  constructor() {
    effect(() => {
      this.turnier();
      void this.ausfuehren(this.api.uebersicht(this.turnier()));
    });
  }

  private async ausfuehren(aufruf: Observable<KlassenFinale[]>): Promise<boolean> {
    try {
      this.klassen.set(await firstValueFrom(aufruf));
      this.fehler.set(null);
      return true;
    } catch (e) {
      this.fehler.set(fehlertext(e));
      return false;
    }
  }

  protected async erstellen(k: KlassenFinale): Promise<void> {
    await this.ausfuehren(this.api.erstellen(this.turnier(), k.nummer));
  }

  protected oeffnen(k: KlassenFinale, m: MatchDaten): void {
    if (!m.bereit) return;
    const zeilen = Math.min(k.maxPassen, Math.max(m.passenA.length + 1, 1));
    const a = Array.from({ length: zeilen }, (_, i) => m.passenA[i]?.toString() ?? '');
    const b = Array.from({ length: zeilen }, (_, i) => m.passenB[i]?.toString() ?? '');
    this.dialogFehler.set(null);
    this.bearbeitung.set({ klasse: k, match: m, a, b });
  }

  protected setze(seite: 'a' | 'b', i: number, wert: string): void {
    const b = this.bearbeitung();
    if (!b) return;
    const liste = [...b[seite]];
    liste[i] = wert.replace(/\D/g, '');
    this.bearbeitung.set({ ...b, [seite]: liste });
  }

  /** Speichert alle ausgefüllten Passen. Unvollständige Zeilen (nur eine Seite) werden nicht gesendet. */
  protected async speichern(stechen: Seite | null = null): Promise<void> {
    const b = this.bearbeitung();
    if (!b) return;
    const a: number[] = [];
    const bb: number[] = [];
    for (let i = 0; i < b.a.length; i++) {
      if (b.a[i] === '' && b.b[i] === '') continue;
      if (b.a[i] === '' || b.b[i] === '') {
        this.dialogFehler.set(`In Passe ${i + 1} fehlt ein Wert.`);
        return;
      }
      a.push(+b.a[i]);
      bb.push(+b.b[i]);
    }
    try {
      const klassen = await firstValueFrom(this.api.passen(this.turnier(), b.match, a, bb, stechen));
      this.klassen.set(klassen);
      const neu = klassen.find((k) => k.nummer === b.klasse.nummer)?.runden.flatMap((r) => r.matches).find((m) => m.id === b.match.id);
      if (neu && neu.status === 'LAEUFT') this.oeffnen(klassen.find((k) => k.nummer === b.klasse.nummer)!, neu);
      else if (neu && neu.status === 'STECHEN_NOETIG') this.bearbeitung.set({ ...b, match: neu });
      else this.bearbeitung.set(null);
    } catch (e) {
      this.dialogFehler.set(fehlertext(e));
    }
  }

  protected drucken(k: KlassenFinale): void {
    this.druck.set(k.nummer);
    setTimeout(() => {
      window.print();
      this.druck.set(null);
    });
  }

  protected stand(k: KlassenFinale, m: MatchDaten): string {
    if (!m.passenA.length) return '';
    return k.satzsystem ? `${m.punkteA} : ${m.punkteB} Satzpunkte` : `${m.punkteA} : ${m.punkteB} Ringe`;
  }
}
