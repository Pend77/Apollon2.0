-- Meisterschaften verteilen Klassen auf Durchgänge, die an verschiedenen Tagen stattfinden können
-- (z. B. Freitag Senioren und Schüler, Samstag Junioren, Sonntag Damen und Herren mit Finale).
ALTER TABLE klasse    ADD COLUMN durchgang INT;
ALTER TABLE durchgang ADD COLUMN datum     DATE;

UPDATE durchgang d SET datum = (SELECT t.datum FROM turnier t WHERE t.id = d.turnier_id);
