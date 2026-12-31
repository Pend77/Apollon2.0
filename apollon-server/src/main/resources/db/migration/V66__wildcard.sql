-- 13 B4: Wer mit einer Wildcard in einer höheren Klasse startet (DBSV WKO 1.11.2), und aus welcher Klasse er kommt.
-- Die Klassennummer steht fest, sie wird im Turnier nie neu vergeben. NULL = keine Wildcard.
ALTER TABLE teilnehmer ADD COLUMN wildcard_aus INT;
