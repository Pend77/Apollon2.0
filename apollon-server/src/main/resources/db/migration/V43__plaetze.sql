-- 11 L1, 04 Nr. 61 bis 64: Scheiben für das ganze Turnier, Schützen je Scheibe und Plätze je Klasse.
-- Alles darf leer sein, alte Turniere verhalten sich wie bisher.
ALTER TABLE turnier ADD COLUMN scheiben INT;
ALTER TABLE turnier ADD COLUMN schuetzen_je_scheibe INT;
-- Plätze auf die Klassen verteilen (Schalter), Mindestzahl an Schützen, damit eine Klasse angeboten wird
ALTER TABLE turnier ADD COLUMN plaetze_je_klasse BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE turnier ADD COLUMN mindestzahl_klasse INT;
-- Plätze der Klasse, NULL = keine Angabe. Nicht zu verwechseln mit zulassung_ringe und quali_ringe
ALTER TABLE klasse ADD COLUMN plaetze INT;
