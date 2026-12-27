import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AbschlussApi, Ergebnisse, Meldezeile } from '../../api/abschluss-api';
import { fehlertext } from '../../api/turnier-api';
import { UrkundeApi, UrkundeEintrag } from '../../api/urkunde-api';
import { Info } from '../shared/info';
import { FINALE_OFFEN, abschlussFrage } from './abschluss-logik';
import { ergebnisHtml } from './ergebnis-html';
import { Hochladen } from './hochladen';
import { LaendervergleichAnzeige } from './laendervergleich';
import { Limitzahlen } from './limitzahlen';
import { Meldeklassen } from './meldeklassen';
import { NeueRekorde } from './neue-rekorde';
import { Titellimit } from './titellimit';
import { ZweiteRunde } from './zweite-runde';
import { HilfeKnopf } from '../../hilfe/hilfe-knopf';

function fehlendeErgebnisse(e: Ergebnisse | null): number {
  if (!e) return 0;
  return e.klassen.reduce((s, k) => s + k.zeilen.filter((z) => !z.vollstaendig).length, 0)
    + (e.nurMannschaften ? e.mannschaften.flatMap((m) => m.zeilen).flatMap((z) => z.mitglieder).filter((x) => x.ringe === null).length : 0);
}

const URKUNDE_MERKER = 'apollon.urkunde';

type Art = 'EINZEL' | 'MANNSCHAFT';

/** Wizard 8 "Abschluss" (docs/02_Wizards.md W8). */
@Component({
  selector: 'app-abschluss-seite',
  imports: [HilfeKnopf, RouterLink, Info, Hochladen, LaendervergleichAnzeige, Limitzahlen, Meldeklassen, NeueRekorde, Titellimit, ZweiteRunde],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './abschluss-seite.html',
})
export class AbschlussSeite {
  private readonly api = inject(AbschlussApi);
  private readonly router = inject(Router);

  readonly id = input.required<string>();
  protected readonly turnier = computed(() => Number(this.id()));
  protected readonly e = signal<Ergebnisse | null>(null);
  protected readonly fehler = signal<string | null>(null);
  protected readonly durchgang = signal<number | null>(null);
  protected readonly klasse = signal<number | null>(null);
  private readonly artWahl = signal<Art>('EINZEL');
  /** Zählt nur die Mannschaft (07 H2), gibt es keine Einzelwertung zu zeigen. */
  protected readonly art = computed<Art>(() => (this.e()?.nurMannschaften ? 'MANNSCHAFT' : this.artWahl()));
  protected readonly bis = signal(3);
  protected readonly jeMitglied = signal(false);

  protected readonly klassen = computed(() =>
    (this.e()?.klassen ?? []).filter((k) => this.klasse() === null || k.nummer === this.klasse()));
  protected readonly fehlend = computed(() => fehlendeErgebnisse(this.e()));

  protected readonly finaleOffen = FINALE_OFFEN;

  protected artSetzen(a: Art): void {
    this.artWahl.set(a);
  }

  constructor() {
    effect(() => {
      const t = this.turnier();
      const d = this.durchgang();
      void this.laden(t, d);
    });
    void firstValueFrom(inject(UrkundeApi).liste()).then((u) => this.urkunden.set(u.vorlagen)).catch(() => undefined);
  }

  private async laden(t: number, d: number | null): Promise<void> {
    try {
      this.e.set(await firstValueFrom(this.api.ergebnisse(t, d)));
      this.fehler.set(null);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected durchgangNummern(): number[] {
    return Array.from({ length: this.e()?.durchgaenge ?? 1 }, (_, i) => i + 1);
  }

  /** Vorlage der Urkunden (14 M14), dieser Rechner merkt sich die letzte. */
  protected readonly urkunden = signal<UrkundeEintrag[]>([]);
  private readonly urkundeWahl = signal(localStorage.getItem(URKUNDE_MERKER) ?? 'SCHLICHT');
  protected readonly urkunde = computed(() => (this.urkunden().some((u) => u.schluessel === this.urkundeWahl()) ? this.urkundeWahl() : 'SCHLICHT'));

  protected urkundeWaehlen(schluessel: string): void {
    this.urkundeWahl.set(schluessel);
    localStorage.setItem(URKUNDE_MERKER, schluessel);
  }

  protected urkundenLink(): string {
    return `/api/turnier/${this.turnier()}/pdf/URKUNDEN?bis=${this.bis()}&vorlage=${this.urkunde()}${this.jeMitglied() ? '&jeMitglied=true' : ''}`;
  }

  protected druckLink(dokument: string): string {
    const q = dokument === 'ERGEBNISLISTE' ? '' : `?bis=${this.bis()}${this.jeMitglied() ? '&jeMitglied=1' : ''}`;
    return `/druck/${this.turnier()}/${dokument}${q}`;
  }

  /** HTML-Datei zum Hochladen auf die Vereinsseite. Wird im Browser erzeugt, braucht kein Internet. */
  protected async htmlSpeichern(): Promise<void> {
    const e = await firstValueFrom(this.api.ergebnisse(this.turnier()));
    const blob = new Blob([ergebnisHtml(e)], { type: 'text/html;charset=utf-8' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = `ergebnisse-${e.datum}.html`;
    a.click();
    URL.revokeObjectURL(a.href);
  }

  protected async neuLaden(): Promise<void> {
    await this.laden(this.turnier(), this.durchgang());
  }

  /** Verzicht auf die Weitermeldung umschalten (07 E1). Der Begründungsdialog kommt bei Bedarf vom Interceptor. */
  protected async weitermeldung(z: Meldezeile, ja: boolean): Promise<void> {
    try {
      await firstValueFrom(this.api.weitermeldung(this.turnier(), z.teilnehmerId, ja ? 'JA' : 'NEIN'));
      await this.laden(this.turnier(), this.durchgang());
    } catch (e) {
      this.fehler.set(fehlertext(e));
      await this.laden(this.turnier(), this.durchgang());
    }
  }

  protected async abschliessen(ja: boolean): Promise<void> {
    try {
      if (ja) {
        // Frisch und immer für das ganze Turnier fragen: Die Seite kann offen stehen, während Finals noch laufen
        const e = await firstValueFrom(this.api.ergebnisse(this.turnier()));
        const frage = abschlussFrage(fehlendeErgebnisse(e), e.offeneFinals ?? []);
        if (frage && !confirm(frage)) return;
      }
      await firstValueFrom(this.api.abschliessen(this.turnier(), ja));
      await this.laden(this.turnier(), this.durchgang());
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected async loeschen(): Promise<void> {
    const name = this.e()?.turnier ?? '';
    try {
      const { ordner } = await firstValueFrom(this.api.protokollordner(this.turnier()));
      if (!confirm(`Soll das Turnier "${name}" endgültig gelöscht werden? Alle Teilnahmen, Ergebnisse und Finals dieses Turniers gehen verloren. Die Schützen bleiben im Schützenstamm. Vorher am besten eine Sicherung herunterladen.\n\nDas Änderungsprotokoll wird vorher als PDF-Datei im Ordner ${ordner} gespeichert.`)) return;
      if (!confirm('Wirklich löschen? Das lässt sich nicht rückgängig machen.')) return;
      const { protokoll } = await firstValueFrom(this.api.loeschen(this.turnier()));
      if (protokoll) alert(`Das Turnier ist gelöscht. Das Änderungsprotokoll liegt hier:\n${protokoll}`);
      await this.router.navigate(['/']);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected vermerk(zeitpunkt: string): string {
    return new Date(zeitpunkt).toLocaleString('de-DE', { dateStyle: 'medium', timeStyle: 'short' });
  }

  protected wert(ev: Event): string {
    return (ev.target as HTMLSelectElement).value;
  }
}
