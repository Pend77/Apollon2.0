import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Turniertyp } from './turnier-api';

export type ScheibenStatus = 'LEER' | 'TEIL' | 'FERTIG';

export interface EingabeUebersicht {
  turnierId: number;
  turnier: string;
  typ: Turniertyp;
  zaehler1: string;
  zaehler2: string;
  distanzen: number;
  pfeileProDistanz: number;
  pfeileProPasse: number;
  /** Werte der Tastatur, z. B. X, 10 ... 1, M */
  pfeilwerte: string[];
  scheibenwort: string;
  laufenderDurchgang: number;
  durchgaenge: { nummer: number; datum: string; fertig: number; scheiben: { nummer: number; status: ScheibenStatus; schuetzen: number }[] }[];
}

export interface DistanzWert {
  distanz: number;
  ringe: number;
  zaehler1: number;
  zaehler2: number;
  /** null = nur Summen erfasst */
  pfeile: string[] | null;
  version: number;
}

export interface EingabeSchuetze {
  teilnehmerId: number;
  position: string;
  name: string;
  klasse: string;
  distanzen: number;
  /** Rundenvorgabe dieses Schützen aus dem Fachkern. */
  pfeileProDistanz: number;
  pfeileProPasse: number;
  /** Erlaubte Werte auf seiner Auflage, z. B. beim Spot 10 bis 6 und M. */
  pfeilwerte: string[];
  /** Kurzname der Auflage oder null (Feld, 3D). */
  auflage: string | null;
  ergebnisse: DistanzWert[];
}

export interface ScheibeDaten {
  durchgang: number;
  scheibe: number;
  schuetzen: EingabeSchuetze[];
  naechsteScheibe: number | null;
}

export interface Eintrag {
  teilnehmerId: number;
  ringe: number | null;
  zaehler1: number | null;
  zaehler2: number | null;
  pfeile?: string[] | null;
  version: number | null;
}

export interface MonitorDaten {
  turnier: string;
  durchgang: number | null;
  durchgaenge: number;
  zaehler1: string;
  zaehler2: string;
  erfasst: number;
  gesamt: number;
  klassen: {
    klasse: string;
    zeilen: { platz: number | null; name: string; verein: string | null; ringe: number; zaehler1: number; zaehler2: number; distanzen: number[]; vollstaendig: boolean }[];
  }[];
}

@Injectable({ providedIn: 'root' })
export class EingabeApi {
  private readonly http = inject(HttpClient);

  uebersicht(turnier: number): Observable<EingabeUebersicht> {
    return this.http.get<EingabeUebersicht>(`/api/turnier/${turnier}/eingabe`);
  }

  scheibe(turnier: number, durchgang: number, scheibe: number): Observable<ScheibeDaten> {
    return this.http.get<ScheibeDaten>(`/api/turnier/${turnier}/eingabe/${durchgang}/${scheibe}`);
  }

  speichern(turnier: number, durchgang: number, scheibe: number, distanz: number, eintraege: Eintrag[],
            geraet: string, nurRinge: boolean): Observable<ScheibeDaten> {
    return this.http.put<ScheibeDaten>(`/api/turnier/${turnier}/eingabe/${durchgang}/${scheibe}`,
      { distanz, eintraege, geraet, nurRinge });
  }

  pruefen(typ: Turniertyp, pfeile: number, ringe: number, zaehler1: number, zaehler2: number, nurRinge: boolean):
    Observable<{ gueltig: boolean; meldungen: string[] }> {
    return this.http.post<{ gueltig: boolean; meldungen: string[] }>('/api/plausibilitaet',
      { typ, pfeile, ringe, zaehler1, zaehler2, nurRinge });
  }

  verwerfen(turnier: number, durchgang: number): Observable<{ geloescht: number }> {
    return this.http.delete<{ geloescht: number }>(`/api/turnier/${turnier}/eingabe/${durchgang}`);
  }

  umgruppieren(turnier: number, durchgang: number): Observable<void> {
    return this.http.post<void>(`/api/turnier/${turnier}/eingabe/umgruppieren`, null, { params: { durchgang } });
  }

  monitor(turnier: number, durchgang: number | null = null): Observable<MonitorDaten> {
    const params: Record<string, number> = {};
    if (durchgang) params['durchgang'] = durchgang;
    return this.http.get<MonitorDaten>(`/api/turnier/${turnier}/monitor`, { params });
  }

  adressen(): Observable<string[]> {
    return this.http.get<string[]>('/api/system/adressen');
  }
}

/** Name dieses Geräts für das Korrekturprotokoll, im Browser gemerkt. */
export function geraetename(): string {
  return localStorage.getItem('apollon.geraet') ?? '';
}

export function geraetenameMerken(name: string): void {
  localStorage.setItem('apollon.geraet', name);
}
