import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/** Schlüssel der Bogenklasse im Regelwerk des Turniers, z. B. RECURVE (DSB) oder FU (DFBV). */
export type Bogenart = string;
export type Geschlecht = 'MAENNLICH' | 'WEIBLICH';

export interface BogenWahl {
  wert: Bogenart;
  text: string;
}

export interface TeilnehmerZeile {
  id: number;
  startnummer: number | null;
  vorname: string;
  nachname: string;
  verein: string | null;
  geschlecht: Geschlecht;
  geburtsdatum: string | null;
  passnummer: string | null;
  bogen: Bogenart;
  klasseNummer: number;
  klasse: string;
  durchgang: number;
  startplatz: string | null;
  abmeldungEinzel: boolean;
  abmeldungMannschaft: boolean;
  mannschaft: string | null;
  hinweise: string[];
  /** Tatsächliche Auflage, z. B. "40er" oder "Spot". */
  auflage: string | null;
  /** Wählbare Auflagen. Nur bei mehr als einer gibt es eine Wahl. */
  auflagen: { wert: string; text: string }[];
  /** Höhermeldung für das Sportjahr des Turniers (SpO 0.7.1.1), z. B. "JUNIOREN". */
  hoehergemeldet: string | null;
  /** Altersklassen, in die der Schütze höher gemeldet werden kann. */
  hoehermeldungWahl: { wert: string; text: string }[];
  /** Gaststarter erscheinen markiert in der Ergebnisliste (DFBV 6.10.2). */
  gaststarter: boolean;
  /** Land nach IOC (07 C5), am Schützen gespeichert. */
  nation: string | null;
  flagge: string | null;
  /** Weitermeldung an die nächste Meisterschaft (07 E1), null = nicht gefragt, zählt wie Ja. */
  weitermeldung: Weitermeldungswunsch | null;
  /** Ringe aus der unteren Meisterschaft für den Limitrechner (04 Nr. 42). */
  vorleistung: number | null;
  /** Abgemeldet, weil die Vorleistung unter dem Limit liegt (04 Nr. 45). */
  unterLimit: boolean;
}

export type Weitermeldungswunsch = 'JA' | 'NEIN';

/** Kurznamen der Auflagen wie auf dem Platz. */
export const AUFLAGE_TEXT: Record<string, string> = {
  CM40: '40er', DREIFACH_VERTIKAL: 'Spot', LAS_VEGAS: 'Las Vegas', CM60: '60-cm-Auflage', CM80: '80-cm-Auflage',
  IFAA_VOLL: 'Vollscheibe', IFAA_SPOT: 'Spotscheibe', IFAA_FELD: 'Feldauflage', IFAA_FELD_SCHUELER: 'Feldauflage Schüler',
  IFAA_SPOT_35: '35er Spot',
};

export interface KlassenZaehler {
  nummer: number;
  name: string;
  anzahl: number;
  /** ohne Abmeldungen (11 L1) */
  gemeldet?: number;
  /** Plätze aus Station 1, null ohne Verteilung */
  plaetze?: number | null;
  /** Plätze erreicht, nur eine Warnung (04 Nr. 64) */
  voll?: boolean;
  /** weniger Meldungen als die Mindestzahl (04 Nr. 63) */
  zuWenige?: boolean;
  /** Warum es bei zu wenigen Meldungen keinen Wechsel in die nächsthöhere Klasse gibt, null = es gibt ihn */
  aufstiegHinweis?: string | null;
  /** Frauen und Männer in einer Klasse */
  gemischt?: boolean;
  /** Nur Klassen mit demselben Schlüssel bilden streng nach Regelwerk eine Mannschaft */
  mannschaftsgruppe?: string;
  /** Bogen und Altersklasse, gleicher Schlüssel darf zusammen ein Mixed-Team bilden */
  mixedgruppe?: string;
}

/** Vorschau: alle Schützen einer kleinen Klasse in die nächsthöhere (04 Nr. 63). */
export interface Aufstieg {
  klasseNummer: number;
  klasse: string;
  hinweis: string | null;
  /** grund = warum er nicht wechseln kann, null = er wechselt */
  wechsel: { teilnehmerId: number; name: string; verein: string | null; zielNummer: number | null; ziel: string | null; grund: string | null }[];
  ziele: { nummer: number; klasse: string; vorher: number; nachher: number; plaetze: number | null; voll: boolean }[];
}

export interface MannschaftZeile {
  id: number;
  name: string;
  klasse: string;
  verein: string | null;
  automatisch: boolean;
  mitglieder: number[];
  namen: string[];
  /** Mixed-Team aus zwei Vereinen bei einer Meisterschaft (SpO 0.7.2.2), sonst null */
  hinweis?: string | null;
}

export interface TeilnehmerListe {
  teilnehmer: TeilnehmerZeile[];
  klassen: KlassenZaehler[];
  /** Plätze im Turnier aus Station 1 (11 L1), null ohne Angabe */
  plaetzeGesamt?: number | null;
  gemeldetGesamt?: number;
  mindestzahl?: number | null;
  ohneStartplatz: number;
  mannschaftenAktiv: boolean;
  mannschaftsregel: string | null;
  mannschaften: MannschaftZeile[];
  /** Mixed-Teams auf Antrag (04 Nr. 89) */
  mixed?: { moeglich: boolean; teams: MannschaftZeile[] };
  /** Bögen mit einer Klasse in diesem Turnier */
  boegen: BogenWahl[];
  /** Zusammensetzung streng nach Regelwerk, null bei der freien Regel */
  mannschaftsregelText?: string | null;
  /** World Archery Feld und 3D: je ein Schütze jeder Bogenart (14 M19) */
  jeBogenEiner?: boolean;
  /** Mixed Mannschaften des DFBV zu fünft (14 M19) */
  fuenfer?: { moeglich: boolean; teams: MannschaftZeile[] };
  /** Reines Mannschaftsturnier (07 H2) und wer darin noch in keiner Mannschaft steht */
  nurMannschaften?: boolean;
  ohneMannschaft?: string[];
  durchgaenge: number;
  meisterschaft: boolean;
  sportjahr: number;
  international?: boolean;
  /** W2 fragt nach der Weitermeldung (Meisterschaft unterhalb der DM, nicht beim DFBV, 07 E1). */
  weitermeldungFragen?: boolean;
}

export interface Angaben {
  vorname?: string | null;
  nachname?: string | null;
  verein?: string | null;
  bogen?: Bogenart | null;
  geschlecht?: Geschlecht | null;
  geburtsdatum?: string | null;
  passnummer?: string | null;
  klasseNummer?: number | null;
  durchgang?: number | null;
  schuetzeId?: number | null;
  abmeldungEinzel?: boolean;
  abmeldungMannschaft?: boolean;
  auflage?: string | null;
  gaststarter?: boolean;
  /** Land nach IOC, leer löscht (07 C5). */
  nation?: string | null;
  weitermeldung?: Weitermeldungswunsch | null;
  vorleistung?: number | null;
  /** Nimmt die Vorleistung wieder weg (14 M23). */
  vorleistungLeeren?: boolean;
}

/** Ein Land zur Auswahl (07 C5). */
export interface Nation {
  ioc: string;
  iso: string | null;
  name: string;
}

export interface Klassenvorschlag {
  klasseNummer: number | null;
  klasseName: string | null;
  ermittelt: string | null;
  hinweis: string | null;
  auflagen: string[];
}

export interface SchuetzeTreffer {
  id: number;
  vorname: string;
  nachname: string;
  verein: string | null;
  geschlecht: Geschlecht;
  geburtsdatum: string | null;
  bogen: Bogenart | null;
  zuletztAm: string | null;
}

/** Ergebnis beim Einlesen einer Datei (14 M5). */
export interface DateiImportErgebnis {
  kopfzeile: number;
  kopf: string[];
  spaltenNamen: { schluessel: string; name: string }[];
  /** Schlüssel der Spalte zu Index im Kopf */
  spalten: Record<string, number>;
  /** Frage, wenn Vorname oder Nachname fehlen */
  fehlt: string | null;
  /** Beispiel eines zweistelligen Geburtsjahrs, das bestätigt werden muss */
  zweistellig: string | null;
  zeilen: ImportZeile[];
  /** Die Datei ist die Meldedatei einer unteren Meisterschaft (14 M9) */
  herkunft?: string | null;
}

export interface ImportZeile {
  zeile: number;
  name: string | null;
  klasse: string | null;
  status: 'OK' | 'DUBLETTE' | 'FEHLER';
  meldung: string | null;
  /** steht schon im Schützenstamm (07 I2) */
  stamm?: boolean;
}

@Injectable({ providedIn: 'root' })
export class TeilnehmerApi {
  private readonly http = inject(HttpClient);

  /** Länder für die Auswahl, nach Name sortiert (07 C5). */
  nationen(): Observable<Nation[]> {
    return this.http.get<Nation[]>('/api/nationen');
  }

  liste(turnier: number): Observable<TeilnehmerListe> {
    return this.http.get<TeilnehmerListe>(`/api/turnier/${turnier}/teilnehmer`);
  }

  klassenvorschlag(turnier: number, bogen: Bogenart, geschlecht: Geschlecht, geburtsdatum: string | null): Observable<Klassenvorschlag> {
    const params: Record<string, string> = { bogen, geschlecht };
    if (geburtsdatum) params['geburtsdatum'] = geburtsdatum;
    return this.http.get<Klassenvorschlag>(`/api/turnier/${turnier}/klassenvorschlag`, { params });
  }

  anlegen(turnier: number, a: Angaben, trotzDublette = false): Observable<TeilnehmerZeile> {
    return this.http.post<TeilnehmerZeile>(`/api/turnier/${turnier}/teilnehmer`, a, { params: { trotzDublette } });
  }

  aendern(turnier: number, id: number, a: Angaben): Observable<TeilnehmerZeile> {
    return this.http.put<TeilnehmerZeile>(`/api/turnier/${turnier}/teilnehmer/${id}`, a);
  }

  hoehermeldung(turnier: number, id: number, altersklasse: string | null): Observable<TeilnehmerZeile> {
    return this.http.put<TeilnehmerZeile>(`/api/turnier/${turnier}/teilnehmer/${id}/hoehermeldung`, { altersklasse });
  }

  aufstieg(turnier: number, klasse: number): Observable<Aufstieg> {
    return this.http.get<Aufstieg>(`/api/turnier/${turnier}/klassen/${klasse}/aufstieg`);
  }

  /** wechsel: Teilnehmer zu Nummer der neuen Klasse, wie in der Vorschau gezeigt */
  aufstiegBestaetigen(turnier: number, klasse: number, wechsel: Record<number, number>): Observable<void> {
    return this.http.post<void>(`/api/turnier/${turnier}/klassen/${klasse}/aufstieg`, { wechsel });
  }

  loeschen(turnier: number, id: number): Observable<void> {
    return this.http.delete<void>(`/api/turnier/${turnier}/teilnehmer/${id}`);
  }

  /** CSV oder Excel. Ohne Spalten erkennt der Server sie an der Kopfzeile. */
  importieren(turnier: number, datei: File, spalten: Record<string, number>, zweistellig: boolean, nurPruefen: boolean): Observable<DateiImportErgebnis> {
    const form = new FormData();
    form.append('datei', datei, datei.name);
    return this.http.post<DateiImportErgebnis>(`/api/turnier/${turnier}/teilnehmer/import/datei`, form, {
      params: { ...spalten, zweistellig, nurPruefen },
    });
  }

  mannschaftAnlegen(turnier: number, name: string, teilnehmer: number[]): Observable<{ id: number }> {
    return this.http.post<{ id: number }>(`/api/turnier/${turnier}/mannschaften`, { name, teilnehmer });
  }

  /** Mixed-Team von Hand, ohne Namen schlägt der Server einen vor. */
  mixedAnlegen(turnier: number, name: string, teilnehmer: number[]): Observable<MannschaftZeile> {
    return this.http.post<MannschaftZeile>(`/api/turnier/${turnier}/mannschaften/mixed`, { name, teilnehmer });
  }

  /** Mixed Mannschaft des DFBV aus 5 Schützen verschiedener Klassen (14 M19). */
  fuenferAnlegen(turnier: number, name: string, teilnehmer: number[]): Observable<MannschaftZeile> {
    return this.http.post<MannschaftZeile>(`/api/turnier/${turnier}/mannschaften/fuenfer`, { name, teilnehmer });
  }

  mannschaftLoeschen(turnier: number, id: number): Observable<void> {
    return this.http.delete<void>(`/api/turnier/${turnier}/mannschaften/${id}`);
  }

  schuetzen(suche: string): Observable<SchuetzeTreffer[]> {
    return this.http.get<SchuetzeTreffer[]>('/api/stamm/schuetzen', { params: { suche } });
  }

  /** Mannschaft mit neuen Schützen in einem Schritt (07 H2). Geht etwas nicht, legt der Server niemanden an. */
  mannschaftAnmelden(turnier: number, a: { name: string; verein: string; klasseNummer: number | null; startgruppe: number | null; schuetzen: Angaben[] },
                     trotzDublette = false): Observable<MannschaftZeile> {
    return this.http.post<MannschaftZeile>(`/api/turnier/${turnier}/mannschaften/anmelden`, a, { params: { trotzDublette } });
  }

  vereine(suche: string): Observable<string[]> {
    return this.http.get<string[]>('/api/stamm/vereine', { params: { suche } });
  }
}

/** true, wenn der Server eine mögliche Dublette meldet (409 mit dublette = true). */
export function istDublette(e: unknown): boolean {
  return e instanceof HttpErrorResponse && e.status === 409 && (e.error as { dublette?: boolean })?.dublette === true;
}
