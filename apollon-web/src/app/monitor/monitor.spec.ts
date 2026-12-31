import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Monitor } from './monitor';

describe('Monitor einer Startgruppe', () => {
  it('fragt im Finale nur die Bäume seiner Startgruppe ab', async () => {
    TestBed.configureTestingModule({ imports: [Monitor], providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    const http = TestBed.inject(HttpTestingController);
    const f = TestBed.createComponent(Monitor);
    f.componentRef.setInput('id', '7');
    f.componentRef.setInput('durchgang', '2');
    f.detectChanges();
    await Promise.resolve();
    http.expectOne('/api/turnier/7/monitor?durchgang=2').flush({ ansicht: 'FINALE', durchgang: 2, klassen: [], vorlauf: [], laufleiste: [] });
    await new Promise((r) => setTimeout(r));
    f.detectChanges();
    http.expectOne('/api/turnier/7/finalbaum?durchgang=2').flush({ turnier: 'Test', baeume: [] });
    await new Promise((r) => setTimeout(r));
    f.detectChanges();
    expect((f.nativeElement as HTMLElement).textContent).toContain('Für diese Startgruppe gibt es noch kein Finale.');
    f.destroy();
  });
});
