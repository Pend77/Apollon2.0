-- 07 Aufgabe B2: Runde des Turniers und Klassen als Schlüssel des Regelwerks.
-- Beim DSB ist die Runde der Turniertyp, Bogenklasse und Altersgruppe sind die Namen der bisherigen Enums.
-- Die alten Spalten bogenart und altersklasse bleiben vorerst (nur beim DSB gefüllt).
ALTER TABLE turnier ADD COLUMN runde VARCHAR(20);
UPDATE turnier SET runde = typ;
ALTER TABLE turnier ALTER COLUMN runde SET NOT NULL;

ALTER TABLE klasse ADD COLUMN regelwerk VARCHAR(10);
ALTER TABLE klasse ADD COLUMN runde VARCHAR(20);
ALTER TABLE klasse ADD COLUMN bogenklasse VARCHAR(20);
ALTER TABLE klasse ADD COLUMN altersgruppe VARCHAR(20);
UPDATE klasse k SET
    regelwerk = (SELECT t.regelwerk FROM turnier t WHERE t.id = k.turnier_id),
    runde = (SELECT t.runde FROM turnier t WHERE t.id = k.turnier_id),
    bogenklasse = k.bogenart,
    altersgruppe = k.altersklasse;
ALTER TABLE klasse ALTER COLUMN regelwerk SET NOT NULL;
ALTER TABLE klasse ALTER COLUMN runde SET NOT NULL;
ALTER TABLE klasse ALTER COLUMN bogenklasse SET NOT NULL;
ALTER TABLE klasse ALTER COLUMN altersgruppe SET NOT NULL;
