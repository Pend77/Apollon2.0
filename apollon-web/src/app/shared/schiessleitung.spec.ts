import { vonSchiessleitung } from './schiessleitung';

describe('Reihenfolge der Scheiben (13 B8)', () => {
  it('beginnt bei der Schießleitung', () => {
    const scheiben = [1, 2, 3];
    expect(vonSchiessleitung(scheiben, 'LINKS')).toEqual([1, 2, 3]);
    expect(vonSchiessleitung(scheiben, null)).toEqual([1, 2, 3]);
    expect(vonSchiessleitung(scheiben, 'RECHTS')).toEqual([3, 2, 1]);
    expect(scheiben).toEqual([1, 2, 3]);
  });
});
