import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export type LogoArt = 'VEREIN' | 'KREIS' | 'BEZIRK' | 'LANDESVERBAND' | 'SONSTIGES';

export interface Logo {
  id: number;
  name: string;
  art: LogoArt;
  artText: string;
  breite: number;
  hoehe: number;
  /** So viele Turniere zeigen es. */
  turniere: number;
}

export const LOGO_ARTEN: { wert: LogoArt; text: string }[] = [
  { wert: 'VEREIN', text: 'Verein' },
  { wert: 'KREIS', text: 'Kreis' },
  { wert: 'BEZIRK', text: 'Bezirk' },
  { wert: 'LANDESVERBAND', text: 'Landesverband' },
  { wert: 'SONSTIGES', text: 'Anderes' },
];

/** Logos und Wappen im Stamm (14 M13). */
@Injectable({ providedIn: 'root' })
export class LogoApi {
  private readonly http = inject(HttpClient);

  liste(): Observable<Logo[]> {
    return this.http.get<Logo[]>('/api/logos');
  }

  hochladen(datei: File, name: string, art: LogoArt): Observable<Logo> {
    const form = new FormData();
    form.append('datei', datei, datei.name);
    return this.http.post<Logo>('/api/logos', form, { params: { name, art } });
  }

  aendern(id: number, name: string, art: LogoArt): Observable<void> {
    return this.http.put<void>(`/api/logos/${id}`, { name, art });
  }

  loeschen(id: number): Observable<void> {
    return this.http.delete<void>(`/api/logos/${id}`);
  }
}

export function logoBild(id: number): string {
  return `/api/logos/${id}/bild`;
}
