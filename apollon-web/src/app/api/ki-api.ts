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
  /** der gewählte Anbieter, geht mit der Zustimmung zurück (11 L5 Punkt 5) */
  anbieter?: KiAnbieter;
  /** wer das Dokument bekommt, z. B. „Anthropic“, auf diesem Rechner null */
  empfaenger?: string | null;
  /** das Modell läuft auf diesem Rechner (L5 Punkt 7) */
  lokal?: boolean;
}

export type KiAnbieter = 'ANTHROPIC' | 'OPENAI' | 'GEMINI' | 'ANDERE';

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

/** Ein Anbieter in den Kacheln der Einstellungen (11 L5 Punkt 3). Ohne Schlüssel. */
export interface KiAnbieterEintrag {
  anbieter: KiAnbieter;
  name: string;
  firma: string | null;
  schluesselSeite: string | null;
  schluesselNoetig: boolean;
  schluesselGesetzt: boolean;
  modell: string | null;
  modellVorschlag: string | null;
  /** bei „Andere“ die eingetragene Adresse */
  adresse: string | null;
  /** nur Anthropic, bei Schlüsseln für die ganze Organisation (11 L4 Punkt 7) */
  workspace: string | null;
  eingerichtet: boolean;
  lokal: boolean;
}

/** Einstellungen der KI. Den Schlüssel selbst gibt der Server nie heraus. schluesselGesetzt und modell gelten für den gewählten Anbieter. */
export interface KiEinstellung {
  anbieter: KiAnbieter;
  proxy: string | null;
  schluesselGesetzt: boolean;
  modell: string | null;
  workspace: string | null;
  anbieterListe: KiAnbieterEintrag[];
}

/** Speichern wählt den Anbieter zugleich aus. schluessel: undefined = bleibt, leer = löschen */
export interface KiAenderung {
  anbieter: KiAnbieter;
  schluessel?: string;
  modell: string;
  adresse: string | null;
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

  /** Modelle beim Anbieter abgefragt (11 L5 Punkt 4), leer ohne Schlüssel oder Antwort. */
  modelle(anbieter: KiAnbieter): Observable<string[]> {
    return this.http.get<string[]>('/api/ki/modelle', { params: { anbieter } });
  }

  /** W8: PDF oder Foto einer Limitliste, ohne Namen und darum ohne Zustimmung. */
  limitzahlen(turnier: number, datei: File): Observable<KiGelesen<LimitVorschau>> {
    return this.http.post<KiGelesen<LimitVorschau>>(`/api/turnier/${turnier}/ki/limitzahlen`, formular(datei, null));
  }

  /** Stammdaten Rekorde: PDF einer Rekordliste. */
  rekorde(datei: File, vorgabe: RekordVorgabe, anbieter: KiAnbieter | undefined): Observable<KiGelesen<RekordVorschau>> {
    const params: Record<string, string> = { regelwerk: vorgabe.regelwerk, ...zustimmung(anbieter) };
    if (vorgabe.ebene) params['ebene'] = vorgabe.ebene;
    if (vorgabe.gebiet.trim()) params['gebiet'] = vorgabe.gebiet.trim();
    if (vorgabe.runde) params['runde'] = vorgabe.runde;
    if (vorgabe.distanzen) params['distanzen'] = String(vorgabe.distanzen);
    return this.http.post<KiGelesen<RekordVorschau>>('/api/ki/rekorde', formular(datei, null), { params });
  }

  /** W2: Meldung als Datei oder eingefügter Text. */
  meldung(turnier: number, datei: File | null, text: string | null, anbieter: KiAnbieter | undefined): Observable<KiGelesen<ImportZeile[]>> {
    return this.http.post<KiGelesen<ImportZeile[]>>(`/api/turnier/${turnier}/ki/meldung`, formular(datei, text),
      { params: zustimmung(anbieter) });
  }

  /** W1 Schritt 1: Ausschreibung als Datei oder eingefügter Text. */
  ausschreibung(datei: File | null, text: string | null, anbieter: KiAnbieter | undefined): Observable<Vorbelegung> {
    return this.http.post<Vorbelegung>('/api/ki/ausschreibung', formular(datei, text), { params: zustimmung(anbieter) });
  }
}

/** Die Zustimmung gilt nur für den genannten Anbieter. Ist inzwischen ein anderer eingestellt, lehnt der Server ab (11 L5 Punkt 5). */
function zustimmung(anbieter: KiAnbieter | undefined): Record<string, string> {
  return anbieter ? { zustimmung: 'true', anbieter } : { zustimmung: 'true' };
}

function formular(datei: File | null, text: string | null): FormData {
  const form = new FormData();
  if (datei) form.append('datei', datei, datei.name);
  if (text) form.append('text', text);
  return form;
}
