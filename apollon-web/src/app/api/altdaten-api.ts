import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Ebene } from './turnier-api';

export type AltRunde = 'HALLE' | 'FREILUFT' | 'FELD' | 'DREI_D';

export interface AltTurnierAngabe {
  uebernehmen: boolean;
  name: string | null;
  ort: string | null;
  veranstalter: string | null;
  datum: string | null;
  runde: AltRunde;
  /** null = keine Meisterschaft */
  ebene: Ebene | null;
}

export interface AltRekordAngabe {
  ebene: string;
  gebiet: string | null;
  /** Nummer des Rekords zur Runde, wo das Büro sie geändert hat */
  runden: Record<number, AltRunde>;
  /** null = alle ohne Frage */
  auswahl: number[] | null;
}

/** Was das Büro zum Probelauf ergänzt. Der Server rechnet damit neu. */
export interface AltAngaben {
  kennung: string;
  /** Name aus der Datei zu „Nachname, Vorname“ */
  namen: Record<string, string>;
  /** Fragen, bei denen es nicht dieselbe Person ist */
  neueSchuetzen: string[];
  rekorde: AltRekordAngabe | null;
  turnier: AltTurnierAngabe | null;
}

export interface AltRekordZeile {
  nr: number;
  klasse: string;
  mannschaft: boolean;
  runde: AltRunde;
  ringe: number;
  inhaber: string;
  verein: string | null;
  ort: string | null;
  datum: string | null;
  frage: string | null;
  bemerkung: string | null;
  fehler: string | null;
  vorhanden: boolean;
  gewaehlt: boolean;
}

export interface AltTurnier {
  angabe: AltTurnierAngabe;
  durchgaenge: number;
  startgruppen: { nummer: number; datum: string | null; uhrzeit: string | null; teilnehmer: number }[];
  teilnehmer: number;
  mannschaften: number;
  klassen: { name: string; teilnehmer: number; abweichungen: { name: string; ringe: number; platzAlt: number | null; platzNeu: number | null; grund: string | null }[] }[];
  hindernis: string | null;
  aehnlich: string | null;
}

export interface AltMeldung {
  bereich: 'DATEI' | 'VEREINE' | 'SCHUETZEN' | 'REKORDE' | 'TURNIER';
  stufe: 'FEHLT' | 'HINWEIS';
  text: string;
}

export interface AltVorschau {
  kennung: string;
  dateien: string[];
  schonEingelesen: string | null;
  vereineNeu: string[];
  vereineVorhanden: number;
  schuetzenNeu: string[];
  schuetzenVorhanden: number;
  fragen: { schluessel: string; datei: string; stamm: string; gleich: boolean }[];
  ohneKomma: string[];
  rekorde: { ebene: string; gebiet: string | null; zeilen: AltRekordZeile[]; platzhalterEinzel: number; platzhalterMannschaft: number } | null;
  turnier: AltTurnier | null;
  meldungen: AltMeldung[];
  neu: boolean;
}

export interface AltUebernahme {
  vereine: number;
  schuetzen: number;
  rekorde: number;
  rekordeVorhanden: number;
  turnierId: number | null;
  turnier: string | null;
  sicherung: string | null;
}

@Injectable({ providedIn: 'root' })
export class AltdatenApi {
  private readonly http = inject(HttpClient);

  pruefen(dateien: File[]): Observable<AltVorschau> {
    const form = new FormData();
    dateien.forEach((d) => form.append('datei', d, d.name));
    return this.http.post<AltVorschau>('/api/altdaten/pruefen', form);
  }

  vorschau(a: AltAngaben): Observable<AltVorschau> {
    return this.http.post<AltVorschau>('/api/altdaten/vorschau', a);
  }

  uebernehmen(a: AltAngaben): Observable<AltUebernahme> {
    return this.http.post<AltUebernahme>('/api/altdaten/uebernehmen', a);
  }
}
