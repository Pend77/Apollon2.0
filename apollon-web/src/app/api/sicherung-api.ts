import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/** Ein Turnier in der gewählten Sicherung (14 M1). */
export interface SicherungTurnier {
  id: number;
  name: string;
  datum: string;
  teilnehmer: number;
  abgeschlossen: boolean;
}

/** Was in der Sicherung steckt. Die Sicherung ist geprüft und auf den Stand dieses Programms gebracht. */
export interface SicherungPruefung {
  kennung: string;
  /** Zeitpunkt der Sicherung, null wenn die Datei keinen trägt */
  stand: string | null;
  vonVersion: string;
  bisVersion: string;
  angehoben: boolean;
  turniere: SicherungTurnier[];
  schuetzen: number;
}

export interface ZurueckspielAntwort {
  /** true: Apollon startet gleich selbst neu */
  neustart: boolean;
  text: string;
}

/** Was beim letzten Start passiert ist. */
export interface SicherungStatus {
  vorgemerkt: boolean;
  zurueckgespielt: string | null;
  alteDatei: string | null;
  fehler: string | null;
  datenordner: string;
}

@Injectable({ providedIn: 'root' })
export class SicherungApi {
  private readonly http = inject(HttpClient);

  /** Adresse zum Herunterladen der ganzen Datenbank. */
  readonly herunterladenAdresse = '/api/sicherung';

  pruefen(datei: File): Observable<SicherungPruefung> {
    const form = new FormData();
    form.append('datei', datei, datei.name);
    return this.http.post<SicherungPruefung>('/api/sicherung/pruefen', form);
  }

  zurueckspielen(kennung: string): Observable<ZurueckspielAntwort> {
    return this.http.post<ZurueckspielAntwort>('/api/sicherung/zurueckspielen', { kennung });
  }

  status(): Observable<SicherungStatus> {
    return this.http.get<SicherungStatus>('/api/sicherung/status');
  }
}
