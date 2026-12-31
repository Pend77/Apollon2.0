-- Stand des Änderungsprotokolls je Turnier (13 B10): Zahl der Einträge und Prüfsumme des letzten. Fehlt am Ende ein Eintrag,
-- passt beides nicht mehr. Bei der Einführung gilt der vorhandene Stand.
CREATE TABLE aenderung_stand (
    turnier_id  BIGINT PRIMARY KEY,
    anzahl      INT NOT NULL,
    pruefsumme  VARCHAR(64) NOT NULL
);
INSERT INTO aenderung_stand (turnier_id, anzahl, pruefsumme)
SELECT a.turnier_id, z.anzahl, a.pruefsumme
FROM aenderung a
JOIN (SELECT turnier_id, COUNT(*) AS anzahl, MAX(id) AS letzter FROM aenderung GROUP BY turnier_id) z ON z.letzter = a.id;
