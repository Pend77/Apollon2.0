import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { EingabeApi, EingabeSchuetze, EingabeUebersicht, geraetename, ScheibeDaten, ZaehlerFeld } from '../api/eingabe-api';
import { neuGesperrt, vorgabeFuer } from './pfeile';

import { fehlertext } from '../api/turnier-api';
import { PfeilEingabe } from './pfeil-eingabe';
import { HilfeKnopf } from '../hilfe/hilfe-knopf';
import { Zettelfoto } from '../shared/zettelfoto';

interface Zeile {
  ringe: string;
  zaehler1: string;
  zaehler2: string;
  zaehler3: string;
  meldungen: string[];
}

type Zaehlerschluessel = 'zaehler1' | 'zaehler2' | 'zaehler3';

const NUR_RINGE = 'apollon.nurRinge';
const EINGABEART = 'apollon.eingabeart';

/** PFEILE: jeder Pfeil, Summen rechnet das Programm. SUMMEN: Ringe und Zähler vom Papier übertragen. */
export type Eingabeart = 'PFEILE' | 'SUMMEN';

/** W5 Schritt 3 bis 5: Ergebnisse einer Scheibe eingeben, sofort prüfen, speichern und weiter. */
@Component({
  selector: 'app-eingabe-scheibe',
  imports: [HilfeKnopf, RouterLink, PfeilEingabe, Zettelfoto],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './eingabe-scheibe.html',
})
export class EingabeScheibe {
  private readonly api = inject(EingabeApi);
  private readonly router = inject(Router);

  readonly id = input.required<string>();
  readonly durchgang = input.required<string>();
  readonly scheibe = input.required<string>();

  protected readonly u = signal<EingabeUebersicht | null>(null);
  protected readonly daten = signal<ScheibeDaten | null>(null);
  protected readonly distanz = signal(1);
  protected readonly zeilen = signal<Record<number, Zeile>>({});
  protected readonly fehler = signal<string | null>(null);
  protected readonly meldung = signal<string | null>(null);
  protected readonly speichert = signal(false);
  protected readonly nurRinge = signal(localStorage.getItem(NUR_RINGE) === '1');
  protected readonly art = signal<Eingabeart>((localStorage.getItem(EINGABEART) as Eingabeart | null) ?? 'PFEILE');
  private readonly zeitgeber = new Map<number, ReturnType<typeof setTimeout>>();

  protected readonly maxDistanzen = computed(() => Math.max(1, ...(this.daten()?.schuetzen ?? []).map((s) => s.distanzen)));
  protected readonly distanzNummern = computed(() => Array.from({ length: this.maxDistanzen() }, (_, i) => i + 1));
  /** Wer in der gewählten Distanz schießt (Schüler C z. B. nur eine Distanz). */
  protected readonly schuetzen = computed(() => (this.daten()?.schuetzen ?? []).filter((s) => s.distanzen >= this.distanz()));
  protected readonly hatFehler = computed(() => Object.values(this.zeilen()).some((z) => z.meldungen.length));

  /**
   * Schützen, deren Zettel im Büro erfasst ist (14 M22 P3). Pfeile nimmt der Server dann von keinem Gerät mehr an,
   * Summen noch vom Laptop.
   */
  protected readonly gesperrt = computed(() => this.schuetzen().filter((s) => {
    const e = s.ergebnisse.find((x) => x.distanz === this.distanz());
    return !!(this.art() === 'PFEILE' ? e?.zettel : e?.nurBuero);
  }));
  protected readonly allesGesperrt = computed(() => this.gesperrt().length > 0 && this.gesperrt().length === this.schuetzen().length);
  protected readonly gesperrteNamen = computed(() => this.gesperrt().map((s) => s.name).join(', '));

  protected istGesperrt(s: EingabeSchuetze): boolean {
    return this.gesperrt().includes(s);
  }

  constructor() {
    effect(() => {
      const [id, d, s] = [Number(this.id()), Number(this.durchgang()), Number(this.scheibe())];
      // laden liest und setzt u, ohne untracked lädt die Seite beim Öffnen zweimal
      untracked(() => void this.laden(id, d, s));
    });
  }

  private async laden(id: number, d: number, s: number): Promise<void> {
    this.fehler.set(null);
    try {
      if (!this.u() || this.u()!.turnierId !== id) this.u.set(await firstValueFrom(this.api.uebersicht(id)));
      const daten = await firstValueFrom(this.api.scheibe(id, d, s));
      this.daten.set(daten);
      // erste Distanz, die auf dieser Scheibe noch nicht vollständig ist
      const offen = Array.from({ length: this.maxDistanzen() }, (_, i) => i + 1)
        .find((n) => daten.schuetzen.some((x) => x.distanzen >= n && !x.ergebnisse.some((e) => e.distanz === n)));
      this.distanzWaehlen(offen ?? 1);
      queueMicrotask(() => (document.querySelector('.eingabefeld') as HTMLInputElement | null)?.focus());
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected distanzWaehlen(n: number): void {
    this.distanz.set(n);
    const z: Record<number, Zeile> = {};
    for (const s of this.daten()?.schuetzen ?? []) z[s.teilnehmerId] = this.gespeicherteZeile(s, n);
    this.zeilen.set(z);
  }

  private gespeicherteZeile(s: EingabeSchuetze, distanz: number): Zeile {
    const e = s.ergebnisse.find((x) => x.distanz === distanz);
    return {
      ringe: e ? String(e.ringe) : '',
      zaehler1: e ? String(e.zaehler1) : '',
      zaehler2: e ? String(e.zaehler2) : '',
      zaehler3: e ? String(e.zaehler3 ?? 0) : '',
      meldungen: [],
    };
  }

  /**
   * Nach einem abgelehnten Speichern: Hat das Büro inzwischen einen Zettel erfasst, zeigt die Seite das. Was bei den
   * anderen Schützen getippt ist, bleibt, außer ein anderes Gerät hat dort etwas geändert.
   */
  private async zettelNachladen(alt: ScheibeDaten): Promise<void> {
    const neu = await firstValueFrom(this.api.scheibe(Number(this.id()), alt.durchgang, alt.scheibe)).catch(() => null);
    const n = this.distanz();
    if (!neu || !neuGesperrt(alt, neu, n, 'nurBuero')) return;
    const version = (d: ScheibeDaten, id: number) =>
      d.schuetzen.find((s) => s.teilnehmerId === id)?.ergebnisse.find((e) => e.distanz === n)?.version;
    const z = { ...this.zeilen() };
    for (const s of neu.schuetzen) {
      if (version(alt, s.teilnehmerId) !== version(neu, s.teilnehmerId)) z[s.teilnehmerId] = this.gespeicherteZeile(s, n);
    }
    this.daten.set(neu);
    this.zeilen.set(z);
    this.fehler.set(null);
  }

  /** Zähler, die die Helfer tippen. Was das Programm selbst rechnet (Summe der Jagdrunde), fehlt hier. */
  protected readonly zaehlerFelder = computed(() => this.u()?.zaehlerFelder ?? []);
  protected readonly zaehlerNamen = computed(() => {
    const n = this.zaehlerFelder().map((f) => f.name);
    return n.length > 1 ? n.slice(0, -1).join(', ') + ' oder ' + n[n.length - 1] : n.join('');
  });

  protected schluessel(f: ZaehlerFeld): Zaehlerschluessel {
    return `zaehler${f.feld}`;
  }

  protected bisher(s: EingabeSchuetze): number {
    return s.ergebnisse.filter((e) => e.distanz !== this.distanz()).reduce((a, e) => a + e.ringe, 0);
  }

  protected tippen(s: EingabeSchuetze, feld: keyof Omit<Zeile, 'meldungen'>, wert: string): void {
    const zeile = { ...this.zeilen()[s.teilnehmerId], [feld]: wert.replace(/\D/g, '') };
    this.zeilen.set({ ...this.zeilen(), [s.teilnehmerId]: zeile });
    this.meldung.set(null);
    clearTimeout(this.zeitgeber.get(s.teilnehmerId));
    this.zeitgeber.set(s.teilnehmerId, setTimeout(() => void this.pruefen(s.teilnehmerId), 350));
  }

  /** Prüft eine Zeile beim Tippen. Die Regeln stehen im Server (Fachkern). */
  private async pruefen(id: number): Promise<void> {
    const z = this.zeilen()[id];
    const u = this.u();
    if (!z || !u) return;
    let meldungen: string[] = [];
    if (z.ringe !== '' && (this.nurRinge() || this.zaehlerFelder().every((f) => z[this.schluessel(f)] !== ''))) {
      const werte = (['zaehler1', 'zaehler2', 'zaehler3'] as Zaehlerschluessel[]).map((k) => (z[k] === '' ? null : +z[k]));
      const r = await firstValueFrom(this.api.pruefenSumme(Number(this.id()), id, this.distanz(), +z.ringe, werte,
        this.nurRinge())).catch(() => null);
      meldungen = r?.meldungen ?? [];
    }
    this.zeilen.set({ ...this.zeilen(), [id]: { ...this.zeilen()[id], meldungen } });
  }

  /** Enter springt ins nächste Feld, wie bei der Zifferntastatur erwartet. */
  protected naechstesFeld(ev: Event): void {
    ev.preventDefault();
    const felder = [...document.querySelectorAll<HTMLInputElement>('.eingabefeld')];
    const i = felder.indexOf(ev.target as HTMLInputElement);
    if (i >= 0 && i < felder.length - 1) felder[i + 1].focus();
    else (document.querySelector('.speichern-weiter') as HTMLButtonElement | null)?.focus();
  }

  protected artWaehlen(a: Eingabeart): void {
    this.art.set(a);
    localStorage.setItem(EINGABEART, a);
    this.distanzWaehlen(this.distanz());
  }

  /** Pfeil-Eingabe hat gespeichert: neue Daten mit neuen Versionen übernehmen. */
  protected pfeileGespeichert(neu: ScheibeDaten): void {
    this.daten.set(neu);
  }

  /** Distanz fertig: nächste offene Distanz dieser Scheibe, sonst nächste Scheibe, sonst Übersicht. */
  protected async pfeileFertig(neu: ScheibeDaten): Promise<void> {
    const offen = this.distanzNummern().find((n) => n > this.distanz()
      && neu.schuetzen.some((x) => x.distanzen >= n && !(x.ergebnisse.find((e) => e.distanz === n)?.pfeile?.length === vorgabeFuer(x, n).pfeile)));
    if (offen) {
      this.distanzWaehlen(offen);
      return;
    }
    const name = this.u()?.scheibenwort ?? 'Scheibe';
    if (neu.naechsteScheibe) {
      await this.router.navigate(['/eingabe', this.id(), neu.durchgang, neu.naechsteScheibe]);
      this.meldung.set(`${name} ${neu.scheibe} ist fertig.`);
    } else {
      await this.router.navigate(['/eingabe', this.id()]);
    }
  }

  protected nurRingeUmschalten(an: boolean): void {
    this.nurRinge.set(an);
    localStorage.setItem(NUR_RINGE, an ? '1' : '0');
    Object.keys(this.zeilen()).forEach((id) => void this.pruefen(Number(id)));
  }

  protected async speichern(weiter: boolean): Promise<void> {
    const d = this.daten();
    if (!d) return;
    const fehlend = this.schuetzen().filter((s) => {
      const z = this.zeilen()[s.teilnehmerId];
      return z.ringe !== '' && !this.nurRinge() && this.zaehlerFelder().some((f) => z[this.schluessel(f)] === '');
    });
    if (fehlend.length) {
      this.fehler.set(`Bei ${fehlend.map((s) => s.name).join(', ')} fehlen ${this.zaehlerNamen()}.`);
      return;
    }
    const eintraege = this.schuetzen().filter((s) => !this.istGesperrt(s)).map((s) => {
      const z = this.zeilen()[s.teilnehmerId];
      const alt = s.ergebnisse.find((e) => e.distanz === this.distanz());
      return {
        teilnehmerId: s.teilnehmerId,
        ringe: z.ringe === '' ? null : +z.ringe,
        zaehler1: z.zaehler1 === '' ? null : +z.zaehler1,
        zaehler2: z.zaehler2 === '' ? null : +z.zaehler2,
        zaehler3: z.zaehler3 === '' ? null : +z.zaehler3,
        version: alt ? alt.version : null,
      };
    });
    this.speichert.set(true);
    this.fehler.set(null);
    try {
      const neu = await firstValueFrom(this.api.speichern(Number(this.id()), d.durchgang, d.scheibe, this.distanz(),
        eintraege, geraetename() || 'unbekannt', this.nurRinge()));
      this.daten.set(neu);
      const name = this.u()?.scheibenwort ?? 'Scheibe';
      if (weiter && neu.naechsteScheibe) {
        await this.router.navigate(['/eingabe', this.id(), d.durchgang, neu.naechsteScheibe]);
        this.meldung.set(`${name} ${d.scheibe} ist gespeichert.`);
      } else if (weiter) {
        await this.router.navigate(['/eingabe', this.id()]);
      } else {
        this.distanzWaehlen(this.distanz());
        this.meldung.set(`${name} ${d.scheibe}, ${this.distanz()}. Durchgang ist gespeichert.`);
      }
    } catch (e) {
      this.fehler.set(fehlertext(e));
      await this.zettelNachladen(d);
    } finally {
      this.speichert.set(false);
    }
  }
}
