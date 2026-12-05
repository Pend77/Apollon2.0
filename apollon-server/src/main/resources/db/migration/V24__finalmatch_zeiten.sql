-- 07 C4: Zeitpunkte für die Laufleiste des Monitors. Wann im Match die erste Passe eingetragen wurde
-- und wann es entschieden war. Ältere Matches bleiben ohne Zeit.
ALTER TABLE finalmatch ADD COLUMN begonnen_am TIMESTAMP;
ALTER TABLE finalmatch ADD COLUMN entschieden_am TIMESTAMP;
