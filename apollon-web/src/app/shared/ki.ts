import { WritableSignal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { KiApi, KiStatus } from '../api/ki-api';

/** Text an ausgegrauten KI-Knöpfen, solange der Status noch nicht da ist (07 I1). */
export const KI_WIRD_GEPRUEFT = 'Die KI wird noch geprüft.';

/** Text, wenn der Server keinen Grund nennt. Früher stand hier immer „Braucht Internet“, auch wenn es daran nicht lag (11 L4). */
export const KI_NICHT_BEREIT = 'Die KI ist gerade nicht bereit. Unter Einstellungen zeigt „Verbindung testen“ den Grund. Bitte von Hand eingeben.';

/**
 * Warum ein KI-Knopf ausgegraut ist, null = er geht. Ohne Antwort vom Server (noch nicht geladen) bleibt er aus.
 */
export function kiGesperrt(status: KiStatus | null): string | null {
  if (!status) return KI_WIRD_GEPRUEFT;
  if (status.erreichbar) return null;
  return status.hinweis ?? KI_NICHT_BEREIT;
}

/**
 * Frage vor dem Senden, wenn das Dokument Personen enthält (07 I1 Grundsätze). Ohne Ja geht nichts an die KI. Sie
 * nennt den eingestellten Anbieter (11 L5 Punkt 5), bei einem Modell auf diesem Rechner sagt sie das (Punkt 7).
 *
 * @param inhalt was im Dokument steht, z. B. „Namen und Geburtsdaten“
 */
export function zustimmungsfrage(inhalt: string, status: KiStatus | null): string {
  if (status?.lokal) {
    return `Das Dokument wird vom Modell auf diesem Rechner ausgewertet und bleibt auf diesem Rechner. Es enthält ${inhalt}. Fortfahren?`;
  }
  const an = status?.empfaenger ? `an ${status.empfaenger}` : 'an die KI';
  return `Das Dokument wird zur Auswertung ${an} gesendet. Es enthält ${inhalt}. Fortfahren?`;
}

/**
 * Fragt den Status vor der Zustimmung neu ab, damit die Frage den gerade eingestellten Anbieter nennt (11 L5 Punkt 5).
 * Ohne Antwort bleibt der bisherige.
 */
export async function frischerStatus(api: KiApi, ziel: WritableSignal<KiStatus | null>): Promise<KiStatus | null> {
  try {
    ziel.set(await firstValueFrom(api.status()));
  } catch {
    // der bisherige Status bleibt
  }
  return ziel();
}

/** Status, wenn schon die Abfrage beim Server scheitert. So steht am Knopf nicht dauerhaft „wird noch geprüft“. */
export const KI_STATUS_FEHLT: KiStatus = {
  eingerichtet: false,
  erreichbar: false,
  modell: '',
  hinweis: 'Apollon kann den Zustand der KI gerade nicht abfragen. Bitte von Hand eingeben.',
};
