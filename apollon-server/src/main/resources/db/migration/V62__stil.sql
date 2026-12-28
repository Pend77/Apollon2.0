-- Eigener Stil für Oberfläche und Monitor (22 N1). Genau eine Zeile, die Werte des eigenen Stils bleiben auch dann stehen,
-- wenn gerade der Standard gilt (…_eigen = FALSE). Die Vorgaben sind die Werte des Standards.
CREATE TABLE stil (
    id                   INT         PRIMARY KEY CHECK (id = 1),
    oberflaeche_eigen    BOOLEAN     DEFAULT FALSE     NOT NULL,
    akzent               VARCHAR(7)  DEFAULT '#0062cc' NOT NULL,
    grund                VARCHAR(7)  DEFAULT '#f2f2f7' NOT NULL,
    schriftart           VARCHAR(20) DEFAULT 'SYSTEM'  NOT NULL,
    stufe                VARCHAR(20) DEFAULT 'NORMAL'  NOT NULL,
    monitor_eigen        BOOLEAN     DEFAULT FALSE     NOT NULL,
    monitor_grund        VARCHAR(7)  DEFAULT '#0b0f17' NOT NULL,
    monitor_karte        VARCHAR(7)  DEFAULT '#151b26' NOT NULL,
    monitor_text         VARCHAR(7)  DEFAULT '#f5f7fa' NOT NULL,
    monitor_ueberschrift VARCHAR(7)  DEFAULT '#7cbcff' NOT NULL,
    monitor_hervorhebung VARCHAR(7)  DEFAULT '#ffd60a' NOT NULL,
    monitor_stufe        VARCHAR(20) DEFAULT 'NORMAL'  NOT NULL
);
INSERT INTO stil (id) VALUES (1);
