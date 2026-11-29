-- Wizard 2: Schützenstamm merkt sich Bogen und letzten Start, damit "Aus früheren Turnieren übernehmen"
-- die Klasse ohne Rückfrage vorschlagen kann.

ALTER TABLE schuetze ADD COLUMN bogenart   VARCHAR(20);
ALTER TABLE schuetze ADD COLUMN zuletzt_am DATE;

CREATE INDEX ix_teilnehmer_turnier ON teilnehmer(turnier_id);
CREATE INDEX ix_schuetze_name ON schuetze(nachname, vorname);
