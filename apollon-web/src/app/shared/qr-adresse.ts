/**
 * Adresse des Laptops im WLAN für alle QR-Codes (07 D5). W4 lässt sie wählen, W7 nimmt dieselbe für die Finalzettel.
 * Gemerkt im localStorage dieses Laptops. Leer heißt: der Server nimmt seine erste Adresse im WLAN.
 */
const SCHLUESSEL = 'apollon.qr.adresse';

export function gemerkteAdresse(): string {
  try {
    return localStorage.getItem(SCHLUESSEL) ?? '';
  } catch {
    return '';
  }
}

export function adresseMerken(adresse: string): void {
  try {
    localStorage.setItem(SCHLUESSEL, adresse);
  } catch {
    // ohne Speicher gilt die Wahl nur auf dieser Seite
  }
}
