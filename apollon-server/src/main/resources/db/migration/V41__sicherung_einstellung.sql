-- Automatische Sicherung (14 M2, 04 Nr. 66): zusätzlicher Ordner, z. B. ein USB-Stick. NULL = keiner.
CREATE TABLE sicherung_einstellung (
    id          INT PRIMARY KEY,
    zweitordner VARCHAR(500)
);
