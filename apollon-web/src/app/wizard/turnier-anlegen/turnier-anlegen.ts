import { ChangeDetectionStrategy, Component, computed, effect, inject, input, OnInit, signal } from '@angular/core';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import {
  AenderungsErgebnis, Angabe, Ebene, EbeneWahl, Einstellungen, fehlertext, RegelVorschlag, Regelwerk, RegelwerkWahl, RekordWahl, SportjahrVorschlag, TurnierApi, TypVorschlag, PlatzAntwort,
} from '../../api/turnier-api';
import { Info } from '../shared/info';
import { Mannschaftsgruppen } from './mannschaftsgruppen';
import { RekordApi, RekordAuswahl } from '../../api/rekord-api';
import { Vorbelegung, VorlageApi, VorlageQuellen } from '../../api/vorlage-api';
import { Logo, LogoApi, logoBild } from '../../api/logo-api';
import { WizardRahmen } from '../shared/wizard-rahmen';
import { KiApi, KiStatus } from '../../api/ki-api';
import { KI_STATUS_FEHLT, frischerStatus, kiGesperrt, zustimmungsfrage } from '../../shared/ki';
import {
  anfrage,
  anzahl,
  datumSetzen,
  durchgaengeSetzen,
  Entwurf,
  entwurfAusTurnier,
  entwurfLaden,
  entwurfMerken,
  entwurfVerwerfen,
  fehlerImSchritt,
  klassenSchluessel,
  alleMitFinale,
  finalVorauswahl,
  klassenSetzen,
  KlassenWahl,
  meldungenBekannt,
  platzAnfrage,
  plaetzeSetzen,
  plaetzeText,
  namensvorschlag,
  naechsterSchritt,
  nurMannschaft,
  neuerEntwurf,
  regelwerkWaehlen,
  rekordebeneSetzen,
  rekordebeneWaehlen,
  SCHRITTE,
  sichtbareSchritte,
  sperrenSetzen,
  typWaehlen,
  vorherigerSchritt,
  vorbelegungUebernehmen,
} from './entwurf';

/** Kurze Erklärung je Turnierart für die Kacheln in Schritt 1. */
const TYP_TEXT: Record<string, string> = {
  HALLE: 'Drinnen in der Sporthalle auf Scheiben.',
  FREILUFT: 'Draußen auf dem Platz auf feste Entfernungen.',
  FELD: 'Im Gelände auf bekannte und unbekannte Entfernungen.',
  DREI_D: 'Im Gelände auf Tiere aus Schaumstoff.',
};

/** Kurze Namen der Schritte für den Sprung im Änderungsmodus. */
export const SCHRITT_KURZ: Record<number, string> = {
  1: 'Regeln', 2: 'Name und Tag', 3: 'Ablauf', 4: 'Was dazugehört', 5: 'Klassen', 6: 'Mannschaften', 7: 'Meisterschaft',
  8: 'Prüfen und speichern',
};

/**
 * Wizard 1 "Turnier anlegen" nach docs/02_Wizards.md. Mit einer Turniernummer in der Adresse ändert er ein angelegtes
 * Turnier (14 M3): Der Entwurf kommt dann vom Server und wird nicht im Browser gemerkt.
 */
import { anker } from '../../shared/markdown';
@Component({
  selector: 'app-turnier-anlegen',
  imports: [WizardRahmen, Info, Mannschaftsgruppen],
  templateUrl: './turnier-anlegen.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class TurnierAnlegen implements OnInit {
  private readonly api = inject(TurnierApi);
  private readonly router = inject(Router);
  private readonly rekordApi = inject(RekordApi);
  private readonly vorlageApi = inject(VorlageApi);

  /** Aus der Route /turnier/:id/einstellungen, fehlt beim Anlegen. */
  readonly id = input<string>();
  protected readonly aendern = computed(() => this.id() !== undefined);
  protected readonly einstellungen = signal<Einstellungen | null>(null);
  protected readonly aenderungen = signal<AenderungsErgebnis | null>(null);
  protected readonly bereit = computed(() => !this.aendern() || this.einstellungen() !== null);
  protected readonly schrittKurz = SCHRITT_KURZ;
  protected readonly anker = anker;

  /** Schritt 1: gespeicherte Vorlagen und frühere Turniere (07 G1). */
  protected readonly quellen = signal<VorlageQuellen | null>(null);
  protected readonly vorschau = signal<Vorbelegung | null>(null);
  protected readonly vorlageFehler = signal<string | null>(null);

  /** Schritt 1: Vorschlag aus einer Ausschreibung, die die KI gelesen hat (07 I2). */
  private readonly ki = inject(KiApi);
  private readonly kiStatus = signal<KiStatus | null>(null);
  protected readonly kiGesperrt = computed(() => kiGesperrt(this.kiStatus()));
  protected readonly kiLiest = signal(false);
  protected readonly kiVorschau = signal<Vorbelegung | null>(null);
  protected readonly kiFehler = signal<string | null>(null);

  protected readonly e = signal<Entwurf>(entwurfLaden() ?? neuerEntwurf());
  protected readonly regelwerke = signal<RegelwerkWahl[]>([]);
  protected readonly typen = signal<TypVorschlag[]>([]);
  /** Hinweise zu Bogenklassen, die die Runde nicht anbietet (Schritt 5). */
  protected readonly klassenHinweise = signal<string[]>([]);
  protected readonly finalgroessen = signal<number[]>([4, 8, 16, 32]);
  /** Plätze aus Scheiben und Startgruppen und Stand der Verteilung, vom Server gerechnet (11 L1). */
  protected readonly anzahl = anzahl;
  protected readonly plaetzeText = plaetzeText;
  protected readonly platz = signal<PlatzAntwort | null>(null);
  private platzAnfrageNummer = 0;
  /** Was die Platzrechnung braucht. Ändert es sich, rechnet der Server neu. */
  private readonly platzSchluessel = computed(() => {
    const e = this.e();
    return this.bereit() && (e.schritt === 3 || e.schritt === 5) ? JSON.stringify(platzAnfrage(e)) : '';
  });
  protected readonly meldungenBekannt = computed(() => meldungenBekannt(this.e()));
  /** „Scheiben“ oder bei Feld und 3D „Ziele“, das Wort kommt vom Server (11 L1 Punkt 3). */
  protected readonly scheibenwort = computed(() => this.typ()?.scheibenwort ?? 'Scheiben');
  /** Übliche Finalgröße der Runde, für „Alle Klassen mit Finale“ (11 L2). */
  private readonly finalgroesseRunde = signal(32);
  /** Gewählte Klassen mit Finale, für den Überblick in Schritt 5 (11 L2 Punkt 9). */
  protected readonly klassenMitFinale = computed(() =>
    this.e().klassen.filter((k) => k.gewaehlt && k.finalgroesse > 0).map((k) => k.vorschlag.bezeichnung));
  protected readonly regeln = signal<RegelVorschlag[]>([]);
  protected readonly ladefehler = signal<string | null>(null);
  protected readonly fehler = signal<string[]>([]);
  protected readonly speichert = signal(false);
  /** Sportjahr und Vorschlag für Schritt 4, vom Server (SpO 0.1.5). */
  protected readonly sportjahr = signal<SportjahrVorschlag | null>(null);
  /** Schritt 4 bei Meisterschaft: "Auf welcher Ebene?" */
  protected readonly ebenen = signal<EbeneWahl[]>([]);
  /** Schritt 4 bei Rekorden: Ebenen und bekannte Gebiete aus dem Stamm (07 F2). */
  protected readonly rekordAuswahl = signal<RekordAuswahl | null>(null);
  protected readonly ebeneText = computed(() => this.ebenen().find((x) => x.wert === this.e().ebene)?.text ?? null);
  private readonly sportjahrFrage = computed(() =>
    `${this.e().datum ?? ''}|${this.e().meisterschaft ? (this.e().ebene ?? '') : ''}|${this.e().regelwerk}|${this.e().runde ?? ''}`);
  protected readonly typText = TYP_TEXT;

  protected readonly schritte = computed(() => sichtbareSchritte(this.e()));
  protected readonly frage = computed(() => SCHRITTE.find((s) => s.nummer === this.e().schritt)!.frage);
  protected readonly typ = computed(() => this.typen().find((t) => this.istGewaehlt(t)));
  /** Gewählte Seite der Schießleitung, sonst der Vorschlag der Runde (09 K6). */
  protected readonly schiessleitung = computed(() => {
    const wahl = this.typ()?.schiessleitung ?? [];
    const e = this.e().schiessleitung;
    return wahl.find((s) => s.wert === e)?.wert ?? wahl.find((s) => s.vorgeschlagen)?.wert ?? null;
  });
  protected readonly schiessleitungText = computed(() =>
    this.typ()?.schiessleitung?.find((s) => s.wert === this.schiessleitung())?.text ?? '');
  protected readonly regelwerkText = computed(() => this.regelwerke().find((r) => r.schluessel === this.e().regelwerk)?.bezeichnung ?? this.e().regelwerk);
  protected readonly durchgangNummern = computed(() => Array.from({ length: this.e().durchgaenge }, (_, i) => i));
  protected readonly gewaehlteKlassen = computed(() => this.e().klassen.filter((k) => k.gewaehlt));
  protected readonly regel = computed(() => this.regeln().find((r) => r.schluessel === this.e().mannschaftsregel));
  protected readonly nurMannschaft = computed(() => nurMannschaft(this.e()));

  /** Zählt nur die Mannschaft, hat sie mindestens 3 Schützen (07 H2). Geprüft wird das im Fachkern. */
  protected regelName(name: string | undefined): string {
    return this.nurMannschaft() ? (name ?? '').replace('2 bis 4', '3 bis 4') : (name ?? '');
  }

  /** Klassen nach Bogenart gruppiert, Reihenfolge wie vom Server. */
  protected readonly klassenGruppen = computed(() => {
    const gruppen: { bogen: string; klassen: { k: KlassenWahl; index: number }[] }[] = [];
    this.e().klassen.forEach((k, index) => {
      let g = gruppen.find((x) => x.bogen === k.vorschlag.bogenartBezeichnung);
      if (!g) gruppen.push((g = { bogen: k.vorschlag.bogenartBezeichnung, klassen: [] }));
      g.klassen.push({ k, index });
    });
    return gruppen;
  });

  constructor() {
    effect(() => {
      // Beim Ändern bleibt der gemerkte Entwurf für ein neues Turnier unberührt
      const e = this.e();
      if (!this.aendern()) entwurfMerken(e);
    });
    effect(() => {
      const schluessel = this.platzSchluessel();
      if (schluessel) void this.platzRechnen();
    });
    // Vorschlag neu holen, wenn sich Datum, Meisterschaft oder Ebene ändern
    effect(() => {
      const [datum, ebene, regelwerk, runde] = this.sportjahrFrage().split('|');
      if (!datum || !this.bereit()) return;
      void this.sportjahrHolen(datum, (ebene || null) as Ebene | null, regelwerk as Regelwerk, runde || null);
    });
  }

  private readonly logoApi = inject(LogoApi);
  protected readonly logos = signal<Logo[]>([]);
  protected readonly logoBild = logoBild;

  async ngOnInit(): Promise<void> {
    void firstValueFrom(this.ki.status()).then((st) => this.kiStatus.set(st), () => this.kiStatus.set(KI_STATUS_FEHLT));
    try {
      if (this.aendern()) {
        const s = await firstValueFrom(this.api.einstellungen(Number(this.id())));
        this.e.set(entwurfAusTurnier(s));
        this.einstellungen.set(s);
      }
      this.regelwerke.set(await firstValueFrom(this.api.regelwerke()));
      await this.rundenLaden();
      this.ebenen.set(await firstValueFrom(this.api.ebenen()));
      this.logos.set(await firstValueFrom(this.logoApi.liste()));
      // Ein gemerkter Entwurf kann ein inzwischen gelöschtes Logo nennen
      if (this.e().logo && !this.logos().some((l) => l.id === this.e().logo)) this.setze('logo', null);
      this.rekordAuswahl.set(await firstValueFrom(this.rekordApi.auswahl()));
      if (!this.aendern()) this.quellen.set(await firstValueFrom(this.vorlageApi.quellen()));
      await this.schrittVorbereiten();
    } catch (err) {
      this.ladefehler.set(fehlertext(err));
    }
  }

  /** Grund, warum eine Angabe beim Ändern fest ist, sonst null. */
  protected sperre(a: Angabe): string | null {
    return this.einstellungen()?.sperren[a] ?? null;
  }

  /** Eine Startgruppe weniger geht nur, solange die letzte leer ist. */
  protected startgruppenGesperrt(n: number): boolean {
    const s = this.einstellungen();
    return !!s?.letzteStartgruppe && n < s.vorbelegung.durchgaenge;
  }

  /** Beim Ändern direkt zu einem Schritt springen, beim Anlegen geht es der Reihe nach. */
  protected async springen(schritt: number): Promise<void> {
    const f = fehlerImSchritt(this.e());
    this.fehler.set(f);
    if (f.length) return;
    this.setze('schritt', schritt);
    await this.schrittVorbereiten();
  }

  /** Schritt 8 beim Ändern: Der Server spielt die Änderung durch, ohne zu speichern. */
  private async vorschauHolen(): Promise<void> {
    this.aenderungen.set(null);
    const s = this.einstellungen()!;
    this.aenderungen.set(await firstValueFrom(this.api.einstellungenVorschau(Number(this.id()), anfrage(this.e()), s.version)));
  }

  private async sportjahrHolen(datum: string, ebene: Ebene | null, regelwerk: Regelwerk, runde: string | null): Promise<void> {
    try {
      const v = await firstValueFrom(this.api.sportjahrvorschlag(datum, ebene, regelwerk, runde));
      this.sportjahr.set(v);
      // Nicht erlaubt (SpO 0.1.5): immer aus. Erlaubt: Vorschlag übernehmen, bis selbst gewählt wurde.
      if (!v.folgendesSportjahr && this.e().folgendesSportjahr) {
        this.e.update((e) => ({ ...e, folgendesSportjahr: false, sportjahrGewaehlt: false }));
      } else if (!this.e().sportjahrGewaehlt && this.e().folgendesSportjahr !== v.folgendesSportjahr) {
        this.e.update((e) => ({ ...e, folgendesSportjahr: v.folgendesSportjahr }));
      }
    } catch {
      this.sportjahr.set(null);
    }
  }

  /** Vorlage oder früheres Turnier gewählt: Vorschau mit vorgeschlagenem Datum laden (07 G1). */
  protected async vorlageWaehlen(quelle: string, datum: string | null = null): Promise<void> {
    this.vorlageFehler.set(null);
    if (!quelle) {
      this.vorschau.set(null);
      return;
    }
    try {
      this.vorschau.set(await firstValueFrom(this.vorlageApi.vorbelegung(quelle, datum)));
    } catch (err) {
      this.vorschau.set(null);
      this.vorlageFehler.set(fehlertext(err));
    }
  }

  /** Übernimmt die Vorschau in den Entwurf und geht zu Schritt 2. Alles bleibt im Wizard änderbar. */
  protected async vorlageUebernehmen(): Promise<void> {
    const v = this.vorschau();
    if (!v) return;
    if (!v.datum) {
      this.vorlageFehler.set('An welchem Tag findet das Turnier statt?');
      return;
    }
    await this.vorbelegen(v);
    this.vorschau.set(null);
  }

  private async vorbelegen(v: Vorbelegung): Promise<void> {
    this.e.update((e) => vorbelegungUebernehmen(e, v));
    this.fehler.set([]);
    await this.rundenLaden();
  }

  protected async ausschreibungGewaehlt(ev: Event): Promise<void> {
    const input = ev.target as HTMLInputElement;
    const datei = input.files?.[0] ?? null;
    input.value = '';
    if (datei) await this.ausschreibungLesen(datei, null);
  }

  /**
   * Ausschreibung mit der KI lesen (07 I2). Sie kann Namen von Ansprechpartnern enthalten, darum erst fragen. Der
   * Vorschlag füllt nur den Entwurf, gespeichert wird wie immer im letzten Schritt.
   */
  protected async ausschreibungLesen(datei: File | null, text: string | null): Promise<void> {
    this.kiFehler.set(null);
    if (!datei && !text?.trim()) {
      this.kiFehler.set('Welche Ausschreibung soll die KI lesen? Bitte eine Datei wählen oder den Text einfügen.');
      return;
    }
    const st = await frischerStatus(this.ki, this.kiStatus);
    if (!confirm(zustimmungsfrage('vielleicht Namen von Ansprechpartnern', st))) return;
    this.kiLiest.set(true);
    try {
      this.kiVorschau.set(await firstValueFrom(this.ki.ausschreibung(datei, text?.trim() || null, st?.anbieter)));
    } catch (err) {
      this.kiVorschau.set(null);
      this.kiFehler.set(fehlertext(err));
    } finally {
      this.kiLiest.set(false);
    }
  }

  protected kiDatum(datum: string): void {
    this.kiVorschau.update((v) => (v ? { ...v, datum: datum || null } : v));
  }

  protected async kiUebernehmen(): Promise<void> {
    const v = this.kiVorschau();
    if (!v) return;
    if (!v.datum) {
      this.kiFehler.set('An welchem Tag findet das Turnier statt?');
      return;
    }
    await this.vorbelegen(v);
    this.kiVorschau.set(null);
  }

  protected sportjahrWaehlen(folgendes: boolean): void {
    this.e.update((e) => ({ ...e, folgendesSportjahr: folgendes, sportjahrGewaehlt: true }));
  }

  /** Die gewählte Rekordebene, sonst undefined. */
  protected rekordebene(ebene: string): RekordWahl | undefined {
    return (this.e().rekordebenen ?? []).find((r) => r.ebene === ebene);
  }

  protected rekordebeneAn(ebene: string, an: boolean): void {
    this.e.update((e) => rekordebeneWaehlen(e, ebene, an));
    this.fehler.set([]);
  }

  protected rekordebeneAendern(ebene: string, neu: Partial<RekordWahl>): void {
    this.e.update((e) => rekordebeneSetzen(e, ebene, neu));
  }

  /** „LR Westfalen, DR“ für die Zusammenfassung. */
  protected readonly rekordText = computed(() => {
    const a = this.rekordAuswahl();
    return (this.e().rekordebenen ?? []).map((r) => {
      const k = a?.ebenen.find((x) => x.schluessel === r.ebene)?.kuerzel ?? r.ebene;
      return k + (r.gebiet ? ` ${r.gebiet}` : '') + (r.gleichstand ? ' (Gleichstand zählt)' : '');
    }).join(', ');
  });

  protected setze<K extends keyof Entwurf>(feld: K, wert: Entwurf[K]): void {
    this.e.update((e) => ({ ...e, [feld]: wert }));
    this.fehler.set([]);
  }

  protected text(ev: Event): string {
    return (ev.target as HTMLInputElement).value;
  }

  protected zahl(ev: Event): number | null {
    const v = (ev.target as HTMLInputElement).value;
    return v === '' ? null : Number(v);
  }

  protected haken(ev: Event): boolean {
    return (ev.target as HTMLInputElement).checked;
  }

  protected typWaehlen(t: TypVorschlag): void {
    this.e.update((e) => typWaehlen(e, t));
  }

  /** Gewählt ist die Runde, ältere Entwürfe kennen nur die Turnierart. */
  protected istGewaehlt(t: TypVorschlag): boolean {
    return this.e().runde ? t.runde === this.e().runde : t.typ === this.e().typ;
  }

  protected async regelwerkWaehlen(rw: Regelwerk): Promise<void> {
    this.e.update((e) => regelwerkWaehlen(e, rw));
    this.fehler.set([]);
    await this.rundenLaden();
  }

  /** Runden des Regelwerks. Ist noch keine gewählt, die erste zur Turnierart, sonst die erste überhaupt. */
  private async rundenLaden(): Promise<void> {
    try {
      const runden = await firstValueFrom(this.api.typen(this.e().regelwerk));
      this.typen.set(runden);
      if (!runden.some((t) => this.istGewaehlt(t)) && runden.length) {
        this.typWaehlen(runden.find((t) => t.typ === this.e().typ) ?? runden[0]);
      } else if (!this.e().runde) {
        const t = runden.find((x) => x.typ === this.e().typ);
        if (t?.runde) this.setze('runde', t.runde);
      }
    } catch (err) {
      this.ladefehler.set(fehlertext(err));
    }
  }

  protected nameAendern(ev: Event): void {
    this.e.update((e) => ({ ...e, name: this.text(ev), nameGeaendert: true }));
    this.fehler.set([]);
  }

  protected datumAendern(ev: Event): void {
    const datum = this.text(ev);
    this.e.update((e) => ({
      ...datumSetzen(e, datum),
      name: e.nameGeaendert || !datum ? e.name : namensvorschlag(this.typ()?.bezeichnung ?? '', datum),
    }));
    this.fehler.set([]);
  }

  /** Fragt den Server nach Plätzen und Stand. Nur die letzte Antwort zählt. */
  private async platzRechnen(): Promise<void> {
    const e = this.e();
    if (!e.scheiben) {
      this.platz.set(null);
      return;
    }
    const nummer = ++this.platzAnfrageNummer;
    try {
      const antwort = await firstValueFrom(this.api.plaetze(platzAnfrage(e)));
      if (nummer === this.platzAnfrageNummer) this.platz.set(antwort);
    } catch {
      if (nummer === this.platzAnfrageNummer) this.platz.set(null);
    }
  }

  /** Plätze nach den Meldungen der Vorlage oder gleichmäßig verteilen (11 L1, 04 Nr. 62). */
  protected async plaetzeVerteilen(art: 'meldungen' | 'gleich'): Promise<void> {
    try {
      const antwort = await firstValueFrom(this.api.plaetze(platzAnfrage(this.e(), art)));
      this.e.update((x) => plaetzeSetzen(x, antwort.vorschlag));
    } catch {
      this.fehler.set(['Die Plätze ließen sich nicht verteilen. Bitte je Klasse eintragen.']);
    }
  }

  protected scheibenAendern(ev: Event): void {
    const n = Math.floor(Number(this.text(ev)));
    this.setze('scheiben', this.text(ev).trim() && n > 0 ? n : null);
  }

  protected mindestzahlAendern(ev: Event): void {
    const n = Math.floor(Number(this.text(ev)));
    this.setze('mindestzahl', this.text(ev).trim() && n > 0 ? n : null);
  }

  protected plaetzeAendern(index: number, ev: Event): void {
    const t = this.text(ev).trim();
    const n = Math.floor(Number(t));
    this.klasseAendern(index, { plaetze: t && n >= 0 ? n : null });
  }

  protected durchgaengeAendern(ev: Event): void {
    this.e.update((e) => durchgaengeSetzen(e, Number(this.text(ev))));
  }

  protected terminAendern(i: number, feld: 'datum' | 'uhrzeit', ev: Event): void {
    const termine = [...this.e().termine];
    termine[i] = { ...termine[i], [feld]: this.text(ev) };
    this.setze('termine', termine);
  }

  /** Altersklassen mit lesbarem Namen, in der Reihenfolge des Katalogs. */
  protected readonly altersklassen = computed(() => {
    const namen: Record<string, string> = {
      HERREN: 'Damen und Herren', MASTER: 'Master', SENIOREN: 'Senioren', SCHUELER_A: 'Schüler A',
      SCHUELER_B: 'Schüler B', SCHUELER_C: 'Schüler C', JUGEND: 'Jugend', JUNIOREN: 'Junioren',
    };
    return [...new Set(this.e().klassen.map((k) => k.vorschlag.altersklasse))].map((ak) => ({
      ak,
      name: this.e().klassen.find((k) => k.vorschlag.altersklasse === ak)?.vorschlag.altersgruppeBezeichnung ?? namen[ak] ?? ak,
    }));
  });

  /** Alle Klassen einer Altersklasse (alle Bögen) in einen Durchgang, z. B. "Sonntag Damen und Herren". */
  protected altersklasseDurchgang(ak: string, durchgang: number | null): void {
    this.e.update((e) => ({
      ...e,
      klassen: e.klassen.map((k) => (k.vorschlag.altersklasse === ak && !k.sperre?.startgruppe ? { ...k, durchgang } : k)),
    }));
  }

  protected altersklassenDurchgang(ak: string): number | null | 'gemischt' {
    const werte = [...new Set(this.e().klassen.filter((k) => k.vorschlag.altersklasse === ak && k.gewaehlt).map((k) => k.durchgang))];
    return werte.length === 1 ? werte[0] : werte.length ? 'gemischt' : null;
  }

  /** Alle Klassen einer Bogenart in einen Durchgang. */
  protected gruppeDurchgang(bogen: string, durchgang: number | null): void {
    this.e.update((e) => ({
      ...e,
      klassen: e.klassen.map((k) => (k.vorschlag.bogenartBezeichnung === bogen && !k.sperre?.startgruppe ? { ...k, durchgang } : k)),
    }));
  }

  /** Einheitlicher Durchgang einer Gruppe, sonst null (gemischt oder frei). */
  protected gruppenDurchgang(bogen: string): number | null | 'gemischt' {
    const werte = [...new Set(this.e().klassen.filter((k) => k.vorschlag.bogenartBezeichnung === bogen && k.gewaehlt).map((k) => k.durchgang))];
    return werte.length === 1 ? werte[0] : werte.length ? 'gemischt' : null;
  }

  protected terminText(i: number): string {
    const t = this.e().termine[i];
    if (!t) return '';
    return `${this.datumLesbar(t.datum || this.e().datum)}${t.uhrzeit ? ', ' + t.uhrzeit + ' Uhr' : ''}`;
  }

  protected wochentag(iso: string): string {
    return iso ? new Date(iso + 'T12:00:00').toLocaleDateString('de-DE', { weekday: 'long' }) : '';
  }

  protected finalVorauswahlWiederherstellen(): void {
    this.e.update((x) => finalVorauswahl(x, this.finalgroesseRunde()));
  }

  protected alleKlassenMitFinale(): void {
    this.e.update((x) => alleMitFinale(x, this.finalgroesseRunde()));
  }

  protected klasseAendern(index: number, aenderung: Partial<KlassenWahl>): void {
    this.e.update((e) => ({
      ...e,
      klassen: e.klassen.map((k, i) => (i === index ? { ...k, ...aenderung } : k)),
    }));
    this.fehler.set([]);
  }

  protected gruppeWaehlen(bogen: string, gewaehlt: boolean): void {
    this.e.update((e) => ({
      ...e,
      klassen: e.klassen.map((k) => (k.vorschlag.bogenartBezeichnung === bogen ? { ...k, gewaehlt: gewaehlt || !!k.sperre?.entfernen } : k)),
    }));
    this.fehler.set([]);
  }

  protected gruppeGanzGewaehlt(bogen: string): boolean {
    return this.e().klassen.filter((k) => k.vorschlag.bogenartBezeichnung === bogen).every((k) => k.gewaehlt);
  }

  protected zurueck(): void {
    this.setze('schritt', vorherigerSchritt(this.e()));
    void this.schrittVorbereiten();
  }

  protected async weiter(): Promise<void> {
    const f = fehlerImSchritt(this.e());
    if (f.length) {
      this.fehler.set(f);
      return;
    }
    if (this.e().schritt === 8) {
      await (this.aendern() ? this.aenderungenSpeichern() : this.anlegen());
      return;
    }
    this.setze('schritt', naechsterSchritt(this.e()));
    await this.schrittVorbereiten();
  }

  /** Der Stand ist schon im Browser gemerkt. */
  protected verlassen(): void {
    void this.router.navigate(this.aendern() ? ['/turnier', this.id()] : ['/']);
  }

  protected neuBeginnen(): void {
    if (!confirm('Sollen alle Angaben verworfen werden? Das lässt sich nicht rückgängig machen.')) return;
    entwurfVerwerfen();
    this.e.set(neuerEntwurf());
    this.fehler.set([]);
  }

  /** Lädt die Vorschläge, die der aktuelle Schritt braucht. */
  private async schrittVorbereiten(): Promise<void> {
    const e = this.e();
    try {
      if (e.schritt >= 5 && e.klassenFuer !== klassenSchluessel(e)) {
        const auswahl = await firstValueFrom(this.api.klassenauswahl(e.typ, e.meisterschaft, e.regelwerk, e.runde));
        this.finalgroessen.set(auswahl.finalgroessen);
        this.finalgroesseRunde.set(auswahl.finalgroesseVorschlag);
        this.klassenHinweise.set(auswahl.hinweise ?? []);
        this.e.update((x) => klassenSetzen(x, klassenSchluessel(x), auswahl.klassen, auswahl.finalgroesseVorschlag));
        // Plätze nach den Meldungen des Vorjahres, wenn die Vorlage keine eigenen hat (04 Nr. 62)
        const s = this.einstellungen();
        if (s) this.e.update((y) => sperrenSetzen(y, s.klassen));
        const x = this.e();
        if (!s && x.scheiben && x.plaetzeJeKlasse && meldungenBekannt(x) && !x.klassen.some((k) => k.plaetze != null)) {
          await this.plaetzeVerteilen('meldungen');
        }
      }
      if (e.schritt >= 6 && e.mannschaften) {
        const regeln = await firstValueFrom(this.api.mannschaftsregeln(e.meisterschaft, e.regelwerk, e.runde));
        this.regeln.set(regeln);
        if (!regeln.some((r) => r.schluessel === this.e().mannschaftsregel)) {
          this.setze('mannschaftsregel', regeln.find((r) => r.vorgeschlagen)?.schluessel ?? null);
        }
      }
      if (e.schritt === 8 && this.aendern()) await this.vorschauHolen();
      if (e.schritt === 7 && !e.meisterschaftUebernommen) {
        const v = await firstValueFrom(this.api.meisterschaftsvorschlag());
        this.e.update((x) => ({
          ...x,
          meisterschaftUebernommen: true,
          startgeld: x.startgeld ?? v.startgeld,
          startgeldMannschaft: x.startgeldMannschaft ?? v.startgeldMannschaft ?? null,
          qualiRinge: x.qualiRinge ?? v.qualiRinge,
          qualiAnzahl: x.qualiAnzahl ?? v.qualiAnzahl,
          einladung: x.einladung || (v.einladung ?? ''),
          bankverbindung: x.bankverbindung || (v.bankverbindung ?? ''),
          startkarte: x.startkarte || (v.startkarte ?? ''),
        }));
        this.uebernommenAus.set(v.vorhanden ? v.ausTurnier : null);
      }
    } catch (err) {
      this.fehler.set([fehlertext(err)]);
    }
  }

  protected readonly uebernommenAus = signal<string | null>(null);

  private async aenderungenSpeichern(): Promise<void> {
    // Ohne gelungene Vorschau wird nicht gespeichert, der Fehler steht dann schon da
    if (!this.aenderungen()) {
      await this.schrittVorbereiten();
      return;
    }
    this.speichert.set(true);
    try {
      if (this.aenderungen()!.geaendert.length) {
        await firstValueFrom(this.api.einstellungenSpeichern(Number(this.id()), anfrage(this.e()), this.einstellungen()!.version));
      }
      await this.router.navigate(['/turnier', this.id()]);
    } catch (err) {
      this.fehler.set([fehlertext(err)]);
    } finally {
      this.speichert.set(false);
    }
  }

  private async anlegen(): Promise<void> {
    this.speichert.set(true);
    try {
      const t = await firstValueFrom(this.api.anlegen(anfrage(this.e())));
      entwurfVerwerfen();
      await this.router.navigate(['/turnier', t.id]);
    } catch (err) {
      this.fehler.set([fehlertext(err)]);
    } finally {
      this.speichert.set(false);
    }
  }

  protected datumLesbar(iso: string): string {
    if (!iso) return '';
    const [j, m, t] = iso.split('-');
    return `${t}.${m}.${j}`;
  }
}
