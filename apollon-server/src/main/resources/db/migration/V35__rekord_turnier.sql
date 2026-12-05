-- Neue Rekorde aus einem Turnier übernehmen (07 Aufgabe F3).
-- turnier_id merkt, aus welchem Turnier ein Rekord übernommen wurde. Die Rekordprüfung dieses Turniers lässt ihn weg,
-- damit die Markierungen nach der Übernahme gleich bleiben. Rekorde bleiben beim Löschen des Turniers erhalten.
ALTER TABLE rekord ADD COLUMN turnier_id BIGINT;
ALTER TABLE rekord ADD CONSTRAINT rekord_turnier FOREIGN KEY (turnier_id) REFERENCES turnier (id) ON DELETE SET NULL;
