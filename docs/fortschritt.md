# Fortschritt Phase B (Regelwerke)

Arbeitsstand der Aufgaben B1 bis B7 aus `07_Neue_Anforderungen.md`. Je Aufgabe: Stand, geänderte Dateien, offene Punkte.
Ausgangslage am 04.12.2026: 121 Tests im Fachkern, 75 im Server, alle grün.

## Am PDF geklärt

| Stelle in 08 | Ergebnis |
|---|---|
| DBSV 144er, letzte Zeile (Teil 3, PDF-Seite 44) | Bestätigt. U18 bis Ü65 Cb, Bb, Jb, Lb: 20 m 80 cm, 30 m 80 cm, 40 m 122 cm, 50 m 122 cm |
| DBSV 720er, Bögen ohne Visier (Teil 5, PDF-Seite 66) | **Abweichung von 08.** U10 und U12 alle BoV 20 m. U15 alle BoV und U18 bis Ü65 Pb, Kb 30 m. U18 bis Ü65 Cb, Bb, Jb, Lb **40 m** (08 nannte 30 m). 08 ist korrigiert |
| DBSV FeWa (Teil 9) | 24 unbekannte Stände (außer DM auch 12 zweimal), Feld- und Waldauflagen gemischt, Passe 3 Pfeile. Feldauflagen 6 bis 1, Waldauflagen wie Waldrunde (15X bis 2). Gleichstand Feld 5er und 6er, dann 6er. Wald 15er, dann X. Pflöcke wie Feld |
| DBSV 3D (Teil 10) | Wald- und Jagdrunde mit je 28 Ständen (außer DM auch 14 zweimal oder 16) |

## B1: Regelwerk als Begriff im Fachkern

Stand: erledigt. Kein Verhalten geändert, alle bestehenden Tests unverändert grün. Neu `RegelwerkDsbTest` (5 Tests, DsbRegelwerk liefert dieselben Klassen, Runden, Vorgaben, Auflagen und Ranglisten wie bisher).

Umsetzung:
- Paket `domain/regelwerk`: `Regelwerk` (DSB, WA, DBSV, IFAA, bisher nur DSB verfügbar), `Regelwerksdefinition`, Werttypen `Runde`, `Bogenklasse`, `Altersgruppe`, `Klassenkennung`, `Wettkampfklasse`, `Klassenvorschlag`, `Gleichstandsregel`, `Finalregel`, `Klasseneroeffnung`, `Rekordregel`, Enums `Disziplin`, `Entfernungseinheit`, `Eingabeart`.
- `regelwerk/dsb/DsbRegelwerk` ruft die vorhandenen Klassen auf. Die DSB-Klassen bleiben in ihren Paketen, damit bestehende Tests unverändert bleiben (07 B1.2 erlaubt "oder werden von dort aufgerufen").
- `Ergebnis` hat einen dritten Zähler (für B3), der alte Konstruktor mit zwei Zählern bleibt.
- `Ergebnisvergleich` als gemeinsame Schnittstelle von `Wertungsschema` und `Gleichstandsregel`. `Rangliste`, `Gleichstandspruefung.los`, `Mannschaftswertung`, `Mixedbildung`, `Vereinsmannschaften` nehmen sie.
- Server: Migration `V18__regelwerk.sql` (07 nennt V17, die Nummer ist durch A2 belegt). `Turnier.regeln()`, `runde()`, `gleichstand()`, `Klasse.kennung()`, `Klasse.gleicheGruppe()`. Auflagen, Rundenvorgabe, Einheit, Ranglisten, Zählernamen, Finalformat, Mixed- und Vereinsmannschaften, Klassenvorschlag, Alterswarnung, Höhermeldung und W1-Vorschläge laufen über die Regelwerksdefinition.

Geänderte Dateien: `domain/model/Ergebnis`, `Ergebnisvergleich` (neu), `Wertungsschema`, `wertung/Rangliste`, `Gleichstandspruefung`, `mannschaft/*`, `ablauf/Ablaufleiste`, `planung/Einheiten`, `regelwerk/**` (neu). Server: `turnier/Turnier`, `Klasse`, `teilnehmer/Auflagen`, `TeilnehmerService`, `ergebnis/Auswertung`, `EingabeService`, `ZettelService`, `Teamauswertung`, `abschluss/ErgebnisService`, `gleichstand/GleichstandService`, `finale/FinaleService`, `planung/ScheibenplanService`, `druck/DruckService`, `api/TurnierWizardController`, `TurnierController`, `MonitorController`, `TurnierDaten`, Migration V18.

Offene Punkte:
- Die API nimmt noch die DSB-Enums `Bogenart` und `Altersklasse` an (W1 Klassen, W2 Bogen). Umstellung auf Schlüssel in B2.
- Plausibilitätsprüfung und Pfeilwertung rechnen noch mit `Wertungsschema` bzw. `Turniertyp`. Umstellung in B3.
