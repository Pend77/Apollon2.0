import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal, viewChild } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom, Observable } from 'rxjs';
import { Finalzeit, FinaleApi, KlassenFinale, MatchDaten, Seite, ZettelDaten } from '../../api/finale-api';
import { MatchPfeileEingabe } from '../../eingabe/finale/match-pfeile';
import { dritter, platzDreiOhneGegner, seitenname, wirdGeschossen } from '../../finale/ohne-gegner';
import { fehlertext } from '../../api/turnier-api';
import { Info } from '../shared/info';
import { gemerkteAdresse } from '../../shared/qr-adresse';
import { HilfeKnopf } from '../../hilfe/hilfe-knopf';

interface Bearbeitung {
  klasse: KlassenFinale;
  match: MatchDaten;
  a: string[];
  b: string[];
  /** Teams: Pfeile im Stechen je Mitglied. */
  stechenA: string[];
  stechenB: string[];
}

const PAPIER = 'apollon.finalzettel.papier';

/** Dialog „Zettel erfassen“ (07 D3). */
interface Zettelbearbeitung {
  klasse: KlassenFinale;
  match: MatchDaten;
  daten: ZettelDaten;
  a: boolean;
  b: boolean;
  schreiber: boolean;
  /** „Gegner nicht angetreten“: erst fragen, wer fehlt, dann zur Sicherheit nachfragen. */
  abwesend?: 'WER' | Seite;
}

/** Wizard 7 "Finale" (docs/02_Wizards.md W7). Ersetzt das separate Final Apollon. */
@Component({
  selector: 'app-finale-seite',
  imports: [HilfeKnopf, RouterLink, Info, MatchPfeileEingabe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './finale-seite.html',
})
export class FinaleSeite {
  private readonly api = inject(FinaleApi);

  readonly id = input.required<string>();
  protected readonly turnier = computed(() => Number(this.id()));
  protected readonly klassen = signal<KlassenFinale[] | null>(null);
  private readonly zeiten = signal<Finalzeit[]>([]);
  protected readonly fehler = signal<string | null>(null);
  protected readonly dialogFehler = signal<string | null>(null);
  protected readonly bearbeitung = signal<Bearbeitung | null>(null);
  /** Ergebnisse der Finals nur auf Papier: dann zwei Zettel je Match (07 D2, WA Book 3, 12.1.1). */
  protected readonly nurPapier = signal(localStorage.getItem(PAPIER) === '1');
  protected readonly zettel = signal<Zettelbearbeitung | null>(null);
  private readonly zettelEingabe = viewChild(MatchPfeileEingabe);

  protected readonly platzDreiOhneGegner = platzDreiOhneGegner;
  protected readonly seitenname = seitenname;
  protected readonly dritter = dritter;

  /** Runden, für die es Finalzettel gibt. Wo niemand schießt, wird nichts gedruckt. */
  protected zettelRunden(k: KlassenFinale): KlassenFinale['runden'] {
    return k.runden.filter((r) => r.matches.some(wirdGeschossen));
  }

  /** Eindeutig je Klasse und Wettbewerb. */
  protected schluessel(k: KlassenFinale): string {
    return `${k.nummer}|${k.wettbewerb}`;
  }

  constructor() {
    effect(() => {
      this.turnier();
      void this.ausfuehren(this.api.uebersicht(this.turnier()));
      void this.zeitenLaden(this.api.uhrzeiten(this.turnier()));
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

  protected uhrzeiten(k: KlassenFinale): Finalzeit['zeiten'] {
    return this.zeiten().find((z) => z.nummer === k.nummer && z.wettbewerb === k.wettbewerb)?.zeiten ?? [];
  }

  protected async uhrzeitSetzen(k: KlassenFinale, runde: number, uhrzeit: string): Promise<void> {
    await this.zeitenLaden(this.api.uhrzeit(this.turnier(), k.nummer, k.wettbewerb, runde, uhrzeit || null));
  }

  private async zeitenLaden(aufruf: Observable<Finalzeit[]>): Promise<void> {
    try {
      this.zeiten.set(await firstValueFrom(aufruf));
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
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

  protected papierSetzen(ja: boolean): void {
    this.nurPapier.set(ja);
    localStorage.setItem(PAPIER, ja ? '1' : '0');
  }

  /**
   * Finalzettel als PDF aus dem Server (07 D2), ein Blatt je Match.
   * @param runde eine Runde (0 = um Platz 3), ohne Angabe alle Runden
   */
  protected zettelLink(k: KlassenFinale, runde?: number): string {
    const p = new URLSearchParams({ klasse: String(k.nummer), wettbewerb: k.wettbewerb });
    if (runde !== undefined) p.set('runde', String(runde));
    if (this.nurPapier()) p.set('papier', 'true');
    // QR-Codes auf dem Zettel (07 D5): dieselbe Adresse wie in W4, sonst wählt der Server
    const adresse = gemerkteAdresse();
    if (adresse) p.set('adresse', adresse);
    return `/api/turnier/${this.turnier()}/pdf/FINALZETTEL?${p}`;
  }

  protected stand(k: KlassenFinale, m: MatchDaten): string {
    if (!m.passenA.length) return '';
    return k.satzsystem ? `${m.punkteA} : ${m.punkteB} Satzpunkte` : `${m.punkteA} : ${m.punkteB} Ringe`;
  }

  // ---- Zettel eines Matches (07 D3)

  protected async zettelOeffnen(k: KlassenFinale, m: MatchDaten): Promise<void> {
    if (!m.bereit) return;
    this.dialogFehler.set(null);
    try {
      const daten = await firstValueFrom(this.api.zettel(this.turnier(), m.id));
      this.zettel.set({ klasse: k, match: m, daten, a: daten.unterschriftA, b: daten.unterschriftB, schreiber: daten.unterschriftSchreiber });
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  /** Nach jeder Änderung am Zettel die Übersicht neu laden, damit Status und Baum stimmen. */
  private async zettelAktualisieren(daten: ZettelDaten): Promise<void> {
    const z = this.zettel();
    await this.ausfuehren(this.api.uebersicht(this.turnier()));
    const match = this.klassen()?.flatMap((k) => k.runden).flatMap((r) => r.matches).find((m) => m.id === daten.eingabe.id);
    if (z) this.zettel.set({ ...z, match: match ?? z.match, daten, a: daten.unterschriftA, b: daten.unterschriftB, schreiber: daten.unterschriftSchreiber });
    this.dialogFehler.set(null);
  }

  private async zettelAufruf(aufruf: Observable<ZettelDaten>): Promise<void> {
    try {
      await this.zettelAktualisieren(await firstValueFrom(aufruf));
    } catch (e) {
      this.dialogFehler.set(fehlertext(e));
    }
  }

  protected async zettelSpeichern(): Promise<void> {
    const z = this.zettel();
    const stand = this.zettelEingabe()?.stand();
    if (!z || !stand) return;
    await this.zettelAufruf(this.api.zettelSpeichern(this.turnier(), z.match.id, stand, z.daten.eingabe.version));
  }

  protected unterschriftSetzen(feld: 'a' | 'b' | 'schreiber', ja: boolean): void {
    const z = this.zettel();
    if (z) this.zettel.set({ ...z, [feld]: ja });
  }

  protected async unterschriftenSpeichern(): Promise<void> {
    const z = this.zettel();
    if (z) await this.zettelAufruf(this.api.unterschriften(this.turnier(), z.match.id, z.a, z.b, z.schreiber));
  }

  protected async neuErfassen(): Promise<void> {
    const z = this.zettel();
    if (z) await this.zettelAufruf(this.api.neuErfassen(this.turnier(), z.match.id));
  }

  protected async beanstanden(ja: boolean): Promise<void> {
    const z = this.zettel();
    if (z) await this.zettelAufruf(this.api.beanstanden(this.turnier(), z.match.id, ja));
  }

  /** Strittiges Match: Wer kommt weiter? Der Server fragt nach der Begründung. */
  protected async siegerEntscheiden(sieger: Seite): Promise<void> {
    const z = this.zettel();
    if (!z) return;
    try {
      this.klassen.set(await firstValueFrom(this.api.siegerEntscheiden(this.turnier(), z.match.id, sieger)));
      this.zettel.set(null);
    } catch (e) {
      this.dialogFehler.set(fehlertext(e));
    }
  }

  // ---- Gegner nicht angetreten (World Archery Book 3, 11.4.2, 04 Nr. 88)

  protected abwesendSetzen(abwesend: 'WER' | Seite | undefined): void {
    const z = this.zettel();
    this.dialogFehler.set(null);
    if (z) this.zettel.set({ ...z, abwesend });
  }

  /** Name der Seite, die fehlt, oder ihres Gegners. */
  protected wer(m: MatchDaten, s: Seite, gegner = false): string {
    return ((s === 'A') !== gegner ? m.a : m.b)?.name ?? '';
  }

  protected async nichtAngetreten(abwesend: Seite | null): Promise<void> {
    const z = this.zettel();
    if (!z) return;
    try {
      this.klassen.set(await firstValueFrom(abwesend
        ? this.api.nichtAngetreten(this.turnier(), z.match, abwesend)
        : this.api.nichtAngetretenZuruecknehmen(this.turnier(), z.match)));
      this.zettel.set(null);
    } catch (e) {
      this.dialogFehler.set(fehlertext(e));
    }
  }

  /** Vom Zettel-Dialog zu „Nur Summen“. */
  protected nurSummen(): void {
    const z = this.zettel();
    if (!z) return;
    this.zettel.set(null);
    this.oeffnen(z.klasse, z.match);
  }

  /** Vorläufig: noch kein unterschriebener Zettel. */
  protected vorlaeufig(m: MatchDaten): boolean {
    return m.zettel === 'LAEUFT' || m.zettel === 'VORLAEUFIG' || m.zettel === 'ZETTEL_ERFASST';
  }
}
