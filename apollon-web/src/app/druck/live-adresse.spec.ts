import { liveAdresse } from './druckansicht';

describe('QR-Code auf dem Schießzettel (07 D5)', () => {
  it('führt auf die Live-Ergebnisse der Klasse', () => {
    expect(liveAdresse('http://192.168.178.73:8080', '4', [2, 2, 2])).toBe('http://192.168.178.73:8080/monitor/4?klasse=2');
  });

  it('zeigt bei gemischter Scheibe alle Klassen', () => {
    expect(liveAdresse('http://x:8080', '4', [2, 3])).toBe('http://x:8080/monitor/4');
  });
});
