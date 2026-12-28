import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface StilOberflaeche { eigen: boolean; akzent: string; grund: string; schriftart: string; stufe: string }
export interface StilMonitor { eigen: boolean; grund: string; karte: string; text: string; ueberschrift: string; hervorhebung: string; stufe: string }
export interface Stil { oberflaeche: StilOberflaeche; monitor: StilMonitor }

export interface StilWahl { wert: string; text: string }
export interface StilAngebot { stil: Stil; standard: Stil; schriftarten: StilWahl[]; stufen: StilWahl[] }

/** Was sich schlecht liest, und die Token für die Vorschau. Beides rechnet der Server. */
export interface StilKarte { probleme: string[]; token: Record<string, string> }
export interface StilPruefung { oberflaeche: StilKarte; monitor: StilKarte }

/** Eigener Stil für Oberfläche und Monitor (22 N1). */
@Injectable({ providedIn: 'root' })
export class StilApi {
  private readonly http = inject(HttpClient);

  angebot(): Observable<StilAngebot> {
    return this.http.get<StilAngebot>('/api/stil');
  }

  pruefen(stil: Stil): Observable<StilPruefung> {
    return this.http.post<StilPruefung>('/api/stil/pruefen', stil);
  }

  speichern(stil: Stil): Observable<Stil> {
    return this.http.put<Stil>('/api/stil', stil);
  }
}
