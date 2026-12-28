import { dritter, platzDreiOhneGegner, seitenname, wirdGeschossen } from './ohne-gegner';

const match = (x: object) => ({ a: null, b: null, freilos: false, entfallen: false, nichtAngetreten: null, ...x });
const anna = { name: 'Anna' };
const ben = { name: 'Ben' };

describe('Finalmatch ohne Gegner', () => {
  it('zeigt den Dritten mit Namen, vorher einen Hinweis', () => {
    expect(platzDreiOhneGegner(0, match({ freilos: true }))).toBe(true);
    expect(platzDreiOhneGegner(1, match({ freilos: true }))).toBe(false);
    expect(platzDreiOhneGegner(0, match({}))).toBe(false);
    expect(dritter(match({ freilos: true, b: anna }))).toBe('Anna');
    expect(dritter(match({ freilos: true }))).toBe('Steht nach dem Halbfinale fest');
  });

  it('nennt die leere Seite auf beiden Seiten richtig', () => {
    expect(seitenname(match({ freilos: true, b: anna }), 'A')).toBe('Freilos');
    expect(seitenname(match({ freilos: true, b: anna }), 'B')).toBe('Anna');
    expect(seitenname(match({ freilos: true }), 'A')).toBe('offen');
    expect(seitenname(match({ entfallen: true }), 'A')).toBe('entfällt');
    expect(seitenname(match({ a: anna }), 'B')).toBe('offen');
  });

  it('kennt Matches, für die es einen Zettel gibt', () => {
    expect(wirdGeschossen(match({}))).toBe(true);
    expect(wirdGeschossen(match({ freilos: true }))).toBe(false);
    expect(wirdGeschossen(match({ entfallen: true }))).toBe(false);
    expect(wirdGeschossen(match({ a: anna, b: ben, nichtAngetreten: 'B' }))).toBe(false);
  });
});
