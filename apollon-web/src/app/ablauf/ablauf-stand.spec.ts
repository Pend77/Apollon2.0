import { turnierAus } from './ablauf-stand';

describe('Stand der Stationen (14 M17)', () => {
  it('erkennt das Turnier an der Adresse', () => {
    expect(turnierAus('/api/turnier/12/teilnehmer')).toBe(12);
    expect(turnierAus('/api/turnier/7')).toBe(7);
    expect(turnierAus('/api/wizard/turnier')).toBeNull();
    expect(turnierAus('/api/liga/3')).toBeNull();
  });
});
