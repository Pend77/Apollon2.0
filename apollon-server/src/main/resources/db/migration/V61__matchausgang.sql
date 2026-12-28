-- Matches, in denen nicht geschossen wird: FREILOS (kein Gegner möglich), ENTFALLEN (auf keine Seite kann jemand kommen)
-- und NICHT_ANGETRETEN (vom Büro in W7 eingetragen). NULL heißt, es wird geschossen.
ALTER TABLE finalmatch ADD COLUMN ausgang VARCHAR(20);

-- Bisher gab es Freilose nur in Runde 1 und nur ohne Seite B. Freilose späterer Runden und um Platz 3 ergänzt
-- FinaleService.freiloseErgaenzen beim Start, aber nicht in abgeschlossenen Turnieren.
UPDATE finalmatch SET ausgang = 'FREILOS'
WHERE runde = 1 AND sieger IS NOT NULL AND teilnehmer_b IS NULL AND mannschaft_b IS NULL AND passen_a = '' AND passen_b = '';
