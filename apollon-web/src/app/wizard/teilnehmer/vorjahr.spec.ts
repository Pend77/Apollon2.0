import { describe, expect, it } from 'vitest';
import { Vorjahresstart } from '../../api/vorlage-api';
import { startSchluessel, vorjahrFrage } from './vorjahr';

function start(id: number, bogen: string, gemeldet: boolean): Vorjahresstart {
  return { schuetzeId: id, name: `S${id}`, verein: null, bogen, bogenName: bogen, geschlecht: 'MAENNLICH', geburtsdatum: null, gemeldet };
}

describe('Teilnehmer des Vorjahres (07 G1)', () => {
  it('fragt nur nach denen, die noch nicht gemeldet sind', () => {
    const v = { vorjahrId: 1, vorjahr: 'KM 2026', schuetzen: [start(1, 'RECURVE', false), start(1, 'COMPOUND', false), start(2, 'RECURVE', true)] };
    expect(vorjahrFrage(v)).toBe('Diese 2 Schützen waren letztes Jahr dabei. Wer ist wieder gemeldet?');
    expect(vorjahrFrage({ ...v, schuetzen: [start(2, 'RECURVE', true)] })).toBe('Alle Schützen des Vorjahres sind gemeldet.');
  });

  it('unterscheidet denselben Schützen mit zwei Bögen', () => {
    expect(startSchluessel(start(1, 'RECURVE', false))).not.toBe(startSchluessel(start(1, 'COMPOUND', false)));
  });
});
