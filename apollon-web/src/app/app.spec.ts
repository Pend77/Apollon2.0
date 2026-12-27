import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';

async function marke(pfad: string): Promise<string | undefined> {
  history.replaceState(null, '', pfad);
  await TestBed.configureTestingModule({ imports: [App], providers: [provideRouter([])] }).compileComponents();
  const fixture = TestBed.createComponent(App);
  await fixture.whenStable();
  return (fixture.nativeElement as HTMLElement).querySelector('.marke')?.textContent ?? undefined;
}

describe('App', () => {
  afterEach(() => history.replaceState(null, '', '/'));

  it('zeigt die Kopfleiste', async () => {
    expect(await marke('/rekorde')).toContain('Apollon Neu');
  });

  it('lässt sie auf der Startseite weg, die bringt ihren Kopf selbst mit', async () => {
    expect(await marke('/')).toBeUndefined();
  });
});
