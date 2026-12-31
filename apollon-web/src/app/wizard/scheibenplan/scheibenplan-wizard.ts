import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { DurchgangPlan, Eroeffnung, Eroeffnungsvorschlag, PlanungApi, Scheibenplan, Verteilung } from '../../api/planung-api';
import { fehlertext } from '../../api/turnier-api';
import { Info } from '../shared/info';
import { WizardRahmen } from '../shared/wizard-rahmen';
import { LimitrechnerKarte } from './limitrechner';
import { AuflagenSchema } from '../../shared/auflagen-schema';
import { PFLOCK_NAMEN, Pflock, PflockFarbe } from '../../shared/pflock';

type Art = Verteilung | 'HAND';

/** Ein Schütze, der zum Tauschen angetippt wurde. */
interface Auswahl {
  teilnehmerId: number;
  name: string;
}

/** Wizard 3 "Scheibenplan" (docs/02_Wizards.md W3). */
import { anker } from '../../shared/markdown';
import { vonSchiessleitung } from '../../shared/schiessleitung';
@Component({
  selector: 'app-scheibenplan-wizard',
  imports: [WizardRahmen, Info, LimitrechnerKarte, AuflagenSchema, Pflock],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './scheibenplan-wizard.html',
})
export class ScheibenplanWizard {
  private readonly api = inject(PlanungApi);
  private readonly router = inject(Router);

  readonly id = input.required<string>();
  protected readonly turnier = computed(() => Number(this.id()));

  protected readonly plan = signal<Scheibenplan | null>(null);
  protected readonly schritt = signal(1);
  protected readonly proScheibe = signal(4);
  protected readonly art = signal<Art>('AUSLOSEN');
  protected readonly durchgang = signal(1);
  protected readonly auswahl = signal<Auswahl | null>(null);
  protected readonly fehler = signal<string[]>([]);
  protected readonly beschaeftigt = signal(false);
  /** Klasseneröffnung nach Meldeschluss (DBSV), null = noch nicht geladen. */
  protected readonly eroeffnung = signal<Eroeffnung | null>(null);

  protected readonly schritte = [1, 2, 3, 4];
  protected readonly anker = anker;
  protected readonly vonSchiessleitung = vonSchiessleitung;
  protected readonly fragen: Record<number, string> = {
    1: 'Wie viele Schützen pro Scheibe?',
    2: 'Wie sollen sie verteilt werden?',
    3: 'Passt die Einteilung?',
    4: 'Was wird an Material gebraucht?',
  };

  protected readonly frage = computed(() => {
    const wort = this.plan()?.scheibenwort ?? 'Scheibe';
    return this.fragen[this.schritt()].replace('Scheibe', wort);
  });

  protected readonly aktuell = computed<DurchgangPlan | null>(() =>
    this.plan()?.durchgaenge.find((d) => d.nummer === this.durchgang()) ?? null);

  /** Eine leere Scheibe hinter der letzten, damit man von Hand neue belegen kann. */
  protected readonly naechsteFreie = computed(() => {
    const s = this.aktuell()?.scheiben ?? [];
    return s.length ? s[s.length - 1].nummer + 1 : 1;
  });

  protected readonly positionen = computed(() =>
    Array.from({ length: this.plan()?.maxProScheibe ?? 4 }, (_, i) => String.fromCharCode(65 + i)));

  protected readonly hatPlaetze = computed(() =>
    (this.plan()?.durchgaenge ?? []).some((d) => d.scheiben.length > 0));

  /** Wer noch keinen Platz hat, über alle Startgruppen (14 M22 P6). */
  protected readonly ohnePlatz = computed(() => {
    const gruppen = (this.plan()?.durchgaenge ?? []).filter((d) => d.ohnePlatz.length)
      .map((d) => ({ nummer: d.nummer, anzahl: d.ohnePlatz.length }));
    return { gruppen, gesamt: gruppen.reduce((s, g) => s + g.anzahl, 0) };
  });

  protected startgruppeZeigen(nummer: number): void {
    this.durchgang.set(nummer);
    this.auswahl.set(null);
    this.schritt.set(3);
  }

  constructor() {
    effect(() => {
      this.turnier();
      void this.laden(true);
    });
  }

  protected async laden(start = false): Promise<void> {
    try {
      const p = await firstValueFrom(this.api.plan(this.turnier()));
      this.plan.set(p);
      if (start) this.eroeffnung.set(await firstValueFrom(this.api.eroeffnung(this.turnier())));
      if (start) {
        this.proScheibe.set(p.proScheibeVorschlag);
        // Gibt es schon einen Plan, gleich zur Vorschau, und dort zuerst dahin, wo noch jemand ohne Platz ist
        if (p.durchgaenge.some((d) => d.scheiben.length > 0)) this.startgruppeZeigen(this.ohnePlatz().gruppen[0]?.nummer ?? 1);
      }
    } catch (e) {
      this.fehler.set([fehlertext(e)]);
    }
  }

  /** Das Büro übernimmt den Vorschlag: alle Schützen der Klasse starten in der Zielklasse. */
  protected wert(ev: Event): string {
    return (ev.target as HTMLInputElement).value;
  }

  /** „Wann geht es los?“ (07 C1) */
  protected async startzeitAendern(startgruppe: number, datum: string | null, uhrzeit: string | null): Promise<void> {
    try {
      this.plan.set(await firstValueFrom(this.api.startzeit(this.turnier(), startgruppe, datum || null, uhrzeit)));
      this.fehler.set([]);
    } catch (e) {
      this.fehler.set([fehlertext(e)]);
    }
  }

  protected async zusammenlegen(v: Eroeffnungsvorschlag): Promise<void> {
    if (!confirm(`Alle aus ${v.klasse} starten in der Klasse ${v.ziel}. Ihre Startplätze werden frei. Übernehmen?`)) return;
    try {
      this.eroeffnung.set(await firstValueFrom(this.api.eroeffnungBestaetigen(this.turnier(), v.klasseNummer)));
      this.fehler.set([]);
      await this.laden();
    } catch (e) {
      this.fehler.set([fehlertext(e)]);
    }
  }

  protected async wildcard(v: Eroeffnungsvorschlag, teilnehmer: number): Promise<void> {
    const name = v.wildcards.find((w) => w.teilnehmer === teilnehmer)?.name;
    if (!confirm(`${name} startet mit einer Wildcard in der Klasse ${v.ziel}. Der Startplatz wird frei. Übernehmen?`)) return;
    try {
      this.eroeffnung.set(await firstValueFrom(this.api.wildcard(this.turnier(), v.klasseNummer, teilnehmer)));
      this.fehler.set([]);
      await this.laden();
    } catch (e) {
      this.fehler.set([fehlertext(e)]);
    }
  }

  protected readonly pflockNamen = PFLOCK_NAMEN;

  /** Pflock einer Klasse, für die die Sportordnung keinen nennt (04 Nr. 68). Gilt beim nächsten Verteilen. */
  protected async pflockWaehlen(klasse: number, wert: string): Promise<void> {
    try {
      this.plan.set(await firstValueFrom(this.api.pflock(this.turnier(), klasse, (wert || null) as PflockFarbe | null)));
      this.fehler.set([]);
    } catch (e) {
      this.fehler.set([fehlertext(e)]);
    }
  }

  /** Eigene Mindestzahl, leer = Vorgabe des Regelwerks. */
  protected async mindestzahlAendern(jugend: boolean, wert: string): Promise<void> {
    const e = this.eroeffnung();
    if (!e) return;
    const n = wert.trim() === '' ? null : Number(wert);
    // Der andere Wert bleibt eigen, wenn er von der Vorgabe abweicht
    const mindestens = jugend ? (e.mindestens === e.vorgabe ? null : e.mindestens) : n;
    const mindestensJugend = jugend ? n : (e.mindestensJugend === e.vorgabeJugend ? null : e.mindestensJugend);
    try {
      this.eroeffnung.set(await firstValueFrom(this.api.mindestzahlen(this.turnier(), mindestens, mindestensJugend)));
      this.fehler.set([]);
    } catch (err) {
      this.fehler.set([fehlertext(err)]);
    }
  }

  protected anzahlen(): number[] {
    return Array.from({ length: this.plan()?.maxProScheibe ?? 4 }, (_, i) => i + 1);
  }

  protected zurueck(): void {
    this.fehler.set([]);
    this.schritt.set(Math.max(1, this.schritt() - 1));
  }

  protected async weiter(): Promise<void> {
    this.fehler.set([]);
    if (this.schritt() === 2 && this.art() !== 'HAND') {
      if (this.art() !== 'NUR_NEUE' && this.hatPlaetze()
        && !confirm('Die bisherige Einteilung wird dabei überschrieben, auch Änderungen von Hand. Neu verteilen?')) return;
      this.beschaeftigt.set(true);
      try {
        this.plan.set(await firstValueFrom(this.api.erstellen(this.turnier(), this.proScheibe(), this.art() as Verteilung)));
      } catch (e) {
        this.fehler.set([fehlertext(e)]);
        return;
      } finally {
        this.beschaeftigt.set(false);
      }
    }
    if (this.schritt() === 4) {
      await this.router.navigate(['/turnier', this.turnier()]);
      return;
    }
    this.schritt.set(this.schritt() + 1);
  }

  protected verlassen(): void {
    void this.router.navigate(['/turnier', this.turnier()]);
  }

  /** Antippen: erster Tipp wählt einen Schützen, zweiter Tipp setzt ihn dorthin (bei belegtem Platz wird getauscht). */
  protected async tippen(scheibe: number | null, position: string | null, belegtVon: Auswahl | null): Promise<void> {
    const a = this.auswahl();
    // Schützen ohne Platz kann man nur auswählen, sie sind kein Ziel
    if (!a || (scheibe === null && belegtVon)) {
      if (belegtVon) this.auswahl.set(belegtVon);
      return;
    }
    if (belegtVon && belegtVon.teilnehmerId === a.teilnehmerId) {
      this.auswahl.set(null);
      return;
    }
    try {
      this.plan.set(await firstValueFrom(this.api.setzen(this.turnier(), a.teilnehmerId, scheibe, position)));
      this.fehler.set([]);
    } catch (e) {
      this.fehler.set([fehlertext(e)]);
    }
    this.auswahl.set(null);
  }

  /** Scheiben wieder zur Schießleitung hin nummerieren (09 K6). Wer zusammen schießt, bleibt zusammen. */
  protected async sortieren(d: DurchgangPlan): Promise<void> {
    if (!confirm('Die Scheiben bekommen neue Nummern. Schon gedruckte Startkarten und Zettel stimmen danach nicht mehr. Neu sortieren?')) return;
    try {
      this.plan.set(await firstValueFrom(this.api.sortieren(this.turnier(), d.nummer)));
      this.fehler.set([]);
    } catch (e) {
      this.fehler.set([fehlertext(e)]);
    }
  }

  /**
   * Nachmeldungen direkt in der Vorschau einteilen, ohne die bestehenden Plätze anzufassen. Ist die Startgruppe noch
   * ganz leer, wird sie ausgelost, dann liegen die Entfernungen auch richtig zur Schießleitung.
   */
  protected async nachmeldungenEinteilen(d: DurchgangPlan): Promise<void> {
    try {
      this.plan.set(await firstValueFrom(this.api.erstellen(this.turnier(), this.proScheibe(), d.scheiben.length ? 'NUR_NEUE' : 'AUSLOSEN', d.nummer)));
      this.fehler.set([]);
    } catch (e) {
      this.fehler.set([fehlertext(e)]);
    }
  }

  // ---- Ziehen und Ablegen mit der Maus (am Laptop). Auf Tablets gilt weiter das Antippen. ----
  protected readonly zieht = signal<Auswahl | null>(null);
  protected readonly ueber = signal<string | null>(null);

  protected ziehen(ev: DragEvent, x: Auswahl): void {
    ev.dataTransfer?.setData('text/plain', String(x.teilnehmerId));
    if (ev.dataTransfer) ev.dataTransfer.effectAllowed = 'move';
    this.zieht.set(x);
    this.auswahl.set(null);
  }

  protected ueberZiel(ev: DragEvent, ziel: string): void {
    if (!this.zieht()) return;
    ev.preventDefault();
    this.ueber.set(ziel);
  }

  /** Ablegen auf einen Platz (belegt = tauschen) oder auf "ohne Platz" (scheibe null = Platz freigeben). */
  protected async ablegen(ev: DragEvent, scheibe: number | null, position: string | null): Promise<void> {
    ev.preventDefault();
    const x = this.zieht();
    this.zieht.set(null);
    this.ueber.set(null);
    if (!x) return;
    try {
      this.plan.set(await firstValueFrom(this.api.setzen(this.turnier(), x.teilnehmerId, scheibe, position)));
      this.fehler.set([]);
    } catch (e) {
      this.fehler.set([fehlertext(e)]);
    }
  }

  protected ziehenEnde(): void {
    this.zieht.set(null);
    this.ueber.set(null);
  }

  protected belegt(d: DurchgangPlan, scheibe: number, position: string) {
    return d.scheiben.find((s) => s.nummer === scheibe)?.plaetze.find((p) => p.position === position) ?? null;
  }
}
