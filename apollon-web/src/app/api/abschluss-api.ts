import { PflockFarbe } from '../shared/pflock';
import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Figur } from './planung-api';

export interface DruckPerson {
  id: number;
  startnummer: number | null;
  vorname: string;
  nachname: string;
  verein: string | null;
  klasse: string;
  klasseNummer: number;
  durchgang: number;
  scheibe: number | null;
  position: string | null;
  distanzen: number;
  geburtsdatum: string | null;
  passnummer: string | null;
  startgeld: number | null;
  mannschaft: string | null;
  auflage: string | null;
  entfernung: number | null;
  /** Land nach IOC und Dateiname der Flagge, nur bei internationalen Turnieren (07 C5). */
  nation?: string | null;
  flagge?: string | null;
  /** nur im Parcours (14 M6) */
  pflock?: PflockFarbe | null;
}

export interface Druckdaten {
  turnier: {
    name: string; gesamttitel: string; typ: string; typBezeichnung: string; datum: string; ort: string | null;
    veranstalter: string | null; zaehler1: string; zaehler2: string; pfeileProDistanz: number; pfeileProPasse: number;
    scheibenwort: string; meisterschaft: boolean; einladung: string | null; bankverbindung: string | null; startkarte: string | null;
    /** "m" oder "yd". */
    entfernungEinheit?: string;
    international?: boolean;
    /** Startgeld je Mannschaft (14 M10), null = keins. */
    startgeldMannschaft?: number | null;
  };
  durchgaenge: { nummer: number; titel: string; titelZettel: string; datum: string; startzeit: string | null }[];
  teilnehmer: DruckPerson[];
  mannschaften: { name: string; klasse: string; verein: string | null; mitglieder: string[] }[];
  dokumente: { schluessel: string; titel: string; pflicht: boolean; gedruckt: boolean }[];
  warnungen: string[];
  /** Was fehlt, mit den Namen der Teilnehmer oder Vereine (14 M10). */
  luecken?: { text: string; namen: string[] }[];
}

export interface ErgebnisZeile {
  platz: number | null;
  teilnehmerId: number;
  vorname: string;
  nachname: string;
  verein: string | null;
  durchgang: number;
  distanzen: number[];
  ringe: number;
  zaehler1: number;
  zaehler2: number;
  zaehler3?: number;
  kennzeichen: string;
  ausFinale: boolean;
  vollstaendig: boolean;
  gaststarter?: boolean;
  nation?: string | null;
  flagge?: string | null;
  /** Neuer Rekord, z. B. „LR“ oder „LR (Herren)“ (07 F2), sonst null. */
  rekord?: string | null;
}

export interface Mannschaftsmitglied {
  name: string;
  ringe: number | null;
  gestrichen: boolean;
  /** Multiplikator und gewichtetes Ergebnis, z. B. „× 1,12 = 560,00“ */
  rechnung?: string | null;
}

export interface Ergebnisse {
  turnier: string;
  gesamttitel: string;
  typBezeichnung: string;
  datum: string;
  ort: string | null;
  zaehler1: string;
  zaehler2: string;
  /** Dritter Zähler des Regelwerks (07 B3), sonst null. */
  zaehler3?: string | null;
  durchgaenge: number;
  meisterschaft: boolean;
  abgeschlossen: boolean;
  /** Reines Mannschaftsturnier (07 H2), dann sind die Klassen leer. */
  nurMannschaften?: boolean;
  klassen: { nummer: number; name: string; spoZiffer: string | null; mitFinale: boolean; zeilen: ErgebnisZeile[];
    /** Einzelstarter ohne Limit, kein Meistertitel (DFBV 8.1.2) */
    ohneTitel?: string | null;
    /** Finale vorgesehen, aber nicht zu Ende geschossen: Es sind die Plätze der Qualifikation (14 M22 P1) */
    finaleOffen?: boolean }[];
  mannschaften: {
    titel: string;
    zeilen: { platz: number | null; name: string; verein: string | null; mitglieder: Mannschaftsmitglied[];
      ringe: number | null; zaehler1: number | null; zaehler2: number | null; zaehler3: number | null; geplatzt: boolean; rekord?: string | null;
      /** gewichtetes Ergebnis der Mixed Mannschaft des DFBV, gilt statt der Ringe */
      punkte?: string | null;
      /** Vereine eines Mixed-Teams, wenn sein Name sie nicht nennt */
      vereinszusatz?: string | null }[];
    /** Zu wenige Mannschaften für eine Ehrung (DFBV 8.2.2) */
    ohneEhrung?: string | null;
    finaleOffen?: boolean;
  }[];
  /** Finals, die noch fehlen, für die Rückfrage beim Abschluss. */
  offeneFinals?: string[];
  /** Name der ersten Runde, wenn beide zusammengezählt sind (14 M20). */
  ersteRunde?: string | null;
  /** Einzelstarter, für die ein Limit für den Meistertitel gilt (14 M19) */
  titellimits?: { nummer: number; klasse: string; name: string; ringe: number; limit: number | null; titel: boolean | null }[];
  qualifikation: Quali[];
  /** Zeitpunkt der letzten Änderung nach dem ersten Abschluss, sonst null (07 A2). */
  geaendertNachAbschluss: string | null;
  /** Einspruchsfrist nach dem ersten Aushang in Minuten, null ohne Frist (DBSV WKO 1.10.4). */
  einspruchMinuten?: number | null;
  /** Ende der Frist, null solange die Liste nicht ausgehängt ist. */
  einspruchBis?: string | null;
  /** Plätze im Finale aller Bogenklassen (DBSV Parcours). */
  gesamtfinale?: { platz: number; name: string; verein: string | null; klasse: string }[];
  /** Alle Ergebnisse der Liste sind amtlich (07 D1), sonst ist sie vorläufig. */
  amtlich?: boolean;
  /** Erklärung der Rekordkürzel, null ohne neuen Rekord (07 F2). */
  rekordlegende?: string | null;
}

/** Status eines Starts bei der Weitermeldung (07 E1), Schlüssel aus dem Fachkern. */
export type Meldestatus = 'QUALIFIZIERT' | 'GEMELDET' | 'VERZICHTET' | 'UNTER_LIMIT' | 'OHNE_ERGEBNIS';

export interface Meldezeile {
  platz: number | null;
  teilnehmerId: number;
  vorname: string;
  nachname: string;
  verein: string | null;
  passnummer: string | null;
  ringe: number;
  status: Meldestatus;
  statusText: string;
  /** Geht an die nächste Meisterschaft. */
  weiter: boolean;
  /** Klasse der nächsten Meisterschaft (14 M9) */
  meldeklasse?: string;
  /** Neues Sportjahr oder andere Entfernung, sonst null */
  meldehinweis?: string | null;
}

/** Weitermeldung einer Klasse. Qualifiziert wird nur nach Ringen (04_Offene_Fragen Nr. 41). */
export interface Quali {
  klasse: string;
  nummer: number;
  /** Limitzahl der nächsten Meisterschaft, null solange sie nicht bekannt ist. */
  qualiRinge: number | null;
  /** Verfügbare Plätze der nächsten Meisterschaft, nur zur Information (Nr. 43). */
  qualiAnzahl: number | null;
  namen: string[];
  meldungen: Meldezeile[];
}

/** Limitzahl einer Klasse für die nächste Meisterschaft (07 E2). */
export interface Klassenzahl {
  nummer: number;
  name: string;
  kuerzel: string | null;
  ringe: number | null;
  plaetze: number | null;
}

export type LimitSpalte = 'KLASSE' | 'KUERZEL' | 'RINGE' | 'PLAETZE';

export interface LimitVorschauzeile {
  zeile: number;
  text: string;
  ringe: number | null;
  plaetze: number | null;
  klasse: number | null;
  klassenname: string | null;
  grund: 'KUERZEL' | 'NUMMER' | 'NAME' | 'GEMERKT' | 'OFFEN';
  grundText: string;
  bisher: number | null;
  abweichung: boolean;
  doppelt: boolean;
  fehler: string | null;
}

export interface LimitVorschau {
  kopf: string[];
  spalten: Partial<Record<LimitSpalte, number>>;
  zeilen: LimitVorschauzeile[];
  offen: number;
  klassen: Klassenzahl[];
}

export interface LimitUebernahme {
  text: string;
  klasse: number | null;
  ringe: number | null;
  plaetze: number | null;
  ignorieren: boolean;
  vonHand: boolean;
}

/** Auflagenplan für die Helfer (07 K3). Schema und Texte kommen fertig vom Server. */
export interface AuflagenplanScheibe {
  nummer: number;
  entfernung: number | null;
  figuren: Figur[];
  /** z. B. „links: 2 × 40er (A, C)“ */
  auflagen: string[];
  /** Was nach dieser Startgruppe umzubauen ist, sonst null. */
  umbau: string | null;
}

export interface Auflagenplan {
  turnier: string;
  untertitel: string;
  scheibenwort: string;
  entfernungEinheit: string;
  /** jeStartgruppe in der Reihenfolge von startgruppen, hoechstens zum Bereitlegen. */
  bedarf: { auflage: string; kurz: string; jeStartgruppe: number[]; hoechstens: number }[];
  startgruppen: { nummer: number; titel: string | null; startzeit: string | null; scheiben: AuflagenplanScheibe[]; umbauDanach: string[] }[];
  /** LINKS oder RECHTS, damit die Helfer die Richtung erkennen (09 K6), sonst null. */
  schiessleitung?: 'LINKS' | 'RECHTS' | null;
}

@Injectable({ providedIn: 'root' })
export class AbschlussApi {
  auflagenplan(turnier: number): Observable<Auflagenplan> {
    return this.http.get<Auflagenplan>(`/api/turnier/${turnier}/auflagenplan`);
  }

  private readonly http = inject(HttpClient);

  druck(turnier: number): Observable<Druckdaten> {
    return this.http.get<Druckdaten>(`/api/turnier/${turnier}/druck`);
  }

  abhaken(turnier: number, dokument: string, erledigt: boolean): Observable<Druckdaten> {
    return this.http.post<Druckdaten>(`/api/turnier/${turnier}/druck/${dokument}`, null, { params: { erledigt } });
  }

  ergebnisse(turnier: number, durchgang: number | null = null): Observable<Ergebnisse> {
    const params: Record<string, number> = {};
    if (durchgang) params['durchgang'] = durchgang;
    return this.http.get<Ergebnisse>(`/api/turnier/${turnier}/ergebnisse`, { params });
  }

  /**
   * Nur abgeschlossene Turniere. Schützenstamm und Vereine bleiben erhalten.
   * Vorher sichert der Server das Änderungsprotokoll als PDF und meldet den Pfad, null ohne Einträge.
   */
  loeschen(turnier: number): Observable<{ protokoll: string | null }> {
    return this.http.delete<{ protokoll: string | null }>(`/api/turnier/${turnier}`);
  }

  /** Ordner, in den das Änderungsprotokoll beim Löschen geschrieben wird. */
  protokollordner(turnier: number): Observable<{ ordner: string }> {
    return this.http.get<{ ordner: string }>(`/api/turnier/${turnier}/protokollordner`);
  }

  /** "Wird diese Liste ausgehängt?" Ja. Ohne Startgruppe gilt es für die Gesamtliste. */
  aushang(turnier: number, durchgang: number | null): Observable<void> {
    const params: Record<string, number> = {};
    if (durchgang) params['durchgang'] = durchgang;
    return this.http.post<void>(`/api/turnier/${turnier}/aushang`, null, { params });
  }

  aenderungen(turnier: number): Observable<Protokoll> {
    return this.http.get<Protokoll>(`/api/turnier/${turnier}/aenderungen`);
  }

  /** „Möchte die Person bei Qualifikation weitergemeldet werden?“ (07 E1). Nach dem Abschluss mit Begründung. */
  weitermeldung(turnier: number, teilnehmer: number, weitermeldung: 'JA' | 'NEIN'): Observable<unknown> {
    return this.http.put(`/api/turnier/${turnier}/teilnehmer/${teilnehmer}/weitermeldung`, { weitermeldung });
  }

  limitzahlen(turnier: number): Observable<Klassenzahl[]> {
    return this.http.get<Klassenzahl[]>(`/api/turnier/${turnier}/limitzahlen`);
  }

  limitzahlenSpeichern(turnier: number, zahlen: Klassenzahl[]): Observable<Klassenzahl[]> {
    return this.http.put<Klassenzahl[]>(`/api/turnier/${turnier}/limitzahlen`, zahlen);
  }

  /** CSV oder Excel lesen und zuordnen, speichert nichts. Spalten von Hand als Index, sonst an der Kopfzeile erkannt. */
  limitVorschau(turnier: number, datei: File, spalten: Partial<Record<LimitSpalte, number>> = {}): Observable<LimitVorschau> {
    const form = new FormData();
    form.append('datei', datei, datei.name);
    const params: Record<string, number> = {};
    if (spalten.KLASSE !== undefined) params['klasse'] = spalten.KLASSE;
    if (spalten.KUERZEL !== undefined) params['kuerzel'] = spalten.KUERZEL;
    if (spalten.RINGE !== undefined) params['ringe'] = spalten.RINGE;
    if (spalten.PLAETZE !== undefined) params['plaetze'] = spalten.PLAETZE;
    return this.http.post<LimitVorschau>(`/api/turnier/${turnier}/limitzahlen/vorschau`, form, { params });
  }

  limitUebernehmen(turnier: number, zeilen: LimitUebernahme[]): Observable<Klassenzahl[]> {
    return this.http.post<Klassenzahl[]>(`/api/turnier/${turnier}/limitzahlen/uebernehmen`, { zeilen });
  }

  /** Limit für den Meistertitel einer Klasse (14 M19), null löscht es. */
  titellimit(turnier: number, klasse: number, limit: number | null): Observable<Ergebnisse> {
    return this.http.put<Ergebnisse>(`/api/turnier/${turnier}/titellimit`, { klasse, limit });
  }

  zweiteRunde(turnier: number): Observable<ZweiteRundeLage> {
    return this.http.get<ZweiteRundeLage>(`/api/turnier/${turnier}/zweite-runde`);
  }

  zweiteRundeAnlegen(turnier: number, name: string, datum: string | null): Observable<{ id: number; schuetzen: number; mannschaften: number; ohneErgebnis: string[] }> {
    return this.http.post<{ id: number; schuetzen: number; mannschaften: number; ohneErgebnis: string[] }>(`/api/turnier/${turnier}/zweite-runde`, { name, datum });
  }

  /** Ländervergleich (14 M16). Anzahl leer = Vorschlag, 0 = alle. */
  laendervergleich(turnier: number, anzahl: string): Observable<Laendervergleich> {
    return this.http.get<Laendervergleich>(`/api/turnier/${turnier}/laendervergleich`, { params: anzahl ? { anzahl } : {} });
  }

  abschliessen(turnier: number, abgeschlossen: boolean): Observable<void> {
    return this.http.post<void>(`/api/turnier/${turnier}/abschliessen`, null, { params: { abgeschlossen } });
  }
}

/** Zweite Runde an einem weiteren Tag (14 M20). */
export interface ZweiteRundeLage {
  moeglich: boolean;
  runde: string | null;
  name: string;
  datum: string;
  mitFinale: boolean;
  zweite: { id: number; name: string } | null;
  erste: { id: number; name: string } | null;
}

export interface Laendervergleich {
  international: boolean;
  hoechstens: number;
  zaehler1: string;
  zaehler2: string;
  zaehler3: string | null;
  klassen: {
    nummer: number;
    name: string;
    /** null = alle zählen */
    gezaehlt: number | null;
    zeilen: { platz: number | null; verband: string; name: string; flagge: string | null; schuetzen: number; gewertet: number; ringe: number; zaehler1: number; zaehler2: number; zaehler3: number }[];
  }[];
  ohneVerband: string[];
}

/** Ein Eintrag im Änderungsprotokoll (07 A2). Werte als Text, null heißt leer. */
export interface Aenderungseintrag {
  id: number;
  zeitpunkt: string;
  geraet: string;
  art: string;
  artBezeichnung: string;
  betrifft: string | null;
  feld: string | null;
  alt: string | null;
  neu: string | null;
  grund: string | null;
}

export interface Protokoll {
  pruefung: { unveraendert: boolean; ersterBruch: number | null; eintraege: number; text: string };
  eintraege: Aenderungseintrag[];
  aushaenge: { durchgang: number | null; zeitpunkt: string; geraet: string }[];
}
