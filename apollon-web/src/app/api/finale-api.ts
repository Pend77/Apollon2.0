import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Wettbewerb } from './auswertung-api';

export type Seite = 'A' | 'B';

export interface Seitendaten {
  /** Teilnehmer beim Einzel, Mannschaft bei Mannschaft und Mixed. */
  id: number;
  name: string;
  verein: string | null;
  setz: number | null;
  /** Namen der Mitglieder bei Mannschaft und Mixed. */
  mitglieder: string[];
  /** Land nach IOC bei internationalen Turnieren (07 C5), sonst null. */
  nation?: string | null;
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
  /** Pfeile im Stechen je Teammitglied. */
  stechenA: number[];
  stechenB: number[];
  /** Passen bzw. Ziele dieses Matches (Feld und 3D: 4 in den Finalrunden). */
  maxPassen?: number;
  /** Höchste Ringzahl einer Passe bzw. eines Ziels. */
  maxProPasse?: number;
}

export interface KlassenFinale {
  nummer: number;
  name: string;
  wettbewerb: Wettbewerb;
  /** Pfeile je Team im Stechen (Mannschaft 3, Mixed 2), beim Einzel 0. */
  stechenPfeile: number;
  groesse: number;
  satzsystem: boolean;
  pfeileProPasse: number;
  maxPassen: number;
  erstellt: boolean;
  nichtBereit: string | null;
  /** Ein Ergebnis wurde nach Stechen oder Los geändert. */
  hinweis: string | null;
  runden: { runde: number; name: string; matches: MatchDaten[] }[];
  platzierung: { platz: number; name: string; verein: string | null }[];
  fertig: boolean;
  /** Feld und 3D (World Archery): eine Passe ist ein Ziel. */
  parcours?: boolean;
}

@Injectable({ providedIn: 'root' })
export class FinaleApi {
  private readonly http = inject(HttpClient);

  uebersicht(turnier: number): Observable<KlassenFinale[]> {
    return this.http.get<KlassenFinale[]>(`/api/turnier/${turnier}/finale`);
  }

  erstellen(turnier: number, klasse: number, wettbewerb: Wettbewerb = 'EINZEL'): Observable<KlassenFinale[]> {
    return this.http.post<KlassenFinale[]>(`/api/turnier/${turnier}/finale/${klasse}/erstellen`, null, { params: { wettbewerb } });
  }

  /**
   * @param stechenSieger Einzel: Sieger des Stechens. Teams: wessen Pfeil näher am Zentrum liegt (nur bei gleicher Summe)
   * @param stechenA Teams: Pfeile im Stechen je Mitglied
   */
  passen(turnier: number, match: MatchDaten, passenA: number[], passenB: number[], stechenSieger: Seite | null,
         stechenA: number[] | null = null, stechenB: number[] | null = null): Observable<KlassenFinale[]> {
    return this.http.put<KlassenFinale[]>(`/api/turnier/${turnier}/finale/match/${match.id}`,
      { passenA, passenB, stechenSieger, stechenA, stechenB, version: match.version });
  }
}
