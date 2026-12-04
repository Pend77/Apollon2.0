import { ChangeDetectionStrategy, Component, computed, signal } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { DsBlatt, DsRing, DsSchalter, DsSegment, SegmentWahl } from '../design/bausteine';
import { AmpelWert } from '../design/design-logik';

type Ansicht = 'start' | 'turnier' | 'wizard' | 'eingabe' | 'monitor' | 'bausteine';
type Thema = 'system' | 'hell' | 'dunkel';
type Breite = 'laptop' | 'tablet';

type Station = { nummer: number; titel: string; icon: string; ampel: AmpelWert; status: string; erledigt?: number; gesamt?: number };

/** Beispieldaten, nur für den Entwurf. */
const STATIONEN: Station[] = [
  { nummer: 1, titel: 'Turnier', icon: 'turnier', ampel: 'GRUEN', status: 'erledigt' },
  { nummer: 2, titel: 'Teilnehmer', icon: 'teilnehmer', ampel: 'GRUEN', status: '48 gemeldet' },
  { nummer: 3, titel: 'Scheibenplan', icon: 'scheibenplan', ampel: 'GRUEN', status: 'erledigt' },
  { nummer: 4, titel: 'Drucken', icon: 'drucken', ampel: 'GELB', status: '5 von 7 gedruckt', erledigt: 5, gesamt: 7 },
  { nummer: 5, titel: 'Turniertag', icon: 'turniertag', ampel: 'GELB', status: '37 von 48 Ergebnissen', erledigt: 37, gesamt: 48 },
  { nummer: 6, titel: 'Gleichstände', icon: 'gleichstand', ampel: 'GRAU', status: 'noch nicht dran' },
  { nummer: 7, titel: 'Finale', icon: 'finale', ampel: 'GRAU', status: 'noch nicht dran' },
  { nummer: 8, titel: 'Abschluss', icon: 'abschluss', ampel: 'GRAU', status: 'noch nicht dran' },
];

const MONITOR = [
  {
    klasse: 'Recurve Herren',
    zeilen: [
      { platz: 1, name: 'Jonas Becker', verein: 'BSC Nordheide', d: [287, 291], summe: 578 },
      { platz: 2, name: 'Lukas Wagner', verein: 'SV Altenbruch', d: [284, 289], summe: 573 },
      { platz: 3, name: 'Tim Hoffmann', verein: 'TSV Lindenau', d: [286, 283], summe: 569 },
      { platz: 4, name: 'Felix Schulz', verein: 'BSC Nordheide', d: [279, 285], summe: 564 },
      { platz: null, name: 'Max Richter', verein: 'SG Wiesental', d: [281], summe: 281 },
    ],
  },
  {
    klasse: 'Compound Damen',
    zeilen: [
      { platz: 1, name: 'Anna Keller', verein: 'SV Altenbruch', d: [294, 296], summe: 590 },
      { platz: 2, name: 'Lea Braun', verein: 'TSV Lindenau', d: [292, 293], summe: 585 },
      { platz: 3, name: 'Mia Krüger', verein: 'BSC Nordheide', d: [289, 291], summe: 580 },
    ],
  },
  {
    klasse: 'Blankbogen Master',
    zeilen: [
      { platz: 1, name: 'Peter Lang', verein: 'SG Wiesental', d: [251, 262], summe: 513 },
      { platz: 2, name: 'Uwe Fischer', verein: 'TSV Lindenau', d: [248, 255], summe: 503 },
    ],
  },
];

type Schuetze = { pos: string; name: string; klasse: string; pfeile: (string | null)[]; bisher: number };

/**
 * Entwurf des Designsystems (07 A3) zum Anschauen und Freigeben.
 * Zeigt Startseite, Turnier mit Ablaufleiste, einen Wizard-Schritt, die Tablet-Eingabe und den Monitor
 * mit Beispieldaten. Die echten Seiten werden erst nach der Freigabe umgestellt.
 */
@Component({
  selector: 'app-entwurf-seite',
  imports: [NgTemplateOutlet, DsSegment, DsSchalter, DsRing, DsBlatt],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './entwurf-seite.html',
})
export class EntwurfSeite {
  protected readonly ansichten: SegmentWahl<Ansicht>[] = [
    { wert: 'start', text: 'Startseite' },
    { wert: 'turnier', text: 'Turnier' },
    { wert: 'wizard', text: 'Wizard' },
    { wert: 'eingabe', text: 'Tablet' },
    { wert: 'monitor', text: 'Monitor' },
    { wert: 'bausteine', text: 'Bausteine' },
  ];
  protected readonly themen: SegmentWahl<Thema>[] = [
    { wert: 'system', text: 'Wie Gerät' },
    { wert: 'hell', text: 'Hell' },
    { wert: 'dunkel', text: 'Dunkel' },
  ];
  protected readonly breiten: SegmentWahl<Breite>[] = [
    { wert: 'laptop', text: 'Laptop' },
    { wert: 'tablet', text: 'Tablet' },
  ];

  protected readonly ansicht = signal<Ansicht>('start');
  protected readonly thema = signal<Thema>('system');
  protected readonly breite = signal<Breite>('laptop');
  protected readonly themaAttr = computed(() => (this.thema() === 'system' ? null : this.thema()));

  protected readonly stationen = STATIONEN;
  protected readonly naechste = STATIONEN[4];
  protected readonly monitor = MONITOR;

  // Wizard-Schritt
  protected readonly ort = signal<'halle' | 'freien'>('halle');
  protected readonly meisterschaft = signal(false);
  protected readonly finale = signal(true);
  protected readonly mannschaften = signal(true);
  protected readonly infoOffen = signal(false);
  protected readonly orte: SegmentWahl<'halle' | 'freien'>[] = [
    { wert: 'halle', text: 'In der Halle' },
    { wert: 'freien', text: 'Im Freien' },
  ];

  // Tablet-Eingabe
  protected readonly tasten = ['X', '10', '9', '8', '7', '6', '5', '4', '3', '2', '1', 'M'];
  protected readonly schuetzen = signal<Schuetze[]>([
    { pos: 'A', name: 'Jonas Becker', klasse: 'Recurve Herren', pfeile: ['10', '9', '9'], bisher: 287 },
    { pos: 'B', name: 'Lukas Wagner', klasse: 'Recurve Herren', pfeile: ['X', '10', null], bisher: 284 },
    { pos: 'C', name: 'Anna Keller', klasse: 'Compound Damen', pfeile: [null, null, null], bisher: 294 },
    { pos: 'D', name: 'Peter Lang', klasse: 'Blankbogen Master', pfeile: [null, null, null], bisher: 251 },
  ]);
  protected readonly cursor = signal<{ s: number; p: number }>({ s: 1, p: 2 });

  // Bausteine
  protected readonly blattOffen = signal(false);
  protected readonly musterSchalter = signal(true);
  protected readonly musterSegment = signal<'einzel' | 'mannschaft' | 'mixed'>('einzel');
  protected readonly musterSegmente: SegmentWahl<'einzel' | 'mannschaft' | 'mixed'>[] = [
    { wert: 'einzel', text: 'Einzel' },
    { wert: 'mannschaft', text: 'Mannschaft' },
    { wert: 'mixed', text: 'Mixed' },
  ];

  protected wert(w: string | null): number {
    if (w == null || w === 'M') return 0;
    return w === 'X' ? 10 : Number(w);
  }

  protected summe(s: Schuetze): number {
    return s.pfeile.reduce((a, w) => a + this.wert(w), 0);
  }

  protected farbe(w: string | null): string {
    if (w == null) return 'neutral';
    if (w === 'M') return 'm';
    const n = this.wert(w);
    if (n >= 9) return 'gold';
    if (n >= 7) return 'rot';
    if (n >= 5) return 'blau';
    if (n >= 3) return 'schwarz';
    return 'weiss';
  }

  protected tippen(w: string): void {
    const { s, p } = this.cursor();
    this.schuetzen.update((liste) => liste.map((x, i) => (i === s ? { ...x, pfeile: x.pfeile.map((v, j) => (j === p ? w : v)) } : x)));
    // nächster Pfeil, sonst nächster Schütze wie auf dem Schießzettel
    if (p < 2) this.cursor.set({ s, p: p + 1 });
    else this.cursor.set({ s: (s + 1) % this.schuetzen().length, p: 0 });
  }

  protected loeschen(): void {
    const { s, p } = this.cursor();
    this.schuetzen.update((liste) => liste.map((x, i) => (i === s ? { ...x, pfeile: x.pfeile.map((v, j) => (j === p ? null : v)) } : x)));
  }
}
