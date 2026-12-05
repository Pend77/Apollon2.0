-- 07 Aufgabe B1: Regelwerk des Turniers (DSB, WA, DBSV, IFAA). Alle vorhandenen Turniere sind DSB.
-- 07 nennt V17__regelwerk.sql, V17 ist aber schon die Übernahme des Ergebnisprotokolls (A2).
ALTER TABLE turnier ADD COLUMN regelwerk VARCHAR(10) DEFAULT 'DSB' NOT NULL;
