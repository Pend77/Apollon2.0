-- Summe, die beim Setzen von Stechen oder Los galt. Wird ein Ergebnis danach korrigiert, ist die Entscheidung
-- überholt und Wizard 6 legt den Fall neu vor (06_Umsetzung_Review Aufgabe 4).
ALTER TABLE teilnehmer ADD COLUMN gleichstand_ringe INT;
ALTER TABLE teilnehmer ADD COLUMN gleichstand_zaehler1 INT;
ALTER TABLE teilnehmer ADD COLUMN gleichstand_zaehler2 INT;
