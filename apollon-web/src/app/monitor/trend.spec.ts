import { TestBed } from '@angular/core/testing';
import { TrendZeichen } from './trend';

describe('Positionswechsel auf dem Monitor (07 C2)', () => {
  function zeichne(trend: 'HOCH' | 'RUNTER' | 'GLEICH', plaetze: number): HTMLElement {
    const f = TestBed.createComponent(TrendZeichen);
    f.componentRef.setInput('trend', trend);
    f.componentRef.setInput('plaetze', plaetze);
    f.detectChanges();
    return f.nativeElement as HTMLElement;
  }

  it('zeigt Richtung über Form und Text, nicht nur über die Farbe', () => {
    const hoch = zeichne('HOCH', 1);
    expect(hoch.classList).toContain('hoch');
    expect(hoch.getAttribute('aria-label')).toBe('einen Platz besser');
    expect(hoch.querySelector('path')?.getAttribute('d')).toBe('M8 2 15 13H1z');
    expect(hoch.textContent?.trim()).toBe('');

    const runter = zeichne('RUNTER', 3);
    expect(runter.getAttribute('aria-label')).toBe('3 Plätze schlechter');
    expect(runter.textContent?.trim()).toBe('3');

    const gleich = zeichne('GLEICH', 0);
    expect(gleich.querySelector('rect')).not.toBeNull();
    expect(gleich.getAttribute('aria-label')).toBe('Platz gehalten');
  });
});
