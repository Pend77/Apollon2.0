-- 14 M4 Punkt 6: Beim Abschluss Name und Verein am Teilnehmer festhalten. Ändert sich später der Stamm, bleiben
-- abgeschlossene Turniere, wie sie waren. fest_nachname NULL = noch nicht festgehalten, dann gilt der Stamm.
ALTER TABLE teilnehmer ADD COLUMN fest_vorname VARCHAR(200);
ALTER TABLE teilnehmer ADD COLUMN fest_nachname VARCHAR(200);
ALTER TABLE teilnehmer ADD COLUMN fest_verein VARCHAR(200);
ALTER TABLE teilnehmer ADD COLUMN fest_verein_id BIGINT REFERENCES verein(id) ON DELETE SET NULL;
ALTER TABLE teilnehmer ADD COLUMN fest_nation CHAR(3);
ALTER TABLE mannschaft ADD COLUMN fest_verein VARCHAR(200);

-- Ältere abgeschlossene Turniere mit dem heutigen Stand füllen
UPDATE teilnehmer t SET
    fest_vorname = (SELECT s.vorname FROM schuetze s WHERE s.id = t.schuetze_id),
    fest_nachname = (SELECT s.nachname FROM schuetze s WHERE s.id = t.schuetze_id),
    fest_verein = (SELECT v.name FROM schuetze s JOIN verein v ON v.id = s.verein_id WHERE s.id = t.schuetze_id),
    fest_nation = (SELECT s.nation FROM schuetze s WHERE s.id = t.schuetze_id),
    fest_verein_id = (SELECT s.verein_id FROM schuetze s WHERE s.id = t.schuetze_id)
WHERE t.turnier_id IN (SELECT id FROM turnier WHERE abgeschlossen = TRUE);
UPDATE mannschaft m SET fest_verein = (SELECT v.name FROM verein v WHERE v.id = m.verein_id)
WHERE m.turnier_id IN (SELECT id FROM turnier WHERE abgeschlossen = TRUE);
