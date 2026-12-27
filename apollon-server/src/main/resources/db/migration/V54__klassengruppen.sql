-- 14 Aufgabe M11: Welche Klassen schießen zusammen in einer Mannschaft?
-- Nummer der Klasse, in deren Mannschaft diese Klasse schießt. NULL = es gilt der Vorschlag des Fachkerns.
ALTER TABLE klasse ADD mannschaft_in INT;

-- Turniere mit schon gemeldeten Mannschaften nach Sportordnung behalten eine Mannschaftswertung je Klasse.
UPDATE klasse SET mannschaft_in = nummer
WHERE turnier_id IN (SELECT m.turnier_id FROM mannschaft m JOIN turnier t ON t.id = m.turnier_id
                     WHERE m.art = 'TEAM' AND m.automatisch = FALSE AND t.vereinsmannschaften = FALSE);

-- TRUE = nach diesen Gruppen gebildet. Früher gebildete behalten ihre Liste je Bogen.
ALTER TABLE mannschaft ADD je_klasse BOOLEAN DEFAULT FALSE NOT NULL;

-- Aus V1, nie benutzt und immer leer. Sie wird durch klasse.mannschaft_in ersetzt.
DROP TABLE vereinsmannschaft_regel;
