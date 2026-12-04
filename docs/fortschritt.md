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

## B2: Runden, Bogenklassen und Altersgruppen als Daten

Stand: erledigt, sobald `clean verify` grün ist. Alle bestehenden Tests unverändert grün. Neu `RegelwerkDatenTest` (Fachkern, 3 Tests) und `RegelwerkAnlageTest` (Server, 4 Tests).

Umsetzung:
- Werttypen `Runde`, `Bogenklasse`, `Altersgruppe` stehen seit B1 im Fachkern.
- Migration `V19__regelwerk_klassen.sql`: `turnier.runde` (Schlüssel der Runde, beim DSB der Turniertyp), `klasse.regelwerk`, `runde`, `bogenklasse`, `altersgruppe` aus `bogenart` und `altersklasse` gefüllt. Alte Spalten bleiben.
- `Klasse`: neue Felder, Konstruktor nimmt `Wettkampfklasse`. `bogenart` und `altersklasse` nur noch beim DSB gefüllt. `getBogenart()`, `getAltersklasse()`, `schluessel()` entfallen.
- `Turnier`: Spalte `runde`, Konstruktor `Turnier(name, Regelwerk, Runde, datum)`, der alte mit `Turniertyp` ruft ihn mit DSB auf. `runde()` liest aus dem Regelwerk. `klasseHinzufuegen(Wettkampfklasse, ...)` prüft Dubletten über die Kennung. Prüfungen von Distanzen und Finale über die Runde.
- W1 (`TurnierWizardController`): Die Anlage nimmt optional `regelwerk` und `runde` (ohne Angabe DSB und die Runde zum Typ). Regelwerke ohne Umsetzung lehnt der Server mit deutscher Meldung ab. Klassen kommen als `bogenklasse` und `altersgruppe`, ältere Aufrufer schicken weiter `bogenart` und `altersklasse` mit denselben Werten. Die Klasse muss im Katalog der Runde stehen. Klassenvorschläge liefern beide Feldnamen.
- `TurnierDaten` liefert `regelwerk`, `regelwerkBezeichnung`, `runde` und je Klasse `bogenklasse`, `altersgruppe`, `geschlecht`.
- W2: `Angaben.bogen`, Klassenvorschlag, Teilnehmerzeile und Änderung arbeiten mit dem Schlüssel der Bogenklasse. Der Stamm (`Schuetze.bogenart`) merkt sich den Schlüssel als Text. Stammt er aus einem anderen Regelwerk, fragt W2 nach dem Bogen.
- Import: `Regelwerksdefinition.bogenklasseAusText` erkennt Schlüssel, Kürzel, Name, Namensanfang oder eindeutigen Anfangsbuchstaben (beim DSB wie bisher "r" für Recurve).
- Höhermeldung bleibt beim DSB-Enum `Altersklasse`, weil sie nur beim DSB gilt (07 B7.4).

Geänderte Dateien: `domain/regelwerk/Regelwerksdefinition`. Server: `turnier/Turnier`, `Klasse`, `stamm/Schuetze`, `teilnehmer/TeilnehmerService`, `TeilnehmerImport`, `api/TurnierWizardController`, `TurnierDaten`, `TeilnehmerController`, `StammController`, Migration V19. Tests: `RegelwerkDatenTest`, `RegelwerkAnlageTest`.

Offene Punkte:
- 07 B2.4: `Turniertyp` ist noch nicht `@Deprecated`. `Rundenvorgabe`, `Wettkampfvorgabe`, `Plausibilitaet`, `Pfeilwertung` und `Turnier.typ` (Grundform) hängen noch daran. Markierung am Ende von B3, wenn die Wertung umgestellt ist.
- Die Spalten `klasse.bogenart` und `klasse.altersklasse` bleiben, bis alle Regelwerke laufen (07 B2.5). Entfernen nur nach Rückfrage.
- Die W1-Oberfläche schickt weiter nur `typ`. Auswahl von Regelwerk und Runde folgt in B7.
- `RegelwerkAnlageTest.regelwerkOhneUmsetzungWirdAbgelehnt` nutzt IFAA und wird in B6 angepasst.
