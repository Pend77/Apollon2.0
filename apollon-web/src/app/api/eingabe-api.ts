import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Turniertyp } from './turnier-api';

export type ScheibenStatus = 'LEER' | 'TEIL' | 'FERTIG';

/** Pfeilwerte tippen oder je Ziel den Pfeil und die getroffene Zone wählen (07 Aufgabe B3). */
export type Eingabeart = 'PFEILWERTE' | 'TREFFER_NACH_PFEIL';

/** Zonentabelle: werte[pfeil - 1][zone] ist der Wert, der gespeichert wird, z. B. "10X". */
export interface Zonenwertung {
  zonen: string[];
  werte: string[][];
}

/** Ein Zähler, den die Helfer bei der Eingabe der Summen tippen. feld ist 1 bis 3 im Ergebnis. */
export interface ZaehlerFeld {
  feld: 1 | 2 | 3;
  name: string;
}

export interface EingabeUebersicht {
  turnierId: number;
  turnier: string;
  typ: Turniertyp;
  zaehler1: string;
  zaehler2: string;
  /** Nur bei Regelwerken mit drittem Zähler, sonst null. */
  zaehler3?: string | null;
  eingabeart: Eingabeart;
  /** Zähler, die bei der Eingabe der Summen getippt werden. Was das Programm selbst rechnet, fehlt hier. */
  zaehlerFelder: ZaehlerFeld[];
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
  zaehler3?: number;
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
  eingabeart: Eingabeart;
  /** Bei Treffer nach Pfeil die Tabelle je Durchgang, die letzte gilt für alle weiteren. Sonst leer. */
  zonen: Zonenwertung[];
  /** Abweichende Vorgaben je Durchgang, z. B. DBSV FeWa: erst Feldziele, dann Waldziele. Sonst leer. */
  jeDistanz?: DistanzVorgabe[];
}

/** Vorgabe eines Durchgangs, wenn die Durchgänge sich unterscheiden. */
export interface DistanzVorgabe {
  distanz: number;
  pfeile: number;
  pfeileProPasse: number;
  pfeilwerte: string[];
  eingabeart: Eingabeart;
  zonen: Zonenwertung | null;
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
  zaehler3?: number | null;
  pfeile?: string[] | null;
  version: number | null;
}

export interface MonitorDaten {
  turnier: string;
  durchgang: number | null;
  durchgaenge: number;
  zaehler1: string;
  zaehler2: string;
  zaehler3?: string | null;
  erfasst: number;
  gesamt: number;
  klassen: {
    klasse: string;
    zeilen: { platz: number | null; name: string; verein: string | null; ringe: number; zaehler1: number; zaehler2: number; zaehler3: number; distanzen: number[]; vollstaendig: boolean }[];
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

  /** Summen eines Schützen nach seiner Rundenvorgabe prüfen (jedes Regelwerk). */
  pruefenSumme(turnier: number, teilnehmerId: number, distanz: number, ringe: number, zaehler: (number | null)[],
               nurRinge: boolean): Observable<{ gueltig: boolean; meldungen: string[] }> {
    return this.http.post<{ gueltig: boolean; meldungen: string[] }>(`/api/turnier/${turnier}/eingabe/pruefen`,
      { teilnehmerId, distanz, ringe, zaehler1: zaehler[0], zaehler2: zaehler[1], zaehler3: zaehler[2], nurRinge });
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
