import { ChangeDetectionStrategy, Component, effect, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { MeldeketteApi, Meldeklassen as Einstellung } from '../../api/meldekette-api';
import { fehlertext } from '../../api/turnier-api';
import { Info } from '../shared/info';

/** W8: In welcher Klasse wird an die nächste Meisterschaft gemeldet (14 Aufgabe M9)? */
@Component({
  selector: 'app-meldeklassen',
  imports: [Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (fehler(); as f) { <p class="hinweis fehler" role="alert">{{ f }}</p> }
    @if (e(); as e) {
      <h3>In welcher Klasse wird weitergemeldet?
        <app-info text="Meist in derselben. Gibt es die Klasse bei der nächsten Meisterschaft nicht, wählen Sie hier eine andere, vorgeschlagen ist zuerst die nächsthöhere. Im neuen Sportjahr rechnet Apollon die Altersklasse neu." />
      </h3>
      <div class="feld">
        <span id="sportjahr-frage">In welchem Sportjahr ist die {{ e.naechste }}?</span>
        <div class="umschalter" role="group" aria-labelledby="sportjahr-frage">
          @for (j of e.sportjahre; track j) {
            <button type="button" [class.an]="e.sportjahr === j" [attr.aria-pressed]="e.sportjahr === j" (click)="sportjahr(j)">{{ j }}</button>
          }
        </div>
      </div>
      <table class="tabelle">
        <thead><tr><th>Hier geschossen</th><th>Gemeldet als</th></tr></thead>
        <tbody>
          @for (k of e.klassen; track k.nummer) {
            <tr>
              <td>{{ k.name }}</td>
              <td>
                @if (k.wahl.length > 1) {
                  <select (change)="klasse(k.nummer, $any($event.target).value)" [attr.aria-label]="k.name + ' gemeldet als'">
                    @for (w of k.wahl; track w.wert) { <option [value]="w.wert" [selected]="w.wert === k.als">{{ w.text }}</option> }
                  </select>
                } @else { {{ k.name }} }
              </td>
            </tr>
          }
        </tbody>
      </table>
    }
  `,
})
export class Meldeklassen {
  private readonly api = inject(MeldeketteApi);

  readonly turnier = input.required<number>();
  readonly geaendert = output<void>();
  protected readonly e = signal<Einstellung | null>(null);
  protected readonly fehler = signal<string | null>(null);

  constructor() {
    effect(() => {
      const t = this.turnier();
      void this.tun(() => firstValueFrom(this.api.meldeklassen(t)), false);
    });
  }

  protected sportjahr(j: number): Promise<void> {
    return this.tun(() => firstValueFrom(this.api.sportjahr(this.turnier(), j)));
  }

  protected klasse(nummer: number, als: string): Promise<void> {
    return this.tun(() => firstValueFrom(this.api.klasse(this.turnier(), nummer, als)));
  }

  private async tun(laden: () => Promise<Einstellung>, melden = true): Promise<void> {
    this.fehler.set(null);
    try {
      this.e.set(await laden());
      if (melden) this.geaendert.emit();
    } catch (err) {
      this.fehler.set(fehlertext(err));
    }
  }
}
