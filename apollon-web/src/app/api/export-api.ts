import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export type Zeilenart = 'EINZEL' | 'MANNSCHAFT';
export type Dateiart = 'CSV' | 'EXCEL';

/** Entweder Feld oder fester Wert. Ein leerer fester Wert ist eine leere Spalte. */
export interface ExportSpalte {
  ueberschrift: string;
  feld: string | null;
  festwert: string | null;
  format: string | null;
}

/** Eigene Export-Vorlage (14 M12), Aufbau wie im Fachkern. */
export interface ExportVorlage {
  name: string;
  zeilen: Zeilenart;
  datei: Dateiart;
  trennzeichen: string;
  kopfzeile: boolean;
  zeichensatz: string;
  spalten: ExportSpalte[];
}

export interface ExportFeld {
  schluessel: string;
  name: string;
  datum: boolean;
}

export interface ExportEintrag {
  schluessel: string;
  mitgeliefert: boolean;
  vorlage: ExportVorlage;
}

export interface ExportUebersicht {
  vorlagen: ExportEintrag[];
  felder: Record<Zeilenart, ExportFeld[]>;
}

export interface ExportVorschau {
  kopf: string[];
  zeilen: string[][];
  gesamt: number;
  hinweise: string[];
}

export interface ExportBeispiel {
  datei: Dateiart;
  spalten: ExportSpalte[];
  ohneFeld: string[];
}

@Injectable({ providedIn: 'root' })
export class ExportApi {
  private readonly http = inject(HttpClient);

  uebersicht(): Observable<ExportUebersicht> {
    return this.http.get<ExportUebersicht>('/api/export');
  }

  speichern(v: ExportVorlage, ersetzen: boolean): Observable<ExportEintrag> {
    return this.http.post<ExportEintrag>('/api/export', v, { params: { ersetzen: String(ersetzen) } });
  }

  loeschen(schluessel: string): Observable<void> {
    return this.http.delete<void>(`/api/export/${schluessel}`);
  }

  vorschau(turnier: number, v: ExportVorlage): Observable<ExportVorschau> {
    return this.http.post<ExportVorschau>(`/api/turnier/${turnier}/export/vorschau`, v);
  }

  beispiel(datei: File, zeilen: Zeilenart): Observable<ExportBeispiel> {
    const form = new FormData();
    form.append('datei', datei, datei.name);
    return this.http.post<ExportBeispiel>('/api/export/beispiel', form, { params: { zeilen } });
  }
}

export function exportDatei(turnier: number, schluessel: string, art: Dateiart): string {
  return `/api/turnier/${turnier}/export/${schluessel}?art=${art}`;
}
