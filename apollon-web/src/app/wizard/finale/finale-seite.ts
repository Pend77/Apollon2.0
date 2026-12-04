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
  /** Teams: Pfeile im Stechen je Mitglied. */
  stechenA: string[];
  stechenB: string[];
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
  protected readonly druck = signal<string | null>(null);

  /** Eindeutig je Klasse und Wettbewerb. */
  protected schluessel(k: KlassenFinale): string {
    return `${k.nummer}|${k.wettbewerb}`;
  }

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
    await this.ausfuehren(this.api.erstellen(this.turnier(), k.nummer, k.wettbewerb));
  }

  protected oeffnen(k: KlassenFinale, m: MatchDaten): void {
    if (!m.bereit) return;
    const zeilen = Math.min(m.maxPassen ?? k.maxPassen, Math.max(m.passenA.length + 1, 1));
    const a = Array.from({ length: zeilen }, (_, i) => m.passenA[i]?.toString() ?? '');
    const b = Array.from({ length: zeilen }, (_, i) => m.passenB[i]?.toString() ?? '');
    this.dialogFehler.set(null);
    const leer = (alt: number[]) => Array.from({ length: k.stechenPfeile }, (_, i) => alt[i]?.toString() ?? '');
    this.bearbeitung.set({ klasse: k, match: m, a, b, stechenA: leer(m.stechenA), stechenB: leer(m.stechenB) });
  }

  protected setze(seite: 'a' | 'b' | 'stechenA' | 'stechenB', i: number, wert: string): void {
    const b = this.bearbeitung();
    if (!b) return;
    const liste = [...b[seite]];
    liste[i] = wert.replace(/\D/g, '');
    this.bearbeitung.set({ ...b, [seite]: liste });
  }

  /** Speichert alle ausgefüllten Passen. Unvollständige Zeilen (nur eine Seite) werden nicht gesendet. */
  /** Summe der Stechpfeile eines Teams, null solange nicht alle eingetragen sind. */
  protected stechSumme(werte: string[]): number | null {
    if (!werte.length || werte.some((w) => w === '')) return null;
    return werte.reduce((s, w) => s + Number(w), 0);
  }

  protected async speichern(stechen: Seite | null = null): Promise<void> {
    const b = this.bearbeitung();
    if (!b) return;
    const team = b.klasse.stechenPfeile > 0 && b.match.status === 'STECHEN_NOETIG';
    if (team && (this.stechSumme(b.stechenA) === null || this.stechSumme(b.stechenB) === null)) {
      this.dialogFehler.set('Bitte für jedes Teammitglied die Ringe seines Stechpfeils eintragen.');
      return;
    }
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
      const klassen = await firstValueFrom(this.api.passen(this.turnier(), b.match, a, bb, stechen,
        team ? b.stechenA.map(Number) : null, team ? b.stechenB.map(Number) : null));
      this.klassen.set(klassen);
      const klasse = klassen.find((k) => this.schluessel(k) === this.schluessel(b.klasse));
      const neu = klasse?.runden.flatMap((r) => r.matches).find((m) => m.id === b.match.id);
      if (neu && neu.status === 'LAEUFT') this.oeffnen(klasse!, neu);
      else if (neu && neu.status === 'STECHEN_NOETIG') this.bearbeitung.set({ ...b, match: neu });
      else this.bearbeitung.set(null);
    } catch (e) {
      this.dialogFehler.set(fehlertext(e));
    }
  }

  protected drucken(k: KlassenFinale): void {
    this.druck.set(this.schluessel(k));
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
