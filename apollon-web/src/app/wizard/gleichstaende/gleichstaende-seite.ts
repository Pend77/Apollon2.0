import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom, Observable } from 'rxjs';
import { AuswertungApi, Beteiligter, GleichstandUebersicht, KlassenStand } from '../../api/auswertung-api';
import { fehlertext } from '../../api/turnier-api';
import { Info } from '../shared/info';
import { MixedTeams } from '../shared/mixed-teams';
import { HilfeKnopf } from '../../hilfe/hilfe-knopf';

/** Wizard 6 "Gleichstände klären" (docs/02_Wizards.md W6). */
@Component({
  selector: 'app-gleichstaende-seite',
  imports: [HilfeKnopf, RouterLink, Info, MixedTeams],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './gleichstaende-seite.html',
})
export class GleichstaendeSeite {
  private readonly api = inject(AuswertungApi);

  readonly id = input.required<string>();
  protected readonly turnier = computed(() => Number(this.id()));
  protected readonly u = signal<GleichstandUebersicht | null>(null);
  protected readonly fehler = signal<string | null>(null);
  /** Wer im Stechen weiterkommt, je Klasse (IDs). */
  protected readonly weiter = signal<Record<string, number[]>>({});
  /** Klasse, deren Stechzettel gerade gedruckt wird. */
  protected readonly druck = signal<string | null>(null);

  /** Eindeutig je Klasse und Wettbewerb (Einzel, Mannschaft, Mixed). */
  protected schluessel(k: KlassenStand): string {
    return `${k.nummer}|${k.wettbewerb}`;
  }

  /** "Schützen" beim Einzel, sonst "Mannschaften". */
  protected wer(k: KlassenStand): string {
    return k.wettbewerb === 'EINZEL' ? 'Schützen' : 'Mannschaften';
  }

  protected readonly offeneKlassen = computed(() =>
    (this.u()?.klassen ?? []).filter((k) => k.vollstaendig && (k.groesseFrage || k.faelle.some((f) => !f.erledigt))).length);

  /** Erlaubte Größen des Finalfelds (SpO 6.1). */
  protected readonly groessen = computed(() => this.u()?.finalgroessen ?? [4, 8, 16, 32]);

  protected async groesseWaehlen(k: KlassenStand, wert: string): Promise<void> {
    const groesse = wert === '' ? null : Number(wert);
    await this.ausfuehren(this.api.finalgroesse(this.turnier(), k.nummer, groesse));
  }

  /** Einspruchsfrist ändern, leer = Frist des Regelwerks (04_Offene_Fragen Nr. 39). */
  protected async fristSetzen(wert: string): Promise<void> {
    const minuten = wert === '' ? null : Number(wert);
    await this.ausfuehren(this.api.aushangfrist(this.turnier(), minuten));
  }

  protected wert(e: Event): string {
    return (e.target as HTMLSelectElement).value;
  }

  constructor() {
    effect(() => {
      this.turnier();
      void this.ausfuehren(this.api.gleichstaende(this.turnier()));
    });
  }

  protected async neuLaden(): Promise<void> {
    await this.ausfuehren(this.api.gleichstaende(this.turnier()));
  }

  private async ausfuehren(aufruf: Observable<GleichstandUebersicht>): Promise<void> {
    try {
      this.u.set(await firstValueFrom(aufruf));
      this.fehler.set(null);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected gewaehlt(k: KlassenStand, b: Beteiligter): boolean {
    return (this.weiter()[this.schluessel(k)] ?? []).includes(b.id);
  }

  protected anzahlGewaehlt(k: KlassenStand): number {
    return (this.weiter()[this.schluessel(k)] ?? []).length;
  }

  protected antippen(k: KlassenStand, b: Beteiligter): void {
    const bisher = this.weiter()[this.schluessel(k)] ?? [];
    const neu = bisher.includes(b.id) ? bisher.filter((x) => x !== b.id) : [...bisher, b.id];
    this.weiter.set({ ...this.weiter(), [this.schluessel(k)]: neu });
  }

  protected async stechenSpeichern(k: KlassenStand): Promise<void> {
    await this.ausfuehren(this.api.stechen(this.turnier(), k.nummer, this.weiter()[this.schluessel(k)] ?? [], k.wettbewerb));
    this.weiter.set({ ...this.weiter(), [this.schluessel(k)]: [] });
  }

  /** K.O.-Runde: angetippte Reihenfolge je Klasse und Fall, der Beste zuerst. */
  private readonly ko = signal<Record<string, number[]>>({});

  protected koReihe(k: KlassenStand, fall: number): number[] {
    return this.ko()[this.schluessel(k) + '/' + fall] ?? [];
  }

  /** Platz in der angetippten Reihenfolge, 0 = noch nicht angetippt. */
  protected koPlatz(k: KlassenStand, fall: number, b: Beteiligter): number {
    return this.koReihe(k, fall).indexOf(b.id) + 1;
  }

  protected koAntippen(k: KlassenStand, fall: number, b: Beteiligter): void {
    const reihe = this.koReihe(k, fall);
    const neu = reihe.includes(b.id) ? reihe.filter((x) => x !== b.id) : [...reihe, b.id];
    this.ko.set({ ...this.ko(), [this.schluessel(k) + '/' + fall]: neu });
  }

  protected koZuruecksetzen(k: KlassenStand, fall: number): void {
    this.ko.set({ ...this.ko(), [this.schluessel(k) + '/' + fall]: [] });
  }

  protected async koSpeichern(k: KlassenStand, fall: number): Promise<void> {
    await this.ausfuehren(this.api.koRunde(this.turnier(), k.nummer, this.koReihe(k, fall)));
    this.koZuruecksetzen(k, fall);
  }

  /** "Müller vor Meier" nach dem Ergebnis der K.O.-Runde. */
  protected koErgebnis(beteiligte: Beteiligter[]): string {
    return [...beteiligte].sort((a, b) => b.stechen - a.stechen).map((b) => b.name).join(' vor ');
  }

  /** "20 Treffer, 8 X, 12 5er" mit allen Zählern des Regelwerks. */
  protected zaehlerText(b: Beteiligter): string {
    const u = this.u();
    if (!u) return '';
    const teile = [`${b.zaehler1} ${u.zaehler1}`, `${b.zaehler2} ${u.zaehler2}`];
    if (u.zaehler3) teile.push(`${b.zaehler3} ${u.zaehler3}`);
    return teile.join(', ');
  }

  protected async losen(k: KlassenStand, wiederholen: boolean): Promise<void> {
    if (wiederholen && !confirm('Die Auslosung darf nur einmal wiederholt werden, zum Beispiel wenn beim ersten Mal etwas schiefging. Wirklich neu losen?')) return;
    await this.ausfuehren(this.api.losen(this.turnier(), k.nummer, wiederholen, k.wettbewerb));
  }

  protected async mixed(): Promise<void> {
    if (this.u()?.mixedGebildet && !confirm('Die automatisch gebildeten Mixed-Teams werden ersetzt. Weiter?')) return;
    await this.ausfuehren(this.api.mixed(this.turnier()));
  }

  protected async vereinsmannschaften(): Promise<void> {
    if (this.u()?.vereinsmannschaftenGebildet && !confirm('Die bisher automatisch gebildeten Vereinsmannschaften werden ersetzt. Weiter?')) return;
    await this.ausfuehren(this.api.vereinsmannschaften(this.turnier()));
  }

  protected drucken(k: KlassenStand): void {
    this.druck.set(this.schluessel(k));
    setTimeout(() => {
      window.print();
      this.druck.set(null);
    });
  }

  /** Ergebnis des Stechens: wer weiterkommt (Stechwert 2, siehe Gleichstandspruefung.WEITER). */
  protected geklaert(liste: Beteiligter[]): string {
    return this.namen(liste.filter((b) => b.stechen === 2));
  }

  protected namen(liste: Beteiligter[]): string {
    return liste.map((b) => b.name).join(', ');
  }
}
