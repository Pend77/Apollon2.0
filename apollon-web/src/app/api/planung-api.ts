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
  /** Beginn der Startgruppe ohne Zeitzone, null = noch offen (07 C1). */
  startzeit?: string | null;
}

export interface Scheibenplan {
  typ: Turniertyp;
  scheibenwort: string;
  proScheibeVorschlag: number;
  maxProScheibe: number;
  maxScheiben: number;
  durchgaenge: DurchgangPlan[];
  /** "m" oder "yd". */
  entfernungEinheit?: string;
}

/** Vorschlag der Klasseneröffnung (DBSV WKO 1.11.2). zusammenlegen = mit einem Klick übernehmbar. */
export interface Eroeffnungsvorschlag {
  klasseNummer: number;
  klasse: string;
  meldungen: number;
  mindestens: number;
  art: 'AUFRUECKEN' | 'ANDERES_GESCHLECHT' | 'KEIN_ZIEL';
  zielNummer: number | null;
  ziel: string | null;
  wildcard: boolean;
  zusammenlegen: boolean;
  text: string;
}

export interface Eroeffnung {
  aktiv: boolean;
  mindestens: number;
  mindestensJugend: number;
  vorgabe: number;
  vorgabeJugend: number;
  vorschlaege: Eroeffnungsvorschlag[];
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

  eroeffnung(turnier: number): Observable<Eroeffnung> {
    return this.http.get<Eroeffnung>(`/api/turnier/${turnier}/eroeffnung`);
  }

  mindestzahlen(turnier: number, mindestens: number | null, mindestensJugend: number | null): Observable<Eroeffnung> {
    return this.http.put<Eroeffnung>(`/api/turnier/${turnier}/eroeffnung/mindestzahlen`, { mindestens, mindestensJugend });
  }

  eroeffnungBestaetigen(turnier: number, klasseNummer: number): Observable<Eroeffnung> {
    return this.http.post<Eroeffnung>(`/api/turnier/${turnier}/eroeffnung/bestaetigen`, { klasseNummer });
  }

  setzen(turnier: number, teilnehmerId: number, scheibe: number | null, position: string | null): Observable<Scheibenplan> {
    return this.http.post<Scheibenplan>(`/api/turnier/${turnier}/scheibenplan/setzen`, { teilnehmerId, scheibe, position });
  }

  /** „Wann geht es los?“ Uhrzeit null = noch offen. */
  startzeit(turnier: number, startgruppe: number, datum: string | null, uhrzeit: string | null): Observable<Scheibenplan> {
    return this.http.put<Scheibenplan>(`/api/turnier/${turnier}/scheibenplan/startgruppe/${startgruppe}/startzeit`, { datum, uhrzeit });
  }
}
