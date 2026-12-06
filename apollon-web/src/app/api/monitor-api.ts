import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/** Was der Monitor zeigt (07 C1). AUTOMATISCH heißt: er wechselt selbst. */
export type Monitoransicht = 'AUTOMATISCH' | 'VORLAUF' | 'ERGEBNISSE' | 'FINALE';

/** Positionswechsel seit der vorherigen Passe (07 C2). */
export type Trend = 'HOCH' | 'RUNTER' | 'GLEICH';

export interface MonitorZeile {
  platz: number | null;
  name: string;
  verein: string | null;
  ringe: number;
  zaehler1: number;
  zaehler2: number;
  zaehler3: number;
  distanzen: number[];
  vollstaendig: boolean;
  trend: Trend | null;
  plaetzeVeraendert: number;
  /** Nur bei internationalen Turnieren (07 C5). */
  nation: string | null;
  flagge: string | null;
  /** Mindestens ein Ergebnis ist noch nicht amtlich (07 D1). */
  vorlaeufig?: boolean;
  /** Neuer Rekord, z. B. „LR“ (07 F2), sonst null. */
  rekord?: string | null;
}

export interface VorlaufZeile {
  name: string;
  verein: string | null;
  klasse: string;
  scheibe: number | null;
  position: string | null;
  nation: string | null;
  flagge: string | null;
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
  klassen: { klasse: string; zeilen: MonitorZeile[]; nummer: number }[];
  ansicht: Monitoransicht;
  /** Uhrzeit des Laptops, ohne Zeitzone. */
  serverzeit: string;
  startgruppe: number;
  startgruppeTitel: string;
  startzeit: string | null;
  vorlauf: VorlaufZeile[];
  meldung: string | null;
  /** Laufgeschwindigkeit in Pixel je Sekunde (C3). */
  tempo: number;
  /** Laufleiste (C4): laufende Finals, Meldung, nächste Startgruppe. Leer = ausblenden. */
  laufleiste: string[];
  /** LINKS oder RECHTS: Seite der Schießleitung für den Vorlauf (09 K6), sonst null. */
  schiessleitung?: 'LINKS' | 'RECHTS' | null;
}

export interface MonitorEinstellung {
  ansicht: Monitoransicht;
  meldung: string | null;
  tempo: number;
  naechsteStartgruppe: boolean;
}

export interface MonitorEinstellungDaten {
  einstellung: MonitorEinstellung;
  ansichten: { wert: Monitoransicht; text: string }[];
  /** Wie viele Monitore gerade verbunden sind. */
  offen: number;
}

@Injectable({ providedIn: 'root' })
export class MonitorApi {
  private readonly http = inject(HttpClient);

  monitor(turnier: number, durchgang: number | null = null): Observable<MonitorDaten> {
    const params: Record<string, number> = {};
    if (durchgang) params['durchgang'] = durchgang;
    return this.http.get<MonitorDaten>(`/api/turnier/${turnier}/monitor`, { params });
  }

  /** Adresse für Server-Sent Events (04 Nr. 25). */
  stromAdresse(turnier: number, durchgang: number | null = null): string {
    return `/api/turnier/${turnier}/monitor/strom${durchgang ? '?durchgang=' + durchgang : ''}`;
  }

  einstellung(turnier: number): Observable<MonitorEinstellungDaten> {
    return this.http.get<MonitorEinstellungDaten>(`/api/turnier/${turnier}/monitor/einstellung`);
  }

  einstellen(turnier: number, e: MonitorEinstellung): Observable<MonitorEinstellungDaten> {
    return this.http.put<MonitorEinstellungDaten>(`/api/turnier/${turnier}/monitor/einstellung`, e);
  }
}
