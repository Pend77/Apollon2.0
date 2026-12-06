-- 09 K4: Ergebnis aus dem Papierzettel ohne Tablet-Eingabe. Kommt später ein Tablet-Wert, steht er nur zum Vergleich in tablet_*.
ALTER TABLE ergebnis ADD COLUMN ohne_tablet BOOLEAN DEFAULT FALSE NOT NULL;
