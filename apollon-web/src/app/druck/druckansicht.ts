import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { datumLesbar } from '../ablauf/stationen';
import { AbschlussApi, Auflagenplan, Druckdaten, DruckPerson, Ergebnisse, ErgebnisZeile } from '../api/abschluss-api';
import { AuflagenSchema } from '../shared/auflagen-schema';
import { fehlertext } from '../api/turnier-api';
import { TurnierLogo } from '../shared/turnier-logo';
import { vonSchiessleitung } from '../shared/schiessleitung';
import { Flagge } from '../shared/flagge';
import { Pflock } from '../shared/pflock';
import { FINALE_OFFEN } from '../wizard/abschluss/abschluss-logik';

export const DOKUMENT_TITEL: Record<string, string> = {
  STARTLISTE: 'Startliste',
  VEREINSLISTE: 'Vereinsliste',
  ALPHABETISCH: 'Startliste alphabetisch',
  SCHIESSZETTEL: 'Schießzettel',
  MANNSCHAFTEN: 'Mannschaftsliste',
  AUFLAGENPLAN: 'Auflagenplan für die Helfer',
  QRCODES: 'QR-Codes für die Scheiben',
  STARTKARTEN: 'Startkarten',
  STARTGELD: 'Startgeld je Verein',
  ERGEBNISLISTE: 'Ergebnisliste',
  SIEGEREHRUNG: 'Siegerehrung',
  URKUNDEN: 'Urkunden',
};

/**
 * Ziel des QR-Codes auf einem Schießzettel (07 D5): der Monitor mit ?klasse=, der auf den Finalbaum wechselt, sobald
 * die Klasse ein Finale hat. So bleibt der gedruckte Code gültig. Mehrere Klassen auf einem Blatt: alle Ergebnisse.
 */
export function liveAdresse(basis: string, turnier: string, klassen: number[]): string {
  const verschieden = [...new Set(klassen)];
  return `${basis}/monitor/${turnier}` + (verschieden.length === 1 ? `?klasse=${verschieden[0]}` : '');
}

/**
 * Ein Schießzettel: eine ganze Scheibe (alle Schützen nebeneinander) in einer Distanz auf einem A4-Blatt.
 * Bei Papiererfassung gibt es zwei Exemplare, eins schreibt die Gruppe AB, eins die Gruppe CD.
 * Bei elektronischer Erfassung reicht eins, es dient als Kontrolle.
 */
interface Zettel {
  durchgang: number;
  scheibe: number;
  distanz: number;
  titel: string;
  schuetzen: DruckPerson[];
  /** Alle Positionen der Scheibe (A bis D, bei 3D bis F). Freie Spalten bleiben leer für Nachmeldungen. */
  positionen: { position: string; person: DruckPerson | null }[];
  exemplar: number;
  exemplare: number;
  /** QR-Code oben rechts (07 D5): Live-Ergebnisse der Klasse. Stehen mehrere Klassen auf dem Blatt, alle. */
  live: string;
  liveBild: string;
}

/**
 * Druckfertige Seiten für Wizard 4 und 8. Drucken oder "Als PDF speichern" über den Druckdialog des Browsers.
 * Läuft offline, weil alles im Programm steckt.
 */
@Component({
  selector: 'app-druckansicht',
  imports: [Flagge, AuflagenSchema, Pflock, TurnierLogo],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './druckansicht.html',
})
export class Druckansicht {
  private readonly api = inject(AbschlussApi);

  readonly id = input.required<string>();
  readonly dokument = input.required<string>();
  /** Siegerehrung und Urkunden: bis zu welchem Platz. */
  readonly bis = input<string>('3');
  /** Schießzettel: 1 = Ergebnisse auf Papier, dann zwei Blätter je Scheibe und Distanz. */
  readonly papier = input<string>('0');
  /** Ergebnisliste nur für einen Durchgang, zum Aushängen nach dem Durchgang. */
  readonly durchgang = input<string>('');

  /** QR-Codes und Schießzettel: Adresse des Laptops im WLAN, z. B. http://192.168.178.73:8080 */
  readonly adresse = input<string>('');

  /** Urkunden: eine je Mannschaftsmitglied. */
  readonly jeMitglied = input<string>('0');

  protected readonly d = signal<Druckdaten | null>(null);
  /** Nur AUFLAGENPLAN (07 K3). */
  protected readonly ap = signal<Auflagenplan | null>(null);
  protected readonly e = signal<Ergebnisse | null>(null);
  protected readonly fehler = signal<string | null>(null);
  protected readonly datum = datumLesbar;
  protected readonly vonSchiessleitung = vonSchiessleitung;
  protected readonly finaleOffen = FINALE_OFFEN;
  protected readonly jetzt = new Date().toLocaleString('de-DE', { dateStyle: 'medium', timeStyle: 'short' });
  protected readonly titel = computed(() => DOKUMENT_TITEL[this.dokument()] ?? 'Druck');
  protected readonly bisPlatz = computed(() => Math.max(1, Number(this.bis()) || 3));
  /** PDF-Datei aus dem Server. */
  protected readonly pdfLink = computed(() => {
    if (this.dokument() !== 'ERGEBNISLISTE') {
      const q = new URLSearchParams();
      if (this.adresse()) q.set('adresse', this.adresse());
      if (this.papier() === '1') q.set('papier', 'true');
      if (this.dokument() === 'URKUNDEN' && this.jeMitglied() === '1') q.set('jeMitglied', 'true');
      if (['SIEGEREHRUNG', 'URKUNDEN'].includes(this.dokument())) q.set('bis', String(this.bisPlatz()));
      return `/api/turnier/${this.id()}/pdf/${this.dokument()}${q.size ? '?' + q : ''}`;
    }
    const dg = Number(this.durchgang()) || null;
    return `/api/turnier/${this.id()}/pdf/ERGEBNISLISTE${dg ? '?durchgang=' + dg : ''}`;
  });

  constructor() {
    effect(() => {
      const id = Number(this.id());
      const dok = this.dokument();
      const dg = Number(this.durchgang()) || null;
      void this.laden(id, dok, dg);
    });
  }

  private async laden(id: number, dok: string, durchgang: number | null): Promise<void> {
    try {
      if (['ERGEBNISLISTE', 'SIEGEREHRUNG', 'URKUNDEN'].includes(dok)) {
        this.e.set(await firstValueFrom(this.api.ergebnisse(id, dok === 'ERGEBNISLISTE' ? durchgang : null)));
      }
      if (dok === 'AUFLAGENPLAN') this.ap.set(await firstValueFrom(this.api.auflagenplan(id)));
      this.d.set(await firstValueFrom(this.api.druck(id)));
      document.title = `${this.titel()} ${this.d()?.turnier.name ?? ''}`;
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  /** Offene Frage "Wird diese Liste ausgehängt?" und was danach passieren soll (04 Nr. 33). */
  protected readonly aushangFrage = signal<'drucken' | 'pdf' | null>(null);

  protected drucken(): void {
    if (this.dokument() === 'ERGEBNISLISTE') this.aushangFrage.set('drucken');
    else window.print();
  }

  /** Nur die Ergebnisliste fragt nach dem Aushang, alle anderen PDF öffnen sofort. */
  protected pdfOeffnen(): void {
    const link = this.pdfLink();
    if (this.dokument() === 'ERGEBNISLISTE') this.aushangFrage.set('pdf');
    else if (link) window.open(link, '_blank');
  }

  /** Uhrzeit aus einem Zeitpunkt, z. B. "18:00 Uhr". */
  protected zeit(iso: string): string {
    return iso.slice(11, 16) + ' Uhr';
  }

  /**
   * Ja merkt sich den Aushang. Ab dann braucht jede Korrektur dieser Startgruppe eine Begründung.
   * Das PDF öffnet sich sofort, sonst hält der Browser das neue Fenster für ungewollt.
   */
  protected async aushangAntwort(ja: boolean): Promise<void> {
    const was = this.aushangFrage();
    this.aushangFrage.set(null);
    const link = this.pdfLink();
    // Fenster sofort öffnen, sonst hält der Browser es für ungewollt. Die Adresse folgt nach dem Aushang,
    // damit das PDF schon das Ende der Einspruchsfrist enthält.
    const fenster = was === 'pdf' && link ? window.open('about:blank', '_blank') : null;
    if (ja) {
      try {
        await firstValueFrom(this.api.aushang(Number(this.id()), Number(this.durchgang()) || null));
        // Neu laden, damit die Einspruchsfrist auf dem Ausdruck steht
        if (this.e()?.einspruchMinuten) {
          this.e.set(await firstValueFrom(this.api.ergebnisse(Number(this.id()), Number(this.durchgang()) || null)));
        }
      } catch (e) {
        fenster?.close();
        this.fehler.set(fehlertext(e));
        return;
      }
    }
    if (fenster && link) fenster.location.href = link;
    // Nach dem Schließen des Dialogs, damit er nicht mitgedruckt wird
    if (was === 'drucken') setTimeout(() => window.print());
  }

  /** Ende der Einspruchsfrist auf Seite 1 (DBSV WKO 1.10.4). Gleicher Text wie im PDF. */
  protected einspruch(minuten: number, bis: string | null): string {
    if (!bis) return `Einsprüche sind bis ${minuten} Minuten nach dem Aushang möglich.`;
    const d = new Date(bis);
    return `Einsprüche sind bis ${d.toLocaleTimeString('de-DE', { hour: '2-digit', minute: '2-digit' })} Uhr möglich (${minuten} Minuten nach dem ersten Aushang).`;
  }

  protected vermerk(zeitpunkt: string): string {
    const d = new Date(zeitpunkt);
    return `Nach dem Abschluss geändert am ${d.toLocaleDateString('de-DE')} um ${d.toLocaleTimeString('de-DE', { hour: '2-digit', minute: '2-digit' })} Uhr. Die Änderungen stehen im Änderungsprotokoll.`;
  }

  /** Die Druckansicht öffnet sich in einem eigenen Tab. Ohne Tab-Historie zurück zur Übersicht. */
  protected schliessen(): void {
    window.close();
    if (!window.closed) location.href = `/turnier/${this.id()}`;
  }

  protected platz(p: DruckPerson): string {
    return p.scheibe ? `${p.scheibe}${p.position ?? ''}` : '';
  }

  protected durchgaenge(): number[] {
    return (this.d()?.durchgaenge ?? []).map((x) => x.nummer);
  }

  protected imDurchgang(n: number): DruckPerson[] {
    return (this.d()?.teilnehmer ?? []).filter((p) => p.durchgang === n);
  }

  /** Tag und Uhrzeit eines Durchgangs, z. B. "Freitag, 15.01.2027, 18:00 Uhr". */
  protected startzeit(n: number): string {
    const dg = this.d()?.durchgaenge.find((x) => x.nummer === n);
    if (!dg) return '';
    const tag = new Date(dg.datum + 'T12:00:00').toLocaleDateString('de-DE', { weekday: 'long' });
    return `${tag}, ${datumLesbar(dg.datum)}${dg.startzeit ? ', ' + dg.startzeit.slice(11, 16) + ' Uhr' : ''}`;
  }

  /** Spalte Pflock nur im Parcours (14 M6). */
  protected readonly mitPflock = computed(() => !!this.d()?.teilnehmer.some((p) => p.pflock));
  protected readonly alphabetisch = computed(() =>
    [...(this.d()?.teilnehmer ?? [])].sort((a, b) => `${a.nachname} ${a.vorname}`.localeCompare(`${b.nachname} ${b.vorname}`, 'de')));

  protected readonly vereine = computed(() => {
    const m = new Map<string, DruckPerson[]>();
    for (const p of this.alphabetisch()) {
      const v = p.verein ?? 'ohne Verein';
      m.set(v, [...(m.get(v) ?? []), p]);
    }
    return [...m.entries()].sort((a, b) => a[0].localeCompare(b[0], 'de')).map(([verein, personen]) => {
      const jeTeam = this.d()?.turnier.startgeldMannschaft ?? null;
      const teams = jeTeam === null ? [] : (this.d()?.mannschaften ?? []).filter((m) => (m.verein ?? 'ohne Verein') === verein);
      return { verein, personen, teams, startgeld: personen.reduce((s, p) => s + (p.startgeld ?? 0), 0) + teams.length * (jeTeam ?? 0) };
    });
  });

  protected readonly zettel = computed<Zettel[]>(() => {
    const d = this.d();
    if (!d) return [];
    const exemplare = this.papier() === '1' ? 2 : 1;
    const basis = (this.adresse() || location.origin).replace(/\/$/, '');
    const jeScheibe = new Map<string, DruckPerson[]>();
    for (const p of d.teilnehmer.filter((x) => x.scheibe)) {
      const k = `${p.durchgang}|${String(p.scheibe).padStart(4, '0')}`;
      jeScheibe.set(k, [...(jeScheibe.get(k) ?? []), p]);
    }
    const out: Zettel[] = [];
    for (const [k, schuetzen] of [...jeScheibe.entries()].sort((a, b) => a[0].localeCompare(b[0]))) {
      const [durchgang] = k.split('|').map(Number);
      const titel = d.durchgaenge.find((x) => x.nummer === durchgang)?.titelZettel ?? d.turnier.gesamttitel;
      const sortiert = [...schuetzen].sort((a, b) => (a.position ?? '').localeCompare(b.position ?? ''));
      const distanzen = Math.max(...sortiert.map((p) => p.distanzen));
      for (let dist = 1; dist <= distanzen; dist++) {
        // Schützen mit weniger Distanzen (z. B. Schüler C) stehen nur auf den Blättern ihrer Distanzen
        const auf = sortiert.filter((p) => p.distanzen >= dist);
        const anzahl = Math.max(d.turnier.typ === 'DREI_D' ? 6 : 4, ...auf.map((p) => (p.position ?? 'A').charCodeAt(0) - 64));
        const positionen = Array.from({ length: anzahl }, (_, i) => String.fromCharCode(65 + i))
          .map((position) => ({ position, person: auf.find((p) => p.position === position) ?? null }));
        const live = liveAdresse(basis, this.id(), auf.map((p) => p.klasseNummer));
        const liveBild = '/api/qr.svg?text=' + encodeURIComponent(live);
        for (let ex = 1; ex <= exemplare; ex++) {
          out.push({ durchgang, scheibe: sortiert[0].scheibe!, distanz: dist, titel, schuetzen: auf, positionen, exemplar: ex, exemplare, live, liveBild });
        }
      }
    }
    return out;
  });

  protected passen(): number[] {
    const t = this.d()!.turnier;
    return Array.from({ length: Math.ceil(t.pfeileProDistanz / t.pfeileProPasse) }, (_, i) => i + 1);
  }

  /**
   * Spaltenbreiten in mm für den Schießzettel (A4 quer, 277 mm nutzbar).
   * Pfeil und Passensumme sind höchstens 2 Zeichen (oder M), die Gesamtsumme 3 Stellen.
   * Bei vielen Pfeilen je Passe oder 6 Schützen werden die Pfeilfelder schmaler, nie breiter als 9 mm.
   */
  protected breiten(spalten: number): { nr: number; pfeil: number; summe: number; gesamt: number; tabelle: number } {
    const verfuegbar = (277 - 8 - (spalten - 1) * 2.5) / spalten;
    const nr = 6;
    const summe = 9;
    const gesamt = 12;
    const n = this.spalten().length;
    const pfeil = Math.min(9, (verfuegbar - nr - summe - gesamt) / n);
    return { nr, pfeil, summe, gesamt, tabelle: nr + n * pfeil + summe + gesamt };
  }

  /**
   * Höchstens 3 Pfeile je Reihe. Im Freien (6 Pfeile je Passe) steht eine Passe deshalb in zwei Reihen,
   * mit nur einem Feld für die Passensumme und einem für die Gesamtsumme.
   */
  protected spalten(): number[] {
    return Array.from({ length: Math.min(3, this.d()!.turnier.pfeileProPasse) }, (_, i) => i + 1);
  }

  protected reihenJePasse(): number[] {
    return Array.from({ length: Math.ceil(this.d()!.turnier.pfeileProPasse / 3) }, (_, i) => i);
  }

  protected pfeile(): number[] {
    return Array.from({ length: this.d()!.turnier.pfeileProPasse }, (_, i) => i + 1);
  }

  /** Siegerehrung und Urkunden: Zeilen bis zum gewählten Platz. */
  protected bisZum(zeilen: ErgebnisZeile[]): ErgebnisZeile[] {
    return zeilen.filter((z) => z.platz !== null && z.platz <= this.bisPlatz());
  }

  /** Mannschaften für die Siegerehrung, der Sieger zuletzt wie beim Einzel. */
  /** Geehrt wird, wer einen Platz hat, beim DFBV erst ab zwei Mannschaften (8.2.2). */
  protected geehrteTeams(m: Ergebnisse['mannschaften'][number]) {
    return m.ohneEhrung ? [] : m.zeilen.filter((z) => z.platz !== null && z.platz <= this.bisPlatz()).reverse();
  }

  /** „812 Ringe“ oder bei der Mixed Mannschaft des DFBV „2712,40 Punkte“ */
  protected wert(z: { ringe: number | null; punkte?: string | null }, dativ = false): string {
    return z.punkte ? `${z.punkte} Punkte${dativ ? 'n' : ''}` : `${z.ringe} Ringe${dativ ? 'n' : ''}`;
  }

  protected namen(mitglieder: { name: string }[]): string {
    return mitglieder.map((m) => m.name).join(', ');
  }

  /** Noch nicht alle Ergebnisse da: dann ist es ein Zwischenstand. */
  protected readonly zwischenstand = computed(() =>
    (this.e()?.klassen ?? []).some((k) => k.zeilen.some((z) => !z.vollstaendig))
    || (!!this.e()?.nurMannschaften && this.e()!.mannschaften.some((m) => m.zeilen.some((z) => z.mitglieder.some((x) => x.ringe === null)))));

  /** QR-Codes: je Startgruppe und Scheibe ein Code, der direkt auf die Eingabe dieser Scheibe führt. */
  protected readonly qrcodes = computed(() => {
    const d = this.d();
    if (!d) return [];
    const basis = (this.adresse() || location.origin).replace(/\/$/, '');
    const paare = new Map<string, { durchgang: number; scheibe: number }>();
    for (const p of d.teilnehmer) {
      if (p.scheibe) paare.set(`${p.durchgang}|${String(p.scheibe).padStart(4, '0')}`, { durchgang: p.durchgang, scheibe: p.scheibe });
    }
    return [...paare.entries()].sort((a, b) => a[0].localeCompare(b[0])).map(([, x]) => {
      const ziel = `${basis}/eingabe/${this.id()}/${x.durchgang}/${x.scheibe}`;
      return { ...x, ziel, bild: '/api/qr.svg?text=' + encodeURIComponent(ziel) };
    });
  });

  protected readonly urkunden = computed(() => {
    const e = this.e();
    if (!e) return [];
    const out: { name: string; verein: string | null; platz: number; klasse: string; wert: string }[] = [];
    for (const k of e.klassen) {
      // Einzelstarter ohne Limit bekommt keine Urkunde (DFBV 8.1.2)
      if (k.ohneTitel) continue;
      for (const z of this.bisZum(k.zeilen)) {
        out.push({ name: `${z.vorname} ${z.nachname}`, verein: z.verein, platz: z.platz!, klasse: k.name,
          wert: z.ausFinale ? 'im Finale' : `${k.finaleOffen ? 'in der Qualifikation ' : ''}mit ${z.ringe} Ringen` });
      }
    }
    for (const m of e.mannschaften) {
      const quali = m.finaleOffen ? 'in der Qualifikation ' : '';
      for (const z of this.geehrteTeams(m).reverse()) {
        if (this.jeMitglied() === '1') {
          for (const mg of z.mitglieder) out.push({ name: mg.name, verein: z.vereinszusatz ? `${z.name}, ${z.vereinszusatz}` : z.name, platz: z.platz!, klasse: m.titel, wert: `${quali}mit der Mannschaft ${z.name}` });
        } else {
          out.push({ name: z.name, verein: z.verein === z.name ? null : z.verein, platz: z.platz!, klasse: m.titel, wert: `${quali}mit ${this.wert(z, true)}` });
        }
      }
    }
    return out;
  });
}
