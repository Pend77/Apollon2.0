-- 07 Aufgabe B5: Mindestzahlen für die Klasseneröffnung (DBSV WKO 1.11.2), einstellbar, weil Landesverbände
-- abweichen dürfen. NULL heißt Vorgabe des Regelwerks.
ALTER TABLE turnier ADD COLUMN eroeffnung_mindestens INT;
ALTER TABLE turnier ADD COLUMN eroeffnung_mindestens_jugend INT;
