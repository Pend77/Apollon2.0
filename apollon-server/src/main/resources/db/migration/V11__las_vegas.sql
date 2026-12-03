-- SpO 6.4.1.2.1: Recurve Jugend und Senioren schießen in der Halle 40 cm oder Las Vegas, nicht die vertikale
-- Dreifachauflage. Bisher gewählte Auflagen dieser Klassen gehen zurück auf den Vorschlag (40 cm).
UPDATE teilnehmer SET auflage = NULL
WHERE auflage IN ('DREIFACH_VERTIKAL', 'CM40_ODER_LAS_VEGAS')
  AND klasse_id IN (
    SELECT k.id FROM klasse k JOIN turnier t ON t.id = k.turnier_id
    WHERE t.typ = 'HALLE' AND k.bogenart = 'RECURVE' AND k.altersklasse IN ('JUGEND', 'SENIOREN'));
