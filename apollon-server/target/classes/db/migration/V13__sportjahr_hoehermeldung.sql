-- SpO 0.1.5: Das Sportjahr ist das Kalenderjahr. Unterhalb der Landesmeisterschaft dürfen Meisterschaften bis zu
-- drei Monate vorher schon mit den Klassen des folgenden Sportjahres geschossen werden (06_Umsetzung_Review Aufgabe 6).
ALTER TABLE turnier ADD COLUMN folgendes_sportjahr BOOLEAN DEFAULT FALSE NOT NULL;

-- SpO 0.7.1.1: Höhermeldung gilt ein Sportjahr lang für die ganze Sparte Bogen, nicht je Bogenart.
CREATE TABLE hoehermeldung (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    schuetze_id   BIGINT NOT NULL REFERENCES schuetze(id),
    sportjahr     INT NOT NULL,
    altersklasse  VARCHAR(20) NOT NULL,
    CONSTRAINT hoehermeldung_eindeutig UNIQUE (schuetze_id, sportjahr)
);
