-- KI als optionaler Zusatz (07 Aufgabe I1, 04_Offene_Fragen Nr. 20).
-- Eine Zeile mit id 1. Der Schlüssel steht nur hier in der lokalen Datenbank, nie im Repo und nie im Log.
-- proxy leer: Proxy-Einstellungen des Rechners.
CREATE TABLE ki_einstellung (
    id           INT PRIMARY KEY,
    schluessel   VARCHAR(500),
    modell       VARCHAR(100) NOT NULL,
    proxy        VARCHAR(200),
    geaendert_am TIMESTAMP
);
