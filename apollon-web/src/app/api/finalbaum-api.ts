import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Wettbewerb } from './auswertung-api';
import { Seite } from './finale-api';

export interface Endplatz {
  platz: number;
  name: string;
  verein: string | null;
  /** Vereine eines Mixed-Teams, wenn sein Name sie nicht nennt */
  vereinszusatz?: string | null;
}

/** Öffentlicher Finalbaum (07 D4), nur lesend. Kommt ohne Daten des Büros. */
export interface BaumSeite {
  name: string;
  verein: string | null;
  setz: number | null;
  mitglieder: string[];
  nation: string | null;
  flagge: string | null;
  vereinszusatz?: string | null;
}

export interface BaumMatch {
  id: number;
  nummer: number;
  scheibe: number | null;
  a: BaumSeite | null;
  b: BaumSeite | null;
  /** Summe je Satz, Passe oder Ziel. */
  saetzeA: number[];
  saetzeB: number[];
  punkteA: number;
  punkteB: number;
  stechenA: string[];
  stechenB: string[];
  stechenSieger: Seite | null;
  sieger: Seite | null;
  /** Wird gerade geschossen. */
  laeuft: boolean;
  /** Entschieden, aber der unterschriebene Zettel fehlt noch. */
  vorlaeufig: boolean;
  freilos: boolean;
  /** Auf keine Seite kann jemand kommen. */
  entfallen: boolean;
  /** Wer nicht angetreten ist, sonst null. */
  nichtAngetreten: Seite | null;
}

export interface BaumRunde {
  runde: number;
  name: string;
  matches: BaumMatch[];
  /** Geplanter Beginn, „14:30“. */
  uhrzeit?: string | null;
}

export interface Baum {
  klasse: number;
  name: string;
  wettbewerb: Wettbewerb;
  wort: string;
  satzsystem: boolean;
  runden: BaumRunde[];
  platzierung: Endplatz[];
  fertig: boolean;
}

export interface Finalbaum {
  turnier: string;
  baeume: Baum[];
}

@Injectable({ providedIn: 'root' })
export class FinalbaumApi {
  private readonly http = inject(HttpClient);

  /** @param durchgang nur Finals mit Klassen dieser Startgruppe */
  finalbaum(turnier: number, durchgang: number | null = null): Observable<Finalbaum> {
    return this.http.get<Finalbaum>(`/api/turnier/${turnier}/finalbaum${durchgang ? '?durchgang=' + durchgang : ''}`);
  }
}
