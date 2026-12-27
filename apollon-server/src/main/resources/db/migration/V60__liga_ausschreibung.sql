-- Liga nach der Ausschreibung des RSB (docs/19_Liga.md, M24)
ALTER TABLE liga ADD COLUMN ausschreibung VARCHAR(10) DEFAULT 'DSB' NOT NULL;
UPDATE liga SET ausschreibung = 'RSB'
 WHERE LOWER(stufe) LIKE '%rheinlandliga%' OR LOWER(stufe) LIKE '%landesoberliga%' OR LOWER(stufe) LIKE '%landesliga%';

-- BEREICH = 101, 102 für die erste Mannschaft, FORTLAUFEND = je Mannschaft ab 1. Vorhandene Nummern bleiben.
ALTER TABLE liga ADD COLUMN startnummern VARCHAR(20) DEFAULT 'FORTLAUFEND' NOT NULL;

-- Nummer der Mannschaft für den 100er Bereich. Sie bleibt, auch wenn sich der Setzplatz noch ändert.
ALTER TABLE liga_mannschaft ADD COLUMN nummer INT DEFAULT 0 NOT NULL;
UPDATE liga_mannschaft SET nummer = setzplatz;
