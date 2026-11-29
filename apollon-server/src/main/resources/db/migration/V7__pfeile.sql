-- Elektronische Erfassung Pfeil für Pfeil. Kommagetrennt, z. B. "X,10,9,M". Leer bei Eingabe nur der Summen.
-- Ringe und Zähler werden aus den Pfeilen berechnet und weiter in ringe, zaehler1, zaehler2 gespeichert.
ALTER TABLE ergebnis ADD COLUMN pfeile VARCHAR(600);
