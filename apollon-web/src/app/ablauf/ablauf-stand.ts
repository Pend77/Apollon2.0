import { HttpEventType, HttpInterceptorFn } from '@angular/common/http';
import { Injectable, Injector, inject, signal } from '@angular/core';
import { firstValueFrom, tap } from 'rxjs';
import { Ablauf, fehlertext, TurnierApi } from '../api/turnier-api';

/** Wartet kurz, damit mehrere Speicherungen hintereinander nur einmal nachladen. */
const PAUSE_MS = 400;

/** Stand der acht Stationen des geöffneten Turniers, einmal für Seitenleiste und Übersicht (14 M17). */
@Injectable({ providedIn: 'root' })
export class AblaufStand {
  // Erst bei Bedarf holen: Der Interceptor unten hängt am selben HttpClient
  private readonly injector = inject(Injector);
  readonly ablauf = signal<Ablauf | null>(null);
  readonly fehler = signal<string | null>(null);
  private turnier: number | null = null;
  private warten: ReturnType<typeof setTimeout> | undefined;

  async oeffnen(turnier: number): Promise<void> {
    if (this.turnier !== turnier) {
      this.turnier = turnier;
      this.ablauf.set(null);
    }
    try {
      const a = await firstValueFrom(this.injector.get(TurnierApi).ablauf(turnier));
      if (this.turnier !== turnier) return;
      this.ablauf.set(a);
      this.fehler.set(null);
    } catch (e) {
      if (this.turnier === turnier) this.fehler.set(fehlertext(e));
    }
  }

  schliessen(): void {
    this.turnier = null;
    this.ablauf.set(null);
    this.fehler.set(null);
    clearTimeout(this.warten);
  }

  /** Etwas an diesem Turnier wurde gespeichert, die Ringe können sich geändert haben. */
  geaendert(turnier: number): void {
    if (this.turnier !== turnier) return;
    clearTimeout(this.warten);
    this.warten = setTimeout(() => {
      if (this.turnier === turnier) void this.oeffnen(turnier);
    }, PAUSE_MS);
  }
}

/** Nummer des Turniers in der Adresse, null wenn die Anfrage zu keinem Turnier gehört. */
export function turnierAus(url: string): number | null {
  const m = /^\/api\/turnier\/(\d+)(\/|\?|$)/.exec(url);
  return m ? Number(m[1]) : null;
}

/** Nach jedem erfolgreichen Speichern lädt die Seitenleiste ihren Stand neu. */
export const ablaufInterceptor: HttpInterceptorFn = (req, next) => {
  const t = req.method === 'GET' ? null : turnierAus(req.url);
  if (t === null) return next(req);
  const stand = inject(AblaufStand);
  return next(req).pipe(tap((e) => {
    if (e.type === HttpEventType.Response) stand.geaendert(t);
  }));
};
