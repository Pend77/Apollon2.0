import { HttpClient } from '@angular/common/http';
import { firstValueFrom, of, throwError } from 'rxjs';
import { istLaptop, zugriffVergessen } from './zugriff';

describe('Zugriff nur am Laptop', () => {
  it('fragt den Server, ob dieses Gerät der Laptop ist', async () => {
    zugriffVergessen();
    const http = { get: () => of({ laptop: false }) } as unknown as HttpClient;
    expect(await firstValueFrom(istLaptop(http))).toBe(false);
  });

  it('sperrt ohne Antwort nichts, der Server prüft ohnehin', async () => {
    zugriffVergessen();
    const kaputt = { get: () => throwError(() => new Error('weg')) } as unknown as HttpClient;
    expect(await firstValueFrom(istLaptop(kaputt))).toBe(true);
  });
});
