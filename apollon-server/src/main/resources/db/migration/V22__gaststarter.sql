-- 07 Aufgabe B6 Punkt 11: Kennzeichen Gaststarter je Start (DFBV 6.10.2)
ALTER TABLE teilnehmer ADD COLUMN gaststarter BOOLEAN DEFAULT FALSE NOT NULL;
