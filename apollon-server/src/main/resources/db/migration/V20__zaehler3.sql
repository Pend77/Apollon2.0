-- 07 Aufgabe B3: dritter Zähler für den Gleichstand (DFBV: Treffer, X, 5er).
-- Was ein Zähler zählt, legt die Gleichstandsregel des Regelwerks fest. Beim DSB bleibt zaehler3 0.
ALTER TABLE ergebnis ADD COLUMN zaehler3 INT DEFAULT 0 NOT NULL;
ALTER TABLE ergebnis ADD COLUMN zettel_zaehler3 INT;
ALTER TABLE teilnehmer ADD COLUMN gleichstand_zaehler3 INT;
ALTER TABLE mannschaft ADD COLUMN gleichstand_zaehler3 INT;
