import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import {
  RekordAenderung,
  RekordApi,
  RekordAuswahl,
  RekordEintrag,
  RekordFilter,
  RekordRegelwerk,
  RekordVorgabe,
  RekordVorschau,
  RekordZeile,
} from '../api/rekord-api';
import { fehlertext } from '../api/turnier-api';
import { KiApi, KiStatus } from '../api/ki-api';
import { KI_STATUS_FEHLT, frischerStatus, kiGesperrt, zustimmungsfrage } from '../shared/ki';
import { Info } from '../wizard/shared/info';
import { alsEintrag, filterParameter, geschlechter, LEERER_FILTER, neuerEintrag, regelwerkWechseln, tag, vorschauText } from './rekorde-logik';
import { HilfeKnopf } from '../hilfe/hilfe-knopf';

/**
 * Stammdaten-Seite „Rekorde“ (07 Aufgabe F1). Rekorde gehören zu keinem Turnier. Liste mit Filter, Eintragen und
 * Ändern von Hand, Einlesen aus CSV oder Excel mit Vorschau. Abgelöste Rekorde bleiben und lassen sich einblenden.
 */
@Component({
  selector: 'app-rekorde-seite',
  imports: [HilfeKnopf, RouterLink, Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './rekorde-seite.html',
})
export class RekordeSeite {
  private readonly api = inject(RekordApi);
  private readonly ki = inject(KiApi);
  private readonly kiStatus = signal<KiStatus | null>(null);
  /** Warum die KI nicht hilft, null = sie hilft (07 I1). */
  protected readonly kiGesperrt = computed(() => kiGesperrt(this.kiStatus()));
  protected readonly liest = signal(false);

  protected readonly auswahl = signal<RekordAuswahl | null>(null);
  protected readonly rekorde = signal<RekordZeile[] | null>(null);
  protected readonly filter = signal<RekordFilter>({ ...LEERER_FILTER });
  protected readonly fehler = signal<string | null>(null);
  protected readonly meldung = signal<string | null>(null);

  /** Rekord in Bearbeitung, id null = neu. */
  protected readonly bearbeitung = signal<{ id: number | null; e: RekordEintrag } | null>(null);
  private letzter: RekordEintrag | null = null;

  protected readonly einlesen = signal(false);
  protected readonly vorgabe = signal<RekordVorgabe>({ regelwerk: 'DSB', ebene: 'LAND', gebiet: '', runde: '', distanzen: null });
  protected readonly vorschau = signal<RekordVorschau | null>(null);
  /** Je Zeile der Vorschau: übernehmen ja oder nein. */
  protected readonly gewaehlt = signal<boolean[]>([]);
  private datei: File | null = null;

  protected readonly tag = tag;
  protected readonly vorschauText = vorschauText;

  /** Regelwerk des Filters, für Runde, Bogen und Altersklasse. */
  protected readonly filterRegelwerk = computed(() => this.regelwerk(this.filter().regelwerk));
  protected readonly formRegelwerk = computed(() => this.regelwerk(this.bearbeitung()?.e.regelwerk ?? ''));
  protected readonly vorgabeRegelwerk = computed(() => this.regelwerk(this.vorgabe().regelwerk));
  protected readonly formGeschlechter = computed(() => {
    const b = this.bearbeitung();
    const alter = this.formRegelwerk()?.altersgruppen.find((a) => a.schluessel === b?.e.altersgruppe);
    return geschlechter(alter, !!b?.e.mannschaft);
  });
  protected readonly formMitGebiet = computed(() => {
    const e = this.bearbeitung()?.e;
    return this.auswahl()?.ebenen.find((x) => x.schluessel === e?.ebene)?.mitGebiet ?? false;
  });
  protected readonly anzahlGewaehlt = computed(() => this.gewaehlt().filter((x) => x).length);

  constructor() {
    void this.start();
    void firstValueFrom(this.ki.status()).then((s) => this.kiStatus.set(s), () => this.kiStatus.set(KI_STATUS_FEHLT));
  }

  private regelwerk(schluessel: string): RekordRegelwerk | undefined {
    return this.auswahl()?.regelwerke.find((r) => r.schluessel === schluessel);
  }

  private async start(): Promise<void> {
    try {
      this.auswahl.set(await firstValueFrom(this.api.auswahl()));
      await this.laden();
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  private async laden(): Promise<void> {
    try {
      this.rekorde.set(await firstValueFrom(this.api.liste(filterParameter(this.filter()))));
      this.fehler.set(null);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected readonly aenderungen = signal<RekordAenderung[] | null>(null);

  protected zeitpunkt(iso: string): string {
    return new Date(iso).toLocaleString('de-DE', { dateStyle: 'medium', timeStyle: 'short' });
  }

  /** Wird beim Aufklappen geladen, so ist die Liste immer aktuell. */
  protected async aenderungenZeigen(offen: boolean): Promise<void> {
    if (!offen) return;
    try {
      this.aenderungen.set(await firstValueFrom(this.api.aenderungen()));
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected async filtern(neu: Partial<RekordFilter>): Promise<void> {
    const f = { ...this.filter(), ...neu };
    // Ein anderes Regelwerk hat andere Runden und Klassen
    if (neu.regelwerk !== undefined) Object.assign(f, { runde: '', bogenklasse: '', altersgruppe: '' });
    this.filter.set(f);
    await this.laden();
  }

  // ---------------------------------------------------------------- Eintragen und Ändern

  protected neu(): void {
    const a = this.auswahl();
    if (!a) return;
    this.einlesen.set(false);
    this.meldung.set(null);
    this.bearbeitung.set({ id: null, e: neuerEintrag(a, this.letzter) });
  }

  protected aendern(z: RekordZeile): void {
    this.einlesen.set(false);
    this.meldung.set(null);
    this.bearbeitung.set({ id: z.id, e: alsEintrag(z) });
  }

  protected setze(neu: Partial<RekordEintrag>): void {
    const b = this.bearbeitung();
    const a = this.auswahl();
    if (!b || !a) return;
    let e = { ...b.e, ...neu };
    if (neu.regelwerk !== undefined) e = regelwerkWechseln(b.e, a, neu.regelwerk);
    // Gemischt nur, wo es angeboten wird
    if (!geschlechter(this.regelwerk(e.regelwerk)?.altersgruppen.find((x) => x.schluessel === e.altersgruppe), e.mannschaft)
      .some((g) => g.wert === e.geschlecht)) {
      e = { ...e, geschlecht: 'MAENNLICH' };
    }
    this.bearbeitung.set({ ...b, e });
  }

  protected text(ev: Event): string {
    return (ev.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected zahl(ev: Event): number | null {
    const w = (ev.target as HTMLInputElement).value.trim();
    return w === '' ? null : Number(w);
  }

  protected async speichern(): Promise<void> {
    const b = this.bearbeitung();
    if (!b) return;
    try {
      const z = b.id === null
        ? await firstValueFrom(this.api.anlegen(b.e))
        : await firstValueFrom(this.api.aendern(b.id, b.e));
      this.letzter = b.e;
      this.bearbeitung.set(null);
      this.meldung.set(`${z.ebeneName} ${z.klasseName} mit ${z.ringe} Ringen ist gespeichert.`);
      await this.laden();
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected async loeschen(z: RekordZeile): Promise<void> {
    const vorgaenger = z.abgeloestDurch === null ? ' Ein Rekord, den er abgelöst hat, gilt danach wieder.' : '';
    if (!confirm(`Soll der ${z.ebeneName} ${z.klasseName} von ${z.inhaber} (${z.ringe}) gelöscht werden?${vorgaenger}`)) return;
    try {
      await firstValueFrom(this.api.loeschen(z.id));
      await this.laden();
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  // ---------------------------------------------------------------- Einlesen

  protected einlesenOeffnen(): void {
    this.bearbeitung.set(null);
    this.meldung.set(null);
    const rw = this.vorgabeRegelwerk() ?? this.auswahl()?.regelwerke[0];
    this.vorgabe.update((v) => ({ ...v, runde: v.runde || rw?.runden[0]?.schluessel || '' }));
    this.einlesen.set(true);
  }

  protected vorgabeSetzen(neu: Partial<RekordVorgabe>): void {
    let v = { ...this.vorgabe(), ...neu };
    if (neu.regelwerk !== undefined) v = { ...v, runde: this.regelwerk(neu.regelwerk)?.runden[0]?.schluessel ?? '' };
    this.vorgabe.set(v);
    this.vorschau.set(null);
  }

  protected async dateiGewaehlt(ev: Event): Promise<void> {
    const input = ev.target as HTMLInputElement;
    this.datei = input.files?.[0] ?? null;
    input.value = '';
    if (this.datei) await this.lesen({});
  }

  protected async spalteWaehlen(spalte: string, wert: string): Promise<void> {
    const v = this.vorschau();
    if (!v) return;
    const spalten = { ...v.spalten };
    if (wert === '') delete spalten[spalte];
    else spalten[spalte] = Number(wert);
    await this.lesen(spalten);
  }

  private async lesen(spalten: Record<string, number>): Promise<void> {
    if (!this.datei) return;
    try {
      const v = await firstValueFrom(this.api.vorschau(this.datei, this.vorgabe(), spalten));
      this.vorschau.set(v);
      this.gewaehlt.set(v.zeilen.map((z) => !!z.eintrag && !z.vorhanden));
      this.fehler.set(null);
    } catch (e) {
      this.vorschau.set(null);
      this.fehler.set(fehlertext(e));
    }
  }

  /**
   * PDF einer Rekordliste mit der KI lesen (07 I2). Die Liste enthält Namen, darum erst fragen. Die gelesenen Zeilen
   * bleiben als CSV, so lassen sich Spalten neu wählen, ohne die KI noch einmal zu fragen.
   */
  protected async kiGewaehlt(ev: Event): Promise<void> {
    const input = ev.target as HTMLInputElement;
    const datei = input.files?.[0];
    input.value = '';
    if (!datei) return;
    const st = await frischerStatus(this.ki, this.kiStatus);
    if (!confirm(zustimmungsfrage('Namen der Rekordhalter', st))) return;
    this.liest.set(true);
    try {
      const g = await firstValueFrom(this.ki.rekorde(datei, this.vorgabe(), st?.anbieter));
      this.datei = new File([g.csv], 'ki-rekordliste.csv', { type: 'text/csv' });
      this.vorschau.set(g.vorschau);
      this.gewaehlt.set(g.vorschau.zeilen.map((z) => !!z.eintrag && !z.vorhanden));
      this.fehler.set(null);
    } catch (e) {
      this.vorschau.set(null);
      this.fehler.set(fehlertext(e));
    } finally {
      this.liest.set(false);
    }
  }

  protected waehlen(i: number, an: boolean): void {
    const g = [...this.gewaehlt()];
    g[i] = an;
    this.gewaehlt.set(g);
  }

  protected async uebernehmen(): Promise<void> {
    const v = this.vorschau();
    if (!v) return;
    const eintraege = v.zeilen.filter((z, i) => this.gewaehlt()[i] && z.eintrag).map((z) => z.eintrag as RekordEintrag);
    try {
      const r = await firstValueFrom(this.api.uebernehmen(eintraege));
      this.vorschau.set(null);
      this.einlesen.set(false);
      this.meldung.set(`${r.neu} Rekorde übernommen.${r.vorhanden ? ` ${r.vorhanden} standen schon im Stamm.` : ''}`);
      this.auswahl.set(await firstValueFrom(this.api.auswahl()));
      await this.laden();
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }
}
