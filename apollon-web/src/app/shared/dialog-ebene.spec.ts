// Die Tests laufen in Node, die Typen dafür sind bewusst nicht eingebunden.
// @ts-expect-error node:fs ohne @types/node
import { readFileSync } from 'node:fs';
declare const process: { cwd(): string };
import { describe, expect, it } from 'vitest';

/**
 * 09 K4: Der Hintergrund eines Dialogs lag über dem Dialog selbst. Zettel, Teilnehmer (W2) und Finale (W7) waren grau
 * und nahmen keine Eingabe an. Jede Regel für `.dialog` muss über jeder Regel für `.dialog-hintergrund` liegen.
 */
describe('Ebenen der Dialoge', () => {
  it('der Dialog liegt über seinem Hintergrund', () => {
    const css = (readFileSync as (pfad: string, kodierung: string) => string)(process.cwd() + '/src/styles.css', 'utf8');
    const ebenen = (auswahl: string) =>
      [...css.matchAll(new RegExp(`(^|\\n)${auswahl.replace('.', '\\.')}\\s*\\{([^}]*)\\}`, 'g'))]
        .map((m) => /z-index:\s*(\d+)/.exec(m[2])?.[1])
        .filter((z): z is string => !!z)
        .map(Number);
    const hintergrund = ebenen('.dialog-hintergrund');
    const dialog = ebenen('.dialog');
    expect(hintergrund.length).toBeGreaterThan(0);
    expect(dialog.length).toBeGreaterThan(0);
    expect(Math.min(...dialog)).toBeGreaterThan(Math.max(...hintergrund));
  });
});
