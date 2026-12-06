import { KiStatus } from '../api/ki-api';

/** Text an ausgegrauten KI-Knöpfen (07 I1). */
export const KI_OHNE_NETZ = 'Braucht Internet. Bitte von Hand eingeben.';

/**
 * Warum ein KI-Knopf ausgegraut ist, null = er geht. Ohne Antwort vom Server (noch nicht geladen) bleibt er aus.
 */
export function kiGesperrt(status: KiStatus | null): string | null {
  if (!status) return KI_OHNE_NETZ;
  if (status.erreichbar) return null;
  return status.hinweis ?? KI_OHNE_NETZ;
}

/**
 * Frage vor dem Senden, wenn das Dokument Personen enthält (07 I1 Grundsätze). Ohne Ja geht nichts an die KI.
 *
 * @param inhalt was im Dokument steht, z. B. „Namen und Geburtsdaten“
 */
export function zustimmungsfrage(inhalt: string): string {
  return `Das Dokument wird zur Auswertung an Anthropic gesendet. Es enthält ${inhalt}. Fortfahren?`;
}
