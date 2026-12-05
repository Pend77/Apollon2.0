-- 07 Phase E, Limitrechner der höheren Meisterschaft (04_Offene_Fragen Nr. 42, 45, 46)
-- Vorleistung: Ringe, mit denen die untere Meisterschaft gemeldet hat. unter_limit: abgemeldet, weil unter dem Limit
ALTER TABLE teilnehmer ADD COLUMN vorleistung INT;
ALTER TABLE teilnehmer ADD COLUMN unter_limit BOOLEAN DEFAULT FALSE NOT NULL;
-- Scheiben für die Meldungen und Schützen je Scheibe, NULL = noch nicht eingegeben
ALTER TABLE turnier ADD COLUMN limit_scheiben INT;
ALTER TABLE turnier ADD COLUMN limit_je_scheibe INT;
-- Scheiben der Klasse (NULL = Vorschlag nach Anteil) und bestätigtes Limit dieser Meisterschaft
ALTER TABLE klasse ADD COLUMN limit_scheiben INT;
ALTER TABLE klasse ADD COLUMN zulassung_ringe INT;
