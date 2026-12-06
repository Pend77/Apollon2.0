import { ZaehlerFeld } from './eingabe-api';
import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/** Stand eines Zettels: der schlechteste Status seiner Zeilen (07 D1). */
export type ZettelStatus = 'OFFEN' | 'UNTERSCHRIFT' | 'BEANSTANDET' | 'AMTLICH';

/** Status eines Ergebnisses. Nur amtliche Ergebnisse zählen für Stechen und Finale. */
export type Ergebnisstatus = 'VORLAEUFIG' | 'ZETTEL_ERFASST' | 'AMTLICH' | 'BEANSTANDET';

/** Ein Zettel: Startgruppe, Scheibe und Durchgang. */
export interface Blatt {
  startgruppe: number;
  scheibe: number;
  durchgang: number;
  status: ZettelStatus;
  schuetzen: number;
}

export interface ZettelUebersicht {
  scheibenwort: string;
  zaehler1: string;
  zaehler2: string;
  zaehler3?: string | null;
  /** Zähler, die vom Zettel abgetippt werden (07 B3). */
  zaehlerFelder: ZaehlerFeld[];
  startgruppen: number;
  blaetter: Blatt[];
  offen: number;
  unterschrift: number;
  beanstandet: number;
  amtlich: number;
  /** Zeilen, in denen der Zettel das Tablet ersetzt hat. */
  abweichungen: number;
}

export interface Werte {
  ringe: number;
  zaehler1: number;
  zaehler2: number;
  zaehler3?: number;
}

export interface ZettelZeile {
  teilnehmerId: number;
  position: string;
  name: string;
  klasse: string;
  tabletFertig: boolean;
  zettel: Werte | null;
  /** Erst sichtbar, wenn der Zettel für diesen Schützen erfasst ist. */
  tablet: Werte | null;
  gleich: boolean | null;
  /** Summe, wie sie auf dem Zettel steht. */
  zettelSumme: number | null;
  zettelPfeile: string[] | null;
  unterschriftSchuetze: boolean;
  unterschriftSchreiber: boolean;
  status: Ergebnisstatus | null;
  statusText: string | null;
  /** Was das Büro jetzt tun soll, z. B. „Zettel zur Unterschrift zurückgeben.“ */
  meldung: string | null;
  /** Das Ergebnis kommt nur vom Zettel, kein Tablet zum Vergleich (09 K4). */
  ohneTablet: boolean;
}

export interface BlattDaten {
  startgruppe: number;
  scheibe: number;
  durchgang: number;
  zeilen: ZettelZeile[];
  naechstesOffenes: Blatt | null;
}

export interface ZettelEintrag {
  teilnehmerId: number;
  ringe: number | null;
  zaehler1: number | null;
  zaehler2: number | null;
  zaehler3?: number | null;
  pfeile?: string[] | null;
  unterschriftSchuetze?: boolean;
  unterschriftSchreiber?: boolean;
}

@Injectable({ providedIn: 'root' })
export class ZettelApi {
  private readonly http = inject(HttpClient);

  uebersicht(turnier: number): Observable<ZettelUebersicht> {
    return this.http.get<ZettelUebersicht>(`/api/turnier/${turnier}/zettel`);
  }

  blatt(turnier: number, b: { startgruppe: number; scheibe: number; durchgang: number }): Observable<BlattDaten> {
    return this.http.get<BlattDaten>(`/api/turnier/${turnier}/zettel/${b.startgruppe}/${b.scheibe}/${b.durchgang}`);
  }

  speichern(turnier: number, b: BlattDaten, eintraege: ZettelEintrag[]): Observable<BlattDaten> {
    return this.http.put<BlattDaten>(`/api/turnier/${turnier}/zettel/${b.startgruppe}/${b.scheibe}/${b.durchgang}`, { eintraege });
  }

  unterschriften(turnier: number, b: BlattDaten, liste: { teilnehmerId: number; schuetze: boolean; schreiber: boolean }[]): Observable<BlattDaten> {
    return this.http.put<BlattDaten>(`/api/turnier/${turnier}/zettel/${b.startgruppe}/${b.scheibe}/${b.durchgang}/unterschriften`,
      { unterschriften: liste });
  }

  /** „Zettel neu erfassen“: Das Büro hat falsch abgetippt. */
  neuErfassen(turnier: number, teilnehmerId: number, durchgang: number): Observable<BlattDaten> {
    return this.http.post<BlattDaten>(`/api/turnier/${turnier}/zettel/neu-erfassen`, { teilnehmerId, durchgang });
  }

  /** „Zettel fehlt oder ist nicht unterschrieben“ festhalten (ja) oder zurücknehmen. */
  beanstanden(turnier: number, teilnehmerId: number, durchgang: number, ja: boolean): Observable<BlattDaten> {
    return this.http.post<BlattDaten>(`/api/turnier/${turnier}/zettel/beanstanden`, { teilnehmerId, durchgang, ja });
  }
}
