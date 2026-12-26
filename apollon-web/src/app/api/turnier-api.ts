import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export type Turniertyp = 'HALLE' | 'FREILUFT' | 'FELD' | 'DREI_D';
export type Ampel = 'GRAU' | 'GELB' | 'GRUEN';
/** Regelwerk eines Turniers (07 Phase B). */
export type Regelwerk = 'DSB' | 'WA' | 'DBSV' | 'IFAA';

export interface RegelwerkWahl {
  schluessel: Regelwerk;
  bezeichnung: string;
  beschreibung: string;
  vorgeschlagen: boolean;
}

export interface TypVorschlag {
  typ: Turniertyp;
  bezeichnung: string;
  standardDistanzen: number;
  maxDistanzen: number;
  pfeileProDistanz: number;
  maxScheiben: number;
  zaehler1: string;
  zaehler2: string;
  finaleMoeglich: boolean;
  maxDurchgaenge: number;
  regelwerk?: Regelwerk;
  /** Schlüssel der Runde im Regelwerk, z. B. "FLINT". */
  runde?: string;
  hinweis?: string | null;
  /** "m" oder "yd". */
  entfernungEinheit?: string;
  parcours?: boolean;
  /** „Wo steht die Schießleitung?“ (09 K6). Leer, wenn W1 nicht fragt (Feld, Wald, 3D). */
  schiessleitung?: SchiessleitungWahl[];
  /** „Scheiben“ oder bei Feld und 3D „Ziele“ (11 L1). */
  scheibenwort?: string;
}

/** LINKS bei Scheibe 1, RECHTS bei der letzten Scheibe, KEINE nur in der Halle (04 Nr. 60). */
export type Schiessleitung = 'LINKS' | 'RECHTS' | 'KEINE';

export interface SchiessleitungWahl {
  wert: Schiessleitung;
  text: string;
  vorgeschlagen: boolean;
}

export interface KlassenVorschlag {
  bogenart: string;
  bogenartBezeichnung: string;
  altersklasse: string;
  geschlecht: string;
  bezeichnung: string;
  spoZiffer: string | null;
  bogenklasse?: string;
  altersgruppe?: string;
  /** Name der Altersgruppe für beide Geschlechter, z. B. "Damen und Herren". */
  altersgruppeBezeichnung?: string;
  hinweis?: string | null;
  /** Vorauswahl der Finalgröße für diese Klasse, 0 heißt kein Finale (11 L2). */
  finalgroesse?: number;
}

export interface KlassenAuswahl {
  klassen: KlassenVorschlag[];
  finalgroessen: number[];
  finalgroesseVorschlag: number;
  /** Hinweise zu Bogenklassen, die die Runde nicht anbietet. */
  hinweise?: string[];
}

export interface RegelVorschlag {
  schluessel: string;
  bezeichnung: string;
  minSchuetzen: number;
  maxSchuetzen: number;
  gewertet: number;
  vorgeschlagen: boolean;
}

export interface MeisterschaftsVorschlag {
  vorhanden: boolean;
  ausTurnier: string | null;
  startgeld: number | null;
  qualiRinge: number | null;
  qualiAnzahl: number | null;
  einladung: string | null;
  bankverbindung: string | null;
  startkarte: string | null;
}

export interface KlassenAngabe {
  bogenart: string;
  altersklasse: string;
  geschlecht: string;
  finalgroesse: number;
  durchgang: number | null;
  /** Plätze der Klasse (11 L1), nur wenn die Plätze auf die Klassen verteilt werden. */
  plaetze?: number | null;
}

/** Eine Klasse für die Platzrechnung (11 L1). schluessel ist frei gewählt und kommt zurück. */
export interface PlatzKlasse {
  schluessel: string;
  gewicht: number | null;
  startgruppe: number | null;
  plaetze: number | null;
}

export interface PlatzAnfrage {
  scheiben: number | null;
  schuetzenJeScheibe: number;
  durchgaenge: number;
  klassen: PlatzKlasse[];
}

export interface PlatzAntwort {
  /** Plätze im Turnier, null ohne Scheiben */
  gesamt: number | null;
  jeStartgruppe: number[];
  verteilt: number;
  /** mehr verteilt als vorhanden, nur eine Warnung */
  zuViel: boolean;
  /** Plätze je Klasse nach Anteil, leer ohne Anteile */
  vorschlag: Record<string, number>;
}

export interface AnlageAnfrage {
  name: string;
  typ: Turniertyp;
  regelwerk?: Regelwerk;
  runde?: string | null;
  datum: string;
  ort: string;
  veranstalter: string;
  durchgaenge: number;
  distanzen: number;
  termine: { datum: string; uhrzeit: string | null }[];
  meisterschaft: boolean;
  finale: boolean;
  rekorde: boolean;
  mannschaften: boolean;
  folgendesSportjahr: boolean;
  /** Nur bei Meisterschaft, dort Pflicht. */
  ebene: Ebene | null;
  /** Schützen starten für verschiedene Länder (07 C5). */
  international?: boolean;
  /** Wo die Schießleitung steht (09 K6), null = Vorschlag des Servers. */
  schiessleitung?: Schiessleitung | null;
  /** Welche Rekorde zählen hier (07 F2), nur mit Rekorden. */
  rekordebenen?: RekordWahl[];
  /** Vorlage oder Turnier des Vorjahres, aus dem W1 gefüllt wurde (07 G1). Der Server übernimmt daraus, was W1 nicht fragt. */
  vorlage?: unknown;
  vorjahr?: number | null;
  /** Scheiben für das ganze Turnier und Plätze je Klasse (11 L1, 04 Nr. 61 und 63). */
  scheiben?: number | null;
  schuetzenJeScheibe?: number;
  plaetzeJeKlasse?: boolean;
  mindestzahlKlasse?: number | null;
  klassen: KlassenAngabe[];
  mannschaftsregel: string | null;
  vereinsmannschaften: boolean;
  meisterschaftsdaten: {
    startgeld: number | null;
    qualiRinge: number | null;
    qualiAnzahl: number | null;
    einladung: string;
    bankverbindung: string;
    startkarte: string;
  } | null;
}

/** Ebene einer Meisterschaft (SpO 0.1.5, später Meldekette und Rekorde). */
export type Ebene = 'VEREIN' | 'KREIS' | 'BEZIRK' | 'LAND' | 'DEUTSCH';

export interface EbeneWahl {
  wert: Ebene;
  text: string;
}

/**
 * Schritt 4: Sportjahr nach SpO 0.1.5. folgendesSportjahr ist wahr, wenn die Klassen des folgenden Sportjahres
 * erlaubt sind (unterhalb der Landesmeisterschaft, Oktober bis Dezember). Dann werden sie auch vorgeschlagen.
 */
export interface SportjahrVorschlag {
  sportjahr: number;
  folgendesSportjahr: boolean;
  folgendes: number;
  /** Warum das folgende Sportjahr erlaubt ist. */
  begruendung?: string | null;
}

export interface TurnierDaten {
  id: number;
  name: string;
  typ: Turniertyp;
  typBezeichnung: string;
  datum: string;
  ort: string | null;
  veranstalter: string | null;
  gesamttitel: string;
  durchgaenge: number;
  distanzen: number;
  meisterschaft: boolean;
  finale: boolean;
  rekorde: boolean;
  mannschaften: boolean;
  mannschaftsregel: string | null;
  vereinsmannschaften: boolean;
  wizardSchritt: number;
  durchgangsplan: { nummer: number; titel: string; titelZettel: string; datum: string; startzeit: string | null }[];
  klassen: { nummer: number; name: string; spoZiffer: string | null; durchgang: number | null; finalgroesse: number }[];
  abgeschlossen: boolean;
  /** Sportjahr, nach dem die Altersklassen ermittelt werden. */
  sportjahr: number;
  folgendesSportjahr: boolean;
  ebene: Ebene | null;
  /** Flaggen und Länderkürzel zeigen (07 C5). */
  international?: boolean;
}

export interface StationDaten {
  nummer: number;
  station: string;
  titel: string;
  ampel: Ampel;
}

export interface Ablauf {
  turnier: TurnierDaten;
  stationen: StationDaten[];
  naechster: { nummer: number; text: string } | null;
}

const WIZARD = '/api/wizard/turnier';

@Injectable({ providedIn: 'root' })
export class TurnierApi {
  private readonly http = inject(HttpClient);

  regelwerke(): Observable<RegelwerkWahl[]> {
    return this.http.get<RegelwerkWahl[]>(`${WIZARD}/regelwerke`);
  }

  typen(regelwerk: Regelwerk = 'DSB'): Observable<TypVorschlag[]> {
    return this.http.get<TypVorschlag[]>(`${WIZARD}/typen`, { params: { regelwerk } });
  }

  klassenauswahl(typ: Turniertyp, meisterschaft: boolean, regelwerk: Regelwerk = 'DSB', runde: string | null = null): Observable<KlassenAuswahl> {
    const params: Record<string, string | boolean> = runde ? { meisterschaft, regelwerk, runde } : { meisterschaft, regelwerk };
    return this.http.get<KlassenAuswahl>(`${WIZARD}/klassenauswahl/${typ}`, { params });
  }

  mannschaftsregeln(meisterschaft: boolean, regelwerk: Regelwerk = 'DSB', runde: string | null = null): Observable<RegelVorschlag[]> {
    const params: Record<string, string | boolean> = runde ? { meisterschaft, regelwerk, runde } : { meisterschaft, regelwerk };
    return this.http.get<RegelVorschlag[]>(`${WIZARD}/mannschaftsregeln`, { params });
  }

  ebenen(): Observable<EbeneWahl[]> {
    return this.http.get<EbeneWahl[]>(`${WIZARD}/ebenen`);
  }

  sportjahrvorschlag(datum: string, ebene: Ebene | null, regelwerk: Regelwerk = 'DSB', runde: string | null = null): Observable<SportjahrVorschlag> {
    const params: Record<string, string> = { datum, regelwerk };
    if (ebene) params['ebene'] = ebene;
    if (runde) params['runde'] = runde;
    return this.http.get<SportjahrVorschlag>(`${WIZARD}/vorschlag/sportjahr`, { params });
  }

  meisterschaftsvorschlag(): Observable<MeisterschaftsVorschlag> {
    return this.http.get<MeisterschaftsVorschlag>(`${WIZARD}/vorschlag/meisterschaft`);
  }

  /** Plätze aus Scheiben und Startgruppen und ihr Vorschlag je Klasse (11 L1). */
  plaetze(a: PlatzAnfrage): Observable<PlatzAntwort> {
    return this.http.post<PlatzAntwort>(`${WIZARD}/plaetze`, a);
  }

  anlegen(a: AnlageAnfrage): Observable<TurnierDaten> {
    return this.http.post<TurnierDaten>(WIZARD, a);
  }

  liste(): Observable<TurnierDaten[]> {
    return this.http.get<TurnierDaten[]>(`${WIZARD}/liste`);
  }

  ablauf(id: number): Observable<Ablauf> {
    return this.http.get<Ablauf>(`/api/turnier/${id}/ablauf`);
  }
}

/** Der Server liefert Fehler als ProblemDetail mit deutschem Text. */
export function fehlertext(e: unknown): string {
  if (e instanceof HttpErrorResponse) {
    if (e.status === 0) return 'Der Laptop mit Apollon ist nicht erreichbar. Ist das WLAN verbunden?';
    const detail = (e.error as { detail?: string } | null)?.detail;
    if (detail) return detail;
  }
  return 'Etwas ist schiefgegangen. Bitte noch einmal versuchen.';
}

/**
 * Eine in W1 gewählte Rekordebene (07 F2).
 *
 * @param gebiet Kreis, Bezirk, Land oder Verein, bei Deutschland und Welt leer
 * @param gleichstand zählt ein gleiches Ergebnis als Rekord (nur Verein bis Land, 04_Offene_Fragen Nr. 28)
 */
export interface RekordWahl {
  ebene: string;
  gebiet: string | null;
  gleichstand: boolean;
}
