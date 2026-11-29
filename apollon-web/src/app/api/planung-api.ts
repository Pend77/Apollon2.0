import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Turniertyp } from './turnier-api';

/** NUR_NEUE: Nachmeldungen auf freie Plätze, die bestehende Einteilung bleibt. */
export type Verteilung = 'AUSLOSEN' | 'MELDEREIHENFOLGE' | 'NUR_NEUE';

export interface Platz {
  position: string;
  teilnehmerId: number;
  name: string;
  verein: string | null;
  klasse: string;
  auflage: string | null;
}

export interface Scheibe {
  nummer: number;
  auflage: string | null;
  entfernung: number | null;
  plaetze: Platz[];
}

export interface DurchgangPlan {
  nummer: number;
  scheiben: Scheibe[];
  ohnePlatz: Platz[];
  material: { auflage: string; schuetzen: number; scheiben: number }[];
  warnungen: string[];
}

export interface Scheibenplan {
  typ: Turniertyp;
  scheibenwort: string;
  proScheibeVorschlag: number;
  maxProScheibe: number;
  maxScheiben: number;
  durchgaenge: DurchgangPlan[];
}

@Injectable({ providedIn: 'root' })
export class PlanungApi {
  private readonly http = inject(HttpClient);

  plan(turnier: number): Observable<Scheibenplan> {
    return this.http.get<Scheibenplan>(`/api/turnier/${turnier}/scheibenplan`);
  }

  erstellen(turnier: number, proScheibe: number, verteilung: Verteilung, durchgang: number | null = null): Observable<Scheibenplan> {
    return this.http.post<Scheibenplan>(`/api/turnier/${turnier}/scheibenplan/erstellen`, { proScheibe, verteilung, durchgang });
  }

  setzen(turnier: number, teilnehmerId: number, scheibe: number | null, position: string | null): Observable<Scheibenplan> {
    return this.http.post<Scheibenplan>(`/api/turnier/${turnier}/scheibenplan/setzen`, { teilnehmerId, scheibe, position });
  }
}
