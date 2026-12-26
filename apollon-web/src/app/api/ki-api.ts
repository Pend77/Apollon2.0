import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { LimitVorschau } from './abschluss-api';
import { RekordVorgabe, RekordVorschau } from './rekord-api';
import { ImportZeile } from './teilnehmer-api';
import { Vorbelegung } from './vorlage-api';

/** Kann die KI gerade helfen? (07 I1 Punkt 3) */
export interface KiStatus {
  eingerichtet: boolean;
  erreichbar: boolean;
  modell: string;
  /** warum es nicht geht, sonst null */
  hinweis: string | null;
}

/** Ein Schritt von „Verbindung testen“ (11 L4 Punkt 5). Bei NEIN nennt text Code und Meldung des Anbieters. */
export interface TestSchritt {
  frage: string;
  ergebnis: 'JA' | 'NEIN' | 'AUSGELASSEN';
  text: string | null;
}

export interface Verbindungstest {
  bereit: boolean;
  schritte: TestSchritt[];
}

/** Einstellungen der KI. Den Schlüssel selbst gibt der Server nie heraus. */
export interface KiEinstellung {
  schluesselGesetzt: boolean;
  modell: string;
  proxy: string | null;
  /** nur bei Schlüsseln für die ganze Organisation nötig (11 L4 Punkt 7) */
  workspace: string | null;
  modelle: string[];
}

/** schluessel: undefined = bleibt, leer = löschen */
export interface KiAenderung {
  schluessel?: string;
  modell: string;
  proxy: string | null;
  workspace: string | null;
}

/** Was die KI gelesen hat (07 I2): Vorschau und dieselben Zeilen als CSV für die gewohnten Wege. */
export interface KiGelesen<T> {
  vorschau: T;
  csv: string;
}

@Injectable({ providedIn: 'root' })
export class KiApi {
  private readonly http = inject(HttpClient);

  /** neu: die KI sofort fragen statt den gemerkten Status zu nehmen */
  status(neu = false): Observable<KiStatus> {
    return this.http.get<KiStatus>('/api/ki/status', neu ? { params: { neu: 'true' } } : {});
  }

  /** Prüft Adresse, Schlüssel, Modell und eine kleine Testfrage. Kostet beim Anbieter einen sehr kleinen Betrag. */
  verbindungTesten(): Observable<Verbindungstest> {
    return this.http.post<Verbindungstest>('/api/ki/test', null);
  }

  einstellung(): Observable<KiEinstellung> {
    return this.http.get<KiEinstellung>('/api/ki/einstellung');
  }

  speichern(a: KiAenderung): Observable<KiEinstellung> {
    return this.http.put<KiEinstellung>('/api/ki/einstellung', a);
  }

  /** W8: PDF oder Foto einer Limitliste, ohne Namen und darum ohne Zustimmung. */
  limitzahlen(turnier: number, datei: File): Observable<KiGelesen<LimitVorschau>> {
    return this.http.post<KiGelesen<LimitVorschau>>(`/api/turnier/${turnier}/ki/limitzahlen`, formular(datei, null));
  }

  /** Stammdaten Rekorde: PDF einer Rekordliste. */
  rekorde(datei: File, vorgabe: RekordVorgabe): Observable<KiGelesen<RekordVorschau>> {
    const params: Record<string, string> = { regelwerk: vorgabe.regelwerk, zustimmung: 'true' };
    if (vorgabe.ebene) params['ebene'] = vorgabe.ebene;
    if (vorgabe.gebiet.trim()) params['gebiet'] = vorgabe.gebiet.trim();
    if (vorgabe.runde) params['runde'] = vorgabe.runde;
    if (vorgabe.distanzen) params['distanzen'] = String(vorgabe.distanzen);
    return this.http.post<KiGelesen<RekordVorschau>>('/api/ki/rekorde', formular(datei, null), { params });
  }

  /** W2: Meldung als Datei oder eingefügter Text. */
  meldung(turnier: number, datei: File | null, text: string | null): Observable<KiGelesen<ImportZeile[]>> {
    return this.http.post<KiGelesen<ImportZeile[]>>(`/api/turnier/${turnier}/ki/meldung`, formular(datei, text),
      { params: { zustimmung: 'true' } });
  }

  /** W1 Schritt 1: Ausschreibung als Datei oder eingefügter Text. */
  ausschreibung(datei: File | null, text: string | null): Observable<Vorbelegung> {
    return this.http.post<Vorbelegung>('/api/ki/ausschreibung', formular(datei, text), { params: { zustimmung: 'true' } });
  }
}

function formular(datei: File | null, text: string | null): FormData {
  const form = new FormData();
  if (datei) form.append('datei', datei, datei.name);
  if (text) form.append('text', text);
  return form;
}
