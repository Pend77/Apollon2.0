-- 07_Neue_Anforderungen D1: Der unterschriebene Papierzettel ist führend, das elektronische Ergebnis nur vorläufig.
ALTER TABLE ergebnis ADD COLUMN unterschrift_schuetze  BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE ergebnis ADD COLUMN unterschrift_schreiber BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE ergebnis ADD COLUMN beanstandet            BOOLEAN DEFAULT FALSE NOT NULL;
-- Summe, wie sie auf dem Zettel steht (zettel_ringe ist die gültige Summe nach der Zettelregel), und die Pfeile des Zettels
ALTER TABLE ergebnis ADD COLUMN zettel_summe   INT;
ALTER TABLE ergebnis ADD COLUMN zettel_pfeile  VARCHAR(1000);
-- Werte des Tablets, bevor der Zettel sie ersetzt hat. Nur zur Anzeige im Büro.
ALTER TABLE ergebnis ADD COLUMN tablet_ringe    INT;
ALTER TABLE ergebnis ADD COLUMN tablet_zaehler1 INT;
ALTER TABLE ergebnis ADD COLUMN tablet_zaehler2 INT;
ALTER TABLE ergebnis ADD COLUMN tablet_zaehler3 INT;
ALTER TABLE ergebnis ADD COLUMN zettel_hinweis  VARCHAR(300);

-- Alte Daten (D1 Punkt 9). Summen ohne Pfeile kamen bisher vom Papier: Der Zettel gilt als erfasst.
UPDATE ergebnis SET zettel_ringe = ringe, zettel_zaehler1 = zaehler1, zettel_zaehler2 = zaehler2, zettel_zaehler3 = zaehler3,
                    zettel_von = erfasst_von, zettel_am = erfasst_am
WHERE pfeile IS NULL AND zettel_ringe IS NULL;

-- Erfasster und übereinstimmender Zettel: Die Unterschrift gilt als gegeben (Vermerk im Protokoll durch V27)
UPDATE ergebnis SET unterschrift_schuetze = TRUE, unterschrift_schreiber = TRUE
WHERE zettel_ringe IS NOT NULL AND zettel_ringe = ringe AND zettel_zaehler1 = zaehler1 AND zettel_zaehler2 = zaehler2
  AND COALESCE(zettel_zaehler3, 0) = zaehler3;

-- Früher „Tablet gilt“: bleibt im Protokoll, das Ergebnis braucht einen neuen Blick auf den Zettel
UPDATE ergebnis SET unterschrift_schuetze = FALSE, unterschrift_schreiber = FALSE,
                    zettel_hinweis = 'Früher galt hier das Tablet. Bitte den Zettel prüfen und die Unterschriften abhaken.'
WHERE id IN (SELECT ergebnis_id FROM ergebnis_protokoll WHERE geaendert_von LIKE '%Tablet gilt%');

-- Noch offene Abweichung von früher
UPDATE ergebnis SET zettel_hinweis = 'Zettel und Tablet weichen ab. Bitte den Zettel neu erfassen.'
WHERE zettel_ringe IS NOT NULL AND unterschrift_schuetze = FALSE AND zettel_hinweis IS NULL;

-- Der Aushang merkt sich, ob eine vorläufige oder eine amtliche Liste aushing. Frühere Listen galten als amtlich.
ALTER TABLE aushang ADD COLUMN amtlich BOOLEAN DEFAULT FALSE NOT NULL;
UPDATE aushang SET amtlich = TRUE;

-- Einspruchsfrist vor Stechen und Finale in Minuten (04_Offene_Fragen Nr. 39). NULL = Vorgabe des Regelwerks.
ALTER TABLE turnier ADD COLUMN aushangfrist INT;
