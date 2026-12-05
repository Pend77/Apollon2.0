-- 07 Aufgabe F1: Rekorde im Stamm nach Regelwerk, Runde, Klasse und Ebene mit Gebiet.
-- Bisher hat nichts in die Tabelle geschrieben. turniertyp und spo_ziffer bleiben für den späteren Import aus der .mdb.
ALTER TABLE rekord ALTER COLUMN turniertyp SET NULL;
ALTER TABLE rekord ALTER COLUMN spo_ziffer SET NULL;

-- Schlüssel des Regelwerks wie in turnier.runde und klasse.bogenklasse, altersgruppe, geschlecht
ALTER TABLE rekord ADD COLUMN regelwerk VARCHAR(10);
ALTER TABLE rekord ADD COLUMN runde VARCHAR(40);
-- Zahl der Durchgänge der Runde (in der Datenbank distanzen), NULL = gilt für jede Zahl
ALTER TABLE rekord ADD COLUMN distanzen INT;
ALTER TABLE rekord ADD COLUMN bogenklasse VARCHAR(40);
ALTER TABLE rekord ADD COLUMN altersgruppe VARCHAR(40);
ALTER TABLE rekord ADD COLUMN geschlecht VARCHAR(10);
-- VEREIN, KREIS, BEZIRK, LAND, DEUTSCH, WELT
ALTER TABLE rekord ADD COLUMN ebene VARCHAR(10);
ALTER TABLE rekord ADD COLUMN gebiet VARCHAR(200);
ALTER TABLE rekord ADD COLUMN inhaber_verein VARCHAR(200);
ALTER TABLE rekord ADD COLUMN ort VARCHAR(200);
ALTER TABLE rekord ADD COLUMN gueltig_ab DATE;
-- Nachfolger eines abgelösten Rekords. Wird nach jeder Änderung aus allen Rekorden neu gerechnet (Rekordbestand).
ALTER TABLE rekord ADD COLUMN abgeloest_durch BIGINT;
ALTER TABLE rekord ADD CONSTRAINT fk_rekord_abgeloest FOREIGN KEY (abgeloest_durch) REFERENCES rekord(id) ON DELETE SET NULL;
ALTER TABLE rekord ADD COLUMN erfasst_am TIMESTAMP;
