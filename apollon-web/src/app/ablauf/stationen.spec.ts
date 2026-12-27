import { stationAus } from './stationen';

describe('Stationen', () => {
  it('ordnet jede Seite ihrer Station zu', () => {
    expect(stationAus('/turnier/3')).toBeNull();
    expect(stationAus('/turnier/3/einstellungen')).toBe(1);
    expect(stationAus('/turnier/3/zettel?scheibe=2')).toBe(5);
    expect(stationAus('/turnier/3/aenderungen')).toBe(8);
    expect(stationAus('/turnier/3/finale')).toBe(7);
    expect(stationAus('/turnier/3/ausschreibung')).toBeNull();
  });
});
