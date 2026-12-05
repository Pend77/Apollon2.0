-- 07 Phase C: Einstellungen des Monitors, im Büro in Station 5 gesetzt.
-- monitor_ansicht NULL = selbst wechseln (C1), monitor_meldung z. B. "Pause bis 14:30" (C1, C4),
-- monitor_tempo Laufgeschwindigkeit in Pixel je Sekunde (C3), monitor_naechste nächste Startgruppe in der Laufleiste (C4)
ALTER TABLE turnier ADD COLUMN monitor_ansicht  VARCHAR(20);
ALTER TABLE turnier ADD COLUMN monitor_meldung  VARCHAR(300);
ALTER TABLE turnier ADD COLUMN monitor_tempo    INT DEFAULT 40 NOT NULL;
ALTER TABLE turnier ADD COLUMN monitor_naechste BOOLEAN DEFAULT FALSE NOT NULL;
