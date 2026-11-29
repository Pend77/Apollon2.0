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
  stechen: number;
  los: number;
}

export interface Fall {
  art: 'STECHEN' | 'LOS';
  erledigt: boolean;
  ringe: number;
  beteiligte: Beteiligter[];
}

export interface KlassenStand {
  nummer: number;
  name: string;
  finalgroesse: number;
  vollstaendig: boolean;
  fehlend: number;
  faelle: Fall[];
  auslosungen: string[];
  wiederholbar: boolean;
  finaleBegonnen: boolean;
}

export interface GleichstandUebersicht {
  finale: boolean;
  vereinsmannschaften: boolean;
  zaehler1: string;
  zaehler2: string;
  klassen: KlassenStand[];
  vereinsmannschaftenGebildet: number;
}

@Injectable({ providedIn: 'root' })
export class AuswertungApi {
  private readonly http = inject(HttpClient);

  gleichstaende(turnier: number): Observable<GleichstandUebersicht> {
    return this.http.get<GleichstandUebersicht>(`/api/turnier/${turnier}/gleichstaende`);
  }

  stechen(turnier: number, klasse: number, reihenfolge: number[]): Observable<GleichstandUebersicht> {
    return this.http.post<GleichstandUebersicht>(`/api/turnier/${turnier}/gleichstaende/stechen`, { klasse, reihenfolge });
  }

  losen(turnier: number, klasse: number, wiederholen: boolean): Observable<GleichstandUebersicht> {
    return this.http.post<GleichstandUebersicht>(`/api/turnier/${turnier}/gleichstaende/losen`, null,
      { params: { klasse, wiederholen } });
  }

  vereinsmannschaften(turnier: number): Observable<GleichstandUebersicht> {
    return this.http.post<GleichstandUebersicht>(`/api/turnier/${turnier}/gleichstaende/vereinsmannschaften`, null);
  }
}
