// Die Tests laufen in Node, die Typen dafür sind bewusst nicht eingebunden.
// @ts-expect-error node:fs ohne @types/node
import * as fs from 'node:fs';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { routes } from './app.routes';

declare const process: { cwd(): string };
const dateien = fs as unknown as { readFileSync(p: string, k: string): string; existsSync(p: string): boolean };

/** Quelltext einer Seite samt ihrer HTML-Datei, gefunden über den Import in app.routes.ts. */
function quelle(pfad: string): string {
  const src = process.cwd() + '/src/app/';
  const zeile = dateien.readFileSync(src + 'app.routes.ts', 'utf8').split('\n').find((z) => z.startsWith(`  { path: '${pfad}',`)) ?? '';
  const datei = src + (/import\('\.\/([^']+)'\)/.exec(zeile)?.[1] ?? 'fehlt');
  return dateien.readFileSync(datei + '.ts', 'utf8') + (dateien.existsSync(datei + '.html') ? dateien.readFileSync(datei + '.html', 'utf8') : '');
}

describe('App', () => {
  it('zeigt nur die Seite und den Dialog für Begründungen', async () => {
    await TestBed.configureTestingModule({ imports: [App], providers: [provideRouter([])] }).compileComponents();
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('main router-outlet')).not.toBeNull();
    expect(el.querySelector('app-begruendung-dialog')).not.toBeNull();
  });

  it('jede Seite außerhalb eines Turniers führt zurück zur Startseite, eine Kopfleiste gibt es nicht mehr', () => {
    const seiten = ['rekorde', 'schuetzen', 'vereine', 'urkunden', 'logos', 'stil', 'vorlagen', 'einstellungen', 'sicherung', 'altes-apollon', 'liga', 'ueber'];
    for (const s of seiten) expect(quelle(s), s).toContain('routerLink="/"');
    // W1 verlässt man über „Später weitermachen“
    expect(quelle('turnier/neu')).toContain('(verlassen)');
  });

  it('alle Seiten eines Turniers liegen im Rahmen mit den Stationen', () => {
    const rahmen = routes.find((r) => r.path === 'turnier/:id');
    expect(rahmen?.children?.map((c) => c.path)).toContain('zettel');
    expect(rahmen?.canActivate?.length).toBe(1);
    expect(routes.filter((r) => r.path?.startsWith('turnier/:id')).length).toBe(1);
  });
});
