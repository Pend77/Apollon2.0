-- Pflock einer Klasse, die in der Tabelle der Sportordnung fehlt (14 M6, 04 Nr. 68). null = nach Regelwerk oder offen
ALTER TABLE klasse ADD COLUMN pflock VARCHAR(10);
