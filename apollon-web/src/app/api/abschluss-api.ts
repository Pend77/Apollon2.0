import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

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
}

export interface Druckdaten {
  turnier: {
    name: string; gesamttitel: string; typ: string; typBezeichnung: string; datum: string; ort: string | null;
    veranstalter: string | null; zaehler1: string; zaehler2: string; pfeileProDistanz: number; pfeileProPasse: number;
    scheibenwort: string; meisterschaft: boolean; einladung: string | null; bankverbindung: string | null; startkarte: string | null;
  };
  durchgaenge: { nummer: number; titel: string; titelZettel: string; datum: string; startzeit: string | null }[];
  teilnehmer: DruckPerson[];
  mannschaften: { name: string; klasse: string; verein: string | null; mitglieder: string[] }[];
  dokumente: { schluessel: string; titel: string; pflicht: boolean; gedruckt: boolean }[];
  warnungen: string[];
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
  kennzeichen: string;
  ausFinale: boolean;
  vollstaendig: boolean;
}

export interface Ergebnisse {
  turnier: string;
  gesamttitel: string;
  typBezeichnung: string;
  datum: string;
  ort: string | null;
  zaehler1: string;
  zaehler2: string;
  durchgaenge: number;
  meisterschaft: boolean;
  abgeschlossen: boolean;
  klassen: { nummer: number; name: string; spoZiffer: string | null; mitFinale: boolean; zeilen: ErgebnisZeile[] }[];
  mannschaften: {
    titel: string;
    zeilen: { platz: number | null; name: string; verein: string | null; mitglieder: { name: string; ringe: number | null; gestrichen: boolean }[];
      ringe: number | null; zaehler1: number | null; zaehler2: number | null; geplatzt: boolean }[];
  }[];
  qualifikation: { klasse: string; qualiRinge: number | null; qualiAnzahl: number | null; namen: string[] }[];
}

@Injectable({ providedIn: 'root' })
export class AbschlussApi {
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

  /** Nur abgeschlossene Turniere. Schützenstamm und Vereine bleiben erhalten. */
  loeschen(turnier: number): Observable<void> {
    return this.http.delete<void>(`/api/turnier/${turnier}`);
  }

  abschliessen(turnier: number, abgeschlossen: boolean): Observable<void> {
    return this.http.post<void>(`/api/turnier/${turnier}/abschliessen`, null, { params: { abgeschlossen } });
  }
}
