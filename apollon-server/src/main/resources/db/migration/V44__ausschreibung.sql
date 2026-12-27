-- 11 L3: Angaben, die nur die Ausschreibung braucht (SpO 0.7.6.1). Eine Zeile je Turnier, alles darf leer sein.
CREATE TABLE ausschreibung (
    turnier_id        BIGINT PRIMARY KEY REFERENCES turnier (id),
    anschrift         VARCHAR(500),
    ansprechpartner   VARCHAR(500),
    angesprochen      VARCHAR(500),
    sportstaette      VARCHAR(500),
    startgeld         DECIMAL(8, 2),
    einspruchsgebuehr DECIMAL(8, 2),
    ummeldegebuehr    DECIMAL(8, 2),
    meldeschluss      DATE,
    meldeweg          VARCHAR(500),
    bankverbindung    VARCHAR(500),
    auszeichnung      VARCHAR(2000),
    vorbehalt         VARCHAR(2000)
);
