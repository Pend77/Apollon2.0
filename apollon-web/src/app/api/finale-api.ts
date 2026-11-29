import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export type Seite = 'A' | 'B';

export interface Seitendaten {
  teilnehmerId: number;
  name: string;
  verein: string | null;
  setz: number | null;
}

export interface MatchDaten {
  id: number;
  runde: number;
  nummer: number;
  scheibe: number | null;
  a: Seitendaten | null;
  b: Seitendaten | null;
  passenA: number[];
  passenB: number[];
  status: 'LAEUFT' | 'STECHEN_NOETIG' | 'ENTSCHIEDEN';
  punkteA: number;
  punkteB: number;
  sieger: Seite | null;
  bereit: boolean;
  freilos: boolean;
  version: number;
}

export interface KlassenFinale {
  nummer: number;
  name: string;
  groesse: number;
  satzsystem: boolean;
  pfeileProPasse: number;
  maxPassen: number;
  erstellt: boolean;
  nichtBereit: string | null;
  runden: { runde: number; name: string; matches: MatchDaten[] }[];
  platzierung: { platz: number; name: string; verein: string | null }[];
  fertig: boolean;
}

@Injectable({ providedIn: 'root' })
export class FinaleApi {
  private readonly http = inject(HttpClient);

  uebersicht(turnier: number): Observable<KlassenFinale[]> {
    return this.http.get<KlassenFinale[]>(`/api/turnier/${turnier}/finale`);
  }

  erstellen(turnier: number, klasse: number): Observable<KlassenFinale[]> {
    return this.http.post<KlassenFinale[]>(`/api/turnier/${turnier}/finale/${klasse}/erstellen`, null);
  }

  passen(turnier: number, match: MatchDaten, passenA: number[], passenB: number[], stechenSieger: Seite | null): Observable<KlassenFinale[]> {
    return this.http.put<KlassenFinale[]>(`/api/turnier/${turnier}/finale/match/${match.id}`,
      { passenA, passenB, stechenSieger, version: match.version });
  }
}
