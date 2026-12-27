import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/** Liga (14 M21, docs/19_Liga.md). Alle Regeln und Punkte rechnet der Server. */
export type LigaBogen = 'RECURVE' | 'BLANKBOGEN' | 'COMPOUND';
export type LigaAbschluss = 'REGULAER' | 'ABBRUCH' | 'GESTRICHEN';
export type MatchStatus = 'SPIELFREI' | 'OFFEN' | 'LAEUFT' | 'VORLAEUFIG' | 'AMTLICH' | 'GESTRICHEN';
export type MatchWertung = 'GESCHOSSEN' | 'A_VERLIERT' | 'B_VERLIERT' | 'BEIDE_VERLIEREN';
export type MatchGrund = 'NICHT_ANGETRETEN' | 'UNVOLLSTAENDIG' | 'NICHT_STARTBERECHTIGT' | 'FALSCHE_AUFSTELLUNG' | 'REGELVERSTOSS';
export type LigaAusschreibung = 'RSB' | 'DSB';
/** BEREICH = 101, 102 für die erste Mannschaft, FORTLAUFEND = je Mannschaft ab 1. */
export type LigaStartnummern = 'BEREICH' | 'FORTLAUFEND';

export interface LigaKopf {
  id: number;
  name: string;
  saison: number;
  saisonText: string;
  stufe: string | null;
  ausschreibung: LigaAusschreibung;
  startnummern: LigaStartnummern;
  bogenklasse: LigaBogen;
  bogen: string;
  /** Tasten für die Eingabe je Pfeil, von hoch nach niedrig. */
  pfeilwerte: string[];
  abschluss: LigaAbschluss | null;
  tage: number;
  tageFertig: number;
  laufenderTag: number | null;
  naechstes: string | null;
}

export interface LigaMeldung {
  id: number;
  schuetzeId: number;
  startnummer: number;
  vorname: string;
  nachname: string;
  auslaender: boolean;
  gesperrt: boolean;
  gemeldetAm: string | null;
  eingesetzt: boolean;
  hinweise: string[];
}

export interface LigaMannschaft {
  id: number;
  name: string;
  vereinId: number | null;
  verein: string | null;
  setzplatz: number;
  nummer: number;
  stechen: number | null;
  gestrichen: string | null;
  ausfaelle: number;
  ausschluss: boolean;
  meldungen: LigaMeldung[];
}

export interface LigaTag {
  nummer: number;
  datum: string | null;
  ort: string | null;
  ausrichter: string | null;
  gesetzt: boolean;
  matches: number;
  amtlich: number;
  fertig: boolean;
}

export interface LigaZeile {
  platz: number | null;
  id: number;
  name: string;
  matches: number;
  matchpunkte: number;
  gegenMatchpunkte: number;
  satzpunkte: number;
  gegenSatzpunkte: number;
  differenz: number;
  stechen: boolean;
  gestrichen: string | null;
}

export interface LigaSeite {
  id: number;
  name: string;
  setzplatz: number;
}

export interface LigaSatz {
  ringeA: number;
  ringeB: number;
  abzugA: number;
  abzugB: number;
  pfeileA: string[] | null;
  pfeileB: string[] | null;
}

export interface LigaBegegnung {
  id: number;
  tag: number;
  match: number;
  scheibe: number;
  a: LigaSeite | null;
  b: LigaSeite | null;
  wertung: MatchWertung;
  grund: MatchGrund | null;
  saetze: LigaSatz[];
  stand: { satzpunkteA: number; satzpunkteB: number; fertig: boolean; matchpunkteA: number; matchpunkteB: number };
  standJeSatz: string[];
  status: MatchStatus;
  version: number;
}

export interface LigaUebersicht {
  liga: LigaKopf;
  mannschaften: LigaMannschaft[];
  tage: LigaTag[];
  tabelle: LigaZeile[];
  vorlaeufig: boolean;
  /** Hinweis unter der Abschlusstabelle. */
  aufAbstieg: string | null;
  hinweise: string[];
}

export interface LigaWettkampftag {
  liga: LigaKopf;
  tag: LigaTag;
  setzliste: LigaSeite[];
  begegnungen: LigaBegegnung[];
  aktuellesMatch: number | null;
  hinweise: string[];
}

export interface LigaAnzeige {
  liga: LigaKopf;
  tag: LigaTag | null;
  tabelle: LigaZeile[];
  vorlaeufig: boolean;
  begegnungen: LigaBegegnung[];
  aktuellesMatch: number | null;
}

export interface LigaMatch {
  begegnung: LigaBegegnung;
  tablet: LigaSatz[];
  meldelisteA: LigaMeldung[];
  meldelisteB: LigaMeldung[];
  aufstellungA: number[];
  aufstellungB: number[];
  hinweiseA: string[];
  hinweiseB: string[];
  naechstes: number | null;
}

export interface LigaTabletmatch {
  begegnung: LigaBegegnung;
  tablet: LigaSatz[];
  namenA: string[];
  namenB: string[];
  pfeilwerte: string[];
  gesperrt: string | null;
}

export interface MannschaftAngabe {
  id: number | null;
  name: string;
  vereinId: number | null;
  verein: string | null;
  setzplatz: number;
}

export interface TagAngabe {
  datum: string | null;
  ort: string | null;
  ausrichter: string | null;
}

export interface LigaAngaben {
  name: string;
  saison: number;
  stufe: string | null;
  ausschreibung: LigaAusschreibung;
  startnummern: LigaStartnummern;
  bogenklasse: LigaBogen;
  vorigeId: number | null;
  mannschaften: MannschaftAngabe[];
  tage: TagAngabe[];
}

export interface MeldungAngabe {
  schuetzeId: number | null;
  neu?: { vorname: string; nachname: string; geschlecht: 'MAENNLICH' | 'WEIBLICH'; geburtsdatum: string | null };
  auslaender: boolean;
  gesperrt: boolean;
  gemeldetAm: string | null;
  /** Ohne Angabe die nächste freie, beim Ändern bleibt sie. */
  startnummer?: number;
}

export interface MatchAngabe {
  wertung: MatchWertung;
  grund: MatchGrund | null;
  saetze: LigaSatz[];
  aufstellungA: number[];
  aufstellungB: number[];
  amtlich: boolean;
  version: number;
}

export interface LigaProtokoll {
  zeitpunkt: string;
  betrifft: string;
  feld: string;
  alt: string | null;
  neu: string | null;
  grund: string | null;
}

export type LigaDokument = 'SPIELPLAN' | 'MATCHZETTEL' | 'MELDEZETTEL' | 'STARTNUMMERN' | 'WETTKAMPFTAG' | 'TABELLE';

/** Was gedruckt wird. Ohne Angabe alles. */
export interface LigaDruckwahl {
  tag?: number;
  match?: number | null;
  mannschaft?: number | null;
  meldung?: number;
  adresse?: string;
}

@Injectable({ providedIn: 'root' })
export class LigaApi {
  private readonly http = inject(HttpClient);

  private pfad(id: number, rest = ''): string {
    return `/api/liga/${id}${rest}`;
  }

  alle(): Observable<LigaKopf[]> {
    return this.http.get<LigaKopf[]>('/api/liga');
  }

  lesen(id: number): Observable<LigaUebersicht> {
    return this.http.get<LigaUebersicht>(this.pfad(id));
  }

  anlegen(a: LigaAngaben): Observable<{ id: number }> {
    return this.http.post<{ id: number }>('/api/liga', a);
  }

  aendern(id: number, a: LigaAngaben): Observable<LigaUebersicht> {
    return this.http.put<LigaUebersicht>(this.pfad(id), a);
  }

  loeschen(id: number): Observable<{ sicherung: string }> {
    return this.http.delete<{ sicherung: string }>(this.pfad(id));
  }

  neueSaison(id: number): Observable<LigaAngaben> {
    return this.http.get<LigaAngaben>(this.pfad(id, '/neue-saison'));
  }

  melden(id: number, mannschaft: number, a: MeldungAngabe): Observable<LigaUebersicht> {
    return this.http.post<LigaUebersicht>(this.pfad(id, `/mannschaften/${mannschaft}/meldungen`), a);
  }

  meldungAendern(id: number, meldung: number, a: MeldungAngabe): Observable<LigaUebersicht> {
    return this.http.put<LigaUebersicht>(this.pfad(id, `/meldungen/${meldung}`), a);
  }

  neuNummerieren(id: number): Observable<LigaUebersicht> {
    return this.http.post<LigaUebersicht>(this.pfad(id, '/startnummern'), null);
  }

  meldungLoeschen(id: number, meldung: number): Observable<LigaUebersicht> {
    return this.http.delete<LigaUebersicht>(this.pfad(id, `/meldungen/${meldung}`));
  }

  /** @param grund null nimmt die Streichung zurück */
  streichen(id: number, mannschaft: number, grund: string | null): Observable<LigaUebersicht> {
    return this.http.post<LigaUebersicht>(this.pfad(id, `/mannschaften/${mannschaft}/streichen`), { grund });
  }

  tag(id: number, nummer: number): Observable<LigaWettkampftag> {
    return this.http.get<LigaWettkampftag>(this.pfad(id, `/tage/${nummer}`));
  }

  spielplan(id: number, nummer: number): Observable<LigaWettkampftag> {
    return this.http.post<LigaWettkampftag>(this.pfad(id, `/tage/${nummer}/spielplan`), null);
  }

  spielplanVerwerfen(id: number, nummer: number): Observable<LigaWettkampftag> {
    return this.http.delete<LigaWettkampftag>(this.pfad(id, `/tage/${nummer}/spielplan`));
  }

  abzug(id: number, nummer: number, mannschaft: number, punkte: number): Observable<LigaUebersicht> {
    return this.http.post<LigaUebersicht>(this.pfad(id, `/tage/${nummer}/abzug`), { mannschaft, punkte });
  }

  stechen(id: number, reihenfolge: number[]): Observable<LigaUebersicht> {
    return this.http.post<LigaUebersicht>(this.pfad(id, '/stechen'), { reihenfolge });
  }

  abschliessen(id: number, abbruch: boolean): Observable<LigaUebersicht> {
    return this.http.post<LigaUebersicht>(this.pfad(id, '/abschliessen'), null, { params: { abbruch } });
  }

  oeffnen(id: number): Observable<LigaUebersicht> {
    return this.http.post<LigaUebersicht>(this.pfad(id, '/oeffnen'), null);
  }

  match(id: number, match: number): Observable<LigaMatch> {
    return this.http.get<LigaMatch>(this.pfad(id, `/match/${match}`));
  }

  matchSpeichern(id: number, match: number, a: MatchAngabe): Observable<LigaMatch> {
    return this.http.put<LigaMatch>(this.pfad(id, `/match/${match}`), a);
  }

  anzeige(id: number): Observable<LigaAnzeige> {
    return this.http.get<LigaAnzeige>(this.pfad(id, '/anzeige'));
  }

  tablet(id: number, match: number): Observable<LigaTabletmatch> {
    return this.http.get<LigaTabletmatch>(this.pfad(id, `/eingabe/${match}`));
  }

  tabletSpeichern(id: number, match: number, saetze: LigaSatz[], version: number): Observable<LigaTabletmatch> {
    return this.http.put<LigaTabletmatch>(this.pfad(id, `/eingabe/${match}`), { saetze, version });
  }

  protokoll(id: number): Observable<LigaProtokoll[]> {
    return this.http.get<LigaProtokoll[]>(this.pfad(id, '/protokoll'));
  }

  pdf(id: number, dokument: LigaDokument, wahl: LigaDruckwahl = {}): string {
    const p = new URLSearchParams();
    for (const [k, v] of Object.entries(wahl)) if (v != null && v !== '') p.set(k, String(v));
    const s = p.toString();
    return this.pfad(id, `/pdf/${dokument}`) + (s ? `?${s}` : '');
  }

  html(id: number): string {
    return this.pfad(id, '/tabelle.html');
  }
}
