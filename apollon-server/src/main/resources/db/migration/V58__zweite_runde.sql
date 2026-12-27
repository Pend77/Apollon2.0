-- Zweite Runde als eigenes Turnier mit Verweis auf das erste (14 M20, 04 Nr. 81). Gewertet wird die Summe beider.
ALTER TABLE turnier ADD COLUMN erste_runde_id BIGINT;
ALTER TABLE turnier ADD CONSTRAINT fk_turnier_erste_runde FOREIGN KEY (erste_runde_id) REFERENCES turnier (id);
ALTER TABLE turnier ADD CONSTRAINT uk_turnier_erste_runde UNIQUE (erste_runde_id);
