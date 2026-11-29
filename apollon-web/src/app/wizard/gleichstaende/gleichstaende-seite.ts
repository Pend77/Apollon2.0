import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom, Observable } from 'rxjs';
import { AuswertungApi, Beteiligter, GleichstandUebersicht, KlassenStand } from '../../api/auswertung-api';
import { fehlertext } from '../../api/turnier-api';
import { Info } from '../shared/info';

/** Wizard 6 "Gleichstände klären" (docs/02_Wizards.md W6). */
@Component({
  selector: 'app-gleichstaende-seite',
  imports: [RouterLink, Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './gleichstaende-seite.html',
})
export class GleichstaendeSeite {
  private readonly api = inject(AuswertungApi);

  readonly id = input.required<string>();
  protected readonly turnier = computed(() => Number(this.id()));
  protected readonly u = signal<GleichstandUebersicht | null>(null);
  protected readonly fehler = signal<string | null>(null);
  /** Reihenfolge im Stechen je Klasse, Sieger zuerst. */
  protected readonly reihenfolge = signal<Record<number, Beteiligter[]>>({});
  /** Klasse, deren Stechzettel gerade gedruckt wird. */
  protected readonly druck = signal<number | null>(null);

  protected readonly offeneKlassen = computed(() =>
    (this.u()?.klassen ?? []).filter((k) => k.vollstaendig && k.faelle.some((f) => !f.erledigt)).length);

  constructor() {
    effect(() => {
      this.turnier();
      void this.ausfuehren(this.api.gleichstaende(this.turnier()));
    });
  }

  private async ausfuehren(aufruf: Observable<GleichstandUebersicht>): Promise<void> {
    try {
      this.u.set(await firstValueFrom(aufruf));
      this.fehler.set(null);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected platzImStechen(k: KlassenStand, b: Beteiligter): number {
    return (this.reihenfolge()[k.nummer] ?? []).findIndex((x) => x.id === b.id) + 1;
  }

  protected antippen(k: KlassenStand, b: Beteiligter): void {
    const bisher = this.reihenfolge()[k.nummer] ?? [];
    const neu = bisher.some((x) => x.id === b.id) ? bisher.filter((x) => x.id !== b.id) : [...bisher, b];
    this.reihenfolge.set({ ...this.reihenfolge(), [k.nummer]: neu });
  }

  protected zuruecksetzen(k: KlassenStand): void {
    this.reihenfolge.set({ ...this.reihenfolge(), [k.nummer]: [] });
  }

  protected async stechenSpeichern(k: KlassenStand): Promise<void> {
    const r = (this.reihenfolge()[k.nummer] ?? []).map((b) => b.id);
    await this.ausfuehren(this.api.stechen(this.turnier(), k.nummer, r));
    this.zuruecksetzen(k);
  }

  protected async losen(k: KlassenStand, wiederholen: boolean): Promise<void> {
    if (wiederholen && !confirm('Die Auslosung darf nur einmal wiederholt werden, zum Beispiel wenn beim ersten Mal etwas schiefging. Wirklich neu losen?')) return;
    await this.ausfuehren(this.api.losen(this.turnier(), k.nummer, wiederholen));
  }

  protected async vereinsmannschaften(): Promise<void> {
    if (this.u()?.vereinsmannschaftenGebildet && !confirm('Die bisher automatisch gebildeten Vereinsmannschaften werden ersetzt. Weiter?')) return;
    await this.ausfuehren(this.api.vereinsmannschaften(this.turnier()));
  }

  protected drucken(k: KlassenStand): void {
    this.druck.set(k.nummer);
    setTimeout(() => {
      window.print();
      this.druck.set(null);
    });
  }

  /** Ergebnis des Stechens, Sieger zuerst. */
  protected geklaert(liste: Beteiligter[]): string {
    return [...liste].sort((a, b) => b.stechen - a.stechen).map((b, i) => `${i + 1}. ${b.name}`).join(', ');
  }

  protected namen(liste: Beteiligter[]): string {
    return liste.map((b) => b.name).join(', ');
  }
}
