import { TestBed } from '@angular/core/testing';
import { Flagge } from './flagge';

describe('Landesflagge (07 C5)', () => {
  it('zeigt die Flagge aus /flaggen und das Kürzel', () => {
    const f = TestBed.createComponent(Flagge);
    f.componentRef.setInput('nation', 'AUT');
    f.componentRef.setInput('flagge', 'at');
    f.detectChanges();
    const el = f.nativeElement as HTMLElement;
    expect(el.querySelector('img')?.getAttribute('src')).toBe('/flaggen/at.svg');
    expect(el.textContent?.trim()).toBe('AUT');
  });

  it('zeigt ohne Flagge nur das Kürzel', () => {
    const f = TestBed.createComponent(Flagge);
    f.componentRef.setInput('nation', 'TPE');
    f.detectChanges();
    expect((f.nativeElement as HTMLElement).querySelector('img')).toBeNull();
  });
});
