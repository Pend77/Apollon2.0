-- Wizard 4: abgehakte Drucksachen (kommagetrennte Schlüssel). Wizard 8: Turnier abgeschlossen.
ALTER TABLE turnier ADD COLUMN gedruckt      VARCHAR(500) NOT NULL DEFAULT '';
ALTER TABLE turnier ADD COLUMN abgeschlossen BOOLEAN      NOT NULL DEFAULT FALSE;
