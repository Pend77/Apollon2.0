-- 07 Aufgabe E1: Möchte die Person bei Qualifikation weitergemeldet werden? JA, NEIN, NULL = nicht gefragt (zählt wie JA)
ALTER TABLE teilnehmer ADD COLUMN weitermeldung VARCHAR(10);
