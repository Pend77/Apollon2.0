-- Geplante Uhrzeit je Finalrunde (13 B5). feld = Plätze der Runde (8 Viertelfinale, 4 Halbfinale, 2 Finale), 3 = Match um Platz 3.
-- So bleibt die Uhrzeit bei ihrer Runde, wenn sich die Größe des Finales ändert.
CREATE TABLE finalzeit (
    klasse_id   BIGINT NOT NULL,
    wettbewerb  VARCHAR(20) NOT NULL,
    feld        INT NOT NULL,
    uhrzeit     TIME NOT NULL,
    PRIMARY KEY (klasse_id, wettbewerb, feld),
    CONSTRAINT fk_finalzeit_klasse FOREIGN KEY (klasse_id) REFERENCES klasse (id) ON DELETE CASCADE
);
