import { ChangeDetectionStrategy, Component, effect, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AbschlussApi, ZweiteRundeLage } from '../../api/abschluss-api';
import { fehlertext } from '../../api/turnier-api';
import { Info } from '../shared/info';

/** W8: Zweite Runde an einem weiteren Tag anlegen oder dorthin wechseln (14 M20). Zeigt sich nur, wo es sie gibt. */
@Component({
  selector: 'app-zweite-runde',
  imports: [RouterLink, Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (lage(); as l) {
      @if (l.erste; as e) {
        <section class="karte">
          <h2>Beide Runden zählen zusammen</h2>
          <p>Die erste Runde ist <a [routerLink]="['/turnier', e.id]">{{ e.name }}</a>. Ergebnisliste, Finale, Urkunden und Meldung gelten hier für die Summe beider Runden.</p>
          <a class="knopf zweitrangig" target="_blank" rel="noopener" [href]="'/api/turnier/' + turnier() + '/pdf/ERGEBNISLISTE?nurRunde=true'">Ergebnisliste nur dieser Runde</a>
        </section>
      } @else if (l.zweite; as z) {
        <section class="karte">
          <h2>Es gibt eine zweite Runde</h2>
          <p>Das Endergebnis aus beiden Runden steht in <a [routerLink]="['/turnier', z.id]">{{ z.name }}</a>. Hier steht nur die erste Runde.</p>
        </section>
      } @else if (l.moeglich) {
        <section class="karte">
          <h2>Wird an einem weiteren Tag noch eine Runde geschossen?
            <app-info text="Apollon legt dafür ein zweites Turnier mit denselben Schützen und Mannschaften an. Die Ergebnisse beider Runden werden dort zusammengezählt, die Gruppen lassen sich nach dem Ergebnis der ersten Runde neu bilden. Wer kein vollständiges Ergebnis hat, ist nicht dabei." />
          </h2>
          @if (!offen()) {
            <button type="button" class="knopf zweitrangig" (click)="offen.set(true)">Zweite Runde anlegen</button>
          } @else {
            <p>Geschossen wird: {{ l.runde }}.@if (l.mitFinale) { Das Finale kommt dann erst nach der zweiten Runde. }</p>
            <div class="zweispaltig">
              <label class="feld"><span>Wie soll sie heißen?</span><input #name type="text" maxlength="200" [value]="l.name" /></label>
              <label class="feld"><span>An welchem Tag?</span><input #datum type="date" [value]="l.datum" /></label>
            </div>
            <p><button type="button" class="knopf haupt" [disabled]="laeuft()" (click)="anlegen(name.value, datum.value)">Zweite Runde anlegen</button></p>
          }
        </section>
      }
    }
    @if (fehler(); as f) { <p class="hinweis fehler" role="alert">{{ f }}</p> }
  `,
})
export class ZweiteRunde {
  private readonly api = inject(AbschlussApi);
  private readonly router = inject(Router);

  readonly turnier = input.required<number>();
  protected readonly lage = signal<ZweiteRundeLage | null>(null);
  protected readonly offen = signal(false);
  protected readonly laeuft = signal(false);
  protected readonly fehler = signal<string | null>(null);

  constructor() {
    effect(() => void this.laden(this.turnier()));
  }

  private async laden(turnier: number): Promise<void> {
    try {
      this.lage.set(await firstValueFrom(this.api.zweiteRunde(turnier)));
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected async anlegen(name: string, datum: string): Promise<void> {
    this.laeuft.set(true);
    this.fehler.set(null);
    try {
      const a = await firstValueFrom(this.api.zweiteRundeAnlegen(this.turnier(), name, datum || null));
      if (a.ohneErgebnis.length) alert(`Die zweite Runde ist angelegt. Ohne vollständiges Ergebnis und deshalb nicht dabei: ${a.ohneErgebnis.join(', ')}.`);
      await this.router.navigate(['/turnier', a.id]);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    } finally {
      this.laeuft.set(false);
    }
  }
}
