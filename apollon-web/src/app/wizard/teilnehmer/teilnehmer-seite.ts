import { Info } from '../shared/info';
import { Vorjahr } from './vorjahr';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { fehlertext } from '../../api/turnier-api';
import { Nation, TeilnehmerApi, TeilnehmerListe, TeilnehmerZeile } from '../../api/teilnehmer-api';
import { Flagge } from '../../shared/flagge';
import { Klassenaufstieg } from './klassenaufstieg';
import { DateiImport } from './datei-import';
import { MannschaftAnmelden } from './mannschaft-anmelden';
import { Mannschaften } from './mannschaften';
import { NeuEingeben } from './neu-eingeben';
import { StammUebernehmen } from './stamm-uebernehmen';
import { UntereMeldungen } from './untere-meldungen';
import { HilfeKnopf } from '../../hilfe/hilfe-knopf';

type Einstieg = 'neu' | 'stamm' | 'datei';

/** Wizard 2 "Teilnehmer erfassen" (docs/02_Wizards.md W2). */
@Component({
  selector: 'app-teilnehmer-seite',
  imports: [HilfeKnopf, MannschaftAnmelden, RouterLink, NeuEingeben, StammUebernehmen, DateiImport, Mannschaften, Info, Flagge, Vorjahr, UntereMeldungen, Klassenaufstieg],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './teilnehmer-seite.html',
})
export class TeilnehmerSeite {
  private readonly api = inject(TeilnehmerApi);

  /** Aus der Route /turnier/:id/teilnehmer */
  readonly id = input.required<string>();
  protected readonly turnier = computed(() => Number(this.id()));

  protected readonly liste = signal<TeilnehmerListe | null>(null);
  protected readonly fehler = signal<string | null>(null);
  /** Stelle in der Hilfe zum gewählten Weg */
  protected readonly hilfe = computed(() => 'teilnehmer#' + { neu: 'neu-eingeben', stamm: 'aus-frueheren-turnieren', datei: 'datei-importieren' }[this.einstieg()]);
  protected readonly einstieg = signal<Einstieg>('neu');
  protected readonly filter = signal('');
  protected readonly klassenFilter = signal<number | null>(null);
  protected readonly bearbeitet = signal<TeilnehmerZeile | null>(null);
  /** Länder für die Auswahl, erst geladen, wenn das Turnier international ist (07 C5). */
  protected readonly nationen = signal<Nation[]>([]);

  protected readonly gefiltert = computed(() => {
    const l = this.liste();
    if (!l) return [];
    const f = this.filter().toLowerCase();
    return l.teilnehmer.filter((t) =>
      (this.klassenFilter() === null || t.klasseNummer === this.klassenFilter())
      && (!f || `${t.vorname} ${t.nachname} ${t.verein ?? ''}`.toLowerCase().includes(f)));
  });

  protected readonly leereKlassen = computed(() =>
    (this.liste()?.klassen ?? []).filter((k) => !k.anzahl && k.plaetze == null).map((k) => k.name));

  /** Klassen, deren Plätze erreicht sind. Nur eine Warnung (04 Nr. 64). */
  protected readonly volleKlassen = computed(() => (this.liste()?.klassen ?? []).filter((k) => k.voll));

  /** Klassen unter der Mindestzahl (04 Nr. 63). */
  protected readonly kleineKlassen = computed(() => (this.liste()?.klassen ?? []).filter((k) => k.zuWenige));

  protected readonly mitHinweisen = computed(() =>
    (this.liste()?.teilnehmer ?? []).filter((t) => t.hinweise.some((h) => h !== 'Abgemeldet.')).length);

  constructor() {
    effect(() => {
      this.turnier();
      void this.laden();
    });
  }

  protected async laden(): Promise<void> {
    try {
      this.liste.set(await firstValueFrom(this.api.liste(this.turnier())));
      if (this.liste()?.international && !this.nationen().length) this.nationen.set(await firstValueFrom(this.api.nationen()));
      this.fehler.set(null);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected durchgangNummern(): number[] {
    return Array.from({ length: this.liste()?.durchgaenge ?? 1 }, (_, i) => i + 1);
  }

  protected async speichern(t: TeilnehmerZeile, aenderung: Partial<Omit<TeilnehmerZeile, 'auflage'>> & { verein?: string | null; auflage?: string }): Promise<void> {
    try {
      const neu = await firstValueFrom(this.api.aendern(this.turnier(), t.id, {
        klasseNummer: aenderung.klasseNummer ?? t.klasseNummer,
        durchgang: aenderung.durchgang ?? t.durchgang,
        verein: aenderung.verein !== undefined ? aenderung.verein : undefined,
        abmeldungEinzel: aenderung.abmeldungEinzel,
        abmeldungMannschaft: aenderung.abmeldungMannschaft,
        gaststarter: aenderung.gaststarter,
        weitermeldung: aenderung.weitermeldung ?? undefined,
        vorleistung: aenderung.vorleistung ?? undefined,
        vorleistungLeeren: aenderung.vorleistung === null,
        nation: aenderung.nation !== undefined ? (aenderung.nation ?? '') : undefined,
        auflage: aenderung.auflage,
      }));
      this.bearbeitet.set({ ...neu, mannschaft: t.mannschaft });
      await this.laden();
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  /** "Ist der Schütze höher gemeldet?" Leer = nein. Ein Wechsel der Klasse löscht den Startplatz. */
  protected async hoehermelden(t: TeilnehmerZeile, altersklasse: string): Promise<void> {
    try {
      const neu = await firstValueFrom(this.api.hoehermeldung(this.turnier(), t.id, altersklasse || null));
      this.bearbeitet.set({ ...neu, mannschaft: t.mannschaft });
      await this.laden();
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected async loeschen(t: TeilnehmerZeile): Promise<void> {
    const ergebnisse = 'Eingegebene Ergebnisse werden mitgelöscht.';
    if (!confirm(`Soll ${t.vorname} ${t.nachname} aus dem Turnier gelöscht werden? ${ergebnisse} Im Schützenstamm bleibt der Schütze erhalten.`)) return;
    try {
      await firstValueFrom(this.api.loeschen(this.turnier(), t.id));
      this.bearbeitet.set(null);
      await this.laden();
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected wert(ev: Event): string {
    return (ev.target as HTMLInputElement).value;
  }
}
