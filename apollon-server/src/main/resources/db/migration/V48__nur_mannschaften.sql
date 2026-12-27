-- 14 M8 (07 H2): reines Mannschaftsturnier. Listen, Monitor und Export zeigen dann keine Einzelwertung.
ALTER TABLE turnier ADD COLUMN nur_mannschaften BOOLEAN DEFAULT FALSE NOT NULL;
