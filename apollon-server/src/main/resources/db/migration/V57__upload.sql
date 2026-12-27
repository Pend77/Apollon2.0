-- Hochladen der Ergebnisse ins Internet (14 M16). Das Passwort steht bewusst nicht hier, sondern in einer eigenen Datei
-- im Datenverzeichnis, damit es in keine Sicherung kommt.
CREATE TABLE upload_einstellung (
    id INT PRIMARY KEY CHECK (id = 1),
    server VARCHAR(200) NOT NULL,
    port INT NOT NULL,
    verschluesselt BOOLEAN NOT NULL,
    benutzer VARCHAR(200) NOT NULL,
    ordner VARCHAR(300),
    webadresse VARCHAR(300)
);
