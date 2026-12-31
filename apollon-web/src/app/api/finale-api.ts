import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Wettbewerb } from './auswertung-api';

export type Seite = 'A' | 'B';

export interface Seitendaten {
  /** Teilnehmer beim Einzel, Mannschaft bei Mannschaft und Mixed. */
  id: number;
  name: string;
  verein: string | null;
  setz: number | null;
  /** Namen der Mitglieder bei Mannschaft und Mixed. */
  mitglieder: string[];
  /** Land nach IOC bei internationalen Turnieren (07 C5), sonst null. */
  nation?: string | null;
}

export interface MatchDaten {
  id: number;
  runde: number;
  nummer: number;
  scheibe: number | null;
  a: Seitendaten | null;
  b: Seitendaten | null;
  passenA: number[];
  passenB: number[];
  status: 'LAEUFT' | 'STECHEN_NOETIG' | 'ENTSCHIEDEN';
  punkteA: number;
  punkteB: number;
  sieger: Seite | null;
  bereit: boolean;
  /** Es kann keinen Gegner geben, der Vorhandene kommt ohne Match weiter. */
  freilos: boolean;
  /** Auf keine Seite kann jemand kommen, das Match findet nicht statt. */
  entfallen: boolean;
  /** Wer nicht angetreten ist, der andere hat ohne Zettel gewonnen. */
  nichtAngetreten: Seite | null;
  version: number;
  /** Pfeile im Stechen je Teammitglied. */
  stechenA: number[];
  stechenB: number[];
  /** Passen bzw. Ziele dieses Matches (Feld und 3D: 4 in den Finalrunden). */
  maxPassen?: number;
  /** Höchste Ringzahl einer Passe bzw. eines Ziels. */
  maxProPasse?: number;
  /** Status nach Zettel und Unterschriften (07 D3). */
  zettel: Matchstatus;
  /** Der Status als Wort, z. B. „vorläufig“ oder „Unterschrift fehlt“. */
  zettelText: string;
  /** PFEILE oder SUMMEN („Nur Summen“). */
  erfassung: 'PFEILE' | 'SUMMEN';
  /** Warum das Match noch nicht beginnen darf, sonst null. */
  freigabe: string | null;
  /** Seite A kommt aus einem amtlichen Match. Nur dann steht ihr Name auf dem Finalzettel. */
  aFest: boolean;
  bFest: boolean;
  unterschriftA: boolean;
  unterschriftB: boolean;
  unterschriftSchreiber: boolean;
  /** Hinweis für das Büro, z. B. der Zettel ergibt einen anderen Sieger als das Tablet. */
  zettelHinweis: string | null;
  /** Der Zettel ändert den Sieger, das nächste Match hat aber schon begonnen. Das Büro entscheidet. */
  siegerStrittig: boolean;
}

export type Matchstatus = 'OFFEN' | 'LAEUFT' | 'VORLAEUFIG' | 'ZETTEL_ERFASST' | 'AMTLICH' | 'BEANSTANDET';

/** Was Tablet und Zettelmaske zu einem Match bekommen (07 D3). */
export interface MatchEingabe {
  id: number;
  turnier: string;
  klasse: string;
  runde: string;
  scheibe: number | null;
  a: Seitendaten | null;
  b: Seitendaten | null;
  /** „Satz“, „Passe“, „Ziel“ oder „Stand“. */
  wort: string;
  pfeileJeSatz: number;
  /** Höchstens so viele Sätze bzw. Passen. */
  saetze: number;
  satzsystem: boolean;
  stechenPfeile: number;
  werteA: string[];
  werteB: string[];
  saetzeA: string[][];
  saetzeB: string[][];
  stechenA: string[];
  stechenB: string[];
  naeher: Seite | null;
  summenA: number[];
  summenB: number[];
  /** Satzpunkte oder laufende Summe nach jedem Satz, z. B. „4 : 2“. */
  standJeSatz: string[];
  punkteA: number;
  punkteB: number;
  status: 'LAEUFT' | 'STECHEN_NOETIG' | 'ENTSCHIEDEN';
  sieger: Seite | null;
  weitererSatz: boolean;
  stechenNoetig: boolean;
  zettel: Matchstatus;
  zettelText: string;
  /** Warum hier nichts eingegeben werden kann, sonst null. */
  gesperrt: string | null;
  version: number;
  freilos: boolean;
  entfallen: boolean;
  nichtAngetreten: Seite | null;
  /** Mitglieder mit dem Kürzel vom Finalzettel (13 B1), beim Einzel leer. */
  teamA: Teammitglied[];
  teamB: Teammitglied[];
  /** Wer welchen Pfeil geschossen hat, Aufbau wie saetzeA, null ohne Angabe. */
  mitgliederA: (number | null)[][];
  mitgliederB: (number | null)[][];
  stechenMitgliederA: (number | null)[];
  stechenMitgliederB: (number | null)[];
}

export interface Teammitglied {
  id: number;
  kuerzel: string;
  name: string;
}

/** Zettelmaske im Büro. Die Pfeile des Tablets kommen erst nach dem blinden Abtippen. */
export interface ZettelDaten {
  eingabe: MatchEingabe;
  erfasst: boolean;
  tabletA: string[][];
  tabletB: string[][];
  tabletStechenA: string[];
  tabletStechenB: string[];
  abweichungen: string[];
  unterschriftA: boolean;
  unterschriftB: boolean;
  unterschriftSchreiber: boolean;
  beanstandet: boolean;
  hinweis: string | null;
  nurSummen: boolean;
}

/** Pfeile eines Matches, wie Tablet und Zettelmaske sie schicken. */
export interface MatchPfeile {
  saetzeA: string[][];
  saetzeB: string[][];
  stechenA: string[];
  stechenB: string[];
  naeher: Seite | null;
  /** Nur im Team-Finale: wer den Pfeil geschossen hat. */
  mitgliederA?: (number | null)[][];
  mitgliederB?: (number | null)[][];
  stechenMitgliederA?: (number | null)[];
  stechenMitgliederB?: (number | null)[];
}

export interface KlassenFinale {
  nummer: number;
  name: string;
  wettbewerb: Wettbewerb;
  /** Pfeile je Team im Stechen (Mannschaft 3, Mixed 2), beim Einzel 0. */
  stechenPfeile: number;
  groesse: number;
  satzsystem: boolean;
  pfeileProPasse: number;
  maxPassen: number;
  erstellt: boolean;
  nichtBereit: string | null;
  /** Ein Ergebnis wurde nach Stechen oder Los geändert. */
  hinweis: string | null;
  /** zettelBereit: alle Matches davor sind amtlich, erst dann gibt es die Finalzettel dieser Runde mit Namen. */
  runden: { runde: number; name: string; matches: MatchDaten[]; zettelBereit: boolean }[];
  platzierung: { platz: number; name: string; verein: string | null }[];
  fertig: boolean;
  /** Feld und 3D (World Archery): eine Passe ist ein Ziel. */
  parcours?: boolean;
}

/** Geplanter Beginn je Runde, „14:30“ (13 B5). */
export interface Finalzeit {
  nummer: number;
  wettbewerb: Wettbewerb;
  zeiten: { runde: number; name: string; uhrzeit: string | null }[];
}

@Injectable({ providedIn: 'root' })
export class FinaleApi {
  private readonly http = inject(HttpClient);

  uebersicht(turnier: number): Observable<KlassenFinale[]> {
    return this.http.get<KlassenFinale[]>(`/api/turnier/${turnier}/finale`);
  }

  uhrzeiten(turnier: number): Observable<Finalzeit[]> {
    return this.http.get<Finalzeit[]>(`/api/turnier/${turnier}/finale/uhrzeiten`);
  }

  uhrzeit(turnier: number, klasse: number, wettbewerb: Wettbewerb, runde: number, uhrzeit: string | null): Observable<Finalzeit[]> {
    return this.http.put<Finalzeit[]>(`/api/turnier/${turnier}/finale/${klasse}/uhrzeit`, { wettbewerb, runde, uhrzeit });
  }

  erstellen(turnier: number, klasse: number, wettbewerb: Wettbewerb = 'EINZEL'): Observable<KlassenFinale[]> {
    return this.http.post<KlassenFinale[]>(`/api/turnier/${turnier}/finale/${klasse}/erstellen`, null, { params: { wettbewerb } });
  }

  /**
   * @param stechenSieger Einzel: Sieger des Stechens. Teams: wessen Pfeil näher am Zentrum liegt (nur bei gleicher Summe)
   * @param stechenA Teams: Pfeile im Stechen je Mitglied
   */
  passen(turnier: number, match: MatchDaten, passenA: number[], passenB: number[], stechenSieger: Seite | null,
         stechenA: number[] | null = null, stechenB: number[] | null = null): Observable<KlassenFinale[]> {
    return this.http.put<KlassenFinale[]>(`/api/turnier/${turnier}/finale/match/${match.id}`,
      { passenA, passenB, stechenSieger, stechenA, stechenB, version: match.version });
  }


  // ---- Finals Pfeil für Pfeil (07 D3)

  /** Tablet: ein Match lesen. */
  tablet(turnier: number, match: number): Observable<MatchEingabe> {
    return this.http.get<MatchEingabe>(`/api/turnier/${turnier}/eingabe/finale/${match}`);
  }

  /** Tablet: alle Pfeile des Matches speichern. */
  tabletSpeichern(turnier: number, match: number, pfeile: MatchPfeile, version: number): Observable<MatchEingabe> {
    return this.http.put<MatchEingabe>(`/api/turnier/${turnier}/eingabe/finale/${match}`, { ...pfeile, version });
  }

  zettel(turnier: number, match: number): Observable<ZettelDaten> {
    return this.http.get<ZettelDaten>(`/api/turnier/${turnier}/finale/match/${match}/zettel`);
  }

  zettelSpeichern(turnier: number, match: number, pfeile: MatchPfeile, version: number): Observable<ZettelDaten> {
    return this.http.put<ZettelDaten>(`/api/turnier/${turnier}/finale/match/${match}/zettel`, { ...pfeile, version });
  }

  unterschriften(turnier: number, match: number, a: boolean, b: boolean, schreiber: boolean): Observable<ZettelDaten> {
    return this.http.put<ZettelDaten>(`/api/turnier/${turnier}/finale/match/${match}/unterschriften`, { a, b, schreiber });
  }

  beanstanden(turnier: number, match: number, ja: boolean): Observable<ZettelDaten> {
    return this.http.post<ZettelDaten>(`/api/turnier/${turnier}/finale/match/${match}/beanstanden`, null, { params: { ja } });
  }

  neuErfassen(turnier: number, match: number): Observable<ZettelDaten> {
    return this.http.post<ZettelDaten>(`/api/turnier/${turnier}/finale/match/${match}/zettel/neu`, null);
  }

  /** Wer nicht antritt, verliert ohne Zettel (World Archery Book 3, 11.4.2). */
  nichtAngetreten(turnier: number, match: MatchDaten, abwesend: Seite): Observable<KlassenFinale[]> {
    return this.http.post<KlassenFinale[]>(`/api/turnier/${turnier}/finale/match/${match.id}/nicht-angetreten`,
      { abwesend, version: match.version });
  }

  nichtAngetretenZuruecknehmen(turnier: number, match: MatchDaten): Observable<KlassenFinale[]> {
    return this.http.delete<KlassenFinale[]>(`/api/turnier/${turnier}/finale/match/${match.id}/nicht-angetreten`,
      { params: { version: match.version } });
  }

  /** Strittiges Match: Wer kommt weiter? Der Server fragt nach der Begründung. */
  siegerEntscheiden(turnier: number, match: number, sieger: Seite): Observable<KlassenFinale[]> {
    return this.http.post<KlassenFinale[]>(`/api/turnier/${turnier}/finale/match/${match}/sieger`, { sieger });
  }
}
