# 15 Import der alten Apollon-Datei (Aufgabe M15)

Stand 27.12.2026. Gelesen wurde eine Kopie von `../Apollon_11_4.mdb`, das Original ist unverändert. Zuordnung freigegeben (04 Nr. 78) und am selben Tag gebaut, Abweichungen stehen unter „Gebaut“.

## Wichtigster Befund

**Die vorhandene Datei enthält keine Turniere und keinen Namensstamm.** Alle Tabellen mit Ergebnissen, Mannschaften und Namen sind leer (`Grundtabelle`, `eGruppe1` bis `eGruppe6`, `mGruppe1` bis `mGruppe6`, `NamenTabelle`, `Einzel_Zusatz`). Es ist eine Datei, die für das nächste Turnier geleert wurde. Gefüllt sind nur:

| Tabelle | Inhalt | Brauchbar |
|---|---|---|
| `Rekorde` | 58 Zeilen, 36 Einzel- und 23 Mannschaftsrekorde, alle als Halle eingetragen, 18 davon mit Rückfrage | ja |
| `Klassen` | 105 Klassen mit Nummer und SpO-Ziffer je Turniertyp | als Schlüssel für alles andere |
| `Verbände` | 20 Landesverbände, Kürzel wie in Apollon Neu | schon vorhanden (V46) |
| `verein_mann_klasse` | Klassengruppen der Vereinsmannschaften | Vorbild für M11 |
| `Temp`, `egr3kop` | Reste der letzten Meisterschaft: 210 und 98 Namen ohne Ergebnis | nein, Zwischenstände |
| `UrkundenText`, `Titel*`, `Starttabelle` | Texte der letzten Meisterschaft | als Muster für M14 |

**Alte Turniere liegen im Archiv, nicht in der `.mdb`.** Beim Archivieren schreibt Apollon 11 drei Dateien in den Ordner `Archivfiles` (Handbuch Kapitel 17): `Ergebnisse.xml`, `Turnierdaten.xml` und `Namen_v10_1.xlsx`. Der Import sollte darum beides lesen: die `.mdb` für ein Turnier, das gerade darin steht, und das Archiv für alles Ältere. Vermutlich tragen die XML-Dateien dieselben Tabellen und Spalten wie unten, geprüft ist das nicht. Ohne eine gefüllte Datei lässt sich Punkt 6 der Aufgabe (Summen und Plätze vergleichen) nicht prüfen.

## Zuordnung

### Vereine und Verbände

| Alt | Neu |
|---|---|
| `Verbände.LandV`, `Verband` | `landesverband.kuerzel`, `name` (nur Abgleich) |
| `VerNr.VereinV`, `VereinsNrV` | `verein.name`, `vereinsnummer` |
| `Land` an Schütze oder Teilnehmer | Landesverband des Vereins, bei Widerspruch in den Bericht |

### Schützen (`NamenTabelle`)

| Alt | Neu | Bemerkung |
|---|---|---|
| `NameT` | Vorname, Nachname | „Nachname, Vorname“ trennen. Ohne Komma in den Bericht, nicht raten |
| `VereinT`, `VereinsNrVT` | Verein | erst nach Nummer, dann nach Name |
| `Geb_datumT` | Geburtsdatum | |
| `Pass_NrT` | Passnummer | |
| `KlasseT` | Bogen und Geschlecht | über die Klassennummer `K_Zahl`, die Altersklasse wird aus dem Geburtsdatum gerechnet |
| `Quali_Einzel` | nicht übernehmen | gehört zu einem Turnier, nicht zum Schützen |

Gleiche Person: Passnummer, sonst Name, Verein und Geburtsdatum. Zusammengeführt wird wie in M4 nur nach Vorschau.

### Rekorde

| Alt | Neu |
|---|---|
| `Turniertyp` (H, F, E, D) | Runde Halle, Freiluft, Feld, 3D |
| `Kl_nr` | Klasse über `Klassen` |
| `E_Ges`, `E_Name`, `E_Verein`, `E_Datum`, `E_Ort` | Einzelrekord |
| `M_Ges`, `M_Name`, `M_Verein`, `M_Datum`, `M_Ort` | Mannschaftsrekord |

Die Ebene steht nicht in der Tabelle. Laut Handbuch 13.1 sind es Deutsche Rekorde (DR), das wird vor der Übernahme gefragt. Zeilen ohne Namen (16 Einzel, 35 Mannschaft) oder mit dem Namen „neu“ und 1 Ring (6 Einzel) sind Platzhalter und fallen weg, der Bericht nennt sie.

### Turniere

| Alt | Neu | Bemerkung |
|---|---|---|
| `Turnier_Typ.Turnier_typ`, `Anz_durchgang` | Runde, Zahl der Durchgänge | |
| `TitelG`, `Titel1` bis `Titel6` | Name, Ort, Veranstalter | freier Text, das Büro bestätigt |
| `Startzeit_durch` | Startgruppe mit Datum und Uhrzeit | freier Text, z. B. „Freitag 06.03.2026 10:00 Uhr“ |
| `eGruppe<n>` | Teilnehmer der Startgruppe n | `Start_Nr` „42B“ wird Scheibe 42, Position B |
| `Ring1` bis `Ring4` | Ergebnis je Durchgang | |
| `Zehn1`, `Neun1` und so weiter | Zähler je Durchgang | Bedeutung je Typ aus `Literale`: Halle 10 und 9, Freiluft X und 10, Feld 6 und 5, 3D 11 und 8 |
| `Gleich` | Stechen oder Los | nur im Bericht, in Apollon Neu nicht als Stechwert deuten |
| `Einzel_Zusatz` | Pass, Vereinsnummer, Geburtsdatum, Abmeldungen | über Gruppe und Startnummer |
| `mGruppe<n>`, `MannschaftsTabelle` | Mannschaften mit bis zu 4 Schützen | |
| Finaldatei (Final-Apollon) | nicht in dieser Datei | nur Endplätze, falls vorhanden |

Achtung bei der Freiluft: Apollon alt zählt zuerst X, dann 10. Apollon Neu speichert die Zähler je Regelwerk, die Reihenfolge wird beim Einlesen gesetzt und nicht über die Spaltennamen `Zehn` und `Neun`.

3D: Apollon alt zählt nach 11 die 8er, Apollon Neu nach SpO die 10er. Der zweite Zähler alter 3D-Turniere ist darum nicht vergleichbar. Vorschlag: Summe und 11er übernehmen, 8er nur im Bericht.

## Ablauf

1. Seite „Altes Apollon einlesen“ unter Stammdaten. Datei wählen, Apollon arbeitet nur auf einer Kopie.
2. Vorher automatisch sichern (M2).
3. Probelauf mit Bericht: was kommt neu, was gibt es schon, was passt nicht. Nichts wird still weggelassen.
4. Erst danach übernehmen, in der Reihenfolge Vereine, Schützen, Rekorde, Turnier. Alles oder nichts.
5. Turniere kommen als abgeschlossen. Jede Datei bekommt einen Fingerabdruck, ein zweiter Lauf legt nichts doppelt an.

## Technik

- Jackcess 4.0.8, Apache-Lizenz 2.0, 1,3 MB. Braucht dazu `commons-lang3` (0,7 MB) und `commons-logging` (0,1 MB), beide auch Apache 2.0. Das JAR wächst um rund 2 MB. Freigegeben am 27.12.2026 (04 Nr. 72).
- Die alte Datei enthält verknüpfte Tabellen auf einem Netzlaufwerk (Monitor und Terminals). Der Import folgt diesen Verweisen nie.
- Die Tabelle `ftp-parameter` enthält Zugangsdaten. Sie wird nicht gelesen.

## Gebaut (27.12.2026)

Seite `/altes-apollon`, auf der Startseite unter Stammdaten. Regeln in `domain/altdaten`, Lesen und Übernehmen in `server/altdaten`, Tabelle `alt_import` (V52).

Abweichungen von der Zuordnung oben, jeweils mit Grund:

| Stelle | Gebaut | Grund |
|---|---|---|
| Klasse | über die Klassennummer (Hunderter = Bogen, Rest = Klasse der SpO), nicht über `K_Zif` | `K_Zif` ist in der Datei fehlerhaft: Schüler B und C tragen dieselbe Ziffer, Blankbogen im Feld ist verschoben |
| Runde der Rekorde | `H` wird geprüft. Mehr Ringe als in der Halle möglich oder ein Datum im Sommer ergibt eine Rückfrage, vorgeschlagen wird „Im Freien“ | Alle 58 Zeilen tragen `H`, auch 696 Ringe und 1975 Ringe einer Mannschaft |
| Abmeldungen (`Einzel_nein`) | wird „geht nicht zur nächsten Meisterschaft“ | So meint es das Handbuch (18.3). Als Abmeldung vom Turnier fiele der Schütze aus der Wertung |
| Kein Ergebnis | als abgemeldet, steht nicht in der Ergebnisliste | Sonst bliebe das Turnier für immer ein Zwischenstand |
| Freiluft | Zählt die Datei die 10er ohne die X, werden sie zusammengezählt. Erkannt daran, dass jemand mehr X als 10er hat | Steht nirgends beschrieben, für die Plätze ist es gleich |

Was schon im Stamm steht, ändert der Import nie, Unterschiede nennt der Bericht. Gleiche Person: Der Name muss immer passen, auch bei gleicher Passnummer. Fehlt das Geburtsdatum auf einer Seite, fragt die Seite nach. Namen ohne Komma ergänzt das Büro auf der Seite.

### Geprüft

- Kopie der echten Datei: 59 Rekorde gelesen, 41 ohne Rückfrage, 18 mit. Prüfsumme des Originals vorher und nachher gleich.
- Erfundenes Turnier als `.mdb` und als XML: Ringe, Plätze und Mannschaft stimmen, Abweichungen durch Stechen nennt die Seite. Ein zweiter Lauf legt nichts doppelt an, auch nicht aus der anderen Dateiart. Bei einem Fehler wird nichts übernommen.

### Nicht geprüft

- **Ein echtes Archiv.** Auf diesem Rechner gibt es keines. Das Format von `Ergebnisse.xml` und `Turnierdaten.xml` ist angenommen: so, wie Access Tabellen als XML ausgibt, mit den Tabellennamen von oben. Passt es nicht, nennt die Seite die gefundenen Namen und übernimmt nichts.
- **Ein echtes Turnier** (14 M15 Punkt 6). Der Vergleich von Summen und Plätzen läuft bei jedem Import mit, mit echten Daten steht er aus.

## Fragen

1. Offen: Gibt es einen Ordner `Archivfiles` mit einem ganzen Turnier (`Ergebnisse.xml`, `Turnierdaten.xml`, `Namen_v10_1.xlsx`)? Dieselbe Namensdatei fehlt noch für M5.
2. Passt die Zuordnung? Ja (27.12.2026).
3. Sollen die Rekorde aus dieser Datei schon jetzt übernommen werden können? Sie sind das Einzige, was sich heute prüfen lässt. Ja, gebaut.
