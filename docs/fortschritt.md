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
- Die API nimmt noch die DSB-Enums `Bogenart` und `Altersklasse` an (W1 Klassen, W2 Bogen). Umstellung auf Schlüssel in B2. **Stand 31.12.2026:** Erledigt mit B2.
- Plausibilitätsprüfung und Pfeilwertung rechnen noch mit `Wertungsschema` bzw. `Turniertyp`. Umstellung in B3. **Stand 31.12.2026:** Erledigt mit B3.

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
- 07 B2.4: `Turniertyp` ist noch nicht `@Deprecated`. `Rundenvorgabe`, `Wettkampfvorgabe`, `Plausibilitaet`, `Pfeilwertung` und `Turnier.typ` (Grundform) hängen noch daran. Markierung am Ende von B3, wenn die Wertung umgestellt ist. **Stand 31.12.2026:** Bleibt so, siehe `13` C.
- Die Spalten `klasse.bogenart` und `klasse.altersklasse` bleiben, bis alle Regelwerke laufen (07 B2.5). Entfernen nur nach Rückfrage. **Stand 31.12.2026:** Alle Regelwerke laufen seit B6, die Spalten sind noch da, siehe `13` C.
- Die W1-Oberfläche schickt weiter nur `typ`. Auswahl von Regelwerk und Runde folgt in B7. **Stand 31.12.2026:** Erledigt mit B7.
- `RegelwerkAnlageTest.regelwerkOhneUmsetzungWirdAbgelehnt` nutzt IFAA und wird in B6 angepasst. **Stand 31.12.2026:** Erledigt mit B6.

## B3: Allgemeine Wertung und Gleichstand

Stand: in Arbeit.

Plan:
- `Rundenvorgabe` bekommt `Gleichstandsregel`, `Eingabeart` und `Zonenwertung`. `Pfeilwertung.werte(Rundenvorgabe, distanz, pfeile)` zählt nach der Gleichstandsregel, die alte Methode mit `Turniertyp` bleibt für die DSB-Tests.
- Eingabeart „Treffer nach Pfeil“: je Ziel ein Wert aus der Zonentabelle des Regelwerks (z. B. DBSV Wald `10X` für den 2. Pfeil in der inneren Killzone, `M` für keinen Treffer). Gespeichert wird wie bisher in `ergebnis.pfeile`, Summen und Zettel bleiben gleich. Ein Pfeilwert ist die Zahl am Anfang, `X` allein zählt 10.
- `SummeAndererRunde` und `Anzahl.nurDistanz`: Der Zähler wird je Distanz gefüllt (nur in der genannten Distanz), so ergibt die Summe über die Distanzen den richtigen Wert.
- Server: `ergebnis.zaehler3` (V20), Plausibilität und Pfeilwertung über die Rundenvorgabe.
- W6: `Gleichstandsfall.Art.KO_RUNDE` läuft wie ein Stechen.

Zwischenstand Fachkern (grün, 138 Tests):
- `wertung/Zonenwertung` (Zonen, Werte je Pfeilnummer), `Pfeilwertung.ringe` liest die Zahl am Anfang, `Pfeilwertung.werte(Rundenvorgabe, distanz, pfeile)`.
- `Gleichstandsregel.zaehle`, `ergaenze` (Summe der anderen Runde bei Eingabe nur der Summen), `eingegeben(feld)`.
- `Rundenvorgabe` mit `gleichstand`, `eingabeart`, `zonen` (je Distanz). Der alte Konstruktor bleibt für den DSB.
- `Plausibilitaet.pruefe(Ergebnis, pfeile, Rundenvorgabe)` und `pruefeNurRinge(..., Rundenvorgabe)`.
- `Gleichstandsfall.Art.KO_RUNDE`, `Gleichstandspruefung.koRunde(klasse, regel, bisPlatz)`.
- Tabellen und Gleichstandsregeln für die Tests in `regelwerk/dbsv/DbsvWertung` und `regelwerk/ifaa/IfaaWertung`.
- Annahmen: K.O.-Runde nur um die Plätze 1 bis 3. IFAA 5er zählen das X mit. IFAA Tierbild ohne Vital. Tierbild-Werte aus dem Text, weil das Bild 6.7.6.7 nicht lesbar ist.

Zwischenstand Server und Oberfläche (Test `WertungAllgemeinEingabeTest` grün):
- V20: `ergebnis.zaehler3`, `ergebnis.zettel_zaehler3`, `teilnehmer.gleichstand_zaehler3`, `mannschaft.gleichstand_zaehler3`.
- `EingabeService` und `ZettelService` werten Pfeile und prüfen Summen über die Rundenvorgabe. Die Übersicht nennt `zaehlerFelder` (Name und Feld je Zähler der Gleichstandsregel) und die `eingabeart`, jeder Schütze seine `zonen`.
- `POST /api/turnier/{id}/eingabe/pruefen` prüft die Summen eines Schützen beim Tippen (ersetzt für die Eingabe die DSB-Prüfung über den Turniertyp).
- Ergebnisliste, Monitor, PDF und Mannschaften zeigen den dritten Zähler, wenn das Regelwerk einen hat.
- W6: `POST /api/turnier/{id}/gleichstand/ko-runde` speichert die Reihenfolge einer K.O.-Runde als Stechwerte.
- Oberfläche: Tastatur „Treffer nach Pfeil“ (erst der Pfeil, dann die Zone), Zählerfelder aus dem Server, Spalte für den dritten Zähler, K.O.-Runde in W6.

Offen nach B3:
- `PlausibilitaetController` prüft weiter nur nach DSB über den Turniertyp. Die Eingabe nutzt `/eingabe/pruefen`. **Stand 31.12.2026:** Die Oberfläche ruft ihn nicht mehr auf, siehe `13` C.
- `Turniertyp` wird noch nicht `@Deprecated` gesetzt, weil `Wettkampfvorgabe` und die DSB-Tests ihn brauchen. Das folgt, wenn B4 bis B6 eigene Rundenvorgaben haben. **Stand 31.12.2026:** Bleibt so, siehe `13` C.

Stand: erledigt, committet als „B3: Allgemeine Wertung und Gleichstand“.

## B4: World Archery

Stand: erledigt, committet als „B4: World Archery“.

Zwischenstand Fachkern (grün, 150 Tests):
- `regelwerk/wa/WaRegelwerk` mit den Runden 18 m Halle, 18 m im Freien, 72 Pfeile im Freien, 1440 Runde (nur frei, ohne Entfernung und Auflage je Klasse), Feld und 3D.
- Bogenarten Recurve, Compound, Barebow, Langbogen, Traditional nach Book 2, 4.3. Klassen U15, U18, U21, allgemein und 50+ nach dem Jahr des Geburtstags (4.2). Kürzel wie `RU18W` als Klassennummer (4.4).
- Entfernungen und Auflagen im Freien nach 4.5.1.1, Pflöcke im Feld und 3D (neuer Typ `regelwerk/Pflock`, `Regelwerksdefinition.pflock`). Gleicher Pflock heißt gleiche Gruppe.
- `Regelwerksdefinition.hinweis(runde, bogenklasse)`: Langbogen und Traditional im Feld nur Freizeitrunde.
- Gleichstand über die Schemata des DSB (gleiche Reihenfolge, Book 3, 12.5.1 und Book 4, 22.3.1).
- Finale: `Finaltabelle` und `Finalbaum` kennen jetzt Felder mit Freilosen (24 im Baum für 32, 104 im Baum für 128). Größen je Regelwerk über `Finaltabelle.vorschlag/effektiv/pruefeGroesse(..., groessen)`.
- `Matchformat.PARCOURS_FELD` und `PARCOURS_3D`: 6 Ziele, in Halbfinale und Medaillen 4 (`maxPassen(finalrunde)`, `Matchwertung.werte(f, finalrunde, ...)`), Höchstwert je Pfeil 6 bzw. 11.
- `Regelwerk.WA` ist verfügbar.

Annahmen B4 (im Javadoc von `WaRegelwerk`):
- „10er“ schließt X ein.
- Feld und 3D nur U18, U21 und allgemein. Pflock für U15 wie U18, für 50+ wie allgemein.
- Teamfinale auf der Scheibe mit 4, 8 oder 16 Teams wie DSB. Im Feld und 3D kein Teamfinale (Team aus je einer Bogenart fehlt).
- Bäume über 32: die bessere Setzposition steht oben.
- Eine Meisterschaft gilt als internationales Turnier (nur Dreifach- bzw. 6-Ring-Auflage).

Zwischenstand Server und Oberfläche (Test `WaTurnierTest` grün):
- `Turnier.finalgroessen()`, `finalVorschlag()`, `pruefeFinalgroesse()` nach dem Regelwerk. W1 schlägt bei WA 104 als Obergrenze vor, W6 bietet die Größen des Regelwerks an (`finalgroessen` in der Übersicht).
- `FinaleService` wertet jedes Match mit den Passen seiner Runde (`maxPassen`, `maxProPasse` je Match, `parcours` je Klasse). W7 schreibt dann „Ziel“ statt „Passe“.
- Höhermeldung gilt nur beim DSB. Ein Bogen aus dem Stamm, den die Runde nicht kennt, wird über `bogenklasseAusText` übersetzt (Blankbogen wird Barebow).

Offen nach B4:
- Mannschaften im Feld und 3D nach WA (je ein Schütze jeder Bogenart) und deren Finale. **Stand 31.12.2026:** Erledigt mit M19.
- Bei weniger als 16 Schützen im Feld fragt W6 nach der Größe (Book 2 lässt dann alle ins Finale). **Stand 31.12.2026:** So gebaut, das Büro entscheidet in W6.
- Hinweis zum Langbogen im Feld erscheint im Fachkern (`hinweis`), die Anzeige in W1 kommt mit B7. **Stand 31.12.2026:** Erledigt mit B7 (`TurnierWizardController`, `klassenHinweise` in W1).

## B5: DBSV

Stand: erledigt, committet als „B5: DBSV“.

Fachkern (grün, 162 Tests):
- `regelwerk/dbsv/DbsvRegelwerk` mit 144er (auch halbe und Short Metric), 720er, 900er, Halle 18 und 25 m, Feld, Wald, FeWa und 3D Wald und Jagd. Bogenklassen Rc, Cu, Cb, Bb, Jb, Lb, Pb, Kb. Altersklassen U10 bis Ü65 nach dem Alter im Sportjahr, höhere Klasse erlaubt. Kürzel wie `Rc-U15-w`, `Rc-D`, `Rc-H`.
- FeWa aus WKO Teil 9 gelesen und in 08 ergänzt.
- `Rundenvorgabe.jeDistanz` und `distanz(n)`: Vorgaben je Distanz (144er: andere Auflage und die erste Entfernung in Passen zu 3 Pfeilen, FeWa: erst Feldziele, dann Waldziele, 3D: Waldrunde und Jagdrunde). `Pfeilwertung.werte` nimmt die Vorgabe der Distanz.
- Sportjahr nach WKO 1.9 auf jeder Ebene (`folgendesSportjahrErlaubt`).
- Klasseneröffnung (WKO 1.11.2): `Regelwerksdefinition.klasseneroeffnung(runde, meldungen, regel)` liefert `Eroeffnungsvorschlag` (Aufrücken, anderes Geschlecht, kein Ziel, Wildcard bei anderer Entfernung oder Auflage). Mindestzahlen über `Klasseneroeffnung`, einstellbar.
- Finale im Parcours über alle Bogenklassen: `DbsvFinale` (Bogenfaktor, Frauen mal 1,1, Setzliste der 16 Besten ab U18). Die Paarung der WKO ist das 1/8-Finale der `Finaltabelle`. `Matchformat.DBSV_FELD` und `DBSV_TIER` (4 Pfeile, einer je Stand). Pflock Weiß ergänzt.

Server und Oberfläche (Test `DbsvTurnierTest` grün):
- Vorgabe je Durchgang im Server: `EingabeService` prüft und speichert mit `Rundenvorgabe.distanz(n)`, `Schuetze.jeDistanz` liefert der Eingabe Pfeilzahl, Werte und Zonen je Durchgang. `Auswertung` und `ZettelService` zählen die Pfeile je Durchgang.
- Oberfläche: `vorgabeFuer` in `eingabe/pfeile.ts` (mit Test), Pfeil-Eingabe und Scheibenseite nehmen die Werte des Durchgangs.
- Klasseneröffnung: V21 (`turnier.eroeffnung_mindestens`, `_jugend`, NULL = Vorgabe), `Turnier.eroeffnung()` (nur bei Meisterschaft), `teilnehmer/KlasseneroeffnungService` und `/api/turnier/{id}/eroeffnung` (Übersicht, Mindestzahlen, Bestätigen setzt alle Schützen der Klasse um, protokolliert). W3 Schritt 1 zeigt die Vorschläge und die Mindestzahlen.
- Finale über alle Bogenklassen: `Wettbewerb.GESAMT`, `Turnier.gesamtfinale()` (Finalregel `DBSV_PARCOURS`), `ergebnis/Gesamtfinale` (Setzliste über `DbsvFinale`, Anker ist die erste Klasse). W6 zeigt statt der Klassenfinale einen Eintrag „Finale aller Bogenklassen“ ohne Stechen, W7 erstellt den Baum mit dem Parcoursformat. Die Ergebnisliste hat einen eigenen Abschnitt mit den Finalplätzen. `DbsvFinale.groesse`: 16, bei weniger die größte volle Größe (Annahme).
- Einspruchsfrist: `Regelwerksdefinition.einspruchsfrist()` (DBSV 15 Minuten, WKO 1.10.4). Ergebnisliste und PDF zeigen das Ende ab dem ersten Aushang dieser Liste, vorher den allgemeinen Satz. Die Druckansicht lädt nach dem Aushang neu und öffnet das PDF erst danach.
- Mannschaften: `Regelwerksdefinition.mannschaftsgruppe` und `mannschaftsgruppeFehler` (DSB dieselbe Klasse, DBSV Bogenklasse, Altersstufe und Einheit, im Parcours nur die Bogenklasse, WKO 1.13 und 7.1.3). `MannschaftService` prüft die Gruppe und hängt die Mannschaft an die erste Klasse der Gruppe. `Klasseneroeffnung.mannschaftswertung`: Bei einer DBSV-Meisterschaft unter 3 gewerteten Mannschaften steht die Liste ohne Plätze und mit Vermerk. Mannschaftsfinale ab 4 stand schon in der Finalregel.
- `DbsvTurnierTest`: FeWa mit eigener Eingabe je Durchgang, Klasseneröffnung mit Bestätigung und eigener Mindestzahl, Feldfinale über alle Bogenklassen nach Bogenfaktor, Einspruchsfrist nach dem Aushang.

Offen nach B5:
- Gleichstand an der Grenze des Gesamtfinales: Reihenfolge nach gewichtetem, dann ungewichtetem Ergebnis, dann Zählern (Annahme). Kein Stechen in W6. **Stand 31.12.2026:** Bleibt offen, siehe `13` B.
- Mannschaftsnamen in der Ergebnisliste zeigen die Ankerklasse, bei DBSV also z. B. „Rc-D“ für Damen und Herren gemeinsam. **Stand 31.12.2026:** Bleibt offen, siehe `13` B.
- Wildcard bei der Klasseneröffnung ist nur ein Hinweis, das Büro setzt die zwei Besten in W2 um. **Stand 31.12.2026:** Bleibt so, siehe `13` B.

Annahmen B5 (im Javadoc von `DbsvRegelwerk`): siehe dort. U12 schießt die 144er Runde wie im Zweitagesturnier, U10 wie im Eintagesturnier. 900er U10 und U12 wie U15. Pflock U10 Gelb, Wald und 3D wie Feld. FeWa ohne die X der Waldziele. Vorgeschaltete Meisterschaft im Parcours ab September. Mindestzahl der Jugend auch für U10.

## B6: IFAA (DFBV)

Stand: erledigt, committet als „B6: IFAA (DFBV)“. Alles grün: Fachkern 174, Server 91, Oberfläche 37 Tests.

Entscheidung des Anwenders (05.12.2026): Der Test `RegelwerkAnlageTest.regelwerkOhneUmsetzungWirdAbgelehnt` wird ersetzt. Statt der Ablehnung prüft er, dass ein IFAA-Turnier angelegt werden kann.

Am PDF geprüft (DFBV SpO 2026-09, IFAA Book of Rules 2021):
- Halle 6.6: 2 Runden zu 6 Passen zu 5 Pfeilen je Tag, 20 yd, Schüler 10 yd. Vollscheibe 5 bis 1, Spot 5 und 4, Wahl je Teilnehmer bei der Anmeldung.
- Flint 6.6.10 und verkürzte Flint 6.6.11: 7 Passen zu 4 Pfeilen, zweimal. Verkürzte Flint mit wählbarer 35er Spotauflage.
- Feld, Jagd, Tierbild 6.7.3 bis 6.7.6: Einheit 14 Ziele. Pflöcke Feld weiß, Jagd rot, Tierbild und 3D gelb, Junioren blau, Schüler schwarz.
- Bowhunter 6.7.8 bis 6.7.10: Drei-Pfeil 20, 14, 8 usw., Hunter Bild nur im PDF, Werte aus IFAA Book of Rules (Kill 20, Vital 16, Wound 10), Doppelhunter 10, 8, 5, beide Pfeile zählen.
- Altersklassen 4 nach dem am ersten Wettkampftag vollendeten Lebensjahr, mit Wahl einer älteren Klasse.
- Visier haben FU, FS-R, FS-C, BU und BL (DFBV 3).

Zwischenstand Fachkern (grün, 174 Tests):
- `regelwerk/ifaa/IfaaRegelwerk` mit Halle, Flint, verkürzte Flint, Feld, Jagd, Tierbild, 3D Drei-Pfeil, Hunter, Doppelhunter, Field Hunter mixed und International. Entfernungen in Yards, Halle 20 yd, Schüler 10 yd.
- 12 Stilarten mit Code 0 bis 9, A, B. Altersklassen mit Code, Klassennummer ist Stil plus Altersklasse (`01`, `BD`, `1M`). Profis nur Freestyle.
- Alter am ersten Wettkampftag (`IfaaRegelwerk.alter`), ältere Klasse wählbar (`wahl`), kein folgendes Sportjahr, keine Höhermeldung.
- Halle Vollscheibe oder Spot je Teilnehmer, verkürzte Flint Feldauflage oder 35er Spot. Pflock `SCHWARZ` für Schüler ergänzt.
- Gleichstand Treffer, X, 5er bzw. Treffer, Kill, Vital, danach K.O.-Runde. Kein Finale.
- Stilartmannschaft nach Stil, Altersstufe und Geschlecht (`mannschaftsgruppe`).
- `IfaaMixedmannschaft` (Multiplikator je Klasse, Prüfung der Zusammensetzung) und `IfaaMeistertitel` (Limit für Einzelstarter).
- `Regelwerk.IFAA` ist verfügbar. `RegelwerkAnlageTest.ifaaTurnierLaesstSichAnlegen` ersetzt den alten Test.

Annahmen B6 (im Javadoc von `IfaaRegelwerk`, `IfaaMixedmannschaft`, `IfaaMeistertitel`):
- Hunter-Werte aus dem IFAA Book of Rules, weil das Bild in 6.7.9.4 nicht lesbar ist.
- International Round mit den Pflöcken der Feldrunde.
- Field Hunter mixed: Feld und Jagd als ein Durchgang mit Pfeilwerten, Tierbild als nächster, zweimal.
- Profis nur Freestyle und ab 21, sie zählen in der Mannschaft zu den Erwachsenen.
- Flint und verkürzte Flint zeigen die längste Entfernung.
- Rekord nur bei höherem Ergebnis.
- Multiplikator kaufmännisch gerundet, bei weniger als 5 Schützen der Mittelwert der vorhandenen.
- Ohne festgelegtes Limit gilt der Titel als vergeben.

Zwischenstand Server und Oberfläche (Tests `IfaaTurnierTest` und `RegelwerkAnlageTest` grün):
- V22: `teilnehmer.gaststarter`. W2 hat den Haken „Startet als Gast“, die Änderung wird protokolliert. Ergebnisliste und PDF schreiben „(Gaststarter)“ hinter den Namen.
- Hinweis in W2 bei IFAA ohne Mitgliedsnummer: Das Ergebnis kann nicht in die Score Card eingetragen werden (DFBV 6.10.3).
- Entfernungen mit Einheit der Runde (`entfernungEinheit` im Scheibenplan und in den Druckdaten), bei IFAA „yd“.
- Kurznamen der IFAA-Auflagen in der Oberfläche.

Offen nach B6:
- Mixed Mannschaft und Limit stehen nur im Fachkern. Server und Oberfläche folgen mit E2 (Limitzahlen) bzw. wenn Mannschaften je Regelwerk gebildet werden. **Stand 31.12.2026:** Erledigt mit M19.
- Ehrung ab 2 Mannschaften ist nicht umgesetzt, die Ergebnisliste vergibt Plätze ab einer Mannschaft. **Stand 31.12.2026:** Erledigt mit M19.
- W1 schlägt bei IFAA noch die Mannschaftsregel des DSB vor, das folgt mit B7. **Stand 31.12.2026:** Erledigt mit B7.
- K.O.-Runde der IFAA läuft über den Ablauf aus B3 (Reihenfolge eintragen), eine Passe auf Spot ist nur Hinweis.
- Leistungsklassen A, B, C der IFAA bewusst nicht umgesetzt (07 B6 Punkt 10).

## B7: Auswahl in W1

Stand: erledigt, committet als „B7: Auswahl in W1“. Alles grün: Fachkern 174, Server 96, Oberfläche 38 Tests. Im Browser noch nicht durchgeklickt.

Zwischenstand Server (Test `RegelwerkAuswahlTest` grün, bestehende W1-Tests unverändert grün):
- `GET /api/wizard/turnier/regelwerke` mit DSB als Vorschlag. `/typen?regelwerk=` liefert die Runden des Regelwerks mit Schlüssel, Hinweis, Einheit der Entfernung und Parcours. Ohne Angabe wie bisher der DSB.
- `/klassenauswahl/{typ}?regelwerk=&runde=&ebene=` liefert Katalog und Finalgrößen des Regelwerks, je Klasse den Namen der Altersgruppe und den Hinweis, dazu `hinweise` für Bogenklassen, die die Runde nicht anbietet (WA Langbogen und Traditional im Feld).
- `/mannschaftsregeln` und `/vorschlag/sportjahr` nehmen Regelwerk und Runde. Ohne Angabe der Mannschaftsregel gilt die des Regelwerks (`Mannschaftsregel.schluessel`, IFAA nach Sportordnung).

Zwischenstand Oberfläche (38 Tests grün):
- W1 Schritt 1 fragt zuerst „Nach welchen Regeln wird geschossen?“ (Karten je Regelwerk, Vorschlag DSB), dann „Welche Runde wird geschossen?“ mit den Runden des Regelwerks. Hinweis der Runde und Entfernungen in Yards stehen an der Karte.
- Der Entwurf merkt Regelwerk und Runde (`regelwerkWaehlen`, `klassenSchluessel` mit Regelwerk und Runde) und holt Klassen, Finalgrößen, Mannschaftsregel und Sportjahr mit beiden vom Server. Schritt 5 zeigt die Hinweise zu nicht angebotenen Bogenklassen, Schritt 8 das Regelwerk.
- Begründung für das folgende Sportjahr kommt vom Server (`SportjahrVorschlag.begruendung`, DSB und DBSV).
- W2: Höhermeldung nur beim DSB (seit B4). Bei den anderen Regelwerken wählt das Büro die ältere Klasse je Start über die Klasse des Teilnehmers, W2 vermerkt „Startet in diesem Turnier in einer älteren Klasse.“ (Test `RegelwerkAuswahlTest.aeltereKlasseGiltJeStart`).

# Phase C: Liveanzeige

Entscheidungen aus 04: Server-Sent Events mit `SseEmitter`, die Abfrage bleibt als Rückfall (Nr. 25). Flaggen als SVG-Dateien aus `flag-icons` mit Lizenzhinweis (Nr. 26).

## C1: Ansichten des Monitors und Vorlauf

Stand: erledigt.

Befund: `durchgang.startzeit` gibt es schon seit V1 (TIMESTAMP mit Datum), W1 fragt die Uhrzeit je Startgruppe ab und Meisterschaften übernehmen die Termine der Klassen über ihre Startgruppe. Eine neue Spalte ist deshalb nicht nötig. W3 bekommt die Möglichkeit, die Startzeit nachträglich zu ändern.

Plan:
- Fachkern: `monitor.Monitoransicht` entscheidet die Ansicht (von Hand festgelegt, sonst Vorlauf ohne Ergebnis, Finale bei laufendem Finale, sonst Ergebnisse).
- Server: `monitor/MonitorService` baut die Anzeige (Ansicht, Serverzeit, Startzeit, Vorlauf mit Scheibenplan, Meldung). V23 speichert Ansicht, Meldung, Laufgeschwindigkeit und „nächste Startgruppe zeigen“ am Turnier. `GET /monitor/strom` schickt Server-Sent Events, die Seite fragt bei Störung weiter alle 10 s ab.
- Oberfläche: Vorlauf mit Countdown nach Serverzeit, Station 5 legt Ansicht und Meldung fest, W3 ändert die Startzeit.

Zwischenstand Fachkern und Server (Tests `MonitorTest` und `MonitorAnsichtTest` grün):
- `domain/monitor/Monitoransicht` (AUTOMATISCH, VORLAUF, ERGEBNISSE, FINALE) mit `ermittle(festgelegt, hatErgebnis, finaleLaeuft)` und `COUNTDOWN_MINUTEN = 60`.
- V23: `turnier.monitor_ansicht`, `monitor_meldung`, `monitor_tempo` (C3, Vorschlag 40), `monitor_naechste` (C4). Die Spalten für C3 und C4 kommen gleich mit, damit der Monitor nur eine Migration braucht.
- `monitor/MonitorService` ersetzt die Logik im Controller. Ohne `?durchgang` nimmt der Vorlauf die erste Startgruppe, in der noch nicht alle fertig sind. Ein Finale läuft, wenn eine Klasse der Startgruppe eine Passe im Finale hat und noch ein Match ohne Sieger offen ist.
- `monitor/MonitorStrom`: `GET /monitor/strom` (Server-Sent Events). Alle 2 s rechnet der Server je offenem Monitor neu und schickt nur bei Änderung, alle 30 s trotzdem (Uhrzeit).
- `GET/PUT /monitor/einstellung` für Station 5, mit Zahl der offenen Monitore. `PUT /scheibenplan/startgruppe/{n}/startzeit` für W3, der Scheibenplan liefert die Startzeit je Startgruppe.

Zwischenstand Oberfläche (41 Tests grün):
- `api/monitor-api.ts` fasst alles zum Monitor zusammen (Daten, Strom, Einstellung). `eingabe-api.ts` hat den Monitor abgegeben.
- `monitor/zeit.ts` rechnet Countdown und Uhrzeit mit der Serverzeit. Der Monitor merkt sich beim Empfang seine eigene Uhr und rechnet nur mit dem Abstand, eine falsch gestellte Uhr am Fernseher stört nicht (Test mit einer Stunde Abweichung). Ab 60 Minuten vorher läuft der Countdown, davor steht „Beginn 10:00 Uhr“, an einem anderen Tag mit Wochentag und Datum.
- Der Monitor hört auf den Strom (`EventSource`) und fragt selbst alle 10 s ab, wenn 35 s lang nichts kam. Vorlauf zeigt Name, Verein, Klasse und Scheibe mit Position, die Meldung steht als gelbes Band unter dem Kopf.
- Station 5 hat die Karte „Was zeigt der Monitor?“ mit Ansicht, Meldung, Laufgeschwindigkeit und Ankündigung der nächsten Startgruppe, dazu die Zahl der verbundenen Monitore.
- W3 fragt je Startgruppe „Wann geht es los?“ mit Datum und Uhrzeit.

## C2: Positionswechsel mit Pfeilen

Stand: erledigt.

Plan:
- Fachkern: `monitor.Platzverlauf` vergleicht zwei Platzlisten (`HOCH`, `RUNTER`, `GLEICH` und Zahl der Plätze) und schneidet Pfeile nach n Passen ab, über die Durchgänge gezählt.
- Server: `Auswertung.pfeile` und `Auswertung.nachPassen` rechnen den Stand nach n Passen. Die Monitorzeile bekommt `trend` und `plaetzeVeraendert`.
- Oberfläche: Pfeile als SVG mit Form und Farbe, Zahl bei mehr als einem Platz.

Festlegung: „vorherige vollständige Passe der Startgruppe“ heißt: Haben alle, die in der Startgruppe schon begonnen haben, mindestens n Passen fertig, vergleicht der Monitor den angezeigten Stand mit dem Stand nach n minus 1 Passen. So bleiben die Pfeile stehen, bis die ganze Startgruppe die nächste Passe geschossen hat. Wer in einer anderen Startgruppe schießt, geht mit seinem ganzen Stand ein. Nach der ersten Passe gibt es noch kein Zeichen.

Zwischenstand Fachkern und Server (Tests `MonitorTest` und `PositionswechselTest` grün):
- `Platzverlauf.vergleiche`, `vollstaendigePassen` und `nachPassen`. Test mit drei Schützen: nach Passe 2 überholt B den A, A runter, B hoch, C gleich, ein neuer ohne Vorstand ohne Zeichen.
- `MonitorService` rechnet die Plätze vorher über dieselbe Rangliste (`Auswertung.rangliste`). Hat jemand der Startgruppe nur Summen, hält der Dienst je Monitor und Startgruppe die vorige abweichende Platzliste im Speicher und vergleicht damit. Ein weiterer Abruf ohne Änderung behält die Zeichen.

Zwischenstand Oberfläche (42 Tests grün):
- `monitor/trend.ts` (`app-trend`) zeichnet den Wechsel als SVG: Dreieck nach oben grün, Dreieck nach unten rot, Strich grau. Ab zwei Plätzen steht die Zahl daneben. Für Vorleser trägt das Zeichen einen Text („3 Plätze schlechter“).
- Die Ergebnisse auf dem Monitor haben dafür eine schmale Spalte hinter dem Platz.

## C3: Gleichmäßiges Hoch- und Runterlaufen

Stand: erledigt.

- `monitor/lauf.ts` rechnet das Laufen ohne Browser: oben 5 s halten, mit der eingestellten Geschwindigkeit (Pixel je Sekunde aus Station 5, Vorschlag 40) nach unten, unten 5 s halten, zurück nach oben. Passt alles auf den Bildschirm, steht die Liste.
- Der Monitor ist jetzt ein Rahmen über die ganze Bildschirmhöhe. Kopf und Meldung (und die Laufleiste aus C4) stehen, nur der Bereich `monitor-lauf` dazwischen läuft. Die Position kommt aus dem eigenen Laufstand, neue Daten ändern sie nicht. Wird die Liste kürzer, rückt sie an das neue Ende.
- Klassenüberschriften und der Kopf der Vorlauf-Tabelle haften oben (`position: sticky`). Weil das in mehrspaltigem Satz nicht zuverlässig geht, stehen die Klassen jetzt untereinander statt in zwei Spalten.
- Der Vorlauf läuft genauso (C1.4).
- Bei `prefers-reduced-motion` blättert der Monitor wie bisher alle 12 s eine Seite weiter.
- Tests: `lauf.spec.ts` (46 Tests grün).

## C4: Laufleiste mit Finals

Stand: erledigt.

Festlegung: „Halbfinale ab 15:10“ ist der Zeitpunkt, zu dem das letzte Match der vorigen Runde entschieden war. Eine geplante Uhrzeit je Finalrunde gibt es bisher nicht. Dafür speichert V24 je Match `begonnen_am` (erste Passe) und `entschieden_am` (Sieger steht fest, auch bei Freilos). Ältere Matches ohne Zeit melden „Halbfinale als Nächstes“.

- Fachkern: `Finalbaum.medaillenname` (1/16-Finale, Achtelfinale, Viertelfinale, Halbfinale, Bronze, Gold, `rundenname` bleibt für W7) und `monitor.Laufleiste` für die Texte („Recurve Herren: Achtelfinale auf Scheibe 1 bis 8“, „Scheiben 1, 3 und 5“, „Als Nächstes: 2. Startgruppe, Beginn 14:00 Uhr“).
- Server: `FinaleService.laufendeRunden(turnierId)` liefert je Klasse und Wettbewerb Name, Runde, Scheiben der offenen Matches, Beginn und ob sie läuft. Dran ist die früheste Runde mit einem offenen Match, in dem beide Seiten feststehen, Gold und Bronze zählen zusammen. Ein Finale ohne jede Passe fehlt.
- `MonitorService` setzt `laufleiste` aus den Finals, der Meldung des Büros und, wenn in Station 5 gewünscht, der nächsten Startgruppe zusammen.
- Oberfläche: Die Leiste steht unten fest und läuft von rechts nach links, gleiches Tempo unabhängig von der Länge. Ohne Eintrag ist sie ausgeblendet. Die Meldung des Büros läuft jetzt in der Leiste statt als Band unter dem Kopf. Bei reduzierter Bewegung steht der Text still.
- Tests: `MonitorTest` (Rundennamen, Texte), `LaufleisteTest` (16 Schützen, gestartetes Finale meldet Achtelfinale, danach Viertelfinale mit Uhrzeit, Meldung kommt dazu).

## C5: Landesflaggen bei internationalen Turnieren

Stand: erledigt.

Plan:
- Fachkern: `model.Nationen` ordnet IOC und ISO zu (GER und de), mit deutschem Namen.
- Server: V25 `schuetze.nation CHAR(3)` und `turnier.international`. Monitor, Druckdaten und Ergebnisliste liefern `nation` und `flagge` nur bei internationalem Turnier. Im PDF die Flagge als Vektor.
- Oberfläche: W1 fragt „Starten Schützen für verschiedene Länder?“, W2 nimmt das Land, Teilnehmerliste, Monitor, Startliste und Ergebnisliste zeigen Flagge und Kürzel.

Zwischenstand Fachkern und Server (Tests `NationenTest` und `NationTest` grün):
- `Nationen` mit 112 Ländern (ganz Europa und die Länder, in denen Bogenschießen verbreitet ist). Erkannt wird das Kürzel nach IOC oder ISO, gespeichert immer das nach IOC. Chinesisch Taipeh hat keine Flagge, weil es nicht unter der Landesflagge startet.
- Der Import liest die Spalte Nation, Land, Country oder IOC. Ein unbekanntes Kürzel meldet die Zeile mit „Welches Land ist mit „XYZ“ gemeint?“. W2 ändert das Land über `nation` im Teilnehmer, `GET /api/nationen` liefert die Auswahl. Das Land ist Teil des Änderungsprotokolls.
- `Turnier.nation(schuetze)` gibt das Land nur bei internationalem Turnier zurück. Das Land bleibt am Schützen gespeichert und erscheint wieder, sobald ein Turnier international ist.
- PDF: OpenPDF kann kein SVG zeichnen. `pdf/PdfFlagge` beschreibt deshalb die Flaggen, die nur aus Streifen, einem Kreuz oder einer Scheibe bestehen (31 Länder, darunter alle Nachbarn Deutschlands außer Tschechien), und zeichnet sie als Vektor vor das Kürzel. Flaggen mit Wappen oder Sternen zeichnet das PDF nicht nach, dort steht nur das Kürzel. Die Ergebnisliste hat bei internationalen Turnieren die Spalte Land.
- Flaggen als SVG: 112 Dateien aus `flag-icons` 7.6.0 (4x3) in `apollon-web/public/flaggen`, mit `LIZENZ.txt` (MIT). Keine der Dateien lädt etwas nach.
- Urkunden gibt es noch nicht (Nächste Schritte 3). Die Druckdaten liefern das Land schon, die Urkunde übernimmt es, wenn sie gebaut wird. **Stand 31.12.2026:** Erledigt mit M14.

Zwischenstand Oberfläche (48 Tests grün):
- `shared/flagge.ts` (`app-flagge`) zeigt Flagge und Kürzel, ohne Flagge nur das Kürzel.
- W1 fragt in Schritt 6 „Starten Schützen für verschiedene Länder?“, die Zusammenfassung zeigt „Länder: mit Flaggen“.
- W2: Bei internationalen Turnieren hat die Teilnehmerliste die Spalte Land, der Dialog „Ändern“ fragt „Für welches Land startet …?“ mit der Liste aus `/api/nationen`. Neue Teilnehmer bekommen ihr Land über den Import oder danach über „Ändern“.
- Monitor (Vorlauf und Ergebnisse), Startliste, Startliste alphabetisch und Ergebnisliste zeigen die Flagge hinter dem Namen. Bei nationalen Turnieren liefert der Server kein Land, dann erscheint nichts.

Offen: Ländervergleich (Funktionslandkarte 13.1) nutzt das Feld, sobald er gebaut wird. Urkunde siehe oben. **Stand 31.12.2026:** Beides erledigt, Ländervergleich mit M16, Urkunde mit M14.

# Phase C abgeschlossen

C1 bis C5 sind umgesetzt. Nicht im Browser auf einem echten Fernseher geprüft: Laufen, Laufleiste und Countdown sind mit Tests der Rechnung abgesichert, das Aussehen sollte einmal am Beamer angeschaut werden.

# Phase D: Papier führt, Finale erfassen und live zeigen

Entscheidungen in `04_Offene_Fragen.md` Nr. 37 bis 40. Regeln zu Schusszetteln nachgelesen in `05_SpO_Regeln.md` (Abschnitt „Schusszettel und Einspruch“) und `08_Regelwerke.md` (WA, DBSV, DFBV).

## D1: Papierzettel ist führend

Stand: erledigt.

- Fachkern (`domain/zettel`): `Ergebnisstatus` (vorläufig, Zettel erfasst, amtlich, beanstandet), `Zettelregel` (DSB Halle und Freiluft: Summe der Pfeilwerte nach SpO 6.3.6.7.2, sonst gilt die niedrigere Summe), `Aushangfrist` (Sperre vor Stechen, Los und Finale). Frist je Regelwerk: DSB 20 Minuten (SpO 6.3.6.1.7), WA 5 (Book 2 3.12.3.1), DBSV 15 (WKO 1.10.4), IFAA 60 (DFBV 9.6). `Begruendungspflicht.ausgehaengt` prüft bei Stechen, Los, Finalgröße, Finale und Mannschaften, ob nach ihrer letzten Änderung ausgehängt wurde.
- Server: V26 mit den Feldern für Zettelsumme, Zettelpfeile, beide Unterschriften, beanstandet, den gemerkten Tabletwerten und `aushang.amtlich`, `turnier.aushangfrist`. V27 (Java) schreibt je Turnier einen Vermerk ins Änderungsprotokoll, dass vorhandene stimmige Ergebnisse als unterschrieben gelten. Ergebnisse, die früher mit „Tablet gilt“ entschieden wurden, verlieren die Unterschriften und bekommen den Hinweis, den Zettel neu zu erfassen.
- Der Zettel gilt immer. Weicht er vom Tablet ab, ersetzt er das Ergebnis, das Tablet bleibt zum Vergleich gemerkt und die Abweichung steht im Protokoll. „Tablet gilt“ gibt es nicht mehr. Amtlich ist ein Ergebnis erst mit beiden Unterschriften. Fehlt der Zettel oder eine Unterschrift, kann das Büro nur „beanstandet“ festhalten, das Ergebnis zählt dann nicht.
- Nach dem Erfassen des Zettels ändert nur noch das Büro am Laptop, Tablets bekommen eine Meldung.
- Gesperrt sind Stechen, Los und das Erstellen des Finales, bis alle Ergebnisse der Klasse amtlich sind, die amtliche Liste aushängt und die Frist abgelaufen ist (`ergebnis/Freigabe`). W6 zeigt die Sperre und lässt die Frist für das Turnier ändern. Zwischen den Finalrunden gibt es keine Frist.
- Station 5 ist grün erst, wenn alles amtlich ist, gelb bei beanstandeten Ergebnissen. Ergebnisliste (Druck und PDF) heißt „Vorläufige Ergebnisliste“, solange nicht alles amtlich ist, der Monitor zeigt vorläufige Zeilen kursiv.
- Oberfläche: Zettelseite mit Unterschriften, optionalen Pfeilwerten, „Zettel neu erfassen“ und „Zettel fehlt oder ist nicht unterschrieben“.
- Tests: `ZettelTest` (8), `PapierzettelTest` (6). Bestehende Tests rufen vor Stechen und Finale `TestTurnier.amtlich()` auf (mit Zustimmung des Anwenders). Der Test „Tablet gilt“ prüft jetzt, dass der Zettel immer gilt. Vier Korrekturen nach dem Aushang schicken eine Begründung mit.

Offen: Das Büro kann Zettel nur am Laptop erfassen. Ein Foto des Zettels gibt es nicht. **Stand 31.12.2026:** So gewollt, das Foto steht in `13` B.

## D2: Schießzettel für das Finale

Stand: erledigt.

- Fachkern: `finale/Finalzettel` beschreibt das Blatt nach dem Matchformat: Wort der Zeile (Satz, Passe, Ziel, Stand), Zahl der Zeilen und Pfeilfelder, Satzpunkte oder laufende Summe, Kürzelfeld bei Mannschaft und Mixed, Pfeile im Stechen. `Finalzettel.exemplare` gibt zwei Zettel bei reiner Papiererfassung, sonst einen (WA Book 3, 12.1.1). Test `FinalzettelTest` (7) im Fachkern.
- Server: `finale/FinalzettelPdf`, abrufbar über `GET /api/turnier/{id}/pdf/FINALZETTEL?klasse=&wettbewerb=&runde=&papier=`. Ein A4-Blatt je Match. Kopf mit Turnier, Datum, Ort, Klasse und Wettbewerb, Runde nach `Finalbaum.medaillenname` (Gold, Bronze), Match, Scheibe und einem Feld für die Uhrzeit. Je Seite Name, Setzplatz, Verein, Land bei internationalen Turnieren, bei Mannschaften die Mitglieder mit Kürzel. Darunter Stechen mit „Näher am Zentrum“ zum Ankreuzen und Abstand in mm, im Fuß Sieger, Endstand und drei Unterschriften. Freilose bekommen kein Blatt. Steht eine Paarung noch nicht fest oder ist der Finalbaum noch nicht erstellt, bleiben die Namen leer. `PdfDokument.erzeugeBlaetter` setzt Blätter mit eigenem Kopf je Seite. `FINALZETTEL` steht in `DruckService.Dokument`, erscheint aber nicht in W4. `Seitendaten` hat jetzt `nation`.
- Oberfläche W7: „Matchzettel drucken“ ist ersetzt durch „Finalzettel drucken“ mit einem Knopf je Runde und „Alle Runden“. Vor dem Erstellen gibt es „Leere Finalzettel für alle Runden drucken“. Oben fragt W7 „Werden die Finals nur auf Papier geschrieben?“, die Antwort merkt sich der Browser.
- Tests: Server `FinalzettelTest` (4): Halbfinale mit beiden Namen, Runde und drei Unterschriften, zwei Exemplare auf Papier, Leerzettel, falsche Angaben, Mannschaft mit Mitgliedern, Kürzel und 6 Pfeilen. Beispiel-PDFs schreibt der Test nach `apollon-server/target/testdaten`.

Offen:
- QR-Codes auf dem Finalzettel kommen mit D5. **Stand 31.12.2026:** Erledigt mit D5.
- Eine geplante Uhrzeit je Finalrunde gibt es nicht. Der Zettel hat dafür ein leeres Feld. **Stand 31.12.2026:** Bleibt offen, siehe `13` B.
- W7 bietet die Zettel der nächsten Runde noch nicht erst nach amtlichem Match an, das kommt mit D3. **Stand 31.12.2026:** Erledigt mit D3.
- Das Aussehen des PDF ist nicht im Bild geprüft, nur über den ausgelesenen Text. Bitte einmal ausdrucken und anschauen. **Stand 31.12.2026:** Als Bild geprüft am 31.12.2026, dabei die leere Seite bei langen Namen behoben. Der Ausdruck auf Papier fehlt, siehe `13` A.

## D3: Erfassung der Finals im Satzmodus

Stand: erledigt.

Annahmen aus dem Plan vom 05.12.2026. Vom Anwender am 05.12.2026 alle bestätigt (04 Nr. 54):
1. Der Status eines Matches wird gerechnet, nicht gespeichert (`finale.Matchstatus`). Gespeichert sind nur die Fakten: Zettel erfasst, drei Unterschriften, beanstandet. Das weicht von D3 Server Punkt 1 ab, der eine Spalte `status` nennt.
2. Alte entschiedene Matches sind amtlich, die Unterschriften gelten als gegeben (Vermerk im Protokoll), wie bei D1.
3. Auf dem Finalzettel werden nur die Pfeile abgetippt, Satzsummen und Sieger rechnet der Fachkern. Die Summe auf dem Zettel wird nicht erfasst, eine `Zettelregel` je Satz gibt es deshalb nicht.
4. Stechen im Team: DSB, DBSV und IFAA nach Summe, dann näher am Zentrum (SpO 6.5.3.3.8). WA nach Summe, dann bester, dann zweitbester Pfeil, dann näher am Zentrum (Book 3, 12.5.2). Der Test in D3 („27:27, bester Pfeil 10 gegen 10, zweitbester 9 gegen 8“) geht mit drei Pfeilen nicht auf, weil 10 + 8 + x = 27 einen dritten Pfeil 9 verlangt. Der Test prüft deshalb 10, 10, 7 gegen 10, 9, 8.
5. „Beanstandet“ hält bei einem Match nur fest, dass der Zettel fehlt. Die nächste Runde bleibt gesperrt, bis ein unterschriebener Zettel da ist.
6. Die vier Server-Tests mit Finals unterschreiben jedes Match über `TestTurnier.matchAmtlich` (wie `amtlich()` bei D1).

Fachkern (`domain/finale`):
- `Matchwertung.werte(format, finalrunde, stechregel, stechenPfeile, Matchpfeile)` rechnet aus Pfeilen: Summen je Satz, Satzpunkte, Stand nach jedem Satz, Ende des Matches, Stechen. Ein halber Satz zählt noch nicht. Nach der Entscheidung oder beim Gleichstand nach dem letzten Satz nimmt die Rechnung keine weiteren Pfeile an. `Matchwertung.pruefe` prüft die Werte je Seite, `erlaubteWerte` holt sie aus der Rundenvorgabe des Schützen (beim Team des ersten Mitglieds, bei „Treffer nach Pfeil“ die Werte des ersten Pfeils, nie über dem Höchstwert des Formats).
- `Stechregel` (`SUMME_NAEHER`, `SUMME_BESTER_PFEIL`) über `Regelwerksdefinition.stechregel(wettbewerb)`. `Teamfinale.stechen` nutzt sie.
- `Matchstatus` (offen, läuft, vorläufig, Unterschrift fehlt, amtlich, beanstandet). Ein Freilos ist sofort amtlich.
- `Finalfreigabe` und `Finalbaum.vorgaenger`: Ein Match beginnt erst, wenn die Matches davor amtlich sind (04 Nr. 38). Zwischen den Finalrunden keine Frist (Nr. 40).
- `Begruendungspflicht.verlange` für Entscheidungen, die immer eine Begründung brauchen.
- Test `FinalpfeileTest` (8).

Server:
- V28 `finalpfeil` (Quelle TABLET oder ZETTEL, Satz 0 ist das Stechen, `mitglied_id` für das Kürzelfeld) und an `finalmatch` Erfassung (PFEILE oder SUMMEN), „näher am Zentrum“ je Quelle, Zettel erfasst, drei Unterschriften, beanstandet, Hinweis und `sieger_strittig`. Alte Matches: begonnene und entschiedene laufen mit „Nur Summen“ weiter, der Zettel gilt als erfasst. Entschiedene sind amtlich. V29 (Java) schreibt je Turnier einen Vermerk ins Protokoll. Test `FinalpfeileMigrationTest` migriert bis V27, legt alte Matches an und migriert zu Ende.
- `passen_a`, `passen_b`, `stechen_*` und `sieger` bleiben als berechnete Kopie. Es gibt einen Schreibweg, `FinaleService.ergebnisSetzen`: Kopie setzen, protokollieren, Sieger im Baum nachziehen. Ergibt sich ein anderer Sieger, obwohl das nächste Match schon begonnen hat, bleibt der bisherige stehen und das Match ist strittig. `POST /finale/match/{id}/sieger` entscheidet, immer mit Begründung. Wird getauscht, wird das nächste Match geleert und neu geschossen.
- `FinalpfeilService`: Tablet `GET` und `PUT /api/turnier/{id}/eingabe/finale/{match}` (aus dem WLAN erlaubt, Version wird bei jedem Speichern erhöht). Zettel im Büro `GET` und `PUT /finale/match/{id}/zettel` (blind, die Pfeile des Tablets kommen erst danach mit den Abweichungen), `PUT …/unterschriften`, `POST …/beanstanden`, `POST …/zettel/neu` (bei amtlichem Match mit Begründung). Ist der Zettel einmal erfasst, gibt das Tablet nichts mehr ein.
- W7 mit Summen („Nur Summen“) gilt als Zettel vom Papier. Ein amtliches Match ändert sich nur über „Zettel neu erfassen“.
- Endplätze, „fertig“ und `finalPlaetze` nur aus amtlichen Matches. Die Ergebnisliste bleibt „vorläufig“, solange ein entschiedenes Match nicht amtlich ist.
- `MatchDaten` hat Status, Freigabe, Unterschriften, Hinweis und `aFest`, `bFest`. Der Finalzettel (D2) trägt Namen nur aus amtlichen Matches ein, `Runde.zettelBereit` sagt W7, ab wann es die Zettel einer Runde mit Namen gibt.
- Tests `FinalpfeileTest` (4): Tablet und Zettel weichen in einem Pfeil ab und der Zettel ergibt den anderen Sieger, Freigabe der nächsten Runde, Endplätze nur aus amtlichen Matches, strittiger Sieger nur mit Begründung, Zugriff vom Tablet.

Oberfläche:
- Tablet `/eingabe/:id/finale/:match` (`eingabe/finale/eingabe-match.ts`): große Tasten, Satz für Satz, oben „Satz 3, Stand 4 : 2“. Ist ein Satz voll, wird gespeichert. Danach Stechen mit Pfeilwert und „Wer ist näher am Zentrum?“.
- `eingabe/finale/match-pfeile.ts` ist die gemeinsame Eingabe für Tablet und Zettelmaske, die Reihenfolge (erst A, dann B, dann der nächste Satz) steht in `match-logik.ts` mit Test.
- W7: je Match der Status („ohne Zettel“, „Unterschrift fehlt“, „amtlich“, „Bitte entscheiden“), vorläufige Matches kursiv. Klick öffnet „Zettel“: blind abtippen, Vergleich, drei Unterschriften, „Zettel neu erfassen“, „Zettel fehlt“, bei strittigem Sieger die Entscheidung. „Nur Summen eintragen“ für Matches ohne Pfeile. Finalzettel einer Runde erst, wenn die Matches davor amtlich sind.

Offen:
- Das Kürzelfeld (wer im Team welchen Pfeil geschossen hat) nimmt die API an, die Oberfläche fragt es noch nicht. **Stand 31.12.2026:** Bleibt offen, siehe `13` B.
- Der Monitor zeigt im Finale nur „Das Finale läuft“. Vorläufige Matches markiert der Finalbaum aus D4. **Stand 31.12.2026:** Erledigt mit D4.
- Nicht auf einem echten Tablet ausprobiert. **Stand 31.12.2026:** Siehe `13` A.

## D4: Öffentlicher Finalbaum

Stand 05.12.2026, erledigt.

- Server: `GET /api/turnier/{id}/finalbaum` (`finale/FinalbaumService`, `api/FinalbaumController`), in der Liste `WLAN` des Zugriffsschutzes. Liefert alle erstellten Finals in der Reihenfolge von W7, auch Mannschaft, Mixed und Gesamtfinale. Je Match Summen je Satz, Satzpunkte (oder Ringe), Pfeile im Stechen, Sieger, `laeuft` und `vorlaeufig`. Nichts aus dem Büro (keine Unterschriften, Hinweise oder Versionen). Der Sieger rückt wie in D3 Punkt 5 vorläufig nach und ist dann kursiv.
- Oberfläche: Seite `/finale/:id` ohne Kopfleiste (`finale/finalbaum-seite.ts`), Auswahl der Klasse oben, `?klasse=3` wählt das Einzel der Klasse 3, `?klasse=3-MIXED` ein Teamfinale. Der Baustein `app-finalbaum-anzeige` zeigt je Runde eine Spalte, Bronze steht unter dem Finale. Laufende Matches sind hervorgehoben mit Scheibe, vorläufige kursiv.
- Aktualisierung: Abfrage alle 5 Sekunden (`ABFRAGE_MS`). Bewusst kein eigener Strom, der Baum ist klein und die Seite läuft auf vielen Handys.
- Monitor: In der Ansicht Finale stehen alle Finalbäume untereinander mit demselben Baustein, dunkel eingefärbt. Die Liste der Qualifikation zeigt der Monitor dort nicht mehr. Ohne erstelltes Finale bleibt die Meldung „Das Finale läuft.“
- W7 verlinkt den Finalbaum.
- Tests: `FinalbaumTest` (Server, 3 Tests: Satz vom Tablet erscheint im Baum, Sieger rückt vorläufig nach, ohne Finale leer), `finalbaum-logik.spec.ts` (3 Tests).

Offen:
- Im Browser nur gebaut, noch nicht auf einem echten Handy und am Fernseher angesehen. **Stand 31.12.2026:** Im Browser geprüft mit M22, echte Geräte siehe `13` A.
- Der Monitor zeigt bei `?durchgang=n` alle Finals, nicht nur die der Klassen dieser Startgruppe. **Stand 31.12.2026:** Erledigt am 31.12.2026 (`MonitorFinaleStartgruppeTest`).

## D5: QR-Codes auf Schießzettel und Finalzettel

Stand 05.12.2026, erledigt.

- Finalzettel (PDF): oben rechts zwei QR-Codes, „Live-Finalbaum“ (`/finale/:id?klasse=3`, beim Team `3-MANNSCHAFT` usw.) und „Eingabe am Tablet“ (`/eingabe/:id/finale/:match`). Darunter steht die Adresse klein zum Abtippen. Leere Blätter einer Runde ohne Match tragen nur den Finalbaum. Die Codes sind 17 mm groß und fest gezeichnet, zum Teil im oberen Rand (`FinalzettelPdf.qrCodes`, `PdfDokument.fest`). In einer Tabellenzelle machten sie den Kopf höher und der Mannschaftszettel brauchte zwei Blätter.
- Schießzettel (Druckansicht W4): oben rechts ein QR-Code „Live-Ergebnisse“ auf `/monitor/:id?klasse=3`. Stehen mehrere Klassen auf einer Scheibe, führt er auf alle Ergebnisse. Der gedruckte Code bleibt gültig: Der Monitor mit `?klasse=` zeigt nur diese Klasse und wechselt selbst auf `/finale/:id?klasse=3`, sobald die Klasse ein Finale hat (`finaleDerKlasse`). So ist Punkt 1 erfüllt, ohne dass die Zettel neu gedruckt werden.
- Adresse: W4 lässt sie für QR-Codes und Schießzettel wählen und merkt sie im Browser des Laptops (`shared/qr-adresse.ts`). W7 gibt sie an die Finalzettel weiter. Ohne Wahl nimmt der Server seine erste Adresse im WLAN (`web/Netzadressen`, auch für `/api/system/adressen`). Eine gemerkte Adresse aus einem anderen WLAN verwirft W4.
- Zugriff: Finalbaum, Monitor und Match-Eingabe sind aus dem WLAN erreichbar, die Zettelerfassung nur am Laptop (unverändert aus D3 und D4).
- Monitor: `KlassenTabelle` trägt die Nummer der Klasse.
- Tests: `FinalzettelTest.zweiLinksMitDerMatchId` (beide Links mit Match-ID und gewählter Adresse), Satz vom Tablet im Finalbaum steht in `FinalbaumTest` (D4), `live-adresse.spec.ts` (2 Tests).

Offen:
- Layout der Zettel mit QR-Code nur über Seitenzahl und Text geprüft, nicht gedruckt angesehen. Den Code mit einem echten Handy scannen (wie bei Punkt 17). **Stand 31.12.2026:** Als Bild geprüft mit M10. Druck und Scannen vom Papier siehe `13` A.
- Das Bündel der Oberfläche liegt mit 610 kB über der Warnschwelle von 500 kB (schon vor D5 609 kB, Fehler erst ab 1 MB). **Stand 31.12.2026:** Erledigt mit M17 (385 kB).

# Phase E: Weitermeldung

Entscheidungen in `04_Offene_Fragen.md` Nr. 41 bis 47 (05.12.2026). Wichtigste Abweichung von 07 E1: Qualifiziert wird nur nach Ringen, nicht nach Plätzen. Die Limitzahl rechnet die höhere Meisterschaft aus ihren Scheiben, deshalb gibt es zusätzlich den Limitrechner.

Stand 05.12.2026: erledigt und committet („Weitermeldungen von Meisterschaften“). `mvnw clean verify` ist grün. Dafür waren zwei Korrekturen nötig: Kommentar und Annotation von `ErgebnisService.csv` standen über der neuen Methode `meldedatei`, und die Testergebnisse in `WeitermeldungTest` waren mit 30 Pfeilen nicht möglich (Ringe und Zähler passten nicht zusammen).

## E1: Weitermeldung gewünscht oder nicht

- Fachkern `meldung/Weitermeldung`: Status je Start QUALIFIZIERT, GEMELDET (noch keine Limitzahl), VERZICHTET, UNTER_LIMIT, OHNE_ERGEBNIS. Gleiche Ringe an der Grenze sind alle qualifiziert. Test `WeitermeldungTest` (3).
- `Regelwerksdefinition.weitermeldung()`, beim DFBV false (07 E1 Punkt 5). Gefragt wird nur bei Meisterschaften unterhalb der DM (`TeilnehmerService.weitermeldungFragen`).
- V30 `teilnehmer.weitermeldung` (JA, NEIN, NULL = nicht gefragt, zählt wie Ja).
- W2 fragt beim Anlegen „Möchte die Person bei Qualifikation weitergemeldet werden?“, im Dialog „Ändern“ ein Haken. Der Import liest die Spalte Weitermeldung (Ja oder Nein). Das Änderungsprotokoll kennt das Feld.
- `ErgebnisService.quali` nutzt die Regel, `quali_anzahl` schneidet nichts mehr ab (Nr. 43). Die Quali hat jetzt `meldungen` mit Status je Start.
- W8 Abschnitt 4 zeigt je Klasse eine Tabelle mit Haken „Weitermelden?“. `PUT /teilnehmer/{id}/weitermeldung`, nach dem Abschluss mit Begründung.
- Server-Test `WeitermeldungTest` (4): Verzicht und Gleichstand an der Grenze, Änderung nach Abschluss mit Protokoll, kein Weitermelden beim DFBV, Gemeldetenliste und Meldedatei.

## Limitrechner (Nr. 42, 45, 46)

- Fachkern `meldung/Limitrechner`: Scheiben nach Anteil der Meldungen (größte Reste, jede Klasse mit Meldungen mindestens eine Scheibe), Limit aus den Plätzen, bei Gleichstand an der Grenze beide Möglichkeiten. Test `LimitrechnerTest` (4).
- V31: `teilnehmer.vorleistung`, `teilnehmer.unter_limit`, `turnier.limit_scheiben`, `turnier.limit_je_scheibe`, `klasse.limit_scheiben`, `klasse.zulassung_ringe`.
- Vorleistung kommt über den Import (Spalte Vorleistung, Ringe oder Quali) oder W2 „Ändern“.
- `teilnehmer/LimitService`, `GET/PUT /api/turnier/{id}/limit`, `POST /limit/bestaetigen`. Bestätigen meldet ab, wer darunter liegt (Startplatz wird frei), und wieder an, wer nur wegen eines höheren Limits abgemeldet war. Nach dem ersten Ergebnis gesperrt.
- W3 Schritt 1: Karte „Wie viele Schützen passen in jede Klasse?“ (`scheibenplan/limitrechner.ts`), nur bei Meisterschaften mit Vorleistungen.
- Server-Test `LimitrechnerTest` (3).

Annahmen:
- Meldungen ohne Vorleistung starten immer und nehmen einen Platz (Freistart, Titelverteidiger).
- Jede Klasse mit Meldungen bekommt mindestens eine Scheibe, solange genug Scheiben da sind.
- Wer von Hand wieder angemeldet wird, gilt nicht mehr als „unter dem Limit“.

## E2: Limitzahlen pflegen und einlesen

- Fachkern `meldung/Limitliste`: Spalten an der Kopfzeile erkennen oder von Hand vorgeben, Zuordnung über Kürzel, Nummer, Name oder gemerkte Zuordnung. Test `LimitlisteTest` (3).
- Apache POI 5.5.1 (`poi-ooxml`) in `apollon-server/pom.xml` (Nr. 27). `datei/Tabellendatei` liest CSV (UTF-8 oder Windows) und Excel (erstes Blatt). PDF und Fotos lehnt der Server mit Hinweis auf die KI ab.
- V32 `limit_zuordnung` merkt von Hand gewählte Zuordnungen je Regelwerk.
- `abschluss/LimitzahlService`, `GET/PUT /api/turnier/{id}/limitzahlen`, `POST /limitzahlen/vorschau` (Datei als Multipart, Spalten optional), `POST /limitzahlen/uebernehmen`. Ohne Klärung jeder Zeile wird nichts gespeichert.
- W8: `abschluss/limitzahlen.ts` mit Tabelle zum direkten Ändern, Einlesen mit Vorschau, Spaltenwahl und Klassenwahl je Zeile. „PDF oder Foto einlesen“ ist ausgegraut.
- Server-Test `LimitzahlTest` (3).

## E3: Gemeldetenliste und Meldedatei

- `abschluss/GemeldetenlistePdf`, `GET /api/turnier/{id}/pdf/GEMELDETE`: je Klasse Limit, Qualifizierte (oder Gemeldete), darunter „Unter dem Limit“ und „Verzichtet“, im Fuß Ausrichter, Datum, Unterschrift.
- `GET /api/turnier/{id}/meldung.csv`: alle, die weitergehen, mit Vorleistung, Weitermeldung und Stand. Die höhere Meisterschaft liest sie in W2 wie eine Teilnehmerliste ein, die Ringe werden Vorleistung. Damit ist der erste Schritt der Meldekette (04 Nr. 3) gemacht.

Offen nach Phase E:
- Der alte CSV-Export (Apollon-Spalten) bleibt unverändert, die Weitermeldung steht nur in der neuen Meldedatei. **Stand 31.12.2026:** So gewollt. Eigene Spalten gibt es seit M12.
- Zusammenführen mehrerer unterer Meisterschaften geht über mehrfachen Import in W2. Eine eigene Ansicht der Meldekette (Nr. 3) fehlt noch. **Stand 31.12.2026:** Erledigt mit M9.
- Klassenmodell der nächsten Meisterschaft (Funktionslandkarte 18.2) nicht gebaut (Nr. 44). **Stand 31.12.2026:** Erledigt mit M9.
- Vorleistung lässt sich in W2 ändern, aber nicht leeren. **Stand 31.12.2026:** Erledigt mit M23.
- Die Limitzahlen in W8 werden nicht protokolliert. **Stand 31.12.2026:** Erledigt mit M23.

# Phase F: Rekorde

Stand 05.12.2026: F1 bis F3 erledigt und einzeln committet. `mvnw clean verify` ist grün (Fachkern 231, Server 147, Oberfläche 65 Tests).

## F1: Rekorde pflegen

Stand 05.12.2026: erledigt. Fachkern 222, Server 143, Oberfläche 62 Tests grün. Im Browser nur der Aufruf der Seite und ein Rekord über die API mit dem gebauten JAR geprüft, nicht durchgeklickt.

- Fachkern `domain/rekord`: `Rekordebene` (Verein, Kreis, Bezirk, Land, Deutschland, Welt mit Kürzel VR bis WR), `Rekord` als Werttyp, `Rekordbestand` (welcher gilt, welcher abgelöst ist), `Rekordliste` (Einlesen aus einer Tabelle). Test `RekordbestandTest` (6).
- V33 erweitert `rekord` um Regelwerk, Runde, Zahl der Durchgänge, Bogenklasse, Altersgruppe, Geschlecht, Ebene, Gebiet, Verein des Inhabers, Ort, gültig ab, abgelöst durch und Zeitpunkt der Erfassung.
- Server `rekord/RekordService` mit JdbcTemplate, `api/RekordController` unter `/api/rekorde` (Liste mit Filter, Auswahllisten, Anlegen, Ändern, Löschen, Vorschau, Übernehmen). Server-Test `RekordTest` (5).
- Regel für die Ablösung (`Rekordbestand`): Rekorde mit gleichem Regelwerk, gleicher Runde, Zahl der Durchgänge, Klasse, Einzel oder Mannschaft, Ebene und Gebiet bilden eine Kette nach „gilt ab“ (sonst Wettkampftag), bei gleichem Tag nach Ringen. Jeder wird vom nächsten abgelöst und bleibt sichtbar („abgelöst am 21.01.2024 von Max Muster (581)“). Gleicher Tag und gleiche Ringe sind gemeinsame Halter (WA Book 2, Art. 5). Wird ein Rekord gelöscht, gilt sein Vorgänger wieder. Ob ein Ergebnis überhaupt ein Rekord ist, prüft erst F2.
- Gebiet: Pflicht bei Kreis, Bezirk und Land. Beim Verein steht dort der Verein, bei Deutschland und Welt fällt es weg. Verglichen wird ohne Groß- und Kleinschreibung und Leerzeichen.
- Einlesen (`Rekordliste`): CSV und Excel über `datei/Tabellendatei` aus E2. Spalten an der Kopfzeile erkannt oder von Hand gewählt. Die Klasse steht in einer Spalte („Recurve Herren“, „Damen Blankbogen“, „Compound Damen Mannschaft“) oder in Bogen, Altersklasse und Geschlecht. Regelwerk, Ebene, Gebiet, Runde und Durchgänge gibt das Büro für die ganze Datei vor, eine Spalte der Datei geht vor. Steht nur das Jahr da, gilt der 1. Januar. Die Vorschau zeigt je Zeile den gelesenen Rekord, Fehler, „steht schon im Stamm“ und den bisher geltenden Rekord. Übernommen wird nur, was angehakt ist, Doppelte werden übersprungen.
- Oberfläche: Seite `/rekorde` (nur am Laptop, erst bei Bedarf geladen, damit das Startbündel nicht wächst), Link „Rekorde“ unter „Stammdaten“ auf der Startseite. Filter nach Ebene, Gebiet, Regelwerk, Runde, Bogen, Altersklasse und Geschlecht, Haken „Auch abgelöste Rekorde zeigen?“. Eintragen und Ändern mit Fragen, Löschen mit Rückfrage. „PDF einlesen“ ist ausgegraut (Phase I). Logik in `stamm/rekorde-logik.ts`, Test `rekorde-logik.spec.ts` (4).

Annahmen:
- Ein Rekord gilt für eine Zahl von Durchgängen (`distanzen`, z. B. 2 für 60 Pfeile Halle), leer heißt für jede Zahl. Das steht nicht in 07 F1, ohne das würde F2 einen Rekord über 30 Pfeile mit einem über 60 Pfeile vergleichen.
- `datum` ist der Wettkampftag, `gueltig_ab` nur, wenn ein Rekord erst später anerkannt wurde.
- Alte Spalten `turniertyp` und `spo_ziffer` bleiben für den Import aus der .mdb und dürfen jetzt leer sein. Zeilen ohne Regelwerk zeigt die Seite nicht.

Offen:
- Import aus der alten .mdb (Punkt 5) kommt mit dem Jackcess-Import. **Stand 31.12.2026:** Erledigt mit M15.
- PDF-Rekordlisten über die KI (Phase I). **Stand 31.12.2026:** Erledigt mit I2.
- Änderungen an Rekorden im Stamm werden nicht protokolliert. Das Änderungsprotokoll (A2) gehört zu einem Turnier, die Übernahme aus einem Turnier protokolliert F3. **Stand 31.12.2026:** Erledigt mit M23.
- Seite nicht im Browser durchgeklickt. **Stand 31.12.2026:** Erledigt mit M22.

## F2: Rekorde automatisch markieren

Stand 05.12.2026: erledigt. Fachkern 229, Server 146, Oberfläche 63 Tests grün. Mit dem gebauten JAR nicht im Browser durchgeklickt.

- Regelwerk: `Regelwerksdefinition.rekordMoeglich(runde, ebene des Turniers, Meisterschaft, international, Rekordebene)` und `rekordAuchIn(klasse)`. DSB: DR nur bei einer DM oder einem internationalen Turnier, WR nur international, Junioren dürfen Rekorde der Herren und Damen mit gleichem Bogen aufstellen (SpO 0.14). IFAA: Rekorde nur auf Landes- und Bundesmeisterschaften in Halle, Feld und Jagd. WA: mindestens 1 Ring mehr (über die vorhandene `Rekordregel`).
- Fachkern `domain/rekord/Rekordpruefung`: prüft eine vollständige Leistung gegen den Stamm, Ebenen von oben nach unten, erst die eigene Klasse, dann die aus `rekordAuchIn`. Vereinsrekorde zählen nur für den eigenen Verein. Ein Rekord mit fester Zahl von Durchgängen gilt nur bei gleicher Zahl. Rekorde, die erst nach dem Turniertag gelten, zählen nicht. Gleichstand zählt nur, wenn er für die Ebene eingestellt ist (Nr. 28, nur Verein bis Land). Kürzel höchste Ebene zuerst, z. B. „DR LR“ oder „LR (Herren)“. Test `RekordpruefungTest` (7), darunter die drei aus 07 F2.
- V34 `turnier_rekordwertung` (Ebene, Gebiet, Gleichstand je Turnier). Löschen des Turniers löscht sie mit.
- W1 Schritt 4 fragt „Welche Rekorde zählen hier?“ mit einem Haken je Ebene, dem Gebiet (Vorschläge aus dem Stamm) und „Zählt ein gleiches Ergebnis als Rekord?“. Ohne Auswahl fragt W1 nach. Die Ablaufleiste zeigt die Auswahl, `GET /api/turnier/{id}/rekordwertung`.
- Server `rekord/RekordpruefungService` markiert Einzel und Mannschaften in Ergebnisliste (Druckansicht, PDF, W8) und Monitor. Mannschaften nur, wenn sie gewertet sind, alle Mitglieder fertig und nichts beanstandet ist, automatische Vereinsmannschaften nicht. Die Ergebnisliste erklärt die vorkommenden Kürzel (`Ergebnisse.rekordlegende`). Server-Test `RekordmarkierungTest` (3).

Annahmen:
- Ohne geltenden Rekord im Stamm wird nichts markiert. Ein erster Rekord entsteht nur durch Eintrag im Stamm.
- WA verlangt bei gleichen Ringen mehr X. Der Stamm kennt die X des alten Rekords nicht, deshalb zählt bei WA nur mehr Ringe oder ein gemeinsamer Halter am selben Tag.
- IFAA: „RM“ ist die Landesebene, Halle schließt Flint ein.
- Turniere von vor F2 haben keine Rekordebenen, W1 lässt sich nachträglich nicht ändern (Nächste Schritte Punkt 2). **Stand 31.12.2026:** Erledigt mit M3, W1 lässt sich nachträglich ändern.

Offen:
- Urkunden gibt es noch nicht, dort fehlt das Kürzel. **Stand 31.12.2026:** Erledigt mit M14.
- Ein Rekord aus demselben Turnier, der schon im Stamm steht, wird erst mit F3 erkannt (`rekord.turnier_id`). **Stand 31.12.2026:** Erledigt mit F3.

## F3: Neue Rekorde übernehmen

Stand 05.12.2026: erledigt. Fachkern 231, Server 147, Oberfläche 65 Tests grün. Das gebaute JAR startet mit leerem Datenordner, W8 und `/api/rekorde` antworten. Nicht im Browser durchgeklickt.

- Fachkern `domain/rekord/Rekorduebernahme`: Der neue Rekord bekommt den Schlüssel des bisherigen (Klasse, Ebene, Gebiet, Runde, Durchgänge), damit er ihn im Stamm ablöst. Ein Junior im Herrenrekord steht also in der Herrenklasse. Haben mehrere im selben Turnier denselben Rekord gebrochen, ist nur das beste Ergebnis vorgeschlagen, bei gleichen Ringen alle. Test `RekorduebernahmeTest` (2).
- V35 `rekord.turnier_id`: aus welchem Turnier ein Rekord übernommen wurde. Die Prüfung dieses Turniers lässt ihn weg (`RekordService.stammOhne`), so bleiben die Markierungen nach der Übernahme gleich. Beim Löschen des Turniers bleibt der Rekord (Fremdschlüssel mit SET NULL).
- Server `rekord/RekordUebernahmeService`, API `GET /api/turnier/{id}/neue-rekorde` und `POST .../uebernehmen` mit den gewählten Kennungen. Kandidaten sind genau die Markierungen der Gesamtliste (`ErgebnisService.rekordfunde`). Übernehmen geht erst nach dem Abschluss, schon übernommene werden übersprungen.
- Protokoll: neue `Aenderungsart.REKORD`. Jede Übernahme steht im Änderungsprotokoll mit altem und neuem Wert. Sie braucht keine Begründung und setzt keinen Vermerk „nach dem Abschluss geändert“, weil sie die Ergebnisse nicht ändert.
- PDF `REKORDE` (`rekord/RekordlistePdf`, quer): Ebene, Klasse, bisheriger Rekord mit Inhaber und Datum, neuer Rekord und Stand (im Stamm, offen, übertroffen).
- W8: neue Karte „Welche neuen Rekorde kommen in den Stamm?“ (`wizard/abschluss/neue-rekorde.ts`) mit Haken je Rekord, Vorauswahl der vorgeschlagenen, Rückfrage vor der Übernahme und Link auf das PDF. Test `neue-rekorde.spec.ts` (2).

Annahmen:
- Inhaber einer Mannschaft ist „Mannschaftsname (Mitglieder)“, gestrichene Ergebnisse zählen nicht als Mitglied.
- Ein eingestellter Rekord (Gleichstand) löst den alten im Stamm ab, wenn er an einem anderen Tag fiel. Gemeinsame Halter kennt `Rekordbestand` nur für denselben Tag. Der alte Rekord bleibt als abgelöst sichtbar.
- Ort des neuen Rekords ist der Ort des Turniers.

Offen:
- Wird ein übernommener Rekord nach Wiederöffnen des Turniers ungültig (Ergebnis korrigiert), bleibt er im Stamm. Das Büro löscht ihn auf der Seite Rekorde. **Stand 31.12.2026:** Bleibt offen, siehe `13` B.
- Urkunden mit Rekordkürzel kommen mit den Urkunden. **Stand 31.12.2026:** Erledigt mit M14.

# Phase G: Turnierkonzepte und Stammdaten

Stand 05.12.2026: G1 erledigt, G2 als Entwurf zur Abstimmung (Bau nach Phase H). Je Aufgabe committet, `mvnw clean verify` grün.

## G1: Turnier kopieren und Vorlagen

Stand 05.12.2026: erledigt. Fachkern 234, Server 149, Oberfläche 68 Tests grün. Das gebaute JAR startet, `/vorlagen` und `/api/vorlagen` antworten. Nicht im Browser durchgeklickt.

- Fachkern `domain/vorlage/Vorjahr`: Datum gleicher Wochentag 52 Wochen später (bei älteren Turnieren das nächste ab heute), Name mit neuem Jahr („Halle 2026“ wird „Halle 2027“, „2025/26“ wird „2026/27“, andere Jahreszahlen bleiben), Tag einer Startgruppe als Abstand zum ersten Turniertag. Test `VorjahrTest` (3).
- Vorlage (`server/vorlage/Turniervorlage`, JSON mit `art` und `format`): Regelwerk, Runde, Ort, Veranstalter, Durchgänge, Startgruppen mit Tag und Uhrzeit, Meisterschaft mit Ebene, Finale, Rekorde mit Ebenen, Mannschaften mit Regel, international, Aushangfrist, Klasseneröffnung, Limitrechner, Texte, Laufgeschwindigkeit des Monitors, je Klasse Finalgröße, Startgruppe, Startgeld, Limitzahl, Plätze, Scheiben und Zulassung.
- V36: Tabelle `vorlage` (Name eindeutig, Inhalt als JSON, Turnier, aus dem sie stammt) und `turnier.vorjahr_id`.
- `VorlageService`, API `/api/vorlagen`: Liste (Vorlagen und die letzten 20 Turniere), Vorbelegung für W1 (`/vorbelegung?quelle=turnier:5&datum=`), Speichern aus einem Turnier, Datei herunterladen, Datei einlesen, Löschen. Gibt es den Namen schon, antwortet der Server mit 409 und `ersetzen`, die Seite fragt nach.
- W1 Schritt 1 fragt zuerst „Soll das Turnier wie ein früheres aussehen?“ mit Vorlagen und früheren Turnieren, dann das Datum. Die Vorschau zeigt neuen Namen, Klassen, Startgruppen und was sich nicht übernehmen ließ. „Einstellungen übernehmen und weiter“ füllt den Entwurf (`vorbelegungUebernehmen`) und springt zu Schritt 2, danach ist alles wie gewohnt änderbar. Die Klassen der Vorlage werden in Schritt 5 gewählt, sobald der Server die Klassen liefert. Beim Anlegen geht die Vorlage mit, der Server übernimmt, was W1 nicht fragt (`VorlageService.anwenden`).
- Seite `/vorlagen` (Stammdaten, erst bei Bedarf geladen): Vorlagen ansehen, als Datei speichern, löschen, ein Turnier als Vorlage speichern, Datei eines anderen Vereins einlesen.
- W2: Karte „Diese 34 Schützen waren letztes Jahr dabei. Wer ist wieder gemeldet?“ (`wizard/teilnehmer/vorjahr.ts`, `teilnehmer/VorjahrService`, `/api/turnier/{id}/vorjahr`). Wer mit zwei Bögen dabei war, steht zweimal da. Gemeldet wird mit dem Bogen des Vorjahres, die Klasse ermittelt W2 neu, jede Meldung für sich. Wer nicht passt, steht mit Grund darunter.
- Server-Test `VorlageTest` (2), Oberfläche `entwurf.spec.ts` (+1) und `vorjahr.spec.ts` (2).

Annahmen:
- Startgeld, Limitzahl und Plätze je Klasse kommen aus der Vorlage, solange das Büro in W1 Schritt 7 den vorgeschlagenen Wert (den der ersten Klasse) nicht ändert. Ändert es ihn, gilt der neue Wert für alle Klassen.
- Das folgende Sportjahr wird nicht übernommen, Schritt 4 schlägt es für das neue Datum neu vor.
- Gesamttitel und Titel der Startgruppen entstehen wie bisher aus dem neuen Namen.
- Logos gibt es noch nicht (Nächste Schritte Punkt 2), deshalb übernimmt die Vorlage keine. **Stand 31.12.2026:** Erledigt mit M13.
- Die Ansicht und Meldung des Monitors gehören zum Turniertag und werden nicht übernommen, nur Laufgeschwindigkeit und Ankündigung.
- Teilnehmer des Vorjahres gibt es nur bei „wie ein früheres Turnier“ oder einer Vorlage, die aus einem Turnier gespeichert wurde. Eine eingelesene Datei hat kein Vorjahr.

Offen:
- Das Startbündel ist um rund 36 kB gewachsen (675 kB, Warnung ab 500 kB, Fehler ab 1 MB). **Stand 31.12.2026:** Erledigt mit M17.
- Nicht im Browser durchgeklickt.

## G2: Modulares Turnier

Stand 05.12.2026: Entwurf geschrieben, Bau zurückgestellt. Nach 04_Offene_Fragen Nr. 29 wird G2 erst nach Phase H gebaut und vorher mit dem Anwender abgestimmt. Deshalb kein Code in dieser Aufgabe.

- Entwurf in `docs/02_Wizards.md`, Abschnitt „Entwurf: Modulares Turnier“: Bausteine Qualifikation, Mannschaftswertung, Finale Einzel, Finale Mannschaft, Finale Mixed, Zweite Runde und Ligaspieltag mit Abhängigkeiten, Stationen und Fragen in W1. Ablaufleiste aus den Bausteinen mit Beispiel DBSV 3D Wald und Jagd. Datenmodell mit Tabelle `baustein` und Migration der vorhandenen Turniere aus den Schaltern `finale`, `mannschaften` und dem Teamfinale. Vorlagen (G1) steigen dann auf Format 2.
- Offene Fragen Nr. 48 bis 53 in `docs/04_Offene_Fragen.md`, je mit Vorschlag.

Offen:
- Nr. 48 bis 53 am 05.12.2026 entschieden (alle wie vorgeschlagen, keine weiteren Turniere mit zwei Runden). Bau nach Phase H. **Stand 31.12.2026:** Erledigt mit M20.

# Phase I: KI

Entscheidung in `04_Offene_Fragen.md` Nr. 20: KI nur als optionaler Zusatz mit Internet, ohne Netz geht alles von Hand weiter. Phase H wurde auf Wunsch des Anwenders nach Phase I verschoben.

## I1: KI-Dienst als optionaler Zusatz

Stand 05.12.2026: Server und Oberfläche gebaut, Tests grün (Server 12 neue Tests, Oberfläche 2 neue Tests).

- Paket `server/ki`: `KiDienst.lies(Dokument, Zielschema)` und `status()`. `Dokument` erkennt PDF, Foto (JPEG, PNG, GIF, WebP) und Text am Inhalt, Excel wird über `Tabellendatei` zu Text. Grenzen: PDF 20 MB, Foto 5 MB.
- `ClaudeKiDienst` über `java.net.http.HttpClient` gegen die Anthropic Messages API, keine neue Bibliothek. Modell als Vorschlag `claude-opus-5-5`, `effort` medium, `max_tokens` 32000, Zeitlimit 180 s (`apollon.ki.zeitlimit`). Bei den großen Modellen fängt `fallbacks: "default"` eine Ablehnung aus Sicherheitsgründen mit einem anderen Modell auf. Ein zweiter Versuch bei Überlastung (429, 529, 5xx).
- Abweichung von 07 I1 Punkt 1: Die Struktur kommt über die strukturierte Ausgabe (`output_config.format` mit JSON-Schema), nicht über Tool Use. Die aktuellen Modelle lehnen ein erzwungenes Werkzeug mit 400 ab.
- `Schemapruefung` prüft jede Antwort noch einmal gegen das Schema (Typ, Pflichtfelder, Werte, keine fremden Felder). Ablehnung, abgeschnittene Antwort und kein JSON werden zu `KiFehler`.
- `KiFehler` kommt als 503 mit deutschem `detail`, z. B. „Braucht Internet. Bitte von Hand eingeben.“ oder „Die KI hat nicht geantwortet. Bitte von Hand eingeben.“
- V37 `ki_einstellung`: Schlüssel, Modell, Proxy in der lokalen Datenbank. `KiEinstellungen` gibt den Schlüssel nie heraus, die Oberfläche sieht nur `schluesselGesetzt`. `toString` von Einstellung und Dokument ohne Inhalt, das Log nennt nur Fehlerart und Modell.
- Proxy: aus den Einstellungen („Name:Port“), sonst der des Rechners (`java.net.useSystemProxies`, gesetzt in `ApollonApplication`).
- API (nur am Laptop): `GET /api/ki/status` (fragt `GET /v1/models/{modell}`, höchstens einmal je Minute), `GET/PUT /api/ki/einstellung`.
- Oberfläche: Seite `/einstellungen` (erst bei Bedarf geladen), Link „Einstellungen“ unter Stammdaten. `api/ki-api.ts`, `shared/ki.ts` mit `kiGesperrt` (Grund für ausgegraute Knöpfe) und `zustimmungsfrage`.
- Tests: `ClaudeKiDienstTest` (8) gegen `FakeApi`, eine nachgebaute API auf localhost. `KiEinstellungTest` (3) mit geschlossenem Port statt Internet, `SchemapruefungTest` (1), `ki.spec.ts` (2). Kein Test ruft das Internet.

Offen:
- Mit einem echten Schlüssel noch nicht ausprobiert. Die Form der Anfrage folgt der Dokumentation der API (Stand Dezember 2026). **Stand 31.12.2026:** Siehe `13` A.
- Ein Schlüssel aus der Umgebungsvariable `ANTHROPIC_API_KEY` wird nicht gelesen, nur der aus den Einstellungen. **Stand 31.12.2026:** So gewollt, der Schlüssel kommt nur aus den Einstellungen.

## I2: Anwendungsfälle

Stand 05.12.2026: erledigt. `mvnw clean verify` grün (Fachkern 236, Server 166, Oberfläche 70 Tests).

Server:

- `ki/KiLesen` mit den vier Fällen aus 07 I2. Die KI liest Zeilen mit festen Feldern (`KiTabelle`), daraus wird eine Tabelle mit Kopfzeile wie aus einer CSV-Datei. Zuordnung und Prüfung laufen über dieselben Wege wie beim Einlesen einer Datei. Die Antwort enthält die Vorschau und die CSV, so wählt die Oberfläche Spalten neu, ohne die KI noch einmal zu fragen (und zu bezahlen).
- Limitzahlen (E2): `POST /api/turnier/{id}/ki/limitzahlen`, Vorschau aus `LimitzahlService.vorschau(turnier, tabelle, spalten)`. Neu für alle Wege, auch CSV und Excel: Eine Limitzahl über dem höchsten möglichen Ergebnis der Klasse ist ein Fehler der Zeile (`Limitliste.pruefeRinge`, `Rundenvorgabe.hoechstmoeglich` im Fachkern, 07 I1 Punkt 5).
- Rekorde (F1): `POST /api/ki/rekorde` mit denselben Vorgaben wie `/api/rekorde/vorschau`. Leere Spalten bleiben weg, damit Ebene, Gebiet und Runde des Büros gelten.
- Meldungen: `POST /api/turnier/{id}/ki/meldung` mit Datei (PDF, Foto, Excel) oder Text (E-Mail). Liefert die Prüfung des Imports aus W2, gespeichert wird erst mit dem Import der CSV. `ImportZeile.stamm` markiert, wer schon im Schützenstamm steht (Vorschlag aus dem Stamm).
- Ausschreibung (W1): `POST /api/ki/ausschreibung`. Die Anweisung nennt alle Regelwerke mit Runden, Bögen und Altersgruppen, die KI antwortet mit Schlüsseln. Daraus entsteht eine `Turniervorlage`, `VorlageService.vorbelegung(vorlage, ...)` macht die Vorbelegung wie bei einer Vorlage. Klassen, die es in der Runde nicht gibt, fallen mit Hinweis weg. Die Vorlage geht beim Anlegen nicht mit (`vorlage` leer).
- Zustimmung: Rekorde, Meldungen und Ausschreibungen nur mit `zustimmung=true`, sonst 400. Limitlisten ohne.
- Hochladen bis 25 MB (`spring.servlet.multipart`), vorher 1 MB.
- Tests: `KiAnwendungTest` (5) mit Fake-`KiDienst`, der jede Antwort gegen das Schema prüft. `LimitlisteTest` und `RundenvorgabeTest` je ein neuer Test.

Oberfläche:

- W8 Limitzahlen: Knopf „PDF oder Foto mit der KI lesen“ statt des bisher ausgegrauten Platzhalters. Die gelesene CSV bleibt als Datei im Speicher, Spaltenwahl und Übernehmen laufen wie beim Einlesen einer CSV.
- Stammdaten Rekorde: Knopf „PDF mit der KI einlesen“ öffnet das Einlesen, dort liest die KI mit den gewählten Vorgaben. Vorher die Frage nach der Zustimmung (Namen der Rekordhalter).
- W2 Import: Aufklapper „Kam die Meldung als PDF, Foto, Excel oder E-Mail?“ mit Datei oder eingefügtem Text. Nach der Zustimmung (Namen und Geburtsdaten) zeigt die gewohnte Prüfung des Imports die Zeilen, wer schon im Schützenstamm steht, ist markiert. Angelegt wird erst mit „Übernehmen“.
- W1 Schritt 1: Aufklapper „Gibt es eine Ausschreibung als PDF, Foto oder Text?“. Der Vorschlag zeigt Name, Klassen, Startgruppen und die Hinweise, „Vorschlag übernehmen und weiter“ füllt den Entwurf wie eine Vorlage. Fehlt das Datum, fragt die Vorschau danach.
- Alle KI-Knöpfe sind ohne Schlüssel oder Netz ausgegraut und zeigen den Grund (`shared/ki.ts`).

Offene Punkte:

- Nicht mit einem echten Schlüssel und echten Dokumenten getestet. Wie gut die KI Ausschreibungen und handschriftliche Meldungen liest, zeigt erst der Probelauf. **Stand 31.12.2026:** Siehe `13` A.
- Die Ausschreibung übernimmt keine Mannschaftsregel und keine Rekordebenen, das fragt W1 wie bisher. **Stand 31.12.2026:** So gewollt.
- Die Meldung per KI kennt keine Auflage und keine Höhermeldung, beides setzt das Büro danach in W2. **Stand 31.12.2026:** So gewollt.

# Phase K: Auflagen je Scheibenhälfte und Zettel ohne Tablet

Anweisungen in `09_Phase_K_Auflagen_und_Zettel.md`. Entscheidungen 04 Nr. 56 bis 59.

## K1: Belegung der Scheibe mit Auflagen (Fachkern)

Stand 06.12.2026: erledigt.

Vorab geprüft (SpO 2027 als PDF in `../Regelwerke/SpO`, WA Book 2 und 3, DBSV WKO, DFBV): Alle Regelwerke teilen die Scheibe gleich. Die linke Hälfte gehört A und C, die rechte B und D, weil A und B gleichzeitig nebeneinander schießen (SpO 6.3.2.4, 6.4.1.2.1 bis 6.4.1.2.3, WA Book 3 11.1.2, DBSV WKO 4.1.3, DFBV 6.7.2.5). `09` und Nr. 56 nannten „AB links, CD rechts“. Der Anwender hat am 06.12.2026 die Berichtigung bestätigt. Tabelle mit Fundstellen in `05_SpO_Regeln.md` (Abschnitt „Auflagen auf der Scheibe“) und `08_Regelwerke.md`.

- `Wettkampfvorgabe.Platzbedarf` und `Auflage.platzbedarf()`: 122 cm und 80 cm ganze Scheibe, 60 cm eine je Hälfte, alle übrigen eine je Schütze (04 Nr. 59). `Auflage.mitArtikel()` für die Meldungen.
- `planung/Scheibenbelegung`: `Haelfte` (A, C, E links, B, D, F rechts), `Belag` (Entfernung und Auflage), `pruefe` mit Klartext, `passt`, `bilder` (Auflagenbilder je Hälfte oder für die ganze Scheibe, für K3).
- `Scheibenplan.erstelle`: Mit Belag und gerader Zahl je Scheibe belegt eine Einheit Hälften. Erst ganze Scheiben der Einheit, ein Rest kommt in die freie rechte Hälfte der vorigen Einheit gleicher Entfernung, sonst auf eine neue Scheibe links. Die Reihenfolge bleibt „Einheit 1, gemeinsame Scheibe, Einheit 2“. Ohne Belag, bei Auflagen für die ganze Scheibe und bei ungerader Zahl je Scheibe wie bisher.
- `Scheibenplan.ergaenze`: erster freier Platz der niedrigsten Scheibe, auf dem `Scheibenbelegung.passt`.
- Zwei Schützen je Scheibe: A links, B rechts (WA Book 3 11.1.2). Das ergibt sich aus der Hälftenregel, eine Sonderregel ist nicht nötig.
- Tests `ScheibenbelegungTest` (13), darunter alle sechs aus `09`. Der Server nutzt die neue Belegung erst mit K2.

Offene Punkte:

- IFAA: Ob Vollscheibe und Spotscheibe auf einer Scheibe hängen dürfen, regelt DFBV 6.6.5.5 nicht. Bis zur Klärung gilt die Hälftenregel (04, Entscheidungen der neunten Runde). **Stand 31.12.2026:** Bleibt offen, siehe `13` D.
- Nachtrag aus K2: Teilt eine Einheit keine Scheibe mit einer anderen, werden ihre Scheiben wie bisher gleichmäßig gefüllt (6 Schützen: 3 und 3, nicht 4 und 2).

## K2: Scheibenplan W3 und Nachmeldungen

Stand 06.12.2026: erledigt.

- `ScheibenplanService` gibt jedem Schützen seinen `Belag` (Entfernung und Auflage aus `Auflagen.vorgabe`), Automatik und Nachmeldungen (`NUR_NEUE`) nutzen damit die Hälften aus K1.
- Umsetzen von Hand prüft vorher die Zielscheibe und bei einem Tausch auch die alte Scheibe mit `Scheibenbelegung.pruefe`. Ein Verstoß ist 400 mit Klartext, z. B. „Auf der linken Hälfte von Scheibe 1 schießt A auf die 40er, C auf den Spot. A und C brauchen dieselbe Auflage.“ Wer eine ungültige Scheibe ohne Tausch verlässt, wird nicht aufgehalten, so lassen sich alte Pläne reparieren.
- Warnungen im Plan kommen aus derselben Prüfung (statt „unterschiedlicher Entfernung oder Auflage“).
- Je Scheibe neu: `bilder` (Auflage je Hälfte oder für die ganze Scheibe mit Positionen und Zahl der Auflagen), `figuren` (Schema aus `planung/Auflagenschema`, Kreise in cm) und `hinweis` („Die rechte Hälfte ist frei.“, kein Fehler).
- `Material.auflagen`: wie viele Auflagen aufgezogen werden. Eine 60er zählt einmal je Hälfte, 122 cm und 80 cm einmal je Scheibe, alle übrigen je Schütze. W3 Schritt 4 zeigt die Spalte „Auflagen“.
- `planung/Auflagenschema` (Fachkern): Lage der Auflagen nach SpO 6.4.1.2.1 bis 6.4.1.2.3 und 6.5.1.2.1, gemischt wie WA Book 2 7.2.3. Der Baustein `shared/auflagen-schema.ts` zeichnet das als SVG, W3 zeigt es klein je Scheibe. K3 nutzt dasselbe groß und im PDF.
- Keine Migration, vorhandene Pläne bleiben gültig. Monitor-Vorlauf, Startlisten und Druck lesen nur Scheibe und Position, geprüft, unverändert.
- Tests: `AuflageUndQrTest.umsetzenPrueftDieHaelften` (Spot auf C neben 40er auf A wird abgewiesen, D rechts neben dem Spot geht, Hinweis auf freie Hälfte). `ScheibenplanControllerTest` erwartet jetzt 400 statt einer Warnung, wenn ein Schüler mit 80er auf die Scheibe der 40er soll. `ScheibenbelegungTest` um Schema und gleichmäßige Verteilung ergänzt. Oberfläche `auflagen-schema.spec.ts` (2).

Abweichung von `09`: Der Test „Spot auf B neben 40er auf A wird abgewiesen“ passt nicht zur berichtigten Nr. 56, A und B stehen in verschiedenen Hälften. Geprüft wird stattdessen C neben A.

Offen: Im Browser noch nicht angesehen, das folgt mit dem Durchklicken nach Phase K. **Stand 31.12.2026:** Erledigt nach Phase K.

## K3: Auflagenplan für die Helfer

Stand 06.12.2026: erledigt.

- Fachkern `planung/Auflagenplan`: `bedarf` zählt je Auflage die aufgezogenen Auflagen jeder Startgruppe und den Höchstwert zum Bereitlegen, `umbau` vergleicht aufeinanderfolgende Startgruppen je Scheibe und sagt in Klartext, was getauscht, abgenommen oder aufgezogen wird (z. B. „Scheibe 3: nach der 1. Startgruppe links 2 × 40er gegen 1 × 60-cm-Auflage tauschen“).
- Server `druck/AuflagenplanService` und `GET /api/turnier/{id}/auflagenplan` (nur Laptop). Je Scheibe Entfernung, Schema (`figuren`), Zeilen wie „links: 2 × 40er (A, C)“ und Umbau. Bei Feld und 3D 400 mit Hinweis, dass die Ziele im Parcours stehen.
- PDF `AUFLAGENPLAN` (`druck/AuflagenplanPdf`, A4 quer): vorne „Wie viele Auflagen werden gebraucht?“, dann je Startgruppe eine Seite mit vier Karten je Reihe (Scheibe, Entfernung, Schema 48 mm, Auflagen, Umbau danach). `pdf/PdfAuflagenschema` zeichnet das Schema als Vektor mit OpenPDF aus derselben Geometrie wie das SVG.
- Druckansicht `/druck/:id/AUFLAGENPLAN` mit demselben Aufbau und Knopf „Als PDF-Datei öffnen“ (fragt nicht nach dem Aushang, das tut nur die Ergebnisliste). Erreichbar aus W3, W4 und dem Turniertag, nicht am Tablet.
- Tests: `AuflageUndQrTest.auflagenplanMitBedarfUndPdf` (Bedarf 40er und Spot, Zeile der rechten Hälfte, Text im PDF), `ScheibenbelegungTest.bedarfZaehltAuflagenJeStartgruppe` und Umbau.

Offen: Das PDF ist nur über den Text geprüft, nicht angesehen (kein PDF-Betrachter in der Kommandozeile). Ansehen beim Durchklicken nach Phase K. **Stand 31.12.2026:** Erledigt nach Phase K.

## K4: Zettelkontrolle ohne Tablet am Laptop

Stand 06.12.2026: erledigt.

Fehlerbild nachgestellt (headless Edge über das DevTools-Protokoll, auf einer Kopie der Datenbank, Turnier „Kreismeisterschaft Kreis Krefeld“):
- Grau ist der **Dialog des Zettels** (`section.dialog.breit` in `zettel-seite.ts`), nicht eine Kachel und nicht die Ablaufleiste. Über ihm liegt der Hintergrund `div.dialog-hintergrund`. `document.elementFromPoint` auf einem Eingabefeld liefert den Hintergrund, jeder Klick schließt den Dialog.
- Ursache: Seit A2 (Commit 96b8f72) steht in `styles.css` eine zweite Regel `.dialog-hintergrund` mit `z-index: 100` für die Dialoge, die im Hintergrund liegen (Begründung, Aushang). Die älteren Dialoge stehen neben dem Hintergrund und hatten `z-index: 11`. Betroffen waren auch der Teilnehmer-Dialog in W2 und die Dialoge Match und Zettel in W7.
- Behoben: `.dialog` hat `z-index: 101`. Test `shared/dialog-ebene.spec.ts` prüft, dass jeder Dialog über jedem Hintergrund liegt. Im Browser nachgeprüft: das Feld liegt oben, ein Zettel lässt sich eintippen und speichern.
- Zweite Ursache wie in `09` beschrieben: Die Übersicht zeigte nur Blätter mit Ergebnis (hier 1 von 174), Speichern ohne Tablet wurde abgewiesen.

Umgesetzt:
- `ZettelService.uebersicht` baut die Blätter aus dem Scheibenplan, je Startgruppe, Scheibe und Durchgang. Fehlt ein Ergebnis, ist das Blatt `OFFEN`.
- `ZettelService.speichern` legt ohne Tablet das Ergebnis aus dem Zettel an (`Ergebnis.ausZettel`, Spalte `ergebnis.ohne_tablet`, V38), protokolliert als „Zettel ohne Tablet“. Mit beiden Unterschriften `AMTLICH`, sonst `ZETTEL_ERFASST`. Die Zeile meldet `ohneTablet`, die Seite zeigt „ohne Tablet erfasst“. Eingetippte Pfeile stehen in `zettel_pfeile`, das Ergebnis ist eine Summe.
- Summen am Laptop über die Eingabe („Nur Summen“) gelten ebenfalls als ohne Tablet.
- Schickt ein Tablet danach Werte, speichert `EingabeService` sie nur in `tablet_*` (`tabletNachtragen`), das Ergebnis bleibt der Zettel, die Abweichung wird gezählt.
- Gilt für alle Eingabearten, bei „Treffer nach Pfeil“ ergänzt die Gleichstandsregel die Zähler wie bisher. Mannschaften rechnen aus den Einzelergebnissen, dafür ist nichts weiter nötig.
- Der Hinweis auf „Nur Summen“ in der Fehlermeldung ist weg.
- Tests `PapierzettelTest`: `ohneTabletAlleBlaetterAusDemScheibenplan`, `zettelOhneTabletWirdAmtlich`, `zettelOhneTabletOhneUnterschriftKeinStechen`, `spaeteresTabletAendertDenZettelNicht` (287 ändert 285 nicht). `EingabeControllerTest` an das neue Verhalten angepasst.

Offen: Ein Tablet, das nach dem Zettel Pfeil für Pfeil weiter eingeben will, sieht die Summe vom Zettel und keine Pfeile. Es kann nur noch einen Vergleichswert schicken. Das ist gewollt, im Browser am Tablet aber nicht angesehen. **Stand 31.12.2026:** Seit M22 (P3) zeigt es den Zettel und ist gesperrt.

## K5: Zettelerfassung nur mit Tastatur

Stand 06.12.2026: erledigt.

- Der Zettel ist eine Tabelle mit festen Breiten: Position, Name, Klasse, Summe, die Zähler aus `zaehlerFelder`, Unterschrift. Tab und Enter springen ins nächste Feld, Umschalt+Tab zurück.
- Unterschrift als ein Zeichen (04 Nr. 57): `2` oder `J` beide, `S` nur der Schütze, `R` nur der Schreiber, `0` oder `N` keine, groß oder klein. Daneben steht, was das Zeichen bedeutet, die Legende steht einmal über der Tabelle. Leer bei einer Zeile mit Werten ist ein Fehler der Zeile („Unterschrift fehlt in der Eingabe.“), eine ganz leere Zeile bleibt weg.
- Die Checkboxen sind weg, auch bei erfassten Zetteln. Dort zeigt das Feld die gespeicherten Unterschriften als Zeichen, eine Änderung wird mit Enter gespeichert.
- Das Pfeilfeld ist nicht in der Tab-Reihenfolge (`tabindex=-1`). P im Summenfeld oder Alt+P öffnet es, Enter springt zurück in die Zeile.
- Enter im letzten Feld speichert und öffnet den nächsten offenen Zettel in Scheibenreihenfolge, am Ende wieder von vorn, der Cursor steht im ersten Feld. Ein Knopf „Zettel abtippen“ öffnet den ersten offenen Zettel ohne Maus.
- Escape schließt. Ist schon etwas eingetippt, fragt der Dialog selbst nach (zweimal Escape), ohne `confirm()`. `confirm()` bleibt nur bei „Zettel neu erfassen“ und „beanstanden“.
- Plausibilität beim Tippen über `POST /eingabe/pruefen` (Rundenvorgabe des Schützen, keine Regel in Angular). Unplausible Felder werden rot mit dem Text des Servers, der Sprung wird nicht blockiert, Speichern erst wenn alles plausibel ist.
- Reine Funktionen in `zettel-tastatur.ts`. Tests `zettel-tastatur.spec.ts` (4) und `zettel-seite.spec.ts` (4): „285 Tab 20 Tab 8 Tab 2 Enter“ für vier Zeilen speichert vier Einträge mit beiden Unterschriften, `S` und leeres Feld, Pfeilfeld nicht in der Tab-Reihenfolge, Fokus im ersten Feld des nächsten Zettels, Escape fragt nach.
- Im Browser mit echten Tastendrücken geprüft (headless Edge, Kopie der Datenbank): Einstieg mit Enter, vier Zeilen abgetippt, Enter speichert und öffnet den nächsten Zettel, P öffnet die Pfeile, Escape fragt nach, Plausibilität färbt rot („Mit 36 Pfeilen sind höchstens 360 Ringe möglich.“).
- Nebenbei behoben: Die zweite Regel `.dialog` aus A2 begrenzt auf 34rem. Der Zettel-Dialog in W5 und W7 (`dialog breit`) war deshalb zu schmal und lief seitlich über. Beide setzen jetzt `max-width: none`.

## Nach Phase K: Turnier ohne Tablets im Browser durchgeklickt

Stand 06.12.2026.

Headless Edge über das DevTools-Protokoll, eigene leere Datenbank. W1 und W2 über die API (Halle DSB, Recurve Herren 6, Compound Herren 2, Recurve Schüler A 2), ab W3 im Browser, alle Zettel nur mit echten Tastendrücken.
- W3: 4 je Scheibe, Auslosen. Scheibe 1 vier 40er, Scheibe 2 links 40er (A, C) und rechts Spot (B, D), Scheibe 3 zwei 60er (A links, B rechts). Material: 6 × 40er, 2 × 60er, 2 × Spot.
- Auflagenplan als Ansicht und als PDF angesehen (das PDF zeigt Edge über das DevTools-Protokoll, mit `--screenshot` blieb es leer). Schema, Buchstaben und Zeilen stimmen mit W3 überein.
- Zettel: Einstieg mit Enter auf „Zettel abtippen“, drei Zettel abgetippt, Enter springt jeweils zum nächsten. Danach 0 offen, 3 amtlich, Station 5 und 6 grün.
- Ergebnisliste: Drucken fragt nach dem Aushang, Ja. Die Liste ist vollständig und nicht mehr vorläufig.

Dabei gefunden und behoben:
- `pdfLink` der Druckansicht kannte AUFLAGENPLAN nicht, der Knopf „Als PDF-Datei öffnen“ fehlte (Nachtrag zu K3).
- Der Bedarf nannte „Vertikale Dreifachauflage“, die Karten „Spot“. Der Bedarf zeigt jetzt beides, z. B. „Vertikale Dreifachauflage (Spot)“, in Ansicht und PDF.
- PDF: Die Überschrift der Karte stieß an das Schema, freie Zellen am Ende einer Reihe hatten einen Rahmen.

Offen: Als Überschrift der Startgruppe steht im Auflagenplan ihr Titel, ohne eigenen Titel also der Name des Turniers. Station 4 (Drucken) bleibt grau, solange die Pflichtlisten nicht gedruckt sind, das ist gewollt. **Stand 31.12.2026:** So gewollt.

## K6: Entfernungen zur Schießleitung hin sortiert

Stand 06.12.2026. Entscheidung Nr. 60: in der Halle wählbar und vorgeschlagen (weicht vom Vorschlag in 09 ab, dort „Vorschlag aus“).

- Fundstelle: SpO 6.5.2.5 „Empfohlene Anlage des Wettkampffeldes“. Die Skizze zeigt den Stand des Schießleiters (8) am Ende der Schießlinie auf der Seite der 90-m-Scheiben, ohne Text dazu. WA Book 2 7.2.5.8 verlangt nur eine erhöhte Plattform mit freier Sicht, WA Book 3 sagt zum Aufbau des Feldes nichts. Dass die Entfernungen über alle Scheiben sortiert liegen und die Schießleitung links oder rechts stehen kann, ist als Anforderung des Anwenders gekennzeichnet (Javadoc `planung/Schiessleitung`, 04 Nr. 60).
- Fachkern `planung/Schiessleitung` (LINKS, RECHTS, KEINE): `wahl(runde)` (im Freien links oder rechts, in der Halle auch „nicht sortieren“, bei Feld, Wald und 3D nichts), `vorschlag` LINKS, `sortiere` stabil nach Entfernung, `pruefe` liefert die Warnung mit der ersten Bruchstelle, `neueNummern` für „neu sortieren“. `Scheibenplan.erstelle(..., leitung)` sortiert die Einheiten vor der Vergabe, gleiche Entfernungen behalten Klassenfolge, Hälftenregel und Vereinsregel. 8 Tests (70, 60, 50 und 30 m links und rechts, gleiche Entfernung mit zwei Auflagen weiter 2 Scheiben, zwei Startgruppen je für sich).
- `turnier.schiessleitung` (V39), null bei Parcours und älteren Turnieren, dann wird nicht sortiert (`Turnier.schiessleitung()` gibt KEINE). W1 fragt in Schritt 3 „Wo steht die Schießleitung?“, die Wahl kommt mit `/typen` (`schiessleitung` je Runde). Geht in Vorlagen mit (`Turniervorlage.schiessleitung`, Vorbelegung).
- Nachmeldungen (`NUR_NEUE`) kommen wie bisher zuerst auf eine freie Hälfte gleicher Entfernung (`Scheibenbelegung.passt` verlangt eine Entfernung je Scheibe). Muss hinten eine Scheibe angehängt werden und bricht das die Reihe, zeigt W3 die Warnung (`DurchgangPlan.sortierung`) mit dem Knopf „Scheibenplan neu sortieren“. Umsetzen von Hand ebenso, nur Warnung.
- „Neu sortieren“ (`POST /scheibenplan/startgruppe/{n}/sortieren`) vergibt die vorhandenen Scheibennummern neu, wer zusammen schießt, bleibt zusammen. Jeder geänderte Startplatz steht im Änderungsprotokoll (A2), Startnummern werden neu vergeben. Vorher fragt W3, weil gedruckte Startkarten und Zettel danach nicht mehr stimmen.
- W3, Auflagenplan (Ansicht und PDF) und Monitor-Vorlauf zeigen „◀ Schießleitung bei Scheibe 1“ links oder „Schießleitung bei der letzten Scheibe ▶“ rechts über der Scheibenreihe.
- Server-Tests `SchiessleitungTest` (4): Vorschlag und Wahl je Runde, RECHTS mit Auflagenplan, Monitor und Vorlage, Nachmeldung mit 60 m hinten erzeugt die Warnung, „neu sortieren“ stellt 70, 60, 50 her und protokolliert, Halle „nicht sortieren“.

Im Browser durchgeklickt (06.12.2026, headless Edge, eigene leere Datenbank). W1 und W2 über die API: zwei Turniere im Freien mit Recurve Herren (70 m, 6), Recurve Master (60 m, 4), Compound Herren (50 m, 5) und Blankbogen Schüler A (30 m, 3), die Schüler als erste Klasse, damit ohne Sortierung 30 m vorne läge. Ab W3 im Browser.
- W1 Schritt 3 im Freien: „Wo steht die Schießleitung?“ mit „links bei Scheibe 1“ (vorgewählt) und „rechts bei der letzten Scheibe“.
- LINKS: W3 Auslosen, 4 je Scheibe ergibt 70, 70, 60, 50, 50, 30 m. Über der Reihe links „◀ Schießleitung bei Scheibe 1, größte Entfernung“. Auflagenplan als Ansicht und als PDF zeigen dieselbe Reihe und den Hinweis.
- RECHTS: 30, 50, 50, 60, 70, 70 m, der Hinweis steht rechts. Auflagenplan ebenso.
- Nachmeldung eines Masters (60 m) bei RECHTS: „Automatisch auf freie Plätze verteilen“ hängt Scheibe 7 mit 60 m an. W3 zeigt „Scheibe 7 mit 60 m liegt neben Scheibe 6 mit 70 m …“ mit dem Knopf „Scheibenplan neu sortieren“. Danach 30, 50, 50, 60, 60, 70, 70 m ohne Warnung. Protokolliert wird erst ab dem ersten Ergebnis, das prüft der Server-Test.
- Monitor-Vorlauf zeigt „Schießleitung bei der letzten Scheibe ▶“ rechts.

Dabei gefunden und behoben: Im Monitor-Vorlauf stand die Spalte Scheibe weiß auf weiß. Die Zelle hat die Klasse `platz`, die seit C1 auch den weißen Platz-Kasten aus W3 bekam. `.monitor-vorlauf td.platz` setzt das jetzt zurück.

Offen: Im Raster von W3 und im Auflagenplan laufen die Scheiben zeilenweise. Bei RECHTS steht die letzte Scheibe deshalb nicht immer ganz rechts, der Hinweis sagt die Richtung in Worten. **Stand 31.12.2026:** Bleibt so, siehe `13` B.


# Phase L: Scheibenzahl, Finalvorauswahl, Ausschreibung und KI-Anbieter

Aufgaben und Reihenfolge in `11_Phase_L_Scheiben_Finale_Ausschreibung_KI.md`. Ausgangspunkt am 26.12.2026 auf dem Branch `phase-l`: 261 Tests im Fachkern, 82 in der Oberfläche, 176 im Server.

## L4: KI-Verbindung prüfen und reparieren (Teil 1: Diagnose)

Stand 26.12.2026. Die Ursache des Fehlers beim Anwender ist **noch nicht belegt**. Den Fehlertext hat der Anwender nicht. Deshalb wurde nach 11 L4 zuerst die Diagnose gebaut (Punkte 2, 3 und 5, dazu Mangel 6).

Nachgestellt ohne Schlüssel (am Laptop des Anwenders, im selben Netz wie beim Fehler):
- `curl.exe -i https://api.anthropic.com/v1/models` gibt `401 Unauthorized`.
- Java 21.0.12 aus dem PATH (wie `start.cmd`) und das Java des Installationspakets geben mit demselben `HttpClient` wie Apollon `HTTP 401`, „x-api-key header is required“.
- Damit sind Internet, Namensauflösung und Zertifikate für Java in diesem Netz in Ordnung. Ein Proxy ist nicht eingetragen.

Verbleibende Ursachen nach der Dokumentation von Anthropic (gelesen am 26.12.2026, platform.claude.com/docs/en/api/errors und .../structured-outputs/schema-rules):
- Schlüssel, fehlendes Guthaben (402, bisher als „hat nicht geantwortet“ gemeldet) oder ein selbst gesetztes Ausgabenlimit (400, bisher „kann dieses Dokument nicht lesen“).
- Mangel 8: Die Doku verlangt für ein Feld mit `enum` und `null` ausdrücklich `anyOf` mit einem eigenen Zweig `{"type": "null"}`. Apollon schickt `type: ["string","null"]` mit `enum`. Betroffen sind Meldung (Geschlecht), Ausschreibung (Regelwerk, Ebene) und jede `KiTabelle` mit Auswahlwerten. Ob die API das mit 400 ablehnt, ist nicht belegt.
- Der Status (`/v1/models/{modell}`) prüft die eigentliche Anfrage nicht. „Die KI ist bereit“ konnte also erscheinen, obwohl jede Auswertung scheitert.

Gebaut:
- `ki/KiFehlerart` trennt kein Netz, Name nicht gefunden, Proxy, Zertifikat, Zeitlimit, Schlüssel (401), Berechtigung (403), Guthaben (402), Ausgabengrenze (429 mit `enforced_spend_limit_reached`, ohne zweiten Versuch), abgelehnt (400), Modell (404), zu groß (413) und überlastet (429, 5xx, 529). Netzfehler werden über die ganze Kette der Ursachen zugeordnet (`SSLException` und `GeneralSecurityException` sind Zertifikat). `KiFehler.art()` trägt die Ursache.
- Log (Punkt 3): `KI-Fehler <Art> beim <Lesen|Status|Verbindungstest>: HTTP <Code> <Typ> (<Fehlercode>): <Meldung des Anbieters>`, bei Netzfehlern der Weg (direkt, Proxy der Einstellungen oder des Rechners) und die Kette der Ausnahmen. Alles, was wie ein Schlüssel aussieht (`sk-…`), wird entfernt. Dokumentinhalt kommt nie ins Log.
- „Verbindung testen“ (Punkt 5, `POST /api/ki/test`, nur Laptop): Adresse erreichbar (ohne Schlüssel, jede Antwort der API reicht), Schlüssel gültig (`/v1/models`), Modell vorhanden, kleine Testfrage. Die Testfrage ist dieselbe Anfrage wie eine echte Auswertung (`anfrage`, `output_config.format`, Ausweichen) mit einem Schema aus `KiTabelle` samt Auswahlfeld mit `null`, also genau der Form aus Mangel 8. Bei einem Fehler zeigt der Schritt Code und Meldung des Anbieters. Nach dem ersten Fehler sind die übrigen Schritte ausgelassen. Der Test umgeht den gemerkten Status und setzt ihn zurück.
- Mangel 6: „Speichern und prüfen“ fragt `/api/ki/status?neu=true`.
- Oberfläche: Knopf „Verbindung testen“ in den Einstellungen mit Ergebnis je Schritt und dem Hinweis auf die Kosten (weniger als ein Cent). An ausgegrauten KI-Knöpfen stand bisher „Braucht Internet“ auch dann, wenn der Status noch lud oder die Abfrage selbst scheiterte. Jetzt „Die KI wird noch geprüft“, „Apollon kann den Zustand der KI gerade nicht abfragen“ oder der Grund vom Server.
- Tests `KiVerbindungTest` (8): je eigene Meldung für 400, 401, 402, 403, 404, 413, 429, Ausgabengrenze und 529, Abbruch und Zeitlimit, Zuordnung der Ausnahmen, HTTPS-Server mit eigenem Zertifikat (mit keytool erzeugt) ergibt die Zertifikatsmeldung, Log ohne Schlüssel und Dokument, Verbindungstest bestanden und mit Fehler je Schritt, Test und `neu` umgehen den gemerkten Status. Tablet bekommt 403 auf `/api/ki/test`.

## L4: KI-Verbindung (Teil 2: Workspace, Zertifikate, Schemata)

Stand 26.12.2026, nach der Erweiterung von 11 L4 (Mangel 9, Punkte 7 und 8). Der Fehlertext des Anwenders steht weiter aus, die Ursache ist **nicht belegt**.

Geprüft ohne Schlüssel:
- Mangel 9 (Workspace): Laut Doku (platform.claude.com/docs/en/manage-claude/api-keys, „Select a workspace“, gelesen am 26.12.2026) braucht ein Schlüssel mit Scope „Organisation“ bei jeder Anfrage an die Claude API den Header `anthropic-workspace-id`, ein Schlüssel für einen Workspace nicht. Apollon schickte ihn nie. Dann scheitert schon der Status, vermutlich mit 400 und dem alten Text „kann dieses Dokument nicht lesen“. Den genauen Fehlertext der API nennt die Doku nicht (auch nicht unter api/errors, api/overview, manage-claude/workspaces), er ist nicht geraten. Ob der Schlüssel des Anwenders so einer ist, lässt sich ohne ihn nicht prüfen. Weiter der naheliegendste Verdacht.
- Mangel 7 (Zertifikate): Java 21.0.12 des Rechners und das Java des Installationspakets haben denselben Speicher (111 Einträge). Windows-ROOT hat 68, davon 22 nicht in Java (Microsoft, Logitech, Battle.net, ältere Stammzertifikate), kein Virenscanner und kein Proxy. Beide Java erreichen die API mit 401. Auf diesem Laptop ist es nicht die Ursache.
- Punkt 8: `start.cmd` und das installierte Programm nutzen dieselbe Datenbank und dieselben Einstellungen, beide haben ein Konsolenfenster für das Log (`--win-console`). Das installierte setzt zusätzlich `-Dfile.encoding=UTF-8` (bei Java 21 ohnehin Vorgabe), den Proxy des Rechners setzt `ApollonApplication` für beide.
- Am laufenden Programm geprüft (26.12.2026, eigener Datenordner, ohne Schlüssel): Das neue JAR mit dem Java aus dem PATH und mit dem Java des Installationspakets antwortet auf „Verbindung testen“ gleich, Adresse erreichbar, Schlüssel fehlt. Das Installationspaket selbst enthält noch das alte JAR und wird in L7 neu gebaut.

Gebaut:
- Punkt 7: Feld „Workspace-ID“ in den Einstellungen (`ki_einstellung.workspace`, V40, Muster `wrkspc_…`). Ist es gefüllt, geht `anthropic-workspace-id` bei jeder Anfrage mit Schlüssel mit (Status, Modellliste, Nachricht), sonst nicht. Fehlerart `WORKSPACE`, wenn kein Workspace eingetragen ist und die API mit 400, 401 oder 403 antwortet und ihre Meldung den Workspace nennt (ein Ausgabenlimit eines Workspace bleibt „abgelehnt“). Die Meldung nennt als Ausweg die Workspace-ID oder einen Schlüssel für einen einzelnen Workspace. Scheitert Schritt 2 des Verbindungstests sonst mit 400, 401 oder 403 ohne Workspace, steht der Hinweis auf die Workspace-ID darunter.
- Punkt 4: `ki/KiZertifikate` nimmt unter Windows zusätzlich `Windows-ROOT`. Eine Kette gilt, wenn einer der Speicher sie vollständig bestätigt. Die erweiterten Prüfmethoden werden weitergereicht, der Rechnername wird also weiter geprüft. Die Prüfung wird nie abgeschaltet.
- Punkt 6: Felder mit Auswahl sind jetzt `anyOf` aus `{type, enum}` und `{type: null}` ohne `type` daneben (`KiTabelle.auswahlOderNull`, auch für Regelwerk und Ebene der Ausschreibung). `Schemapruefung` kennt `anyOf`.
- Tests: `KiVerbindungTest` jetzt 11 (zweiter Speicher macht die Verbindung möglich, über 127.0.0.1 statt localhost wird trotzdem abgelehnt, nur Java lehnt ab, Workspace-Header mit und ohne Eintrag, fehlender Workspace mit eigener Meldung und als Hinweis), `SchemapruefungTest` 2 (Auswahl oder null, Form der Meldung), `KiEinstellungTest` mit Workspace speichern, leeren und ablehnen.

Offen in L4: Ursache mit „Verbindung testen“ beim Anwender belegen. **Stand 31.12.2026:** Siehe `13` A.

## L5: Mehrere KI-Anbieter (26. und 27.12.2026)

Schritt 1, gemeinsame Schicht: `HttpKiDienst` ersetzt `ClaudeKiDienst` und hält Netz, Proxy, Zertifikate, Wiederholung bei Überlastung, Log, Status, Modellliste und Verbindungstest. Was je Anbieter anders ist (Anfrage bauen, Antwort lesen, Modelle, Fehler zuordnen, Grenzen), steht in `KiAnbieter`, heute `AnthropicAnbieter`. Claude verhält sich wie vorher, alle KI-Tests liefen unverändert.

Schritt 2, Migration und Einstellungen:

- Nr. 61 bis 65 und L5 Punkt 11 mit dem Anwender entschieden (04). Punkt 11: Die Sicherung lässt die Schlüssel weg.
- V42 (Java-Migration): Tabelle `ki_zugang` je Anbieter mit Modell, Adresse und Workspace, `ki_einstellung` mit gewähltem Anbieter und Proxy. Ein vorhandener Schlüssel wird als Anthropic übernommen und steht danach in `<daten>/ki-schluessel.properties` (`KiSchluesselablage`, erst `.teil`, dann umbenennen). Die Spalten mit Schlüssel fallen weg.
- Zurückspielen: Der Schlüssel des Laptops bleibt, weil er nicht in der Datenbank steht. Hebt die Prüfung eine alte Sicherung an, löscht sie die Schlüsseldatei aus dem Prüfordner. Die alte Übernahme `kiSchluesselBehalten` ist weg.
- Nicht behebbar ohne Kompaktieren: Alte Seiten der Datenbankdatei können den früheren Schlüssel noch enthalten, bis H2 sie überschreibt. Wer sicher gehen will, legt beim Anbieter einen neuen Schlüssel an.
- Einstellungen: Anbieter als Kacheln, je Anbieter eigener Schlüssel, Link zur Schlüsselseite, Modell als freies Feld mit Liste vom Anbieter (`GET /api/ki/modelle`), Adresse bei „Andere“ (nur https, http nur auf diesem Rechner), Workspace nur bei Anthropic, Proxy für alle. Speichern wählt den Anbieter, Wechseln löscht keinen Schlüssel.
- Modellnamen nur als Vorschlag in `application.yml` (`apollon.ki.vorschlag.*`, geprüft am 26.12.2026).
- Zustimmung: Frage und Fehlertext nennen den eingestellten Anbieter, bei einem Modell auf diesem Rechner „bleibt auf diesem Rechner“. Die Oberfläche fragt den Status vor der Frage neu ab und schickt `anbieter` mit. Ist inzwischen ein anderer eingestellt oder fehlt die Angabe, lehnt der Server ab und nichts geht hinaus.
- Tests: `KiZugangMigrationTest` (3), `KiEinstellungTest` (neu `mehrereAnbieter`), `KiAnwendungTest` (Zustimmung für einen anderen oder keinen Anbieter), `SicherungTest` (Sicherung ohne Schlüssel, Schlüssel des Laptops bleibt), `ki.spec.ts`.
- Am gebauten JAR mit einer alten Testdatenbank (V40) geprüft: V41 und V42 laufen, der eingetragene Probeschlüssel steht nur in der Datei, nicht in der Sicherung und nicht im Log.
- OpenAI, Gemini und „Andere“ meldeten bis Schritt 3 und 4 „Dieser Anbieter ist noch nicht verfügbar“.

Schritt 3, OpenAI und Gemini (27.12.2026):

- `OpenAiAnbieter`: Responses API (`POST /v1/responses`, Bearer), PDF als `input_file` mit Data-URL, Fotos als `input_image`, Text als `input_text`, Struktur über `text.format` mit `json_schema` und `strict`. Antwort aus `output[]`, Ablehnung als `refusal`, `status: incomplete` heißt abgeschnitten. `store: false`. Fehler: 429 trennt Guthaben (`insufficient_quota`, `credit_balance_exhausted`), Ausgabengrenze (`*_spend_limit_exceeded`) und Ratenlimit.
- `GeminiAnbieter`: `generateContent` unter `/v1beta/models/{modell}`, Schlüssel nur im Header `x-goog-api-key`, nie in der Adresse. PDF und Fotos als `inlineData`, Struktur über `responseMimeType` und `responseJsonSchema`. Ablehnung über `promptFeedback.blockReason` oder `finishReason`. Ein falscher Schlüssel kommt als 400, 401 oder 403 mit „API key not valid“. Die Modellliste zeigt nur Modelle mit `generateContent`, ohne „models/“.
- Quellen und Datum stehen im Javadoc beider Klassen.
- `Schemaform.streng` bringt das Zielschema in die strenge Form für OpenAI (alle Felder Pflicht, was vorher frei war, darf null sein, auch in Aufzählungen). Gemini bekommt das Schema unverändert. Jede Antwort prüft `Schemapruefung` weiter gegen das Original.
- Grenzen je Anbieter (Punkt 10): Anthropic 20 MB je PDF und 5 MB je Foto, OpenAI 32 MB und 20 MB, Gemini 14 MB (20 MB je Anfrage inline, Base64 macht ein Drittel mehr). `Dokument` prüft nur noch die Obergrenze von 50 MB, die genaue Grenze prüft der Dienst vor dem Senden.
- „Auf diesem Rechner“ gilt nur für „Andere“. OpenAI bleibt OpenAI, auch wenn die Adresse im Test auf localhost zeigt.
- Tests: `AnbieterFake` spricht alle drei Schnittstellen auf localhost. `KiAnbieterTest` (11: je Anbieter gute Antwort, Ablehnung, falsches Schema, falscher Schlüssel, Verbindungstest, Modellliste, Anfrageform bei OpenAI und Gemini, Grenzen, Fehlerzuordnung, strenges Schema). `KiAnbieterAnwendungTest` (4: Limitzahlen, Rekorde, Meldung und Ausschreibung mit jedem Anbieter durch den echten Server, nach einem Wechsel ohne neue Zustimmung geht nichts hinaus).
- Nicht mit echten Schlüsseln geprüft. Den Test mit Schlüssel macht der Anwender in der Oberfläche.

Schritt 4, „Andere“ mit eigener Adresse (27.12.2026):

- `AndereAnbieter`: Schnittstelle wie OpenAI Chat Completions (`POST {adresse}/chat/completions`), die Adresse trägt den Pfad mit (`http://localhost:11434/v1`). Schlüssel freiwillig, dann als Bearer. Struktur über `response_format` mit `json_schema` in strenger Form. Lehnt der Anbieter das ab (400 oder 422 mit „response_format“ oder „schema“ in der Meldung), fragt Apollon ein zweites Mal mit dem Schema im Text, geprüft wird dann allein mit `Schemapruefung`. Ein Codeblock um das JSON stört nicht.
- PDF liest Apollon vorher mit OpenPDF aus und schickt nur den Text (Punkt 8). Ohne Text (Scan) kommt „Bitte als Foto einlesen oder von Hand eingeben“ und nichts geht hinaus. Fotos gehen als `image_url`, das kann nicht jedes Modell.
- Nicht jeder dieser Anbieter kennt `/models/{id}`. Ob das Modell da ist, prüft Apollon an der Liste `/models`, eine leere Liste zählt nicht.
- Auf diesem Rechner (Punkt 7): nur bei „Andere“, http erlaubt, nie über einen Proxy. Fehlermeldungen sprechen dann nicht vom Internet, sondern fragen, ob Ollama oder LM Studio läuft. Die Zustimmungsfrage sagt „bleibt auf diesem Rechner“.
- Tests: `KiAnbieterTest` (15, „Andere“ in allen Prüfungen je Anbieter, dazu PDF als Text, Scan, zweiter Versuch ohne Struktur, Foto, unbekanntes Modell, ohne Schlüssel auf diesem Rechner, Programm läuft nicht), `KiAnbieterAnwendungTest` (alle vier Anwendungsfälle auch mit „Andere“).
- Am gebauten JAR geprüft: „Andere“ mit `http://localhost:11999/v1` ohne laufendes Modell, Verbindungstest und Status nennen Ollama und LM Studio, nicht das Internet.
- Nicht geprüft: ein echtes Modell unter Ollama, LM Studio oder Mistral (keins auf diesem Rechner).

## L6: Beschreibung der KI abgeglichen (27.12.2026)

- `docs/12_KI_Anbindung.md` auf den gebauten Stand gebracht: alle vier Anbieter, Kacheln, Felder und Knöpfe mit ihren genauen Namen, Verbindungstest mit den vier Fragen, alle Meldungen aus `KiFehlerart` und den Anbietern mit Abhilfe, Grenzen je Anbieter, Zustimmungsfrage, Schlüssel in `ki-schluessel.properties` statt in Datenbank und Sicherung. Keine Kennzeichnung „geplant“ mehr. Teil 2 mit Klassen, Endpunkten, Einstellungen und Vergleich der Anbieter.
- Offline in der Oberfläche: Das Web-Modul kopiert die Datei beim Bau nach `static/anleitung` (maven-resources-plugin, keine neue Bibliothek), die Seite `/anleitung/ki` zeigt Teil 1 mit einer eigenen kleinen Markdown-Darstellung (`shared/markdown.ts`). Link „Anleitung öffnen“ auf der Seite Einstellungen.
- Tests: `markdown.spec.ts` (3), `KiEinstellungTest.anleitungLiegtImProgramm`.
- Nicht im Browser durchgeklickt (kein steuerbarer Browser in dieser Sitzung).

## L2: Vorauswahl der Finalklassen (27.12.2026)

- Regel (Vorgabe des Anwenders, keine Regel einer Sportordnung, so im Javadoc): Mit Finale haben nur Recurve und Compound der Erwachsenen ein Finale, Herren höchstens 16, Damen höchstens 8. Alle anderen Klassen stehen auf „kein Finale“ und lassen sich je Klasse einschalten.
- Fachkern: `Regelwerksdefinition.finalgroesseVorschlag(Runde, Klassenkennung)`, welche Klassen dazugehören, sagt `finalVorauswahl` je Regelwerk (DSB `HERREN`, WA und DBSV `ALLGEMEIN`, Bögen `RECURVE`/`COMPOUND` bzw. `RC`/`CU`). IFAA hat kein Finale. Passt die Größe nicht (WA Feld und 3D nur 16 und 24), gilt die kleinste erlaubte, also 16 auch für die Damen. DBSV Parcours (Finale über alle Bogenklassen) bleibt beim Vorschlag der Runde.
- Server: `KlassenVorschlag.finalgroesse` je Klasse in `/klassenauswahl`, `Turnier.finalVorschlag(kennung)` beim Anlegen ohne Klassen oder ohne Größe, `KiLesen.ausschreibung` setzt die Größe je Klasse.
- Oberfläche: `klassenSetzen` nimmt die Größe je Klasse vom Server. Fehler behoben (Punkt 6): Eine Vorlagenklasse mit 0 bekam bisher den Standard. Jetzt bleibt die 0, wenn die Vorlage ein Finale hatte (`vorgabeMitFinale`). Hatte sie keines, gilt die Vorauswahl. Schritt 5 zeigt oben, welche Klassen ein Finale haben, mit „Vorauswahl wiederherstellen“ und „Alle Klassen mit Finale“. Die Beschriftung „höchstens n“ bleibt, die Größe ist weiter eine Obergrenze (`Finaltabelle.effektiv`).
- Mannschafts- und Mixed-Finale hängen nicht am Einzelfinale: `TeamfinaleControllerTest` legt beide Klassen mit Größe 0 an und schießt das Mannschaftsfinale trotzdem (Punkt 8).
- Tests: Der Test zu Punkt 6 schlug vor der Änderung fehl (16 statt 0). `FinalVorauswahlTest` (5: DSB Halle und Freiluft, WA und DBSV Scheibe genau vier Klassen, WA Feld 16, DBSV Parcours unverändert, ohne Finale 0), `TurnierWizardControllerTest` (Vorauswahl in der Auswahl, Anlegen ohne Klassen, Schüler A von Hand auf 8), `KiAnwendungTest.ausschreibungMitFinaleNimmtDieVorauswahl`, `entwurf.spec.ts` (4). `WaTurnierTest` gibt 104 jetzt selbst an, `legtMeisterschaftMitAllenSchrittenAn` erwartet für Compound Damen ohne Angabe 8.
- Am gebauten JAR mit eigenem Datenordner geprüft (`/klassenauswahl`): DSB Halle und Freiluft, WA 72 m je vier Klassen mit 16 und 8, WA Feld vier Klassen mit 16, DBSV Feld alle 128 Klassen mit dem Vorschlag der Runde. Nicht im Browser durchgeklickt (kein steuerbarer Browser in dieser Sitzung), die Knöpfe stehen im gebauten Bundle.

## L1: Scheibenzahl in W1 und Plätze je Klasse (27.12.2026)

Antworten des Anwenders: Nr. 61 eine Scheibenzahl für das ganze Turnier, Nr. 62 wie vorgeschlagen, Nr. 63 auch Vereinsturniere verteilen die Plätze auf Klassen, Mindestzahl einstellbar (Vorschlag 3), Nr. 64 W2 warnt und sperrt nicht. Die Antworten standen durch einen Fehler beim Eintragen in der Überschrift von `04_Offene_Fragen.md`, sie sind jetzt in der Tabelle.

- Schritt 1: `domain/meldung/Platzverteilung` (Plätze je Startgruppe, Vorschlag nach Gewicht mit größten Resten über `Limitrechner.scheibenVorschlag`, feste Startgruppen bekommen höchstens die Plätze ihrer Startgruppe, Stand mit Warnung, volle Klasse, Mindestzahl). V43: `turnier.scheiben`, `schuetzen_je_scheibe`, `plaetze_je_klasse`, `mindestzahl_klasse`, `klasse.plaetze`. Kein `durchgang.scheiben`, weil die Zahl für das ganze Turnier gilt (Nr. 61).
- Schritt 2: W1 Schritt 3 fragt zuerst nach Scheiben (Wort vom Server, „Ziele“ bei Feld und 3D) und Schützen je Scheibe und zeigt die Plätze. Schritt 5 fragt „Sollen die Plätze auf die Klassen verteilt werden?“, zeigt „Verteilt x von y Plätzen“ mit Warnung, Plätze je Klasse, „Vorschlag nach dem Vorjahr wiederherstellen“ und „Gleichmäßig verteilen“, dazu die Mindestzahl. Aus einer Vorlage mit Meldungen werden die Plätze beim Laden der Klassen verteilt. Vorlagen tragen `plaetze` (Platzplanung) und je Klasse `plaetze` und `meldungen`, alte Vorlagen ohne die Felder bleiben lesbar. Die gelesene Ausschreibung schlägt Scheiben und Plätze vor, wenn sie dort stehen (freiwillige Felder im Schema).
- Schritt 3: W2 zeigt je Klasse „gemeldet von Plätzen“ und gesamt, Warnung bei voller Klasse und unter der Mindestzahl. Limitrechner (W3) nimmt ohne eigene Eingabe Scheiben mal Startgruppen und Schützen je Scheibe aus W1 und sagt das, gespeichert wird erst mit einer Änderung, bestätigte Limits bleiben. Beschriftung jetzt „über alle Startgruppen zusammen“. Scheibenplan warnt, wenn mehr Scheiben gebraucht werden als in W1 angegeben.
- Tests: `PlatzverteilungTest` (6, auch 160, 120, 16 von 160, 15 Scheiben und 40 Klassen ergeben genau 60, feste Startgruppe), `TurnierWizardControllerTest` (Platzrechnung, Höchstzahl, Ziele bei Feld, altes Turnier ohne Angaben), `VorlageTest.scheibenUndPlaetzeInDerVorlage`, `KiAnwendungTest` (Scheiben und Plätze aus der Ausschreibung), `PlaetzeTest` (3: W2 mit voller Klasse ohne Sperre, Mindestzahl, Limitrechner übernimmt 40 Scheiben, Scheibenplan warnt, altes Turnier wie bisher), `entwurf.spec.ts` (2).
- Am gebauten JAR mit eigenem Datenordner über die API durchgespielt: Bezirksmeisterschaft Halle, 20 Scheiben, 2 Startgruppen. 160 Plätze, gleichmäßig auf 3 Klassen 53, 54, 53, angelegt mit Finale nach L2, W2 „1 von 54“ mit Hinweis Mindestzahl, Limitrechner 40 Scheiben aus Station 1, Scheibenplan ohne Warnung. Nicht im Browser durchgeklickt (kein steuerbarer Browser in dieser Sitzung), die neuen Texte stehen im gebauten Bundle.
- Offen: Schützen einer Klasse unter der Mindestzahl automatisch in die nächsthöhere Klasse setzen. Das gibt es bisher nur beim DBSV (Klasseneröffnung in W3). Für die anderen Regelwerke fragt W2, umgesetzt wird von Hand. Der Limitrechner rechnet weiter mit Scheiben je Klasse, die Plätze je Klasse aus W1 nutzt er noch nicht als Vorschlag. **Stand 31.12.2026:** Beides erledigt am 27.12.2026, siehe „Reste nach M24“.

## L3: Ausschreibung herunterladen (27.12.2026)

- Seite `/turnier/:id/ausschreibung` (nur Laptop), erreichbar aus der Übersicht des Turniers und aus W4. Jedes Feld speichert beim Verlassen, die Vorschau kommt vom Server. Fehlende Pflichtangaben stehen als „noch offen“ im Text und als Warnung auf der Seite.
- Server: Paket `ausschreibung`, Tabelle `ausschreibung` (V44, eine Zeile je Turnier, wird mit dem Turnier gelöscht). Text- und Word-Datei schreiben dieselben Abschnitte aus dem Fachkern. Vorlagen tragen die Angaben ohne Meldeschluss.
- Tests: `AusschreibungTest` im Server (5: vollständig in .txt und .docx mit gleichen Abschnitten, „noch offen“, keine Schützen im Text, Vorlage und Löschen, Tablet 403).
- Im Browser durchgeklickt: W1 mit 10 Scheiben und Finale, Ausschreibung ausgefüllt, .txt geladen, 40 Schützen in W2 mit überfüllten Klassen, Limitrechner übernimmt 10 Scheiben und 4 je Scheibe aus W1.
- Eine Kopie der echten Datenbank (Stand V39, vier Turniere) lief ohne Fehler auf V44 hoch, alle Stationen der alten Turniere antworten.

# Phase M (`docs/14_Phase_M_Offene_Punkte_Anweisungen.md`)

## M0: Vorbereitung und Aufräumen (26.12.2026)

- `14` steht in der Pflichtlektüre in `CLAUDE.md`, die Arbeitsregeln (nach jeder Aufgabe bauen, durchklicken, committen, nachziehen, nie an der echten Datenbank testen) unter „Regeln für die Arbeit“.
- Fragen Nr. 66 bis 70 als offen in `04_Offene_Fragen.md`.
- Veraltete Einträge nachgezogen: in `04` Nr. 15 (Mannschafts- und Mixed-Finale) und Nr. 27 (Apache POI) erledigt, Nr. 3, 4, 6, 10, 13 und 16 mit Verweis auf die Aufgabe aus Phase M. In der README Stand der Dokumente, Flyway V40, 188 Server-Tests, Phase E erledigt, Hinweis auf eingecheckte `target/`-Ordner berichtigt (seit 2cea615 ignoriert).
- Kein Code geändert.

## M1: Sicherung zurückspielen (26.12.2026)

Ablauf mit dem Anwender abgestimmt, Neustart nach seiner Antwort im selben Programm statt Beenden.

- Seite `/sicherung` (Startseite, Stammdaten), auch ohne Turnier. Herunterladen (`GET /api/sicherung`), Datei wählen, prüfen (`POST /api/sicherung/pruefen`), Inhalt zeigen (Stand, Turniere mit Datum, Teilnehmern und Stand, Zahl der Schützen), ausdrücklich bestätigen (`POST /api/sicherung/zurueckspielen`). Die Seite sagt deutlich, dass immer alles ersetzt wird. Der Knopf in Station 8 bleibt.
- Prüfen (`sicherung/ZurueckspielService`): Auspacken in `<daten>/zurueckspielen/<Kennung>` (`Sicherungsdatei.auspacken`), angenommen wird nur genau ein Eintrag `apollon.mv.db`, Namen mit Pfadteilen werden abgelehnt, nicht bereinigt, höchstens 2 GB. Öffnen als eigene Datenbank, Trigger und eigene Funktionen werden abgelehnt (Apollon legt beides nie an), Flyway hebt an, eine Migration aus der Zukunft lehnt ab („Bitte zuerst Apollon aktualisieren“). Fehler löschen den Prüfordner, die laufende Datenbank bleibt unberührt.
- Zurückspielen: Enthält die Sicherung keinen Schlüssel für die KI, wird der des Laptops in die geprüfte Kopie übernommen (Punkt 6). Dann `sicherungen/apollon-vor-zurueckspielen-<Zeit>.zip`, dann Vormerkung (`Tausch.vormerken`, vorläufig schreiben und umbenennen), dann Neustart.
- Tausch (`sicherung/Tausch`, `TauschBeimStart`): läuft bei jedem Start nach dem Lesen der Einstellungen und vor dem Öffnen der Datenbank. Alte Datei zu `apollon.mv.db.alt-<Zeit>`, geprüfte an ihren Platz, erst dann fällt die Vormerkung weg. Ein halber Tausch wird beim nächsten Start fertig gemacht, nie entsteht eine leere Datenbank. Startet Apollon mit der getauschten Datei nicht, kommt der vorige Stand zurück (`Tausch.rueckgaengig`).
- Neustart (`ApollonApplication.neuStarten`): Kern schließen, mit denselben Argumenten neu starten, ohne den Browser noch einmal zu öffnen. Fenster, Konsole und Port bleiben. In Tests (Start nicht über `main`) bleibt es bei der Vormerkung. Die Seite fragt `/api/sicherung/status`, bis der Tausch gemeldet ist.
- Grenze für Uploads auf 500 MB (die Datenbank hat heute 5 MB, gezippt mit zwei kleinen Turnieren 21 MB unkomprimiert). Die KI prüft ihre Dokumente weiter selbst.
- Tests: `TauschTest` (7, auch Stromausfall nach der ersten Umbenennung und vor dem Löschen der Vormerkung), `SicherungTest` (6: sichern, ändern, zurückspielen mit Tausch an einer Kopie, fremdes, beschädigtes und abgeschnittenes ZIP, `../` und Unterordner im ZIP, altes Schema V30 angehoben, V999 abgelehnt, Tablet 403), `sicherung-logik.spec.ts` (5).
- Durchlauf am gebauten JAR (26.12.2026), mit dem Java aus dem PATH und dem des Installationspakets: Laptop A mit zwei Turnieren gesichert, auf Laptop B mit leerem Datenordner zurückgespielt. B startet selbst neu, danach sind beide Turniere mit ihren Teilnehmern da, `apollon.mv.db.alt-…` und `sicherungen/apollon-vor-zurueckspielen-….zip` liegen im Datenordner.
- Nicht im Browser durchgeklickt (kein steuerbarer Browser in dieser Sitzung). Die Seite nutzt nur die geprüften Endpunkte.
- Offen: Die Liste der automatischen Sicherungen mit „zurückspielen“ kommt mit M2. **Stand 31.12.2026:** Erledigt mit M2.

## M2: Automatische Sicherung (26.12.2026)

Nr. 66 beantwortet: alle 5 Minuten, wenn sich etwas geändert hat, sonst wie der Vorschlag.

- `sicherung/AutoSicherung` mit `@Scheduled` (`apollon.sicherung.abstand-ms`, Vorgabe 300000), gleicher Weg wie die Sicherung von Hand (`Sicherungsdatei.schreibe`: erst `.teil`, dann umbenennen). Dateien `sicherungen/apollon-auto-<Zeit>.zip`. Beim Beenden (`ContextClosedEvent`) wird gesichert, wenn sich etwas geändert hat. Verlass ist auf die regelmäßige.
- Geändert heißt: seit der letzten Sicherung kam mindestens eine erfolgreiche Anfrage mit POST, PUT, PATCH oder DELETE unter `/api/` (`Aenderungszaehler`, ohne `/api/sicherung`). Lesen zählt nicht.
- Aufbewahrung (`Aufbewahrung`): die letzten 20 und je Tag die letzte für 30 Tage, die neueste bleibt immer. Gilt nur für `apollon-auto-*`, nicht für `apollon-vor-zurueckspielen-*`.
- Zweiter Ordner (`sicherung_einstellung`, V41) auf der Seite `/sicherung`. Er muss ein absoluter Pfad außerhalb des Datenordners sein. Kopie erst als `.teil`, dann umbenennen, Aufbewahrung dort ebenso. Fehlt er (Stick abgezogen), klappt die Hauptsicherung trotzdem, und es gibt einen Hinweis.
- Hinweis bei Fehlern auf der Startseite und in Station 5 (`shared/sicherung-hinweis.ts`, `GET /api/sicherung/hinweis`). Die Eingabe läuft weiter.
- Seite `/sicherung`: Liste der automatischen Sicherungen mit Stand und Größe, „Diese zurückspielen“ prüft sie wie eine hochgeladene (`POST /api/sicherung/automatisch/{name}/pruefen`, nur Namen nach Muster, nie Pfade).
- Mit Datenbank im Speicher (die meisten Server-Tests) ist die automatische Sicherung aus, damit kein Test in den echten Datenordner schreibt.
- Messung (Punkt 7, `SicherungMessungTest`, nur mit `-Dmessung=true`): 200 Teilnehmer, 2 Durchgänge zu 36 Pfeilen mit Tablet- und Zettelpfeilen. Datenbank 36 MB, Sicherung 2,5 MB, Dauer je Sicherung 0,41 bis 0,48 s. Schreiben eines Ergebnisses ohne Sicherung Median 0,2 ms, höchstens 5,2 ms, während laufender Sicherungen Median 0,2 ms, höchstens 0,4 ms. Die Eingabe wartet also nicht spürbar.
- Tests: `AufbewahrungTest` (3), `AutoSicherungTest` (2: ohne Änderung keine Datei, fehlender zweiter Ordner gibt Hinweis und die Hauptsicherung klappt, Kopie auf dem wieder eingesteckten Stick, Liste und Prüfen aus der Liste, ungültige Ordner).
- Am gebauten JAR geprüft (Abstand 5 s, eigener Datenordner): ohne Änderung keine Datei, nach dem Anlegen eines Turniers eine Sicherung, Liste mit Größe.
- Nicht im Browser durchgeklickt (kein steuerbarer Browser in dieser Sitzung). Nicht geprüft: Sicherung beim Schließen des Fensters (das harte Beenden im Test löst sie nicht aus).

## M3: Turnier nachträglich ändern (27.12.2026)

- Regeln in `domain/ablauf/Aenderbarkeit` (4 Tests): je Angabe erlaubt oder der Grund als Satz. Server in `turnier/TurnierAenderungService`, API `GET /api/turnier/{id}/einstellungen`, `POST .../vorschau`, `PUT`. Die Oberfläche schickt immer den ganzen gewünschten Stand (gleiche Form wie beim Anlegen, dazu `version`), der Server vergleicht und prüft nur, was abweicht. Die Vorschau geht denselben Weg und verwirft am Ende alles.
- Oberfläche: W1 unter `/turnier/:id/einstellungen`, Einstieg in Station 1 über „Einstellungen ändern“. Oben wählt man direkt den Schritt. Gesperrtes ist ausgegraut und nennt den Grund. Schritt 8 zeigt, was sich ändert, wer durch ein neues Datum die Klasse wechselt und was neu gedruckt werden muss. Der gemerkte Entwurf für ein neues Turnier bleibt unberührt.
- Startgruppen und Klassennummern bleiben, neue kommen hinten dazu (höchste Nummer plus 1). Vorhandene Startplätze bleiben.
- Festlegungen über die Tabelle in `14` hinaus: Nur die letzte Startgruppe lässt sich entfernen. Eine Klasse mit Mannschaften lässt sich nicht entfernen. „Klassen des folgenden Sportjahres“ gilt wie das Datum. Klassen mit Teilnehmern wechseln die Startgruppe nur bis zum ersten Ergebnis, die Schützen gehen mit und verlieren den Startplatz. „Beginn des Finales“ heißt: Finalmatches sind erstellt, je Klasse geprüft.
- Neues Datum: Wer in seiner vorgeschlagenen Klasse war, wechselt in die neue vorgeschlagene. Wer von Hand anders gesetzt war, bleibt, passt das Alter nicht, gibt es einen Hinweis. Wer in einer festen Mannschaft gleicher Klasse steht, muss zuerst heraus.
- Protokoll: neue Art „Turnier“ (`Aenderungsart.TURNIER`), ab dem ersten Ergebnis, nach dem Abschluss mit Begründung und Bestätigung. Zwei offene Fenster ergeben 409.
- Limitzahlen der nächsten Meisterschaft ändert weiter nur Station 8.
- Tests: `TurnierAendernTest` (14), zwei neue in `entwurf.spec.ts`. Im Browser durchgeklickt: Name und Datum geändert, Klassenwechsel in der Vorschau und danach in W2, gemerkter Entwurf bleibt. An einer Kopie der echten Datenbank meldet die Vorschau ohne Änderung bei allen vier Turnieren „nichts geändert“. Dabei gefunden und behoben: Turniere von vor F2 mit Rekorden ohne Ebene ließen sich nicht ändern.
- `AutoSicherungTest` fiel einmal unter Last um (letzte Eingabe fehlte in der Sicherung), danach nicht mehr. Er nutzte anders als das Programm kein `WRITE_DELAY=0`, das ist angeglichen. Eine Messung direkt an H2 (966 Sicherungen unter Last) verlor keinen Eintrag. Die Ursache des einen Fehlers ist nicht bewiesen.

## M4: Schützen und Vereine pflegen (27.12.2026)

- **Stand von damals (V45):** Beim Abschluss hält Apollon Vorname, Nachname, Verein und Nation am Teilnehmer fest (`teilnehmer.fest_*`, `mannschaft.fest_verein`). Listen, Ergebnisse und Export lesen `Teilnehmer.vorname()`, `nachname()`, `vereinsname()`, `verein()` und `nation()`, nie mehr direkt den Schützen. Ältere abgeschlossene Turniere sind mit dem Stand vom Tag der Migration gefüllt. Nach dem Wiederöffnen bleibt der festgehaltene Stand, eine Korrektur in W2 gilt für beide.
- **Landesverbände (V46):** alle 20 mit Kürzel aus der SpO 2027 Teil 0, Impressum (PDF-Seiten 11 und 12). Die Tabelle gab es seit V1, sie war leer.
- **Seite `/vereine`:** Name, Vereinsnummer, Landesverband, zusammenführen, löschen ohne Schützen. Vorschläge ohne den Zusatz „e. V.“.
- **Seite `/schuetzen`:** suchen, filtern (Verein, länger nicht gestartet), ändern, ausblenden, zusammenführen, Auskunft als Textdatei, ganz löschen. Ausgeblendete schlägt W2 nicht mehr vor, ein neuer Start hebt das auf.
- **Zusammenführen:** vorher Vorschau mit allem, was wechselt, dann Sicherung `sicherungen/apollon-vor-zusammenfuehren-<Zeit>.zip`, dann die Änderung. Abgelehnt bei gleicher Klasse im selben Turnier und bei verschiedenen Höhermeldungen im selben Sportjahr. Fehlende Angaben kommen vom anderen.
- **Ganz löschen (04 Nr. 67):** Hat der Schütze nie teilgenommen, verschwindet die Zeile. Sonst bleibt sie leer als Anker, in alten Turnieren steht „Gelöschter Schütze“ oder „Gelöschte Schützin“ mit Ringen, Platz und Verein. Der Verein bleibt dort, weil sonst Mannschaften von damals anders wären. Namen im Änderungsprotokoll werden ersetzt, die Prüfsummen neu gerechnet, ein Eintrag „Datenschutz“ sagt es. War die Kette vorher schon gebrochen, bleibt sie gebrochen. Rekorde kennen nur den Namen, darum fragt die Seite, ob sie zu dieser Person gehören. Ein Turnier, das noch nicht vorbei und nicht abgeschlossen ist, hält das Löschen auf.
- Frühere Sicherungen, gespeicherte PDF-Dateien und Ausdrucke enthalten den Namen weiter, die Seite sagt das.
- **Protokoll des Stamms:** `stamm_aenderung`. In offenen Turnieren mit Ergebnissen steht eine Änderung zusätzlich im Protokoll des Turniers, nach dem Aushang mit Begründung.
- Vereinsrekorde hängen am Namen des Vereins. Beim Zusammenführen weist Apollon darauf hin, geändert werden sie unter Rekorde.
- Tests: `StammpflegeTest` (11, der Löschtest durchsucht jede Text- und Datumsspalte jeder Tabelle), `DublettenStammTest` (2), eine neue in `AenderungsprotokollTest`. Im Browser durchgeklickt: Verein ändern und zusammenführen, Schützen zusammenführen und löschen.

## M5: Teilnehmer aus Excel ohne KI (27.12.2026)

- **Vorher (mit Test gezeigt):** Der 4. März 2012 kam aus Excel je nach Format der Zelle als `3/4/12`, `03/04/2012` oder `März 4, 2012` an, die Zeile wurde abgelehnt. Jetzt liest `Tabellendatei` den Tag aus der Zelle, das Format spielt keine Rolle. Das gilt auch für Rekorde und Limitzahlen.
- W2 lädt die Datei hoch (`POST /teilnehmer/import/datei`), xlsx, xls und CSV laufen durch dieselbe Vorschau. Der Weg über Text bleibt für die KI und Tests. Die doppelte CSV-Zerlegung ist weg.
- Die Kopfzeile wird unter den ersten zehn beschriebenen Zeilen gesucht. Werden Vorname oder Nachname nicht erkannt, fragt Apollon nach der Spalte. Alle Spalten lassen sich von Hand zuordnen.
- Zweistellige Geburtsjahre werden erst nach Bestätigung übernommen. Schreibt jemand das Datum als Text mit Schrägstrichen, fragt Apollon nach dem Tag, denn 3/4/2012 ist zweideutig.
- Leere Meldeliste für Vereine: `GET /meldeliste.xlsx`, Auswahllisten für Bogen (nur die des Turniers), Geschlecht und Startgruppe.
- Offen: die alte Namentabelle von Apollon. Dafür braucht es ein Muster vom Anwender. **Stand 31.12.2026:** Siehe `13` A.
- Tests: `TabellendateiTest`, `DateiImportTest` (7). Im Browser durchgeklickt.

## M6: Pflock beim DSB in Feld und 3D (27.12.2026)

- Beide Tabellen der SpO im Seitenbild geprüft (6.6.1.1 und 6.7.1.1, 6.7.1.2), sie stimmen mit `14` überein und stehen jetzt in `05`.
- `DsbRegelwerk.pflock`, gleicher Pflock heißt gleiche Gruppe. Recurve Herren und Compound Master schießen im Feld jetzt zusammen. „Auslosen“ mischt darin die Vereine.
- Klassen, die in der Tabelle fehlen (04 Nr. 68), haben keinen Pflock. W3 Schritt 1 fragt „Von welchem Pflock schießen diese Klassen?“ (`klasse.pflock`, V47, geht in Vorlagen mit). Ohne Angabe bilden sie eigene Gruppen.
- Pflock mit Farbe und Wort in W3, auf Startliste und Schießzettel, für alle Regelwerke (`shared/pflock.ts`).
- Vorhandene Einteilungen bleiben, bis das Büro neu verteilt.
- Umgruppieren für den zweiten Tag: volle Gruppen je Klasse nach Ergebnis wie bisher. Wer übrig bleibt, schießt mit Schützen vom selben Pflock statt in Kleingruppen.
- Tests: `PflockDsbTest` (5), `PflockTest`.

## M7: Mixed-Teams von Hand (27.12.2026)

- Station 2 (Mannschaften) und Station 6 zeigen alle Mixed-Teams und stellen eins von Hand zusammen: erst die Frau, dann nur die Männer aus demselben Verein mit demselben Bogen.
- Die Prüfung steht im Fachkern (`Mixedbildung.pruefe`, SpO 6.5.3.3): eine Frau und ein Mann, gleicher Verein, gleicher Bogen, gleiche Altersklasse (04 Nr. 71), niemand in zwei Teams von Hand.
- „Mixed-Teams bilden“ ersetzt nur die automatischen. Teams von Hand (`mannschaft.automatisch = false`) bleiben, ihre Schützen werden nicht noch einmal eingeteilt. **Stand 31.12.2026:** Seit dem 28.12.2026 überholt, das automatische Bilden gibt es nicht mehr (04 Nr. 89).
- Auflösen geht, bis das Finale begonnen hat, nach dem Aushang mit Begründung.
- Tests: `MixedVonHandTest`, `TeamfinaleControllerTest.mixedVonHandBleibtBeimBilden`. Im Browser durchgeklickt.
- **Sicherung, zweite Beobachtung:** `SicherungTest` fiel einmal unter Last um, das Turnier fehlte in der frischen Sicherung. Wie bei M2 lief der Test ohne `WRITE_DELAY=0`, das Programm läuft immer damit. Der Test ist angeglichen. Vermutung aus dem Bytecode von H2 2.2.224: Der Hintergrundschreiber gibt den letzten Block an einen eigenen Thread, `BACKUP TO` wartet nicht auf ihn. Mit `WRITE_DELAY=0` ist er aus. Nachstellen ließ sich der Fehler nicht, die Ursache ist also nicht bewiesen.

## M8: Reine Mannschaftsturniere (27.12.2026)

- W1 Schritt 4 fragt bei einer Mannschaftswertung „Zählt nur die Mannschaft?“ (`turnier.nur_mannschaften`, V48). Geht in Vorlagen und Ausschreibung mit und lässt sich nachträglich ändern (M3).
- Jede Mannschaft hat 3 bis 4 feste Schützen (04 Nr. 69), nach SpO genau 3. Kein Einzelfinale. Das Finale schießen die Mannschaften, wo die Runde eines kennt, sonst entscheidet die Qualifikation. W1 sagt das.
- W2 meldet eine ganze Mannschaft in einem Dialog an (`POST /mannschaften/anmelden`). Geht etwas nicht, legt der Server niemanden an. Schützen ohne Mannschaft stehen als Warnung in W2, W3 und beim Drucken, Station 2 bleibt gelb.
- W3 setzt eine Mannschaft auf eine eigene Scheibe. Freie Plätze bekommt keine andere Mannschaft. Auflagen je Hälfte, Schießleitung und Scheibenzahl gelten weiter. Setzt das Büro von Hand um, warnt W3, wenn eine Mannschaft auf mehreren Scheiben schießt.
- Ergebnisliste, PDF, HTML, Urkunden, Export und Monitor zeigen nur Mannschaften. Der Monitor rechnet Zwischenstände aus den vorhandenen Ergebnissen.
- Die Liste für die Siegerehrung nannte bisher nie Mannschaften, jetzt stehen sie in jedem Turnier darauf.
- Tests: `MannschaftsturnierTest` (7), `NurMannschaftenTest` (5). Im Browser von W1 bis zur Urkunde durchgeklickt.

## M23: Kleine Lücken (27.12.2026)

- **Vorleistung leeren:** Das Feld in W2 darf leer werden (`vorleistungLeeren`). Der Limitrechner zählt den Schützen dann als „ohne Vorleistung“, er startet also und belegt einen Platz. Wer schon wegen des Limits abgemeldet war, kommt erst mit dem nächsten Bestätigen des Limits zurück.
- **Limitzahlen:** Limit und Plätze der nächsten Meisterschaft stehen je Klasse mit altem und neuem Wert im Änderungsprotokoll, von Hand und aus einer Datei. Wie bei allen Änderungen erst ab dem ersten Ergebnis, nach dem Abschluss mit Begründung und Vermerk.
- **Rekorde:** Anlegen, Ändern, Löschen und Einlesen stehen im Protokoll des Stamms (`stamm_aenderung`, Art `REKORD`). Die Seite `/rekorde` zeigt sie unter „Was wurde an den Rekorden geändert?“. Rekorde aus einem Turnier stehen weiter im Protokoll des Turniers.
- **Datenschutz:** Beim ganzen Löschen eines Schützen verschwindet der Name auch aus diesem Protokoll. Er bleibt nur, wenn das Büro sagt, dass die Rekorde mit dem Namen jemand anderem gehören, oder wenn noch jemand so heißt.
- Tests: je einer in `LimitrechnerTest`, `LimitzahlTest`, `RekordTest`, der Löschtest in `StammpflegeTest` ist erweitert.

## M12: Export mit eigenen Spalten (27.12.2026)

- Station 8, „Export mit eigenen Spalten“ (`/turnier/:id/export`). Mitgeliefert sind „Apollon Ergebnisse Einzel“ und „Apollon Ergebnisse Mannschaft“, jede als CSV oder Excel. Eigene Vorlagen (`export_vorlage`, V49) gelten für alle Turniere.
- Assistent mit fünf Fragen: Zeile je Schütze oder Mannschaft, Art der Datei, Spalten, Vorschau mit fünf echten Zeilen, Name. Eine Beispieldatei des anderen Programms gibt die Spalten vor, Apollon schlägt je Überschrift das Feld vor.
- „Apollon Einzel“ ist bitgleich geblieben. Der Test dazu entstand vor der Änderung, gegen den alten Code (`ExportControllerTest.apollonEinzelBleibtBitgleich`).
- Mannschaftsexport mit den 30 Spalten der alten Datei. Die Namen stimmen mit der Tabelle `Exp_excel_mann` der alten Datenbank überein, auch `E_Teiln_4`. `M_k_Zif` ist die Ziffer der Klasse, eine eigene Ziffer für Mannschaften kennt Apollon Neu nicht.
- Formelschutz: In CSV-Dateien eigener Vorlagen bekommt ein Text mit `=`, `+`, `-` oder `@` am Anfang ein Hochkomma. In Excel ist er immer eine Textzelle. **Ausnahme:** Die mitgelieferten Vorlagen als CSV haben keinen Schutz, weil sie bitgleich bleiben müssen.
- Punkt 5: Geschlecht und Abmeldung Mannschaft blieben leer und sind jetzt gefüllt. Abgemeldete fehlen in jeder Ergebnisliste, sie kommen nur in die Datei, wenn sie die Spalte „Abmeldung Einzel“ hat. Ein Test prüft, dass jedes Feld des Katalogs gefüllt wird. Neu sind Startgruppe, Nation, Bogen und Zähler 3.
- Buchstaben, die der Windows-Zeichensatz nicht kennt (z. B. Ş), werden dort zum Fragezeichen. Das war schon immer so, die Vorschau sagt es jetzt.
- Tests: `ExportTest` (7), `ExportControllerTest` (8), `export-logik.spec`. Im Browser durchgeklickt.

## M13: Logos und Wappen (27.12.2026)

- Logos stehen in der Datenbank (`logo`, V50) und gehen damit in jede Sicherung mit. Seite `/logos` auf der Startseite, Auswahl und Hochladen auch in W1 Schritt 2. Das Logo lässt sich jederzeit ändern, auch nach dem ersten Ergebnis.
- Erlaubt sind PNG und JPEG. Geprüft wird der Inhalt, nicht die Endung. SVG wird abgelehnt, weil es Programmcode enthalten kann. Höchstens 20 MB, gespeichert wird eine verkleinerte Kopie mit höchstens 600 Punkten.
- Zu sehen auf Startseite, Monitor, Druckansichten, Urkunde und im Kopf der Listen als PDF. Finalzettel und Schießzettel bleiben ohne Logo, dort zählt jeder Zentimeter.
- Vorlagen merken sich das Logo. In einer Datei für andere Vereine fehlt es, dort muss es neu hochgeladen werden.
- Apollon liefert keine geschützten Logos mit.
- Tests: `LogoTest` (6). Im Browser durchgeklickt.

## M19: DFBV (IFAA) und World Archery vervollständigen (27.12.2026)

- **DFBV Mixed Mannschaft zu fünft** (7.1.2): Station 2 stellt sie zusammen, auch aus verschiedenen Vereinen (7.1.2.1). Jedes Ergebnis wird mit dem Multiplikator der Klasse gewichtet, die Ergebnisliste zeigt die Rechnung je Schütze. Schüler und Junioren haben eine eigene Wertung.
- **Ehrung ab 2 Mannschaften** (8.2.2): Gibt es nur eine, sagt die Ergebnisliste, dass sie nicht geehrt wird.
- **Limit für den Meistertitel** (8.1.2): Station 8 fragt es je Klasse mit nur einem Starter ab (`klasse.titel_limit`, V51). Ergebnisliste, Siegerehrung und Urkunde nennen den Titel nur, wenn das Limit erreicht ist. Es geht nicht in Vorlagen mit, weil es nur für diese DM gilt.
- **World Archery im Parcours** (Book 2, 4.5.2.7): Eine Mannschaft besteht aus je einem Schützen jeder Bogenart, im Feld 3 (Recurve, Compound, Barebow), im 3D 4 (Compound, Barebow, Longbow, Traditional). Teamfinale über 4 Ziele, bei Gleichstand gilt die Summe, dann der Pfeil näher am Zentrum (Book 4, 22.3.3.2 und 22.3.3.3).
- **Dabei gefunden und behoben:** W2 zeigte bei jedem Regelwerk nur die fünf Bögen des DSB, Schützen beim DFBV ließen sich von Hand gar nicht anlegen. Außerdem bot W2 für eine Mannschaft nur Schützen derselben Klasse an, auch wo DBSV und DFBV mehr erlauben.
- **Unklare Stellen im Regeltext, so ist es gebaut:**
  - 7.1.2 DFBV sagt „bis auf zwei signifikante Stellen hinter dem Komma“. Runden oder abschneiden lässt sich am Beispiel (536 : 478 = 1,12) nicht erkennen. Apollon rundet.
  - Darf jemand in zwei Mixed Mannschaften schießen? Steht dort nicht. Apollon erlaubt es nicht.
  - Gleichstand zweier Mixed Mannschaften: nicht geregelt. Apollon nimmt die Zähler aus 7.1.4 ohne Gewichtung, danach gleicher Platz.
  - Fehlt das Limit einer Klasse, gilt der Titel als offen und Station 8 fragt danach.
  - World Archery schreibt „die besten acht“ Teams. Bei weniger als 8 schießen die besten 4 (Annahme).
- **Nicht gebaut:** Rekorde für Mannschaften aus verschiedenen Bogenarten. **Stand 31.12.2026:** Siehe `13` B.
- Tests: `DfbvMannschaftTest` (3), `WaMannschaftTest`, `RegelwerkWaTest.mannschaftImParcours`. Im Browser durchgeklickt, das Mannschaftsfinale in Station 7 nur über den Test.

## M22: Probelauf auf leerer Datenbank (27.12.2026)

Mit `beispieldaten/teilnehmer_national_dsb.csv` im Browser: „Winterpokal 2027“ (Halle, 512 Schützen, 4 Startgruppen) und „Kreismeisterschaft im Freien 2027“ (384 Schützen, 3 Startgruppen, Finale, Kreisrekorde). Beide von Station 1 bis 8. Die Masse der Ergebnisse und Zettel kam über die Schnittstelle. Von Hand im Browser: eine Scheibe Pfeil für Pfeil, ein Zettel nur mit der Tastatur, 16 Finalzettel, ein Match ganz und eins teilweise am Tablet. Nicht durchgeklickt: Stechen und Los (es gab keinen Gleichstand), Mannschaften nach SpO, Mixed-Finals, die Finals Recurve Damen und Compound Herren.

Zum ersten Mal im Browser geprüft und in Ordnung: Rekorde eintragen, ändern, aus CSV einlesen, markieren, nach dem Abschluss übernehmen (F1 bis F3). Turnier als Vorlage speichern, Turnier wie letztes Jahr, Schützen des Vorjahres (G1). Tablet nach erfasstem Zettel: Der Server lehnt die Änderung mit verständlichem Text ab.

**Funde. Alle sind behoben, siehe unten „Funde behoben“. Zu P4 hat der Anwender am 27.12.2026 entschieden (04 Nr. 82).**

| Nr. | Gewicht | Was passiert | Nachstellen |
|---|---|---|---|
| P1 | hoch | Ein Turnier lässt sich ohne Rückfrage abschließen, obwohl Finals fehlen. Siegerehrung und Urkunden nehmen dann die Qualifikation. Gewarnt wird nur bei fehlenden Ergebnissen | Finalbaum für zwei Klassen erstellen, nur eine zu Ende spielen, Station 8, „Turnier abschließen“ |
| P2 | hoch | Ohne feste Startgruppe je Klasse landen alle Schützen einer Datei in Startgruppe 1, die anderen bleiben leer. Station 3 rät dann zu einer weiteren Startgruppe, obwohl drei leer sind | 4 Startgruppen, Klassen auf „frei“, Beispieldatei einlesen, Station 3 |
| P3 | mittel | Nach erfasstem Zettel zeigt das Tablet keinen Hinweis. Wer vom Zettel abweicht, steht dort leer mit 0 Ringen, die Tastatur bleibt offen. Erst beim Speichern kommt die Meldung | Scheibe am Tablet eingeben, Zettel mit anderer Summe erfassen, Scheibe am Tablet wieder öffnen |
| P4 | mittel | Jeder, der über dem alten Rekord liegt, bekommt das Kürzel, bei uns alle 8 der Klasse. Übernommen wird nur der beste. Soll nur er das Kürzel tragen? | Rekord 450 eintragen, 8 Schützen darüber |
| P5 | mittel | Station 3, „Was wird an Material gebraucht?“: Bei einer leeren Startgruppe steht in der Halle „Bei 3D gibt es keine Auflagen“ | Startgruppe ohne Schützen, letzte Frage in Station 3 |
| P6 | mittel | Schützen verlieren den Platz, wenn ihre Klasse die Startgruppe wechselt. Station 3 öffnet danach bei der letzten Frage und sagt dort nicht, wie viele ohne Platz sind | Scheibenplan erstellen, in „Einstellungen ändern“ Klassen verschieben, Station 3 |
| P7 | klein | „FinaleKR“ in Station 8 und „FKR“ in der Druckansicht, es fehlt der Abstand | Finale und Rekord in einer Klasse |
| P8 | klein | Import nennt den Schlüssel statt des Namens: „Den Bogen LANGBOGEN gibt es bei Im Freien nicht.“ | Langbogen in ein Turnier im Freien einlesen |
| P9 | klein | Zusammenfassung in Station 1 sagt „je Klasse verteilt“, obwohl 0 Plätze verteilt sind | Scheiben eintragen, nichts verteilen |
| P10 | klein | Knopf „Gleichmäßig verteilen“ ohne Gestaltung, „Alle wählen“ bei den Schützen des Vorjahres in Rot | Station 1 Frage 5, Station 2 nach „wie letztes Jahr“ |
| P11 | klein | Finalbaum: Die Plätze 1 bis 4 stehen nebeneinander rechts, die Zahl über dem Namen | `/finale/:id` nach dem Finale |
| P12 | klein | Beim Prüfen einer großen Datei (512 Zeilen, etwa 3 Sekunden) steht nirgends, dass Apollon arbeitet | Beispieldatei wählen |
| P13 | klein | „1 Zeilen lassen sich nicht lesen“ beim Einlesen der Rekorde | CSV mit einer falschen Zeile |
| P14 | klein | Schließt jemand den Monitor, steht im Log ein langer Fehler. Ohne Folgen, erschwert aber die Suche nach echten Fehlern | Monitor öffnen und schließen, `server.log` |

Aus früheren Aufgaben dazu: `/rekorde` ohne Abstand zwischen „Ändern“ und „Löschen“, Station 1 „1 Klassen“, Knöpfe der Stammdaten auf der Startseite ohne Abstand, „Liste für die Siegerehrung“ klebt am Auswahlfeld. Alles erledigt, die Startseite schon mit M17.

**Funde behoben (27.12.2026), je Fund mit Test:**

- **P1:** Station 8 nennt vor dem Abschluss die Finals, die nicht zu Ende geschossen sind, und fragt nach. Auch die Listen für Siegerehrung und Urkunden sagen es. Der Server sperrt den Abschluss nicht, wer will, schließt trotzdem ab.
- **P2:** Import und „Schützen des Vorjahres“ verteilen Schützen ohne feste Startgruppe gleichmäßig auf alle Startgruppen (`domain/planung/Startgruppenverteilung`). Reine Mannschaftsturniere sind ausgenommen, damit keine Mannschaft getrennt wird. Eine einzelne Meldung ohne Angabe kommt weiter in Startgruppe 1.
- **P3:** Das Tablet zeigt nach erfasstem Zettel dessen Ringe mit Hinweis und nimmt nichts mehr an. Das gilt auch für Zettel, die ohne Tablet erfasst wurden.
- **P4 (04 Nr. 82):** Je Rekord trägt nur das beste Ergebnis des Turniers das Kürzel, bei gleichen Ringen alle Besten. Das gilt für Ergebnisliste, PDF und Monitor, im Einzel und bei Mannschaften, auch in der Liste einer einzelnen Startgruppe. Station 8 zeigt vor der Übernahme weiter alle und nennt, wer übertroffen wurde.
- **P5:** Eine leere Startgruppe sagt „In dieser Startgruppe schießt noch niemand“.
- **P6:** Station 3 öffnet bei der ersten Startgruppe mit Schützen ohne Platz und nennt die Zahl auch bei der letzten Frage.
- **P7 bis P14 und die kleinen Punkte:** Abstände, Namen statt Schlüssel, Einzahl und Mehrzahl, Knöpfe, Finalbaum mit den Plätzen darunter, Hinweis beim Prüfen und Anlegen einer Datei. Zu P14: Die Ausnahme schrieb Tomcat selbst beim Aufräumen, der Logger `CoyoteAdapter` meldet jetzt nur noch Warnungen und Fehler.
- Tests: Fachkern 322, Server 329, Oberfläche 126. Alle Funde im Browser nachgestellt, mit eigenem Datenordner. Nicht am echten Tablet geprüft.

Checkliste für den Test mit einem echten Tablet und einer Person ohne Vorwissen: `docs/17_Checkliste_Probelauf.html` (im Browser öffnen und drucken).

## M17: Neues Design, erste Seite (27.12.2026)

- Die Startseite nutzt das freigegebene Design (04 Nr. 73). Bild: `docs/bilder/m17-startseite.png`. **Die übrigen Seiten warten auf die Rückmeldung des Anwenders.**
- Neu gegenüber dem Entwurf: Der Ring zeigt je offenem Turnier, wie viele Stationen erledigt sind, darunter steht, was als Nächstes kommt. Die Stammdaten sind eine Liste mit einem Satz je Eintrag.
- Seiten im neuen Design haben keine blaue Kopfleiste mehr (`OHNE_KOPF` in `app.ts`).
- Das Thema ist fest auf hell gestellt (`data-thema="hell"`), bis alle Seiten umgestellt sind. Sonst wechselt ein dunkel eingestellter Laptop zwischen dunkler Startseite und hellen alten Seiten.

## L7, Rest: Installationspaket (27.12.2026)

- `installer/ausgabe/ApollonNeu-0.1.0-Windows.zip` neu gebaut (124 MB, Stand M17 Startseite, Datenbank bis V51). Das Paket vom 06.12.2026 liegt daneben mit dem Zusatz `alt-2026-12-06`.
- Aus dem ZIP in einen Testordner installiert und mit eigenem Datenordner gestartet: Start, alle Migrationen, Startseite und die Seite Einstellungen laufen. „Verbindung testen“ erreicht den Anbieter und meldet den fehlenden Schlüssel.
- Nicht geprüft: Verknüpfungen und Firewall-Regel (bewusst übersprungen, um diesen Rechner nicht zu verändern), KI mit echtem Schlüssel.
- `LIESMICH.txt` nennt jetzt die automatische Sicherung und das Zurückspielen.

## M15: Altes Apollon einlesen (27.12.2026)

- Seite `/altes-apollon` unter Stammdaten: Dateien wählen (`.mdb`, dazu `.xml` und `.xlsx` aus dem Archiv), Probelauf mit Bericht, ergänzen, übernehmen. Bild: `docs/bilder/m15-altes-apollon.png` (erfundene Namen).
- Fachregeln in `domain/altdaten`, Server in `server/altdaten`, Tabelle `alt_import` (V52, ohne Namen). Jackcess 4.0.8 ist eingebunden (04 Nr. 72).
- Vor der Übernahme sichert Apollon, danach läuft alles in einer Transaktion. Das Turnier kommt als abgeschlossen, die Ergebnisse gelten als amtlich.
- Abweichungen von der Zuordnung und was ungeprüft ist, steht in `15_Import_mdb.md`. **Es fehlt ein echter Ordner `Archivfiles`.**
- Nebenbei: Ein abgeschlossenes Turnier schlägt keinen nächsten Schritt mehr vor (`Ablaufleiste`), auch wenn nie ein Schießzettel gedruckt wurde.
- Tests: Fachkern 315, Server 316, Oberfläche 110.
- Das Installationspaket vom 27.12.2026 enthält M15 noch nicht. **Stand 31.12.2026:** Erledigt, alle späteren Pakete enthalten M15.

## M9: Meldekette und Klassen der nächsten Meisterschaft (27.12.2026)

- W2 zeigt bei Meisterschaften über der Vereinsebene, welche Meisterschaften schon gemeldet haben. Eine berichtigte Datei derselben Herkunft zeigt nur den Unterschied: neu, geändert, zweimal gemeldet, von Hand geändert, fällt weg. Gelöscht wird nur mit eigenem Haken und nie, wer schon ein Ergebnis hat.
- Doppelt Gemeldete: Vorgewählt ist die höhere Vorleistung, auch aus der älteren Datei (04 Nr. 75).
- W8 fragt, in welchem Sportjahr die nächste Meisterschaft ist und in welcher Klasse weitergemeldet wird. Wechsel der Altersklasse und nicht vergleichbare Ringe stehen als Hinweis in Liste, PDF und Datei.
- Fachregeln in `domain/meldung` (`Meldeabgleich`, `Meldeklasse`), Tabellen mit V53.
- Tests: Fachkern 332, Server 337, Oberfläche 128. Im Browser geprüft: zwei Kreise, eine Doppelte, berichtigte Datei, Meldeklassen in W8.
- V53 an einer Kopie der echten Datenbank geprüft: 5 Turniere öffnen sich mit allen Listen.

## M11: Klassen einer Mannschaft (27.12.2026)

- W1 fragt in Schritt 6 „Welche Klassen schießen zusammen in einer Mannschaft?“. Vorausgefüllt sind die Gruppen der DM 2026, zum Beispiel Junioren bei den Herren. Alles ist änderbar.
- Nach Sportordnung geht nur der Aufstieg in eine höhere Klasse (SpO 0.7.1.1). Frauen und Männer gemeinsam gibt es mit Hinweis auf die offene Klasse, andere Entfernung oder Auflage ebenfalls nur als Hinweis.
- Das Einzelergebnis zählt in der eigenen Klasse, die Mannschaft steht in der Liste ihrer Mannschaftsklasse. Das gilt für gemeldete und für automatisch gebildete Mannschaften.
- Die Auswahl geht in Vorlagen mit und lässt sich ändern, bis Mannschaften gemeldet sind.
- V54 ersetzt die nie benutzte Tabelle `vereinsmannschaft_regel`. In der echten Datenbank war sie leer, die Migration ist an einer Kopie geprüft.
- Tests: Fachkern 337, Server 342, Oberfläche 129. Im Browser geprüft: Gruppen ändern, speichern, Mannschaft mit einem Junior, Ergebnisliste.

## M10: Drucksachen als PDF und als Paket (27.12.2026)

- W4 öffnet alle Listen als PDF. Die Ansicht im Browser bleibt als Ausweg.
- Neu sind Vereinseinladung, Verbandsliste und die Abrechnung mit dem Landesverband.
- „Alle Unterlagen als ZIP-Datei“ packt alles zusammen, bei Meisterschaften je Verein und je Landesverband eine Datei. Die Namen sind wie im alten Apollon, zum Beispiel `RH_3124_startkarte.pdf`.
- „Wo fehlt noch etwas?“ nennt in W4 die Namen, auch Vereine ohne Nummer oder Landesverband.
- W1 fragt bei Meisterschaften nach dem Startgeld je Mannschaft (V55). Browseransicht und PDF rechnen gleich.
- Beim Ansehen gefunden und behoben: Das Raster der Schießzettel rutschte auf eine zweite Seite, auf dem QR-Blatt fehlten die Codes, schmale Spalten brachen mitten im Wort um.
- Die Browseransicht der Schießzettel druckt bei Runden mit „Treffer nach Pfeil“ (DFBV, DBSV Wald) zu wenige Zeilen. Das PDF macht es richtig und ist jetzt die Vorgabe.
- Geprüft: Schießzettel für 28 Runden aller vier Regelwerke und das Hallenturnier, jeder auf einem Blatt. Nicht geprüft: Druck auf Papier und Scannen der Codes vom Papier.
- Tests: Fachkern 337, Server 352, Oberfläche 129.

## M14: Urkunden (27.12.2026)

- Station 8 druckt Urkunden als PDF, eine je Seite. Zur Wahl stehen „Schlicht“, „Vordruck“ für vorgedrucktes Papier und eigene Vorlagen. Die Ansicht im Browser bleibt als Ausweg.
- Auf der Seite `/urkunden` lassen sich Vorlagen kopieren und ändern: Text mit Platzhaltern, Größen, Abstände, Logo, Hintergrund, zwei Unterzeichner mit Unterschrift, mit Vorschau.
- Den Meistertitel setzt Apollon nach SpO 0.14.1.
- Geprüft: V56 an einer Kopie der echten Datenbank, im Browser angelegt, geändert, mit Hintergrund gedruckt, drei PDF als Bild angesehen. Nicht geprüft: Druck auf echtes Vordruckpapier.
- Tests: Fachkern 342, Server 357, Oberfläche 129.
- Berichtigung zu M10: Geprüft waren Schießzettel für 28 Runden und das Hallenturnier. Nicht erzeugt wurden drei Runden, darunter DFBV Flint und Flint kurz.

## M16: Ländervergleich und Hochladen (27.12.2026)

- Station 8 zeigt den Ländervergleich, auch als PDF. Die Zahl der gewerteten Schützen ist wählbar.
- Unter Einstellungen steht der Zugang zur Internetseite, Station 8 lädt die Ergebnisse dorthin hoch. Verschlüsselt (FTPS) ist die Vorgabe.
- Geprüft: V57 an einer Kopie der echten Datenbank, im Browser gegen einen eigenen Testserver hochgeladen, PDF als Bild angesehen, Passwort nicht im Log. Nicht geprüft: ein echter Webserver.
- Tests: Fachkern 347, Server 363 (davon 1 übersprungen), Oberfläche 129.

## M20: Zweite Runde (27.12.2026)

- Station 8 legt für Feld und für die DBSV Waldrunde eine zweite Runde an einem weiteren Tag an. Schützen, Klassen, Mannschaften, Startnummern und Einstellungen kommen mit, das Endergebnis steht in der zweiten Runde als Summe.
- Station 3 bildet die Gruppen auf Wunsch nach dem Ergebnis der ersten Runde. Die Ergebnisliste gibt es zusätzlich nur für die zweite Runde.
- Neu beim DBSV: „3D nur Waldrunde“ und „3D nur Jagdrunde“. Die bisherige Runde mit beiden an einem Tag bleibt.
- Geprüft: V58 an einer Kopie der echten Datenbank, im Browser angelegt, umgruppiert, erfasst, Monitor und PDF angesehen.
- Tests: Fachkern 348, Server 367 (davon 1 übersprungen), Oberfläche 129.

## M21: Liga (27.12.2026)

- Eine Liga steht neben den Turnieren: bis zu 8 Mannschaften, Wettkampftage mit 7 Matches, Sätze mit Satz- und Matchpunkten, Tabelle nach DSB 2.3, Setzliste des nächsten Tages aus der Tabelle.
- Seiten: Liste, Anlegen in drei Schritten (auch neue Saison), Liga mit Tabelle, Meldeliste je Mannschaft, Wettkampftag, Zettelmaske mit Tastatur, Eingabe am Tablet als Summe oder Pfeile, Anzeige für den Fernseher.
- Drucksachen: Spielplan, Matchzettel mit Code für das Tablet, Ergebnis des Wettkampftages, Tabelle. Dazu die Tabelle als HTML.
- Streichen, Stechen, Abzug des Kampfrichters, kampflose Matches, Abbruch der Saison, Protokoll. Zusammenführen und Löschen im Stamm kennen die Liga.
- Geprüft: V59 an einer Kopie der echten Datenbank, im Browser zwei Wettkampftage mit 8 Mannschaften, alle vier PDF als Bild angesehen.
- Tests: Fachkern 362, Server 378 (davon 1 übersprungen), Oberfläche 133.

## M17: Neues Design auf allen Seiten (27.12.2026)

- Alle Seiten haben das Aussehen der Startseite. Bilder: `docs/bilder/m17-uebersicht.png`, `docs/bilder/m17-scheibenplan.png`.
- Die acht Stationen begleiten durch das ganze Turnier und ändern sich sofort, wenn etwas gespeichert wird.
- Seiten werden erst geladen, wenn sie gebraucht werden: Startbündel 385 kB statt 816 kB. Fehlt nach einem Update eine Datei, lädt sich die Seite einmal neu.
- Dabei gefunden und behoben: In der Eingabe eines Finalmatches war die rechte Seite so schmal, dass sie nicht zu treffen war. Das Feld für das Passwort und die Dateiauswahl hatten kein Aussehen.
- `/entwurf` und die Kopfleiste sind entfernt.
- Geprüft in Fenstergröße von Laptop, Tablet (hoch und quer), Handy und Fernseher, dazu die Dialoge und der Druck. Auf echten Geräten nicht geprüft, das steht in `17`.
- Tests: Fachkern 362, Server 378 (davon 1 übersprungen), Oberfläche 136.

## M18 und J1: Hilfe im Programm (27.12.2026)

- `/hilfe` mit 17 Seiten: Schnellstart, jede Station, Tablets, Liga, Stammdaten, Sicherung, Regelwerke, KI, Fragen und Antworten. Fünf Bildschirmfotos mit erfundenen Namen.
- „?“ neben jeder Frage der Wizards und jeder Überschrift öffnet die passende Stelle.
- Checkliste „Was tun, wenn der Laptop ausfällt?“ zum Ausdrucken.
- „Über Apollon“ mit Version, Ort der Daten und Sicherungen, Lizenzen.
- LIESMICH im Installationspaket verweist auf die Hilfe.
- Geprüft im Browser: alle 29 Sprungziele, Laptop und Handy, Ausdruck der Checkliste als PDF. Tests vergleichen jeden genannten Knopf und jede zitierte Meldung mit dem Quelltext.
- Tests: Fachkern 362, Server 381 (davon 1 übersprungen), Oberfläche 147.

## M22: Zweiter Probelauf (27.12.2026)

Auf leerer Datenbank, eigener Datenordner.

- **Kreismeisterschaft im Freien:** 40 Schützen, 2 Startgruppen, 10 Mannschaften nach SpO, 5 Mixed-Teams. Stechen um 2 Plätze mit 3 Schützen und um 1 Platz mit 2, dazu ein Los. Fünf Finals (Einzel Herren und Damen, zwei Mannschaften, Mixed) mit 36 Matches, in jedem ein Stechen. Setzliste und Endplätze stimmen mit der Rechnung von Hand überein.
- **Danach:** Abschluss, 17 Drucksachen als PDF, Druckpaket, Meldedatei. Die Bezirksmeisterschaft liest sie mit 40 Meldungen ein. Vereinsliste, Mannschaftsliste, Startgeld, Schießzettel, Startliste, Verbandsliste und Urkunden als Bild angesehen.
- **Liga:** 8 Mannschaften, 2 Wettkampftage, 56 Begegnungen, darunter 7 Unentschieden, Ringabzüge und eine nicht angetretene Mannschaft. Paarungen, Setzplätze des zweiten Tages und Tabelle mit direktem Vergleich stimmen mit einer eigenen Nachrechnung überein.
- **Zweite Runde, eigene Urkunde, Ländervergleich, Hochladen** (gegen einen Testserver): laufen durch.

| Nr. | Gewicht | Was passiert | Stand |
|---|---|---|---|
| P15 | mittel | Nach dem letzten Finalmatch zeigte der Monitor wieder die Qualifikation, oben stand nicht der Sieger | behoben, mit Test |
| P16 | klein | Auslosung mit Datum „2026-12-27“ | behoben |

- Der Test der automatischen Sicherung scheiterte manchmal, wenn zwei Sicherungen in dieselbe Sekunde fielen. Er wartet jetzt eine Sekunde, wie an den anderen Stellen auch.
- Echte Datenbank: Die neueste Sicherung als Kopie auf dem Endstand geöffnet, alle 5 Turniere mit allen Listen.
- Tests: Fachkern 362, Server 382 (davon 1 übersprungen), Oberfläche 147.
- Nicht geprüft: echtes Tablet, echter Drucker, Person ohne Vorwissen.

## Installationspaket (27.12.2026, Endstand Phase M)

- `installer/ausgabe/ApollonNeu-0.1.0-Windows.zip` neu gebaut (127 MB, Datenbank bis V59, mit Hilfe). Das Paket vom Mittag liegt daneben mit dem Zusatz `alt-2026-12-27-mittag`.
- Aus dem ZIP entpackt und mit eigenem Datenordner gestartet: alle 59 Migrationen, Startseite, Hilfe, Liga, Kreismeisterschaft mit 36 Matches und Liga mit 56 Begegnungen laufen. „Verbindung testen“ erreicht den Anbieter und meldet den fehlenden Schlüssel.
- `installieren.cmd` lehnte ab, weil auf Port 8080 ein Apollon lief. Kopieren, Verknüpfungen und Firewall sind mit diesem Paket nicht geprüft.

## Build scheitert neben VS Code (27.12.2026)

- `mvn clean install` brach mit 52 gescheiterten Servertests ab (`NoClassDefFoundError`, z. B. `AnthropicAnbieter$1`). Ursache sehr wahrscheinlich: Die Java-Erweiterung von VS Code schrieb während des Builds nach demselben `target/classes`. Derselbe Stand lief kurz danach zweimal ohne Fehler durch, der Fehler hängt also am Zeitpunkt.
- Profil `ide` im Wurzel-POM: Die IDE übersetzt jetzt nach `target-ide`, Maven bleibt bei `target`.
- Tests: Fachkern 362, Server 382 (davon 1 übersprungen), Oberfläche 147.

## Installationspaket neu gebaut (27.12.2026, abends)

- `installer/ausgabe/ApollonNeu-0.1.0-Windows.zip` aus Commit ec58fe2 (127 MB, Datenbank bis V59). Das vorige Paket liegt daneben mit dem Zusatz `alt-2026-12-27-nachmittag`.
- Aus dem ZIP entpackt und mit leerem Datenordner gestartet: alle 59 Migrationen, Startseite, Hilfe und Liga antworten. `installieren.cmd` wurde nicht ausgeführt.
- Achtung: `installer-bauen.cmd` löscht vorher den ganzen Ordner `installer/ausgabe`, auch die alten Pakete.

## M24: Liga nach RSB (27.12.2026)

- Ausschreibung (`domain/liga/Ausschreibung`, V60): RSB oder DSB je Liga, danach richten sich Rangfolge, Vergleich bei Gleichstand, Bogenarten und die Hinweise zu Auf- und Abstieg. Vorhandene Ligen werden RSB und behalten ihre Startnummern.
- Erlaubte Pfeilwerte je Bogenart, Grund „falsche Aufstellung“ für kampflose Matches, bei denen die andere Mannschaft trotzdem Ringe schießt.
- Ausdrucke in der Reihenfolge des Wettkampfs, dazu der Meldezettel je Mannschaft und die Startnummern zum Ausschneiden (`LigaMeldezettel`, `LigaStartnummern`, gezeichnet mit `pdf/PdfZeichner`).
- Startnummern im 100er Bereich je Mannschaft oder fortlaufend. Neu vergeben lassen sie sich nur, solange nichts geschossen ist.
- Festlegungen beim Bauen stehen in `19_Liga.md` unter „Annahmen zu M24“.
- Im Browser durchgespielt: Blankbogenliga mit zwei Tagen zu je 28 Begegnungen, ein Teil am Bildschirm, der Rest über die API, bis zum Abbruch der Liga.
- V60 an einer Kopie der echten Daten (neueste automatische Sicherung): Die Tabelle der vorhandenen Liga ist gleich geblieben.
- Meldezettel, Startnummern und Matchzettel als Bild angesehen, auch mit sehr langen Namen.
- Tests: Fachkern 368, Server 390, Oberfläche 149.
- Nicht geprüft: echter Drucker und echtes Tablet.

## Installationspaket mit M24 (27.12.2026, spät abends)

- `installer/ausgabe/ApollonNeu-0.1.0-Windows.zip` aus Commit 53dfb8a (127 MB, Datenbank bis V60). Das vorige Paket liegt daneben mit dem Zusatz `alt-2026-12-27-abend`.
- Gebaut in einer Kopie des Projekts, so blieben die alten Pakete erhalten. Tests dabei: Fachkern 368, Server 390 (davon 1 übersprungen, die Messung der Sicherung), Oberfläche 149. Auch der Test mit der echten `Apollon_11_4.mdb` lief mit.
- Aus dem ZIP entpackt und mit leerem Datenordner gestartet: alle 60 Migrationen, Startseite, Hilfe und Liga antworten. `installieren.cmd` wurde nicht ausgeführt.

## Offene Lizenz MIT-0 und Prüfung der fremden Teile (27.12.2026)

- `LICENSE` mit dem Text der MIT No Attribution License (Vorlage von SPDX), Abschnitt „Lizenz und Mitmachen“ in der README, eigene Lizenz auf „Über Apollon“ und in `lizenzen.md`, Eintrag in `pom.xml` und `package.json`.
- Installationspaket: `installer/lizenzen-sammeln.ps1` legt die Texte, die die Bibliotheken mitbringen, nach `ApollonNeu\lizenzen`, mit `UEBERSICHT.txt`. 61 von 78 Bibliotheken bringen eigene Texte mit, 17 nicht. `LICENSE.txt` liegt neben `installieren.cmd`.
- Die Angaben in `lizenzen.md` stimmen mit den POM-Dateien der Bibliotheken überein. Falsch war nur Java: Dort stand OpenJDK mit GPL 2, im Paket liegt aber Oracle Java unter der NFTC. Die Zeile verweist jetzt auf den Text im Programmordner.
- Ohne eigenen Text: antlr4-runtime, curvesapi, gson, h2, hibernate-commons-annotations, hibernate-core, hibernate-validator, HikariCP, istack-commons-runtime, jackcess, jakarta.validation-api, jandex, jboss-logging, logback-classic, logback-core, snakeyaml, SparseBitSet. Die Texte der LGPL 2.1, MPL 2.0 und Apache 2.0 liegen über andere Bibliotheken im Paket.
- Schrift Liberation Sans (SIL OFL 1.1), Text liegt bei. Die Oberfläche nutzt nur Schriften des Geräts. Flaggen aus flag-icons (MIT), Text liegt bei. Bilder der Hilfe sind eigene Aufnahmen mit erfundenen Namen. `favicon.ico` ist unverändert das Logo von Angular.
- `docs/05`, `docs/08` und `docs/19` wurden Wort für Wort mit den Originalen verglichen. Gelöscht wurde nichts, die Stellen hat der Anwender als Liste.
- Tests: Fachkern 368, Server 391 (Messung übersprungen), Oberfläche 149. Gebaut in einer Kopie, dort auch das Paket gebaut und das Programm daraus gestartet. `installer/ausgabe` im Projekt ist unverändert, das nächste Paket enthält die Lizenztexte.

## Reste nach M24 (27.12.2026, Branch reste-m24)

### W2: Alle in die nächsthöhere Klasse setzen (04 Nr. 63)

- Fachkern `klassen/Klassenaufstieg` sucht die nächsthöhere angebotene Klasse mit demselben Bogen. Die Reihenfolge kommt aus `Regelwerksdefinition.aufstieg`: DSB SpO 0.7.1.1, DBSV WKO 1.11.3, World Archery Book 2 4.2, DFBV 4.2 bis 4.6.
- Server `teilnehmer/KlassenaufstiegService`, `GET` und `POST /api/turnier/{id}/klassen/{nummer}/aufstieg`. Die Bestätigung schickt mit, was die Vorschau gezeigt hat. Hat sich inzwischen etwas geändert, wird niemand umgesetzt.
- Wer ein Ergebnis hat, in einer festen Mannschaft steht, dort schon gemeldet ist oder wessen Finale begonnen hat, bleibt. Der Grund steht in der Vorschau. Abgemeldete bleiben auch.
- Kein Wechsel, sondern ein Hinweis: Das Regelwerk nennt keine höhere Klasse, sie wird nicht angeboten, oder es gilt die Klasseneröffnung des DBSV in W3. Beim DBSV ohne Meisterschaft gibt es die Klasseneröffnung nicht, dort bietet W2 den Wechsel an (Annahme).

### W3: Limitrechner nimmt die Plätze aus W1

- Reihenfolge je Klasse (`Limitrechner.klassenplaetze`): eigene Zahl im Limitrechner, dann die Plätze aus W1, sonst der Anteil der Meldungen. Bestätigte Limits ändern sich nie von selbst.
- Die Plätze aus W1 gelten, solange Scheiben und Schützen je Scheibe dieselben sind wie dort. Wer hier andere Gesamtzahlen eingibt, plant neu, dann zählt der Anteil der Meldungen (Annahme).
- Krumme Zahlen bleiben: 10 Plätze sind 10 Plätze, auch wenn sie 3 Scheiben zu 4 brauchen.

### Checkliste zum Probelauf mit Liga

- `17_Checkliste_Probelauf.html` hat einen Teil 3: Startnummern, Meldezettel drucken, ausschneiden und ausfüllen, Matchzettel je Verein, Eingabe am Tablet, Tabelle auf dem Fernseher. Als PDF gedruckt sind es genau 3 Seiten.

### Geprüft

- README auf dem Endstand, 04 Nr. 4 und 13 erledigt, Nr. 56 vom Anwender bestätigt.
- Tests: Fachkern 372, Server 394 (Messung übersprungen), Oberfläche 154.
- Im Browser mit eigenem Datenordner: Bezirksmeisterschaft mit vier Klassen. Vorschau, Abbrechen, Escape, Umsetzen, Klasse ohne höhere Klasse. Im Limitrechner Plätze aus W1, bestätigtes Limit, eigene Zahl und zurück.
- Nicht geprüft: echtes Tablet und echter Drucker.

### Installationspaket

- `installer/ausgabe/ApollonNeu-0.1.0-Windows.zip` aus Commit 42fff3a (127 MB, Datenbank bis V60, erstmals mit den Lizenztexten). Gebaut in einer Kopie, das vorige Paket liegt daneben mit dem Zusatz `alt-2026-12-27-spaetabend`.
- Aus dem ZIP entpackt und mit leerem Datenordner gestartet: alle 60 Migrationen, W2 und W3 wie oben und eine Liga mit 4 Mannschaften bis zum ersten amtlichen Match. `installieren.cmd` wurde nicht ausgeführt.

## Logo, Java 25, Spring Boot 4.2.1 und Lizenzen (27.12.2026, Branch java25)

### Umstellung

- Eigenes Logo für Programm, Verknüpfungen, Browser und „Über Apollon“.
- Zwischenschritt Spring Boot 3.5.16, danach 4.2.1 mit den neuen Startern für Web MVC, Flyway und Tests. `MigrationTest` beweist, dass eine leere Datenbank alle 60 Migrationen bekommt.
- Jackson 3 mit den Vorgaben von Jackson 2 (`use-jackson2-defaults`). `api/Fehlerantwort` ergänzt `type` und `instance`, die Spring 7 sonst weglässt. `AlterStandTest` liest Sicherung, Turniervorlagen, Meldedatei und Prüfsummen aus dem alten Stand.
- H2 bleibt auf 2.2.224 und läuft mit Hibernate 7.4 und Flyway 12.11.
- Java 25 als Ziel. `start.cmd` lehnt älteres Java mit klarer Meldung ab, `installer-bauen.cmd` jedes JDK außer Temurin 25. Temurin bringt keine `jmods` mit, die Module stehen deshalb im Skript und werden nach dem Bau geprüft.

### Lizenzen

- 88 fremde Bibliotheken im JAR. 75 bringen ihren Lizenztext mit, für 13 liegt er aus dem Quellprojekt genau zur Version in `installer/lizenztexte` (Herkunft und Prüfsumme in `HERKUNFT.txt`). Logback legt nur einen Hinweis bei, die vollen Texte stammen von der Eclipse Foundation und von GNU.
- `QUELLTEXTE.txt` im Paket nennt Java und 9 Bibliotheken unter LGPL, MPL oder EPL. Alle Adressen am 27.12.2026 aufgerufen, die Quellpakete auf Maven Central enthalten wirklich Quelltext.
- `MitgelieferteBibliothekenTest` vergleicht das fertige JAR mit `lizenzen.md`, `lizenztexte` und `QUELLTEXTE.txt`, in beide Richtungen und mit Versionen. Mit vier absichtlichen Fehlern erprobt.

### Geprüft

- Tests: Fachkern 372, Server 407 (vorher 394), Oberfläche 156 (vorher 154). Übersprungen ist nur die Messung der Sicherung, sie lief einzeln und ist grün. Der Test mit der echten `Apollon_11_4.mdb` lief mit.
- Vergleich altes gegen neues Programm mit erfundenen Turnieren, Finale und Liga: 341 von 341 Antworten gleich (JSON, CSV, Text aller PDF). Bild der 160 PDF-Seiten: anders sind nur Uhrzeit und QR-Codes, weil der Test einen anderen Port benutzt.
- Kopie der echten Datenbank: altes Programm, neues Programm, danach dieselbe Kopie wieder im alten. Je 214 Antworten, alle gleich. Das Original ist unverändert (Prüfsumme).
- Mit dem neuen Paket: alte Sicherung zurückgespielt (Neustart in 2 Sekunden, auch mit offenem Monitor), neue Sicherung, `.mdb`, Excel, CSV, Hochladen gegen den Testserver, „Verbindung testen“ gegen eine nachgebaute API und mit ungültigem Schlüssel gegen die echte Adresse, Eingabe im Browser in Tabletgröße mit offenem Monitor.
- Kleine Unterschiede: Der Titel bei zu großen Dateien heißt „Content Too Large“, die Oberfläche zeigt ihn nicht. Der Ersatzname einer Datei im Kopf `filename=` ist jetzt reines ASCII, der richtige Name in `filename*` ist gleich.
- Nicht geprüft: echtes Tablet, echter Drucker, echter Webserver, KI mit gültigem Schlüssel, `installieren.cmd`.

### Installationspaket

- `installer/ausgabe/ApollonNeu-0.1.0-Windows.zip` aus Commit 8b8f7cc, gebaut in einer Kopie. Das vorige Paket liegt daneben mit dem Zusatz `alt-2026-12-27-java21`.
- 118 MB statt 127 MB, eingebautes Java 117 MB statt 150 MB. Start im Mittel 6,9 statt 10,8 Sekunden (je drei Starts am selben Rechner).
- Am selben Abend auf dem Endstand neu gebaut (Commit 0247080): `apollon-neu.jar` mit `start.cmd neu` und das Paket mit allen Tests (Fachkern 372, Server 407). Aus dem ZIP mit leerem Datenordner gestartet. Das Paket davor trägt den Zusatz `alt-2026-12-27-java25`.

## Finale mit Freilosen (28.12.2026, Branch finale-freilos)

### Fehler

- Bei 3 Schützen im Viererfeld blieb das Match um Platz 3 mit dem Verlierer des Halbfinales allein stehen. Es ließ sich nicht starten, das Finale wurde nie fertig und die Ergebnisliste zeigte die Plätze der Qualifikation. Ebenso hing ein Finale mit 2 Schützen und im Achterfeld nach World Archery mit 3.
- Ursache: Freilose gab es nur in Runde 1, nur mit leerer Seite B und nur beim Erstellen des Baums.
- Dabei gefunden: Die Station Finale blieb auf „begonnen“, solange eine Klasse mit Finale gar keine Schützen hatte. Jetzt gilt dieselbe Regel wie bei der Rückfrage vor dem Abschluss.

### Umsetzung

- Fachkern: `finale.Freilose` rechnet aus der Besetzung von Runde 1, welches Match ein Freilos ist und welches entfällt, für jede Runde und beide Seiten. Ein Gegner, der nur noch nicht feststeht, ist kein Freilos. `Matchstatus.freilos`: so amtlich wie das Match, aus dem der Vorhandene kommt.
- Server: V61 mit `finalmatch.ausgang` (FREILOS, ENTFALLEN, NICHT_ANGETRETEN). `FinaleService.freiloseNachziehen` läuft nach jeder Änderung im Baum. Wird das Halbfinale berichtigt, wechselt der Dritte mit. Ein Freilos zählt nicht als begonnen.
- Alte Finalbäume ergänzt `FreiloseBeimStart` beim Programmstart, mit Eintrag im Änderungsprotokoll. Abgeschlossene Turniere bleiben, wie sie sind, bis das Büro sie wieder öffnet.
- „Gegner nicht angetreten“ im Zettel des Matches, mit Rückfrage und zum Zurücknehmen (04 Nr. 88, für DSB, DBSV und DFBV eine Annahme).
- Anzeige „Platz 3 ohne Gegner“ in W7, am Tablet, im Finalbaum und auf dem Monitor. Kein Zettel für ein Freilos. Ein entfallenes Match um Platz 3 fehlt überall.
- `alterstand/antworten/turnier-2-finale.json` hat die zwei neuen Felder `entfallen` und `nichtAngetreten`, sonst ist die Datei gleich.

### Geprüft

- Die neuen Tests liefen zuerst gegen den alten Stand, die gemeldeten Fälle waren rot. Jetzt Fachkern 378 (vorher 372), Server 427 (vorher 407), Oberfläche 159 (vorher 156).
- Im Browser mit eigenem Datenordner: 3 Schützen von W1 bis zur Urkunde, mit „Gegner nicht angetreten“ und Zurücknehmen, Tablet, Finalbaum und Monitor.
- Mit dem Programm vom 27.12.2026 hängende Finals erzeugt und mit dem neuen geöffnet: Die offenen sind fertig, das abgeschlossene bleibt und wird beim Wiederöffnen ergänzt.
- Kopie der echten Datenbank: Dort hingen zwei Finals in einem offenen Turnier. Beide sind nach dem Start fertig (Plätze 1, 2 und 3 aus dem Finale). Teilnehmer, Zettel und die sechs übrigen Matches sind gleich. Das Original ist unverändert (Prüfsumme).
- Mannschaften und Mixed: Das Feld ist nie größer als die Zahl der Teams, ein Freilos entsteht dort nur, wenn ein Team im Baum fehlt. Geprüft im Test.
- Einmal schlug `FinalpfeileTest` beim Aufbau fehl, weil die Einspruchsfrist von 0 Minuten noch lief. Das geht nur, wenn die Uhr des Rechners zurückspringt. Danach nicht wieder aufgetreten, die Ursache ist nicht belegt.
- Nicht geprüft: echtes Tablet, echter Drucker.

### Installationspaket

- `installer/ausgabe/ApollonNeu-0.1.0-Windows.zip` aus Commit a579106 (118 MB, Datenbank bis V61), gebaut in einer Kopie mit allen Tests. Aus dem ZIP mit leerem Datenordner gestartet, ein Finale mit 3 Schützen wird dort fertig. Das vorige Paket liegt daneben mit dem Zusatz `alt-2026-12-27-nacht`.

## Eigener Stil für Oberfläche und Monitor (22 N1, 28.12.2026, Branch stil)

### Umsetzung

- V62 mit Tabelle `stil` (eine Zeile, Werte in Spalten). Beim Umschalten auf „Standard“ bleiben die eigenen Werte gemerkt.
- `server/stil`: `Farbe` (Mischen, Kontrast nach WCAG), `Stil` (Werte und ihre Prüfung), `StilCss` (Token und Lesbarkeit), `StilService`. `/stil.css` ist beim Standard leer. Unlesbare Werte in der Datenbank, z. B. aus einer von Hand geänderten Sicherung, ergeben den Standard.
- `design.css` und `styles.css`: Nur die einstellbaren Farben sind jetzt Token, dazu Schriftart und Schriftgröße. Neu sind die Token `--mo-` für Monitor, Finalbaum auf dem Monitor und Liga.
- Seite „Stil“ mit zwei Karten und Vorschau. Kontraste, abgeleitete Farben und Vorschau rechnet der Server.

### Annahmen

- Die drei Stufen der Schriftgröße heißen Normal, Groß und Sehr groß (Faktor 1, 1,1 und 1,2). Normal ist der Standard.
- Schriftarten: Standard, Arial, Verdana, Trebuchet, Cambria. Georgia ist nicht dabei, ihre Null sieht aus wie ein kleines o.
- Farbe für Knöpfe und Links ist eine einzige. Weil Links auf weißen Karten lesbar sein müssen, lässt sich eine helle Farbe wie Gelb nicht speichern.
- Ein eigener Stil am Monitor gibt auch den Überschriften der Liga seine Farbe, im Standard bleiben sie weiß. Auf hellen Karten werden Grün, Rot und Orange dunkler, ihre Bedeutung bleibt.
- Der Finalbaum auf dem Handy (`/finale`) gehört zur Oberfläche, nur der auf dem Monitor zum Monitor.
- Werte eines ausgeschalteten Stils müssen gültige Farben sein, aber nicht lesbar. Zu sehen sind sie nirgends.

### Geprüft

- Tests: Fachkern 378, Server 441 (vorher 427), Oberfläche 163 (vorher 159). Kein Test entfernt. `MigrationTest` verlangt jetzt mindestens 62 Migrationen.
- Standard: 29 Seiten vor und nach dem Umbau Punkt für Punkt verglichen (Startseite, Wizards, Tablet, Monitor, Finalbaum, Liga, Druckansichten). Gleich bis auf 1 Bildpunkt im Scheibenplan, der auch zwischen zwei Läufen des alten Standes abweicht. Auf der Startseite kommt der Eintrag „Stil“ dazu, für den Vergleich war er ausgeblendet.
- Nur Oberfläche bunt: Monitor, Liga-Monitor und Druckansichten bleiben gleich. Nur Monitor bunt: Oberfläche, Tablet und Druckansichten bleiben gleich.
- HTML-Datei der Ergebnisse mit und ohne bunten Stil gleich. Ergebnisliste als PDF bis auf Erstellzeit, Kennung und zufällige Schriftkürzel gleich.
- Migration an einer Kopie der echten Datenbank, das Original ist unverändert (Prüfsumme).
- Nicht geprüft: echtes Tablet, echter Fernseher.

### Installationspaket

- `installer/ausgabe/ApollonNeu-0.1.0-Windows.zip` aus Commit 45cc083 (118 MB, Datenbank bis V62), gebaut in einer Kopie mit allen Tests. Mit leerem Datenordner gestartet: Der Standard ist leer, ein eigener Stil gilt nach dem Neustart weiter, schlecht lesbare Farben werden abgelehnt. Das vorige Paket liegt daneben mit dem Zusatz `alt-2026-12-28`.
- Die ersten zwei Läufe brachen ab, einmal mit zwei roten Tests (`FinaleControllerTest`, `GleichstandControllerTest`), einmal mit einem (`FinalpfeileTest`). Der dritte Lauf mit demselben Stand war grün. Es liegt an der Aushangfrist und der Rundung des Zeitpunkts, nicht am Stil, und steht als offener Punkt in `13` unter E. Damit ist wahrscheinlich auch der Fehler von `FinalpfeileTest` beim Finale mit Freilosen erklärt, die dort vermutete zurückspringende Uhr ließ sich nicht messen.

## Restarbeiten (31.12.2026, Branch restarbeiten)

### Mixed-Teams auf Antrag (04 Nr. 89 bis 91)

- Das automatische Bilden ist weg (Knopf, Schnittstelle, `Mixedbildung.bilde`). Teams legt nur das Büro an, in Station 2 oder 6, auch aus verschiedenen Vereinen und ohne Verein. Vorhandene Teams bleiben und lassen sich auflösen.
- Bei einer Meisterschaft nach DSB steht am Team der Hinweis auf SpO 0.7.2.2. Gesperrt wird nicht.
- Beide Vereine stehen überall, wo ein Verein steht. V63 macht dafür die Felder für Name, Verein und Auslosung länger. Der Finalzettel wird bei sehr langen Namen kleiner gesetzt, vorher gab es eine leere Seite.
- Kein Mannschaftsrekord für Teams aus zwei Vereinen (SpO 0.14.2). Annahme: Das gilt auch bei World Archery, DBSV und DFBV.
- Annahme: Bei Schützen mit und ohne Verein in einem Team zählt das als „nicht aus demselben Verein“, der Hinweis erscheint auch dort.
- Dabei gefunden und behoben: Station 7 blieb offen, wenn es gar kein Finale gab. Im Scheibenplan stand bei Schützen ohne Verein ein loses Komma.

### Aushang und Monitor

- Der Zeitpunkt des Aushangs wird vor dem Speichern auf Millisekunden abgeschnitten. `AushangZeitpunktTest` war ohne die Korrektur rot. `FinalpfeileTest`, `FinaleControllerTest` und `GleichstandControllerTest` liefen danach zwanzigmal hintereinander grün.
- Der Monitor mit `?durchgang=n` zeigt im Finale nur noch die Klassen dieser Startgruppe, auch in der Laufleiste (`MonitorFinaleStartgruppeTest`, `monitor.spec.ts`).

### Geprüft

- Tests: Fachkern 379 (vorher 378), Server 454 (vorher 441), Oberfläche 166 (vorher 163). Übersprungen ist nur die Messung.
- Im Browser: Kreismeisterschaft im Freien mit 8 Schützen und 4 Mixed-Teams, eines aus zwei Vereinen mit langen Namen und eines mit einer Schützin ohne Verein. Von Station 1 bis zur Urkunde, das erste Match am Tablet Pfeil für Pfeil, die Zettel dieses Matches und des Mixed-Finales im Büro. Import, Ergebnisse, Aushang und die übrigen Matches kamen über die Schnittstelle.
- Als Bild angesehen: Urkunden, Ergebnisliste, Siegerehrung, Finalzettel, Finalbaum und Monitor.
- Kopie der echten Datenbank: Sie enthält kein Turnier mehr, nur eine Liga. Alle Seiten der Liga öffnen ohne Fehler, die Antworten sind gleich wie mit der Version vom 28.12.2026. Das Original ist unverändert (Prüfsumme).
- Ersatz für die fehlenden Turniere: Mit der Version vom 28.12.2026 ein Turnier mit vier automatisch gebildeten Mixed-Teams angelegt und mit der neuen geöffnet. Alle Teams sind da, eines ließ sich auflösen, alle Stationen öffnen.
- Nicht geprüft: echtes Tablet, echter Drucker, echter Fernseher, `installieren.cmd`.

### Installationspaket

- `installer/ausgabe/ApollonNeu-0.1.0-Windows.zip` aus Commit 85fadcd (118 MB, Datenbank bis V63), gebaut in einer Kopie mit allen Tests. Aus dem ZIP mit leerem Datenordner gestartet. Das vorige Paket liegt daneben mit dem Zusatz `alt-2026-12-31`.

## Punkte B1 bis B11 (31.12.2026, Branch restarbeiten)

Auftrag des Anwenders: alle Punkte unter B in `13_Offene_Punkte.md` vor dem Zusammenführen nach main. Die Fragen dort unter D sind beantwortet (04, Bestätigungen vom 31.12.2026).

### Gebaut

- B1, B2, B11: Finalzettel für Teams haben unter jedem Pfeil ein Feld für das Kürzel des Schützen. Mannschaftslisten beim DBSV nennen alle Klassen der Wertung, Mixed heißt überall gleich.
- B3: Gleichstände im DBSV-Finale aller Bogenklassen klärt Station 6. An der Grenze des Finalfelds wird gestochen, sonst entscheidet das Los über die Setzposition. In den Klassen teilen sich Gleiche weiter den Platz.
- B4: Wildcard für die zwei Besten einer nicht eröffneten Klasse beim DBSV, in Station 3 (V66).
- B5: Station 7 fragt je Finalrunde nach der geplanten Uhrzeit. Sie steht auf Finalzetteln und im Finalbaum (V64).
- B6: Passt ein übernommener Rekord nach einer Korrektur nicht mehr, meldet Station 8 das und nimmt ihn auf Knopfdruck aus dem Stamm.
- B7: Rekorde auch für Mannschaften aus verschiedenen Bogenarten (World Archery Feld und 3D) und für Vereinsmannschaften, die je Klasse gewertet werden.
- B8: Bei Schießleitung rechts steht die letzte Scheibe in Scheibenplan und Auflagenplan oben rechts.
- B9: Foto des Papierzettels an der Eingabe und in der Zettelkontrolle (V67). Tablets laden nur hoch, ansehen und löschen darf der Laptop. Das Foto geht mit dem Turnier und mit dem Schützen.
- B10: Die Prüfung des Änderungsprotokolls erkennt auch, wenn am Ende Einträge fehlen (V65).

### Annahmen

04 Nr. 92 bis 95. Der Anwender hat alle vier am 31.12.2026 bestätigt.

### Geprüft

- Tests: Fachkern 386 (vorher 379), Server 466 (vorher 454), Oberfläche 169 (vorher 166). Kein Test entfernt. Übersprungen ist nur die Messung.
- Im Browser mit leerer Datenbank: Uhrzeiten und Finalbaum einer Mannschaft, Stechen und Los im DBSV-Finale, Wildcard, Schießleitung rechts, überholter Rekord aus dem Stamm, Foto hochladen an der Eingabe und ansehen in der Zettelkontrolle. Keine Fehler in der Konsole.
- Als Bild angesehen: Finalzettel mit Uhrzeit und Kürzeln (ein Blatt je Match) und Auflagenplan mit Schießleitung rechts.
- Migration an einer Kopie der echten Datenbank (V62 auf V67) ohne Fehler, das Original ist unverändert (Prüfsumme). Dazu ein Turnier mit der Version vom 28.12.2026 angelegt und mit der neuen geöffnet: Das Änderungsprotokoll bleibt vollständig und unverändert.
- Nicht geprüft: Foto mit der Kamera eines echten Tablets.

### Installationspaket

- `installer/ausgabe/ApollonNeu-0.1.0-Windows.zip` aus Commit 02e40f0 (118 MB, Datenbank bis V67), gebaut in einer Kopie mit allen Tests. Aus dem ZIP mit leerem Datenordner gestartet und fünf Turniere angelegt. Das vorige Paket liegt daneben mit dem Zusatz `alt-2026-12-31-vormittag`.
