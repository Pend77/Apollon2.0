import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface Beteiligter {
  id: number;
  name: string;
  verein: string | null;
  ringe: number;
  zaehler1: number;
  zaehler2: number;
  zaehler3?: number;
  stechen: number;
  los: number;
}

export interface Fall {
  art: 'STECHEN' | 'LOS' | 'KO_RUNDE';
  erledigt: boolean;
  ringe: number;
  /** Beim Stechen: so viele Plätze sind frei, so viele kommen weiter. */
  plaetze: number;
  beteiligte: Beteiligter[];
}

/** Einzel, Mannschaft oder Mixed (Mannschaft und Mixed nur im Freien). */
export type Wettbewerb = 'EINZEL' | 'MANNSCHAFT' | 'MIXED' | 'GESAMT';

export interface KlassenStand {
  nummer: number;
  name: string;
  wettbewerb: Wettbewerb;
  /** Tatsächliche Größe des Finalfelds, 0 = kein Finale. */
  finalgroesse: number;
  /** Obergrenze aus Wizard 1. */
  hoechstens: number;
  schuetzen: number;
  /** Das Büro muss entscheiden, ob mit so wenigen Schützen ein Finale geschossen wird. */
  groesseFrage: boolean;
  groesseGeaendert: boolean;
  vollstaendig: boolean;
  fehlend: number;
  faelle: Fall[];
  auslosungen: string[];
  wiederholbar: boolean;
  finaleBegonnen: boolean;
  /** Gesetzt, wenn ein Ergebnis nach Stechen oder Los geändert wurde. */
  hinweis: string | null;
  /** Nur Mannschaft und Mixed: gewertete Teams, die nicht am Finale teilnehmen (SpO 6.5.3.3). */
  ohneFinale: string | null;
  /** Warum Stechen, Los und Finale noch warten: Ergebnisse nicht amtlich, Liste nicht ausgehängt oder Einspruchsfrist (07 D1). */
  gesperrt?: string | null;
}

export interface GleichstandUebersicht {
  finale: boolean;
  vereinsmannschaften: boolean;
  zaehler1: string;
  zaehler2: string;
  zaehler3?: string | null;
  /** Erlaubte Größen des Einzelfinales nach dem Regelwerk (07 B4). */
  finalgroessen?: number[];
  klassen: KlassenStand[];
  vereinsmannschaftenGebildet: number;
  /** Mixed-Teams können gebildet werden (Finale und Mannschaften im Freien). */
  mixedMoeglich: boolean;
  mixedGebildet: number;
  /** Einspruchsfrist vor Stechen und Finale in Minuten (04_Offene_Fragen Nr. 39). */
  aushangfrist: number;
  /** Frist laut Regelwerk. */
  aushangfristRegelwerk: number;
}

@Injectable({ providedIn: 'root' })
export class AuswertungApi {
  private readonly http = inject(HttpClient);

  gleichstaende(turnier: number): Observable<GleichstandUebersicht> {
    return this.http.get<GleichstandUebersicht>(`/api/turnier/${turnier}/gleichstaende`);
  }

  /** K.O.-Runde (DFBV 7.2): alle Beteiligten, der Beste zuerst. */
  koRunde(turnier: number, klasse: number, reihenfolge: number[]): Observable<GleichstandUebersicht> {
    return this.http.post<GleichstandUebersicht>(`/api/turnier/${turnier}/gleichstaende/ko-runde`, { klasse, reihenfolge });
  }

  stechen(turnier: number, klasse: number, weiter: number[], wettbewerb: Wettbewerb = 'EINZEL'): Observable<GleichstandUebersicht> {
    return this.http.post<GleichstandUebersicht>(`/api/turnier/${turnier}/gleichstaende/stechen`, { klasse, weiter, wettbewerb });
  }

  /** Einspruchsfrist in Minuten, null = Frist des Regelwerks. */
  aushangfrist(turnier: number, minuten: number | null): Observable<GleichstandUebersicht> {
    return this.http.post<GleichstandUebersicht>(`/api/turnier/${turnier}/gleichstaende/aushangfrist`, { minuten });
  }

  /** groesse 0 = kein Finale, null = Vorschlag nach Teilnehmerzahl. */
  finalgroesse(turnier: number, klasse: number, groesse: number | null): Observable<GleichstandUebersicht> {
    return this.http.post<GleichstandUebersicht>(`/api/turnier/${turnier}/gleichstaende/finalgroesse`, { klasse, groesse });
  }

  losen(turnier: number, klasse: number, wiederholen: boolean, wettbewerb: Wettbewerb = 'EINZEL'): Observable<GleichstandUebersicht> {
    return this.http.post<GleichstandUebersicht>(`/api/turnier/${turnier}/gleichstaende/losen`, null,
      { params: { klasse, wiederholen, wettbewerb } });
  }

  /** Je Verein, Bogenart und Altersklasse die beste Frau und der beste Mann. */
  mixed(turnier: number): Observable<GleichstandUebersicht> {
    return this.http.post<GleichstandUebersicht>(`/api/turnier/${turnier}/gleichstaende/mixed`, null);
  }

  vereinsmannschaften(turnier: number): Observable<GleichstandUebersicht> {
    return this.http.post<GleichstandUebersicht>(`/api/turnier/${turnier}/gleichstaende/vereinsmannschaften`, null);
  }
}
