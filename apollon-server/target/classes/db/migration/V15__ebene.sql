-- 06_Umsetzung_Review Aufgabe 11: Ebene der Meisterschaft (SpO 0.1.5, später Meldekette und Rekorde).
-- NULL bei Turnieren ohne Meisterschaft. Vorhandene Meisterschaften bleiben NULL (unbekannt).
ALTER TABLE turnier ADD COLUMN ebene VARCHAR(10);
