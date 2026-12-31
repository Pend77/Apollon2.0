import { zielgroesse } from './zettelfoto';

describe('Zettelfoto', () => {
  it('verkleinert auf die lange Seite und vergrößert nie', () => {
    expect(zielgroesse(4000, 3000, 1600)).toEqual({ breite: 1600, hoehe: 1200 });
    expect(zielgroesse(3000, 4000, 1600)).toEqual({ breite: 1200, hoehe: 1600 });
    expect(zielgroesse(800, 600, 1600)).toEqual({ breite: 800, hoehe: 600 });
  });
});
