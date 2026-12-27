import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Dateiart, ExportApi, ExportEintrag, ExportSpalte, ExportUebersicht, ExportVorlage, ExportVorschau, Zeilenart, exportDatei } from '../../api/export-api';
import { fehlertext } from '../../api/turnier-api';
import { istNameVergeben } from '../../api/vorlage-api';
import { Info } from '../shared/info';
import { WizardRahmen } from '../shared/wizard-rahmen';
import { DATUMSFORMATE, beschreibung, feldGewechselt, festeSpalte, leereVorlage, mitBeispiel, nochLeer, spalteAus, spaltenFehler, verschoben } from './export-logik';
import { HilfeKnopf } from '../../hilfe/hilfe-knopf';

const FRAGEN: Record<number, string> = {
  1: 'Wofür soll jede Zeile der Datei stehen?',
  2: 'Wie sieht die Datei aus?',
  3: 'Welche Spalten soll die Datei haben?',
  4: 'Sieht die Datei so richtig aus?',
  5: 'Unter welchem Namen speichern?',
};

/** Export-Wizard (14 M12, 02_Wizards): einmal Spalten festlegen, danach ist der Export ein Klick. */
@Component({
  selector: 'app-export-seite',
  imports: [HilfeKnopf, RouterLink, Info, WizardRahmen],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './export-seite.html',
  styleUrl: './export-seite.css',
})
export class ExportSeite implements OnInit {
  private readonly api = inject(ExportApi);

  readonly id = input.required<string>();
  protected readonly turnier = computed(() => Number(this.id()));

  protected readonly u = signal<ExportUebersicht | null>(null);
  protected readonly fehler = signal<string[]>([]);
  protected readonly meldung = signal<string | null>(null);

  /** null: Liste der Vorlagen, sonst läuft der Assistent. */
  protected readonly v = signal<ExportVorlage | null>(null);
  protected readonly schritt = signal(1);
  protected readonly schritte = signal<number[]>([1, 2, 3, 4, 5]);
  protected readonly vorschau = signal<ExportVorschau | null>(null);
  protected readonly ohneFeld = signal<string[]>([]);
  protected readonly beschaeftigt = signal(false);

  protected readonly frage = computed(() => FRAGEN[this.schritt()]);
  protected readonly felder = computed(() => {
    const v = this.v();
    return v ? (this.u()?.felder[v.zeilen] ?? []) : [];
  });
  /** Spalten aus der Beispieldatei, die noch keinen Inhalt haben. */
  protected readonly leer = computed(() => nochLeer(this.v()?.spalten ?? [], this.ohneFeld()));
  protected readonly formate = DATUMSFORMATE;
  protected readonly beschreibung = beschreibung;

  async ngOnInit(): Promise<void> {
    await this.laden();
  }

  private async laden(): Promise<void> {
    try {
      this.u.set(await firstValueFrom(this.api.uebersicht()));
    } catch (e) {
      this.fehler.set([fehlertext(e)]);
    }
  }

  protected link(e: ExportEintrag, art: Dateiart): string {
    return exportDatei(this.turnier(), e.schluessel, art);
  }

  // ---------------------------------------------------------------- Liste

  protected neu(): void {
    this.beginnen(leereVorlage('EINZEL'), 1);
  }

  /** Eigene Vorlagen behalten ihren Namen, aus einer mitgelieferten wird eine neue. */
  protected bearbeiten(e: ExportEintrag): void {
    this.beginnen({ ...e.vorlage, name: e.mitgeliefert ? '' : e.vorlage.name }, 2);
  }

  private beginnen(v: ExportVorlage, schritt: number): void {
    this.v.set(v);
    this.schritte.set([1, 2, 3, 4, 5].filter((n) => n >= schritt));
    this.schritt.set(schritt);
    this.vorschau.set(null);
    this.ohneFeld.set([]);
    this.fehler.set([]);
    this.meldung.set(null);
  }

  protected async loeschen(e: ExportEintrag): Promise<void> {
    if (!confirm(`Soll die Vorlage „${e.vorlage.name}“ gelöscht werden?`)) return;
    this.fehler.set([]);
    try {
      await firstValueFrom(this.api.loeschen(e.schluessel));
      this.meldung.set(`Die Vorlage „${e.vorlage.name}“ ist gelöscht.`);
      await this.laden();
    } catch (err) {
      this.fehler.set([fehlertext(err)]);
    }
  }

  // ---------------------------------------------------------------- Assistent

  protected setzen(teil: Partial<ExportVorlage>): void {
    this.v.update((v) => (v ? { ...v, ...teil } : v));
  }

  /** Andere Zeilen heißt andere Felder, die alten Spalten passen dann nicht mehr. */
  protected zeilenart(z: Zeilenart): void {
    if (this.v()?.zeilen !== z) this.setzen({ zeilen: z, spalten: [] });
  }

  protected wert(ev: Event): string {
    return (ev.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected hinzufuegen(auswahl: HTMLSelectElement): void {
    const f = this.felder().find((x) => x.schluessel === auswahl.value);
    this.spalten((s) => [...s, f ? spalteAus(f) : festeSpalte()]);
  }

  protected alle(): void {
    this.setzen({ spalten: this.felder().map(spalteAus) });
  }

  protected schieben(i: number, um: -1 | 1): void {
    this.spalten((s) => verschoben(s, i, um));
  }

  protected entfernen(i: number): void {
    this.spalten((s) => s.filter((_, n) => n !== i));
  }

  protected spalte(i: number, teil: Partial<ExportSpalte>): void {
    this.spalten((s) => s.map((x, n) => (n === i ? { ...x, ...teil } : x)));
  }

  protected feld(i: number, schluessel: string): void {
    this.spalten((s) => s.map((x, n) => (n === i ? feldGewechselt(x, schluessel, this.felder()) : x)));
  }

  protected istDatum(s: ExportSpalte): boolean {
    return !!this.felder().find((f) => f.schluessel === s.feld)?.datum;
  }

  private spalten(aendern: (s: ExportSpalte[]) => ExportSpalte[]): void {
    this.v.update((v) => (v ? { ...v, spalten: aendern(v.spalten) } : v));
  }

  protected async beispiel(ev: Event): Promise<void> {
    const feld = ev.target as HTMLInputElement;
    const datei = feld.files?.[0];
    const v = this.v();
    if (!datei || !v) return;
    this.fehler.set([]);
    try {
      const b = await firstValueFrom(this.api.beispiel(datei, v.zeilen));
      this.v.set(mitBeispiel(v, b));
      this.ohneFeld.set(b.ohneFeld);
    } catch (e) {
      this.fehler.set([fehlertext(e)]);
    }
    feld.value = '';
  }

  protected zurueck(): void {
    this.fehler.set([]);
    this.schritt.update((n) => n - 1);
  }

  protected async weiter(): Promise<void> {
    const v = this.v();
    if (!v || this.beschaeftigt()) return;
    this.fehler.set([]);
    this.beschaeftigt.set(true);
    try {
      if (this.schritt() === 3) {
        const f = spaltenFehler(v);
        if (f.length) {
          this.fehler.set(f);
          return;
        }
        this.vorschau.set(await firstValueFrom(this.api.vorschau(this.turnier(), v)));
      }
      if (this.schritt() === 5) await this.speichern(v);
      else this.schritt.update((n) => n + 1);
    } catch (e) {
      if (!istNameVergeben(e)) this.fehler.set([fehlertext(e)]);
    } finally {
      this.beschaeftigt.set(false);
    }
  }

  /** Gibt es den Namen schon, fragt die Seite und versucht es mit Ersetzen noch einmal. */
  private async speichern(v: ExportVorlage): Promise<void> {
    let e: ExportEintrag;
    try {
      e = await firstValueFrom(this.api.speichern(v, false));
    } catch (err) {
      if (!istNameVergeben(err) || !confirm(fehlertext(err))) throw err;
      e = await firstValueFrom(this.api.speichern(v, true));
    }
    this.v.set(null);
    this.meldung.set(`Die Vorlage „${e.vorlage.name}“ ist gespeichert. Jetzt lässt sich die Datei herunterladen.`);
    await this.laden();
  }

  protected verlassen(): void {
    this.fehler.set([]);
    this.v.set(null);
  }
}
