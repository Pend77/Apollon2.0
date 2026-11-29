-- Wizard 1 Schritt 6 und 7: Mannschaftsregel und Meisterschaftsdaten am Turnier.
-- Startgeld, Quali-Ringzahl und Quali-Plätze liegen schon je Klasse (V1).

ALTER TABLE turnier ADD COLUMN mannschaftsregel    VARCHAR(20);
ALTER TABLE turnier ADD COLUMN vereinsmannschaften BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE turnier ADD COLUMN einladung_text      VARCHAR(4000);
ALTER TABLE turnier ADD COLUMN bankverbindung      VARCHAR(500);
ALTER TABLE turnier ADD COLUMN startkarten_text    VARCHAR(4000);
