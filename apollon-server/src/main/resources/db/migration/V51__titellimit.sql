-- Limit für den Meistertitel bei Deutschen Meisterschaften des DFBV (14 M19, DFBV SpO 8.1.2), null = nicht eingetragen.
-- Nicht zu verwechseln mit plaetze, zulassung_ringe (dieses Turnier) und quali_ringe (nächste Meisterschaft).
ALTER TABLE klasse ADD COLUMN titel_limit INT;
