-- Auch bei elektronischer Erfassung wird der Kontroll-Zettel am Laptop erfasst und mit der Tablet-Eingabe verglichen.
ALTER TABLE ergebnis ADD COLUMN zettel_ringe    INT;
ALTER TABLE ergebnis ADD COLUMN zettel_zaehler1 INT;
ALTER TABLE ergebnis ADD COLUMN zettel_zaehler2 INT;
ALTER TABLE ergebnis ADD COLUMN zettel_von      VARCHAR(50);
ALTER TABLE ergebnis ADD COLUMN zettel_am       TIMESTAMP;

-- Begriffe: die Startgruppen eines Turniers hießen bisher "Durchgang".
UPDATE durchgang SET titel = REPLACE(titel, '. Durchgang', '. Startgruppe'),
                     titel_zettel = REPLACE(titel_zettel, '. Durchgang', '. Startgruppe');
