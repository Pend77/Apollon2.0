# Neue Anforderungen (Anweisungen für Claude Code)

Stand 05.12.2026. Grundlage ist die Anforderungsliste des Anwenders vom 04.12.2026 und der Code mit Flyway V1 bis V15. Phase D am 05.12.2026 um Papierzettel, Finalzettel und Finalerfassung erweitert (Stand des Codes dann V25). Die Entscheidungen stehen in `04_Offene_Fragen.md` Nr. 20 bis 36.
Die Regelwerksdaten stehen in `08_Regelwerke.md`.

Entscheidungen des Anwenders vom 04.12.2026:

- KI nur als **optionaler Zusatz mit Internet** (Cloud-API). Ohne Netz läuft alles mit manueller Eingabe weiter.
- Auswählbare Regelwerke: **DSB (SpO), World Archery, DBSV, IFAA**.
- **Keine eigene Webseite.** Anleitungen und Hilfe kommen ins Programm.

## Regeln für alle Aufgaben

Es gelten die Regeln aus `CLAUDE.md` und `06_Umsetzung_Review.md`. Zusätzlich:

- Jede Aufgabe ist für sich baubar und testbar. Nach jeder Aufgabe `mvnw clean verify`, alle Tests grün.
- Vor jeder Aufgabe mit einer **(Entscheidung)** den Anwender fragen und die Antwort in `04_Offene_Fragen.md` eintragen.
- Neue Bibliotheken nur nach Rückfrage. Die Aufgaben nennen, welche gebraucht werden könnten. Bis zur Freigabe ohne bauen oder warten.
- Nach jeder Aufgabe `CLAUDE.md` (Stand, fachliche Eckpunkte), `01_Funktionslandkarte.md` und das Todo im `README.md` nachziehen.
- Fachregeln eines Regelwerks immer mit Fundstelle im Javadoc. Die Werte in `08_Regelwerke.md` sind gegen die Originale geprüft. Stellen mit „Offen“ oder „am PDF bestätigen“ vor dem Bau klären.

---

## Bestandsaufnahme

| Nr. | Anforderung | Stand | Wo im Code |
|---|---|---|---|
| 1 | Mehrere Regelwerke am Anfang wählbar | **fehlt**. Alles ist DSB-fest (`Turniertyp`, `Altersklasse`, `Bogenart`, `KlassenKatalog`, `Wertungsschema`) | Aufgabe B |
| 2 | Person will weitergemeldet werden oder nicht | **fehlt**. Es gibt nur Abmeldung Einzel und Mannschaft | Aufgabe E1 |
| 3 | Limitzahlen je Altersklasse eingeben oder aus Dokument, PDF der Gemeldetenliste | **teilweise**. `klasse.quali_ringe` und `klasse.quali_anzahl` gibt es (W1), `ErgebnisService.quali` berechnet die Liste. Es fehlen eigener Pflegedialog, Import und PDF | Aufgabe E2, E3 |
| 4 | KI für das Auslesen von Dokumenten | **fehlt** | Aufgabe I |
| 5 | Liveanzeige läuft bei langen Listen hoch und runter | **teilweise**. `monitor.ts` springt alle 12 s eine Bildschirmhöhe weiter und dann nach oben | Aufgabe C3 |
| 6 | Pfeile rot, grün und Strich für Positionswechsel | **fehlt** | Aufgabe C2 |
| 7 | Laufleiste mit laufenden Finals je Klasse | **fehlt** | Aufgabe C4 |
| 8 | Design wie von Apple | **fehlt**. Eigenes CSS mit Systemschrift ist da (`styles.css`), das ist die Grundlage | Aufgabe A3 |
| 9 | Mixed-Teams, Liga, Mannschaftsturniere | **teilweise**. Mixed-Teams werden automatisch gebildet, Mannschafts- und Mixed-Finale im Freien gibt es. Es fehlen Mixed von Hand, reine Mannschaftsturniere und Liga | Aufgabe H |
| 10 | Finalbaum live mit QR-Code auf dem Schießzettel | **teilweise**. Finalbaum in W7 und Matchzettel gibt es, eigener QR-Kodierer gibt es (`util/QrCode`). Es fehlen öffentliche Live-Ansicht und QR auf den Zetteln | Aufgabe D |
| 11 | Rekorde pflegen, Landes-, Bezirks-, Kreisrekorde, automatisch markieren | **teilweise**. Tabelle `rekord` (V1) und Schalter `turnier.rekorde` gibt es, aber keinen Service, keine Oberfläche, keine Markierung | Aufgabe F |
| 12 | Änderungshistorie gegen Regress | **teilweise**. `ergebnis_protokoll` hält Korrekturen der Ringe fest. Änderungen an Teilnehmern, Klassen, Stechen, Los, Finale und Abmeldungen werden nicht protokolliert. Beim Löschen eines Turniers geht das Protokoll verloren | Aufgabe A2 |
| 13 | Vor den Ergebnissen Scheibenpositionen und Startzeit oder Countdown | **fehlt** | Aufgabe C1 |
| 14 | Daten speichern: Rekorde, Ergebnisse, Turniere, Turnierkonzepte, Personen | **teilweise**. Schützen und Vereine sind dauerhafter Stamm, Turniere mit Ergebnissen bleiben bis zum Löschen. Es fehlen Turniervorlagen, Kopieren eines Turniers und das modulare Turnier | Aufgabe G |
| 15 | Landesflagge bei internationalen Turnieren auf Monitor und Papier | **fehlt**. Der Schütze hat kein Feld für die Nation | Aufgabe C5 |
| 16 | Eigene Webseite mit Download und Anleitungen | **entfällt** nach Entscheidung. Ersetzt durch Hilfe im Programm | Aufgabe J |
| 17 | Der unterschriebene Papierzettel ist führend vor dem elektronischen Ergebnis (Nachtrag 05.12.2026) | **teilweise**. Die Zettelkontrolle (`ergebnis/ZettelService`) erfasst den Zettel blind und vergleicht. Bei Abweichung darf das Büro aber „Tablet gilt“ wählen. Unterschriften werden nicht erfasst, vorläufige und amtliche Ergebnisse werden nicht unterschieden | Aufgabe D1 |
| 18 | Schießzettel für das Finale (Nachtrag 05.12.2026) | **fehlt**. „Matchzettel drucken“ in W7 druckt nur die Seite über den Browser | Aufgabe D2 |
| 19 | Vollständige Erfassung der Finals im Satzmodus (Nachtrag 05.12.2026) | **teilweise**. `Finalmatch` speichert nur Summen je Satz bzw. Passe (`passen_a`, `passen_b`) und den Stechpfeil als Text. Eingabe nur im Büro in W7, keine Pfeile, kein Tablet, kein Zettelabgleich | Aufgabe D3 |

Grundlage für mehrere Aufgaben (E3, F, A2, D) ist PDF. OpenPDF ist freigegeben, aber noch nicht eingebunden (Aufgabe A1).

## Reihenfolge

| Phase | Aufgaben | Warum zuerst |
|---|---|---|
| A Grundlagen | A1 PDF, A2 Änderungshistorie, A3 Designsystem | Alle späteren Seiten nutzen PDF, Protokoll und das neue Design |
| B Regelwerke | B1 bis B7 | Größter Umbau im Fachkern. Alles Spätere soll schon regelwerksneutral gebaut werden |
| C Liveanzeige | C1 bis C5 | Sichtbarster Nutzen am Turniertag |
| D Papier führt, Finale | D1 bis D5 | D1 ändert die Zettelkontrolle für alle Runden. D2 und D3 bauen darauf auf, D4 und D5 brauchen die Daten aus D3 |
| E Weitermeldung | E1 bis E3 | |
| F Rekorde | F1 bis F3 | braucht B (Rekord je Regelwerk) und A1 |
| G Vorlagen | G1, G2 | |
| H Turniermodelle | H1 bis H3 | Liga braucht vorher eine Entscheidung |
| I KI | I1, I2 | Zusatz, alles muss vorher ohne KI gehen |
| J Hilfe | J1 | begleitend, am Ende vollständig |

---

# Phase A: Grundlagen

## Aufgabe A1: PDF mit OpenPDF

**Ziel.** Der Server erzeugt PDF-Dateien selbst. Der Druckdialog des Browsers bleibt als Ausweg für die vorhandenen Druckansichten.

1. OpenPDF in `apollon-server/pom.xml` aufnehmen (freigegeben, 04_Offene_Fragen Nr. 16). Schriften lokal einbetten.
2. Paket `server/pdf` mit einer kleinen Bausteinschicht: `PdfDokument` (Kopf mit Logo und Titel, Fußzeile mit Seite x von y, Stand und Uhrzeit), `PdfTabelle`, `PdfQr` (SVG aus `util/QrCode` als Vektor zeichnen, keine neue Bibliothek).
3. Endpunkt `GET /api/turnier/{id}/pdf/{dokument}` liefert `application/pdf` mit sprechendem Dateinamen.
4. Zuerst nur die Ergebnisliste als PDF. Die übrigen Drucksachen folgen in den Aufgaben, die sie brauchen.

**Tests:** Ergebnisliste als PDF hat die richtige Seitenzahl und enthält Namen und Summen (Text per OpenPDF auslesen).

## Aufgabe A2: Änderungshistorie

**Ziel.** Jede Änderung nach Beginn des Turniertags ist nachvollziehbar: wer, wann, was, alter und neuer Wert, warum. Das Protokoll ist nicht veränderbar und überlebt das Löschen eines Turniers als PDF.

**Fachlich:**
- Protokolliert wird ab dem ersten Ergebnis eines Turniers: Ergebnisse, Pfeile, Zettelentscheidungen, Teilnehmer (Klasse, Verein, Abmeldung, Auflage, Startplatz, Höhermeldung, Weitermeldung), Mannschaften, Stechen, Los, Finalgröße, Finalmatches, Rekordübernahme.
- Nach dem ersten Aushang einer Ergebnisliste verlangt jede Änderung eine **Begründung** (Pflichtfeld, Frage: „Warum wird das geändert?“).
- Nach dem Abschluss des Turniers sind Änderungen nur mit Begründung und Bestätigung möglich. Die Ergebnisliste bekommt dann einen Vermerk „geändert am …“.

**Server:**
1. Migration `V16__aenderung.sql`: Tabelle `aenderung(id, turnier_id, zeitpunkt, geraet, objekt, objekt_id, feld, alt, neu, grund, pruefsumme)`. Kein Fremdschlüssel auf das Turnier, damit das Protokoll beim Löschen bleiben kann.
2. `pruefsumme` ist SHA-256 über den Datensatz und die Prüfsumme des Vorgängers im selben Turnier (Kette). So fällt jede nachträgliche Änderung in der Datenbank auf. `AenderungService.pruefen(turnierId)` meldet einen Bruch.
3. Ein `AenderungService.protokolliere(...)` wird aus den Services aufgerufen, nicht über JPA-Listener. So steht die Begründung zur Verfügung. Hibernate Envers wäre eine neue Bibliothek, deshalb nicht.
4. `geraet` ist die Absenderadresse plus Rolle (Laptop, Tablet Scheibe 7).
5. `ergebnis_protokoll` bleibt bestehen. Neue Einträge laufen zusätzlich in `aenderung`. Eine Migration übernimmt die alten Einträge.
6. Es gibt keine API zum Ändern oder Löschen von `aenderung`. `TurnierLoeschService` fragt vor dem Löschen, ob das Protokoll als PDF gesichert werden soll, und löscht die Einträge erst danach. **(Entscheidung)** Wie lange soll das Protokoll mindestens aufbewahrt werden? Vorschlag: bis zum Löschen des Turniers, mit PDF.

**Angular:** W8 neue Seite „Änderungen“ mit Filter nach Art und Person, Export als PDF. Begründungsdialog als gemeinsamer Baustein.

**Tests:** Korrektur nach Aushang ohne Begründung wird abgewiesen. Manipulierter Datensatz wird von `pruefen` erkannt. Protokoll bleibt nach dem Löschen eines Turniers als PDF erhalten.

## Aufgabe A3: Designsystem im Stil von Apple

**Ziel.** Ruhige, klare Oberfläche nach den Grundsätzen der Apple Human Interface Guidelines: viel Weißraum, große Titel, wenige Farben, deutliche Hierarchie, weiche Übergänge. Keine Apple-Schriften oder Apple-Icons einbinden (Lizenz). `system-ui` zeigt auf Apple-Geräten ohnehin San Francisco.

1. `styles.css` in Design-Token umbauen: Farben (hell und dunkel über `prefers-color-scheme`), Abstände in 4er-Schritten, Radius 12 und 20 px, Schatten in zwei Stufen, Schriftgrößen wie „Large Title, Title, Headline, Body, Footnote“.
2. Bausteine: Knopf (gefüllt, getönt, schlicht), Segmentsteuerung statt Auswahlknöpfen, Listen mit gruppierten Zeilen, Karten, Schalter, Blatt (Dialog von unten auf dem Tablet), Fortschrittsring statt Ampelpunkt.
3. Ablaufleiste als Seitenleiste auf dem Laptop, als Tab-Leiste auf dem Tablet.
4. Monitor bekommt ein eigenes dunkles Thema mit großer Schrift, ruhiger Animation und `prefers-reduced-motion`.
5. Druckansichten bleiben schlicht schwarz auf weiß.
6. Wappen einbinden wie im README-Todo (Verein, Kreis, Bezirk, Landesverband).

**Vorgehen:** Erst einen Entwurf von Startseite, einem Wizard-Schritt, der Tablet-Eingabe und dem Monitor bauen und dem Anwender zeigen. Erst nach Freigabe alle Seiten umstellen. Icons als eigene SVG-Dateien im Projekt.

**Tests:** vorhandene Vitest-Tests bleiben grün. Tastaturbedienung und Kontrast nach WCAG AA prüfen.

---

# Phase B: Regelwerke

**Ziel.** In W1 Schritt 1 fragt Apollon zuerst „Nach welchem Regelwerk wird geschossen?“ mit DSB, World Archery, DBSV, IFAA. Danach bietet W1 nur die Runden, Klassen, Auflagen und Finalformen dieses Regelwerks an. Ein Turnier hat genau ein Regelwerk, es ist nach dem ersten Teilnehmer nicht mehr änderbar.

Grundsatz: Erst umbauen ohne Verhaltensänderung (DSB bleibt bitgleich), dann Regelwerk für Regelwerk ergänzen.

## Aufgabe B1: Regelwerk als Begriff im Fachkern (ohne Verhaltensänderung)

1. Neues Paket `de.apollon.domain.regelwerk` mit Enum `Regelwerk { DSB, WA, DBSV, IFAA }` und Schnittstelle `Regelwerksdefinition`:
   - `List<Runde> runden()` (ersetzt auf Dauer `Turniertyp`, siehe B2)
   - `List<Bogenklasse> bogenklassen(Runde)`, `List<Altersgruppe> altersgruppen()`
   - `Altersgruppe altersgruppe(LocalDate geburt, LocalDate stichtag, boolean folgendesSportjahr)`
   - `KlassenKatalog katalog(Runde, Ebene)`
   - `Rundenvorgabe rundenvorgabe(Runde, Klasse, Auflage)`
   - `Gleichstandsregel gleichstand(Runde)`
   - `Optional<Finalregel> finale(Runde, Wettbewerb)`
   - `Mannschaftsregel mannschaft(Runde)`, `Klasseneroeffnung eroeffnung()`, `Rekordregel rekorde()`
2. `DsbRegelwerk` setzt die Schnittstelle mit den vorhandenen Klassen um (`Klassenermittlung`, `KlassenKatalog`, `Wettkampfvorgabe`, `Rundenvorgabe`, `Finaltabelle`, `Matchformat`, `Hoehermeldung`). Diese Klassen wandern nach `regelwerk/dsb` oder werden von dort aufgerufen.
3. Server und Angular fragen nur noch `Regelwerksdefinition`, nie direkt `Altersklasse` oder `Bogenart`.
4. Migration `V17__regelwerk.sql`: `turnier.regelwerk VARCHAR(10) NOT NULL DEFAULT 'DSB'`.

**Tests:** alle 111 Fachkern- und 64 Servertests bleiben unverändert grün. Ein neuer Test prüft, dass `DsbRegelwerk` dieselben Klassen liefert wie bisher `KlassenKatalog.standard`.

## Aufgabe B2: Runden, Bogenklassen und Altersgruppen als Daten

Die heutigen Enums sind DSB-fest. Sie werden zu Werttypen, die jedes Regelwerk selbst liefert.

1. `Runde` (Record): Schlüssel, Name, Disziplin (`SCHEIBE_HALLE`, `SCHEIBE_FREI`, `FELD`, `WALD`, `DREI_D`), Zahl der Distanzen bzw. Ziele, Entfernungseinheit (`METER`, `YARD`), Eingabeart (siehe B3), Gruppengröße min und max je Scheibe oder Ziel.
2. `Bogenklasse` (Record): Schlüssel, Kürzel, Name, Gruppe (z. B. DBSV „mit Visier“), Visier ja oder nein.
3. `Altersgruppe` (Record): Schlüssel, Kürzel, Name, Altersregel, national ja oder nein.
4. `Turniertyp` bleibt als DSB-Runde erhalten, bis alle Aufrufer umgestellt sind. Danach als `@Deprecated` markieren.
5. Datenbank: `klasse` bekommt `regelwerk`, `bogenklasse`, `altersgruppe`, `runde` als Schlüssel (VARCHAR). Migration füllt die Werte aus `bogenart` und `altersklasse` mit den DSB-Schlüsseln. Alte Spalten erst später entfernen.
6. Klassennummern: Der DSB behält die SpO-Ziffern. WA, DBSV und IFAA bekommen Kürzel als Nummer, z. B. WA `RU18W` (Book 2, 4.4), DBSV `Rc-U15-w`, IFAA (DFBV) `01` für Longbow Herren (DFBV 5.1). **(Entscheidung)** Soll das Kürzel oder eine laufende Nummer auf Startkarte und Liste stehen?

## Aufgabe B3: Allgemeine Wertung und Gleichstand

1. `Gleichstandsregel` ersetzt `Wertungsschema.zaehler1/zaehler2`. Sie ist eine Liste von `Kriterium`:
   - `Anzahl(Set<String> werte)`, z. B. DSB Halle `{10}`, dann `{9}`. DBSV Feld `{5,6}`, dann `{6}`. DBSV Wald `{15,15X}`, dann `{X-Werte}`.
   - `SummeAndererRunde(Runde)`, für DBSV 3D Wald (Summe der 3D-Jagdrunde zuerst, WKO 10.7.4).
   - `AnzahlTreffer()`, für IFAA (DFBV) zuerst die Zahl der getroffenen Pfeile (DFBV 7.1.4).
   - `Sonderverfahren(KO_RUNDE)`, wenn danach noch Gleichstand ist (DFBV 7.2). W6 führt es wie ein Stechen.
2. `Ergebnis` speichert statt zwei Zählern eine Map `Kriterium -> Anzahl`. Migration: `zaehler1` und `zaehler2` bleiben als Spalten, neue Spalte `zaehler3`. Drei Zähler sind nötig, weil der DFBV Treffer, dann X, dann 5er zählt. Für DBSV 3D kommt die Summe einer anderen Runde dazu.
3. Neue **Eingabeart „Treffer nach Pfeil“** für DBSV Wald, DBSV 3D und IFAA Animal: Je Ziel wird erfasst, mit dem wievielten Pfeil welche Zone getroffen wurde (oder kein Treffer). Der Fachkern rechnet daraus die Punkte nach der Tabelle des Regelwerks (`Zonenwertung`). Die Tablet-Eingabe zeigt dafür je Ziel drei große Knöpfe für den Pfeil und dann die Zonen.
4. DFBV Doppelhunter: 2 Pfeile je Ziel, beide zählen, Zonen 10, 8, 5. DFBV Hunter und DBSV 3D Jagd: 1 Pfeil. DFBV 3D Drei-Pfeil: drei Zonen, Werte je Pfeilnummer.
5. `Rangliste.berechne` nimmt die `Gleichstandsregel` statt des `Wertungsschema`.

**Tests:** je Regelwerk mindestens ein Gleichstand nach Tabelle in `08_Regelwerke.md`. DBSV Wald: 2. Pfeil in der äußeren Killzone ergibt 10. IFAA Animal: 3. Pfeil Wound ergibt 10. DBSV 3D: Gleichstand in der Waldrunde wird über die Jagdrunde aufgelöst.

## Aufgabe B4: World Archery

Daten aus `08_Regelwerke.md` Abschnitt 1 (Book 2 bis 4, Stand August und September 2026, geprüft).

1. `WaRegelwerk` mit Runden 18 m (Halle und Freiluft), Freiluft 72 Pfeile (Entfernung je Kategorie), Feld, 3D. Die 1440 Runde nur als freie Runde, weil Book 2 die Entfernungen je Klasse nicht nennt.
2. Klassen U15, U18, U21, Women und Men, 50+ nach dem Jahr des Geburtstags. Kategoriekürzel wie in Book 2 Art. 4.4 (`RU18W`).
3. Bogenarten je Disziplin: Longbow und Traditional nur im 3D (im Feld nur Freizeitrunde mit Hinweis), Recurve nicht im 3D.
4. Gleichstand: lange Entfernung X, dann 10er. Kurze Entfernung 10er, dann 9er. Feld 6er, dann 5er. 3D 11er, dann 10er.
5. Finale Scheibe wie DSB, Größen 8 bis 104 mit Freilosen. Feld und 3D: Elimination der besten 24 über 6 Ziele, dann Halbfinale und Medaillen über 4 Ziele.
6. Feld-Pflöcke gelb, blau, rot nach Tabelle.
7. Rekordregel: mindestens 1 Ring mehr, bei voller Ringzahl ab 30 m ein X mehr.

**Tests:** U18 für Geburtsjahr 2009 im Turnier 2026. Recurve 50+ schießt 60 m. Feldpflock Barebow U18 gelb. Longbow ist im Feld nur mit Freizeit-Hinweis wählbar. Feld-Gleichstand nach 6ern.

## Aufgabe B5: DBSV

Daten aus `08_Regelwerke.md` Abschnitt 2 (WKO 2026-1, geprüft).

1. `DbsvRegelwerk` mit den Runden 144er (auch halbe und Short Metric), 720er, 900er, Halle 18 und 25 m, Feld, Wald, FeWa, 3D Wald, 3D Jagd. FeWa vorher in WKO Teil 9 lesen und in `08` ergänzen.
2. Bogenklassen Rc, Cu, Cb, Bb, Jb, Lb, Pb, Kb (Kompositbogen). Altersklassen U10, U12, U15, U18, **U21**, Damen und Herren (22 bis 50), Ü50, Ü65 nach dem Alter im Sportjahr.
3. Sportjahr (WKO 1.9): vorgeschaltete Meisterschaften Halle ab Oktober, Feld, Wald und 3D nach der letzten DM des Vorjahres mit den Klassen des folgenden Jahres. Ohne die Einschränkung auf Ebenen unter Land wie beim DSB.
4. **Klasseneröffnung** (WKO 1.11.2) als Fachregel: unter 5 Meldungen (U12 bis U21 unter 3) schlägt W3 nach Meldeschluss das Aufrücken in die nächsthöhere Klasse vor, sonst die Klasse des anderen Geschlechts, sonst Wildcard für die zwei Besten. Das Büro bestätigt. Mindestzahlen einstellbar, weil Landesverbände abweichen dürfen.
5. **Finale Feld, Wald, FeWa, 3D** über alle Bogenklassen ab U18: Ergebnis mal Bogenfaktor (Cu 0,67, Rc 0,70, Cb und Bb 0,75, Jb 0,80, Lb 0,90, Pb und Kb 1,00), Frauen zusätzlich mal 1,1. Die besten 16, Paarung 1-16, 9-8, 5-12, 13-4, 3-14, 11-6, 7-10, 15-2, je Match 4 Pfeile. Neue `Finalregel.DBSV_PARCOURS`. Die Wertung des Matches bleibt ungewichtet.
6. Finale Scheibe und Halle wie DSB. Mannschaftsfinale erst ab 4 Mannschaften, Mannschaftswertung ab 3.
7. Mannschaft: 3 Schützen eines Vereins, gleicher Pflock bzw. gleiche Auflage, gleiche Bogenklasse, Altersstufe U12 bis U21, Damen und Herren oder Ü50 und Ü65. Im Feld dürfen U-Klassen bei den Erwachsenen mitschießen.
8. Ergebnisliste: Ende der Einspruchsfrist (15 Minuten nach dem ersten Aushang) auf Seite 1 (WKO 1.10.4).
9. Pflöcke Feld nach WKO 7.2.2. U10 fehlt dort, Vorschlag Gelb, als Annahme markieren.

**Tests:** Klasse mit 4 Meldungen Herren wird nicht eröffnet, U15 mit 3 schon. Damen Rc 400 ergeben im Finale 400 mal 0,70 mal 1,1 = 308. Feld-Gleichstand: 5er und 6er zusammen vor den 6ern. 3D: Gleichstand über die Jagdrunde. Wald: 2. Pfeil innere Killzone ergibt 10X.

## Aufgabe B6: IFAA (DFBV)

Daten aus `08_Regelwerke.md` Abschnitt 3. Für Deutschland gilt die DFBV-Sportordnung September 2026, wo sie schweigt das IFAA Book of Rules 2021. In der Auswahl heißt das Regelwerk „IFAA (DFBV)“.

1. `IfaaRegelwerk` mit Halle (Vollscheibe und Spot), Flint, verkürzte Flint, Feld, Jagd, Tierbild bekannt, 3D Drei-Pfeil, Hunter, Doppelhunter, Field Hunter mixed, International.
2. 12 Stilarten mit DFBV-Code (0 bis 9, A, B). Altersklassen mit Code (1 bis 8, A bis D, M und F). Wettbewerbsklasse ist Stil plus Altersklasse (`01` Longbow Herren).
3. **Alter am ersten Wettkampftag**, nicht nach Sportjahr. Junioren, Junge Erwachsene, Junge Senioren und Senioren dürfen je Turnier eine ältere Klasse wählen. Die Wahl gilt nur für dieses Turnier, Entfernung dann nach der gewählten Klasse.
4. Gleichstand mit neuem Kriterium **Zahl der Treffer**, danach X (auf Feld- und Hallenauflagen nur für den Gleichstand), dann 5er. Bowhunter Treffer, Kill, Vital. Danach **K.O.-Runde** (eine Passe auf Spot) und Stechen. W6 bekommt dafür einen eigenen Ablauf.
5. Spot in der Halle frei wählbar je Teilnehmer. Zwei Pfeile in einem Spot: der höhere zählt nicht.
6. Entfernungen in Yards und Feet anzeigen.
7. Kein K.O.-Finale.
8. Mannschaften: Stilartmannschaft zu 3, Mixed Mannschaft zu 5 mit Multiplikator je Wettbewerbsklasse (Mittelwert der ersten 5 der besten Klasse geteilt durch den eigenen). Ehrung ab 2 Mannschaften.
9. **Limit** je Wettbewerbsklasse für den Meistertitel eines Einzelstarters in Halle und Feld und Jagd. Passt zu E2 (Limitzahlen).
10. Leistungsklassen A, B, C der IFAA vorerst nicht umsetzen.
11. Kennzeichen „Gaststarter“ je Start (Migration). Gaststarter erscheinen markiert in der Ergebnisliste und gehen nicht in Ligawertungen ein (DFBV 6.10.2). Ohne Mitgliedsnummer zeigt W2 einen Hinweis, dass das Ergebnis nicht in die Score Card eingetragen werden kann (6.10.3).

**Tests:** Schütze wird am Tag nach dem Turnierbeginn 13 und startet noch als Schüler. Halle 300 zu 300: mehr Treffer gewinnt. 3D Drei-Pfeil: 2. Pfeil Vital ergibt 12. Doppelhunter: Kill und Wound ergeben 15. Mixed Mannschaft: Multiplikator 1,12 wird auf zwei Stellen gerundet.

## Aufgabe B7: Auswahl in W1

1. W1 Schritt 1 fragt zuerst nach dem Regelwerk, mit kurzem Text und Logo-freier Karte je Regelwerk. Vorschlag ist DSB.
2. Danach die Runde (statt heute nur Halle, Freiluft, Feld, 3D).
3. Alle folgenden Vorschläge holt W1 vom Server mit dem Regelwerk als Parameter.
4. Schützenstamm: Schützen sind regelwerksneutral. Höhermeldung (DSB) hängt am Regelwerk. Die Wahl einer älteren Klasse (DBSV, DFBV) hängt am Start im Turnier.

---

# Phase C: Liveanzeige

Grundlage ist `apollon-web/src/app/monitor/monitor.ts` und `MonitorController`. Der Monitor fragt alle 10 s ab. Server-Sent Events sind laut Architektur geplant. **(Entscheidung)** Jetzt auf SSE umstellen? Vorschlag ja, weil Countdown und Laufleiste davon profitieren. Spring kann das ohne neue Bibliothek (`SseEmitter`).

## Aufgabe C1: Ansichten des Monitors und Vorlauf

Der Monitor kennt drei Ansichten und wechselt selbst:

| Ansicht | Wann | Inhalt |
|---|---|---|
| Vorlauf | Startgruppe hat noch kein Ergebnis | Scheibenplan der Startgruppe (Name, Verein, Scheibe und Position A bis D), groß und alphabetisch, dazu Startzeit oder Countdown |
| Ergebnisse | ab dem ersten Ergebnis | wie heute |
| Finale | Finale der Startgruppe läuft | Finalbaum (Aufgabe D) |

1. Migration: `durchgang.startzeit TIME`. W1 und W3 fragen „Wann geht es los?“. Bei Meisterschaft gibt es Startzeiten je Klasse schon, diese übernehmen.
2. Countdown ab 60 Minuten vor Start, vorher die Uhrzeit. Die Zeit kommt vom Laptop, nicht vom Gerät des Monitors (Feld `serverzeit` in der Antwort), damit falsch gestellte Fernseher nicht stören.
3. Das Büro kann die Ansicht in Station 5 von Hand festlegen und eine Meldung einblenden („Pause bis 14:30“).
4. Vorlauf blättert wie die Ergebnisse (C3).

**Tests:** Server liefert Ansicht Vorlauf ohne Ergebnis und Ergebnisse nach dem ersten Pfeil. Angular: Countdown rechnet mit der Serverzeit.

## Aufgabe C2: Positionswechsel mit Pfeilen

**Regel.** Vergleich mit dem Stand nach der vorherigen vollständigen Passe der Startgruppe. Grüner Pfeil nach oben bei Verbesserung, roter Pfeil nach unten bei Verschlechterung, grauer Strich bei gleichem Platz. Neue Schützen ohne Vorstand bekommen kein Zeichen.

1. Fachkern: `Platzverlauf.vergleiche(vorher, nachher)` liefert je Teilnehmer `HOCH`, `RUNTER`, `GLEICH` und die Zahl der Plätze.
2. Server: `Auswertung` kann den Stand nach n Passen berechnen (`ergebnis.pfeile` bis Pfeil n mal Passengröße). Die Monitorzeile bekommt `trend` und `plaetzeVeraendert`.
3. Angular: Pfeile als eigene SVG mit Form und Farbe, nicht nur Farbe (Farbenblindheit). Bei mehr als einem Platz die Zahl daneben.
4. Bei „Nur Summen“ ohne Pfeile wird gegen den vorigen Abruf verglichen. Den Stand dafür hält der Server je Startgruppe im Speicher.

**Tests:** drei Schützen, nach Passe 2 überholt B den A. A runter, B hoch, C gleich.

## Aufgabe C3: Gleichmäßiges Hoch- und Runterlaufen

Heute springt der Monitor seitenweise. Gewünscht ist ein ruhiges Laufen.

1. Ist die Liste länger als der Bildschirm, läuft sie langsam nach unten, hält 5 s am Ende, läuft zurück nach oben und hält 5 s am Anfang. Geschwindigkeit einstellbar (Pixel je Sekunde, Vorschlag 40).
2. Kopfzeile und Laufleiste (C4) bleiben stehen.
3. Klassenüberschriften bleiben beim Laufen oben haften (`position: sticky`), damit man immer weiß, welche Klasse man sieht.
4. Neue Daten ändern die Laufposition nicht.
5. `prefers-reduced-motion`: dann seitenweise wie heute.

## Aufgabe C4: Laufleiste mit Finals

1. Unten eine dauerhaft laufende Leiste (Tickerband), Lauf von rechts nach links.
2. Inhalt je Klasse mit laufendem Finale: „Recurve Herren: 1/16-Finale auf Scheibe 1 bis 16“, nach Abschluss „Recurve Herren: Halbfinale ab 15:10“. Rundennamen 1/16-Finale, Achtelfinale, Viertelfinale, Halbfinale, Bronze, Gold.
3. Dazu die Meldung des Büros aus C1 und auf Wunsch die nächste Startgruppe.
4. Server: `FinaleService.laufendeRunden(turnierId)` liefert Klasse, Wettbewerb, Runde, Scheiben, Beginn.
5. Ohne Finale zeigt die Leiste nur Meldungen. Ist nichts da, wird sie ausgeblendet.

**Tests:** Klasse mit 16 Schützen und gestartetem Finale meldet Achtelfinale.

## Aufgabe C5: Landesflaggen bei internationalen Turnieren

1. Migration: `schuetze.nation CHAR(3)` (Länderkürzel nach IOC, z. B. GER, AUT, SUI) und `turnier.international BOOLEAN`.
2. W1 fragt „Starten Schützen für verschiedene Länder?“. Nur dann zeigen Teilnehmerliste, Monitor, Startliste, Ergebnisliste und Urkunde die Flagge und das Kürzel.
3. Die Flaggen kommen als SVG-Dateien ins Projekt. **(Entscheidung)** Bibliothek `flag-icons` (MIT-Lizenz, nur die SVG-Dateien) oder ein eigener kleiner Satz? Vorschlag: SVG-Dateien von `flag-icons` mit Lizenzhinweis, weil keine Laufzeitbibliothek nötig ist.
4. IOC- und ISO-Kürzel weichen ab (GER und DE). Eine Tabelle im Fachkern ordnet zu.
5. Die alte Funktion Ländervergleich (Funktionslandkarte 13.1) nutzt dieses Feld.
6. Im PDF die Flagge als Vektor zeichnen.

**Tests:** Monitor liefert `nation` nur bei internationalem Turnier.

---

# Phase D: Papier führt, Finale erfassen und live zeigen

Nachtrag vom 05.12.2026. Vorgabe des Anwenders: **Der gedruckte, unterschrieben zurückgegebene Schießzettel ist das führende Dokument. Das elektronische Ergebnis ist nur vorläufig.** Das gilt für Qualifikation und Finale, für alle Regelwerke.

Grundlage in den Regelwerken:
- World Archery Book 3, 12.1.1 und 12.4.1: Bei Abweichung zwischen elektronischem und Papierzettel gilt der Papierzettel. Summenfehler: Ist die Summe auf dem Zettel niedriger als die richtige Summe, gilt die niedrigere. Ist sie höher, gilt die richtige Summe. Eine fehlende Unterschrift darf der Veranstalter beanstanden.
- DBSV WKO 1.6.7: Bei Abweichung gilt die handschriftliche Wertungskarte. Bei Unstimmigkeit im Gesamtergebnis gilt das niedrigere. Offensichtliche Fehler darf der Veranstalter berichtigen. Nicht unterschriebene Karten muss er nicht annehmen.
- DSB SpO und DFBV: Vor dem Bau die Abschnitte zu Schießzettel bzw. Scorecard lesen und in `05_SpO_Regeln.md` bzw. `08_Regelwerke.md` eintragen. Sagen sie nichts anderes, gilt die Regel des Anwenders oben.

## Aufgabe D1: Der Papierzettel ist führend

**Heute:** `ZettelService` erfasst den Zettel blind und vergleicht. Bei Abweichung wählt das Büro `Gilt.ZETTEL` oder `Gilt.TABLET`.

**Neu:**

1. **„Tablet gilt“ entfällt.** Bei einer Abweichung gilt immer der Zettel. Hat das Büro nur falsch abgetippt, gibt es stattdessen „Zettel neu erfassen“: Der Zettel wird noch einmal blind eingegeben, der alte Eintrag bleibt im Protokoll (A2).
2. **Status je Ergebnis** (Fachkern, Enum `Ergebnisstatus`):
   - `VORLAEUFIG`: nur elektronisch erfasst (Tablet oder Pfeileingabe).
   - `ZETTEL_ERFASST`: Zettel im Büro abgetippt, aber Unterschrift fehlt.
   - `AMTLICH`: Zettel erfasst und unterschrieben. Nur dann zählt das Ergebnis für Stechen, Setzliste, Finale, Rekorde und die amtliche Ergebnisliste.
   - `BEANSTANDET`: Zettel fehlt oder ist nicht unterschrieben und das Büro hat das festgehalten.
3. **Unterschriften erfassen.** Bei der Zettelerfassung je Zeile zwei Haken: „Schütze hat unterschrieben“ und „Schreiber hat unterschrieben“. Die Fragen stehen so in der Oberfläche. Fehlt eine Unterschrift, zeigt Apollon „Zettel zur Unterschrift zurückgeben“.
4. **Fehlende Unterschrift annehmen.** Das Büro kann einen Zettel trotz fehlender Unterschrift annehmen, nur mit Begründung, protokolliert. **(Entscheidung)** Soll das erlaubt sein oder bleibt das Ergebnis dann gesperrt? Vorschlag: erlaubt mit Begründung, weil WA und DBSV dem Veranstalter die Wahl lassen.
5. **Summenfehler auf dem Zettel** nach Regelwerk, im Fachkern als `Zettelregel` je Regelwerk:
   - WA: Summe auf dem Zettel niedriger als die Summe der Pfeilwerte, dann gilt die Zettelsumme. Höher, dann gilt die Summe der Pfeilwerte.
   - DBSV: Es gilt die niedrigere Summe. Offensichtliche Fehler darf das Büro mit Begründung berichtigen.
   - DSB und DFBV nach dem, was die Abschnitte oben ergeben.
   Dazu erfasst die Zettelmaske neben den Zählern auch die Summe, wie sie auf dem Zettel steht, getrennt von der Summe der Pfeilwerte, falls die Pfeile eingetippt werden.
6. **Vorläufig sichtbar machen.**
   - Monitor und Live-Ergebnisse markieren vorläufige Ergebnisse dezent (z. B. kursiv mit dem Hinweis „vorläufig“ in der Legende).
   - Die Ergebnisliste heißt „Vorläufige Ergebnisliste“, solange nicht alle Ergebnisse der Liste amtlich sind. Erst dann „Ergebnisliste“. Der Aushang (A2) merkt sich, ob eine vorläufige oder eine amtliche Liste aushing.
   - Station 5 der Ablaufleiste ist erst grün, wenn alle Ergebnisse amtlich sind.
7. **Stechen und Finale nur mit amtlichen Ergebnissen.** W6 zeigt Gleichstände schon vorläufig an, Stechen, Los und „Finale erstellen“ sind aber erst möglich, wenn alle Ergebnisse der Klasse amtlich sind. Die Meldung nennt die fehlenden Scheiben.
8. **Ohne Tablets** ist der Papierzettel ohnehin die einzige Quelle. Das Ergebnis wird mit der Erfassung `ZETTEL_ERFASST` und mit den Unterschriften `AMTLICH`.
9. **Alte Daten.** Migration: Ergebnisse mit erfasstem und übereinstimmendem Zettel werden `AMTLICH` (die Unterschrift gilt als gegeben, Vermerk im Protokoll). Entscheidungen „Tablet gilt“ aus der Vergangenheit bleiben im Protokoll stehen, das Ergebnis wird `ZETTEL_ERFASST` mit Hinweis.
10. Gilt auch für Feld, Wald und 3D (Eingabeart „Treffer nach Pfeil“ aus B3) und für Mannschaften.

**Tests:**
- Fachkern: `Zettelregel` WA Zettelsumme 280 bei Pfeilsumme 285 ergibt 280, Zettelsumme 290 bei 285 ergibt 285. DBSV 290 bei 285 ergibt 285.
- Server: Abweichung Tablet 285, Zettel 283, ergibt 283 ohne Wahlmöglichkeit. „Tablet gilt“ ist über die API nicht mehr möglich.
- Server: Ohne Unterschrift bleibt das Ergebnis `ZETTEL_ERFASST`, W6 lässt kein Stechen zu. Annehmen ohne Begründung wird abgewiesen.
- Server: Ergebnisliste heißt „Vorläufige Ergebnisliste“, bis das letzte Ergebnis amtlich ist.

## Aufgabe D2: Schießzettel für das Finale

**Ziel.** Für jedes Match ein gedruckter Schießzettel, den Schützen bzw. Mannschaften und Schreiber ausfüllen und unterschreiben. Er ist nach D1 das führende Dokument.

1. Neue Drucksache `FINALZETTEL` in `DruckService.Dokument` und als PDF mit OpenPDF (A1). Ein A4-Blatt je Match, beide Seiten des Matches auf einem Blatt.
2. **Kopf:** Turnier, Datum, Klasse und Wettbewerb (Einzel, Mannschaft, Mixed, Gesamtfinale DBSV), Runde mit Namen (1/16-Finale, Achtelfinale, Viertelfinale, Halbfinale, Bronze, Gold), Match-Nummer, Scheibe, geplante Uhrzeit, QR-Codes aus D5.
3. **Je Seite des Matches:** Name, Verein, Setzplatz, Nation bei internationalem Turnier (C5). Bei Mannschaften die Mitglieder mit einem Kürzelfeld je Pfeil, damit erkennbar ist, wer welchen Pfeil geschossen hat.
4. **Zeilen je Satz bzw. Passe** nach dem Matchformat des Regelwerks (`Matchformat`, `Finalregel`):
   - Satzsystem: je Satz die Pfeilfelder, Satzsumme, Satzpunkte, Stand der Satzpunkte.
   - Kumulativ (Compound): je Passe die Pfeilfelder, Passensumme, laufende Summe.
   - Mannschaft 6 Pfeile, Mixed 4 Pfeile je Satz.
   - DBSV-Gesamtfinale (Feld, Wald, 3D): 4 Zeilen, eine je Stand mit einem Pfeil, laufende Summe.
   - WA Feld und 3D: 6 Ziele (Elimination) bzw. 4 Ziele (Finale) mit 3 bzw. 2 Pfeilen.
   - Die Zahl der Felder richtet sich nach dem Format, nicht fest nach Halle oder Freiluft.
5. **Stechen:** eigene Zeile mit Pfeilwert, bei Mannschaften je Mitglied. Dazu das Feld „Näher am Zentrum“ zum Ankreuzen und ein Feld für den Abstand, falls gemessen wird.
6. **Fuß:** Sieger, Endstand, Unterschrift Schütze bzw. Mannschaftsführer A, Unterschrift Schütze bzw. Mannschaftsführer B, Unterschrift Schreiber oder Kampfrichter.
7. **Druckwege:**
   - „Alle Zettel dieser Runde drucken“ in W7. Sobald eine Runde vollständig amtlich ist (D3), bietet W7 die Zettel der nächsten Runde mit eingetragenen Namen an.
   - Leerzettel ohne Namen für Runden, deren Paarungen noch nicht feststehen.
   - Anzahl je Match wie bei den Schießzetteln der Qualifikation: Papier allein zwei Exemplare, mit Tablet eines (WA Book 3, 12.1.1: zwei Zettel, einer darf elektronisch sein).
8. Der bisherige Knopf „Matchzettel drucken“ in W7 wird durch diese Drucksache ersetzt.

**Tests:** Zettel Recurve Einzel hat 5 Satzzeilen zu 3 Feldern, Compound 5 Passen zu 3 Feldern, Recurve Mannschaft 4 Sätze zu 6 Feldern mit Kürzelfeld, Mixed 4 Felder, DBSV-Gesamtfinale 4 Zeilen zu 1 Feld. PDF enthält beide Namen, die Runde und drei Unterschriftsfelder.

## Aufgabe D3: Erfassung der Finals im Satzmodus

**Ziel.** Jedes Match wird Pfeil für Pfeil erfasst, auf dem Tablet an der Scheibe und vom unterschriebenen Zettel im Büro. Satzpunkte, Summen, Stechen und Sieger rechnet der Fachkern. Der Zettel ist führend (D1).

**Fachkern:**
1. `finale/Matchwertung` rechnet aus Pfeilen statt aus Summen: je Satz die Summe, Satzpunkte (2, 1, 0), Stand, Ende des Matches (Sieg bei 6 bzw. 5, nach allen Passen kumulativ), Stechen nötig ja oder nein. Für alle Finalregeln aus B: Satzsystem, kumulativ, Mannschaft, Mixed, DBSV-Gesamtfinale, WA Feld und 3D.
2. Eingabe bricht ab, sobald das Match entschieden ist. Weitere Sätze werden nicht mehr angeboten.
3. Stechen: Einzel ein Pfeil, Mannschaft ein Pfeil je Mitglied (Summe, dann bester, dann zweitbester Pfeil nach WA 12.5.2 bzw. Regel des Regelwerks). Bei gleichem Wert entscheidet die Angabe „näher am Zentrum“. Ohne diese Angabe ist das Match nicht entschieden.
4. Pfeilwerte je Auflage aus der `Rundenvorgabe` des Finals (z. B. Compound nur Innen-10, Spot 10 bis 6).

**Server:**
1. Migration: Tabelle `finalpfeil(finalmatch_id, seite, satz, pfeil, wert, mitglied_id, quelle)` mit `quelle` `TABLET` oder `ZETTEL`. Dazu an `finalmatch` Status (`OFFEN`, `LAEUFT`, `VORLAEUFIG`, `ZETTEL_ERFASST`, `AMTLICH`, `BEANSTANDET`) und die Unterschriften wie in D1. Die vorhandenen Spalten `passen_a`, `passen_b`, `stechen_*` werden aus den Pfeilen berechnet. Alte Matches ohne Pfeile behalten ihre Summen als „Nur Summen“.
2. Tablet-Eingabe `/eingabe/:id/finale/:match` (QR auf dem Finalzettel, D5): beide Seiten des Matches, Satz für Satz, mit `@Version` gegen gleichzeitige Eingabe. Nach jedem Satz zeigt das Tablet den Stand der Satzpunkte.
3. Zettelerfassung im Büro für Finals wie in der Qualifikation: blind abtippen, vergleichen, bei Abweichung gilt der Zettel, Unterschriften abhaken.
4. **„Nur Summen“** bleibt als Ausweg: Satzsummen statt Pfeilen. Dann rechnet der Fachkern aus den Summen.
5. **Nächste Runde.** Der Sieger rückt im Finalbaum vorläufig nach, sobald das Match elektronisch entschieden ist, damit die Laufleiste (C4) und der Finalbaum (D4) aktuell sind. Die Zettel der nächsten Runde werden aber erst angeboten, wenn das Match amtlich ist. **(Entscheidung)** Darf die nächste Runde schon mit einem vorläufigen Sieger beginnen? Vorschlag: nein, erst nach erfasstem und unterschriebenem Zettel. Ändert der Zettel den Sieger nach Beginn der nächsten Runde, zeigt W7 eine deutliche Warnung und das Büro entscheidet mit Begründung.
6. Endplätze (`Endplatzierung`) und Urkunden nur aus amtlichen Matches.

**Angular:**
1. W7: je Match Status, Stand und Knopf „Zettel erfassen“. Ein Match ohne Zettel ist erkennbar.
2. Tablet: große Tasten wie bei der Qualifikation, Satz für Satz, Anzeige „Satz 3, Stand 4 : 2“. Stechen mit Pfeilwert und „Wer ist näher am Zentrum?“.
3. Finalbaum und Monitor zeigen vorläufige Ergebnisse markiert (D1).

**Tests:**
- Fachkern: Satzsystem 28:27, 27:27, 29:26 ergibt 5:1 und noch kein Ende. Danach 26:28 und 27:28 ergibt 5:5 und Stechen. Stechen 9:9 mit „B näher“ ergibt Sieg B 6:5.
- Fachkern: Compound 5 Passen kumulativ, Gleichstand 148:148 ergibt Stechen.
- Fachkern: Mannschaft Stechen 27:27, bester Pfeil 10 gegen 10, zweitbester 9 gegen 8 ergibt Sieg der ersten Mannschaft.
- Fachkern: DBSV-Gesamtfinale 4 Pfeile, Summe entscheidet, Gleichstand führt zum Stechen.
- Server: Tablet und Zettel weichen in einem Pfeil ab, der Zettel entscheidet das Match anders als das Tablet: Sieger nach Zettel, Warnung in W7.
- Server: Nächste Runde ist erst nach amtlichem Match freigegeben.

## Aufgabe D4: Öffentlicher Finalbaum

1. Neue Route `/finale/:id` (ohne Kopfleiste, nur lesend) mit allen Finalbäumen des Turniers, Auswahl der Klasse oben. Auch für Mannschaft und Mixed.
2. Zeigt je Match Sätze oder Passen, Satzpunkte, Stechen und Sieger. Laufende Matches hervorgehoben.
3. Aktualisierung wie der Monitor (SSE oder Abfrage).
4. In `SpaWeiterleitung` und `app.routes.ts` ergänzen. Nach der Sicherheitsaufgabe im README (Turnierleitung nur am Laptop) aus dem WLAN erreichbar.
5. Der Monitor zeigt in der Ansicht Finale denselben Baustein.

## Aufgabe D5: QR-Codes auf Schießzettel und Finalzettel

1. Jeder **Schießzettel** bekommt oben rechts einen QR-Code auf die Live-Ergebnisse seiner Klasse (`/monitor/:id?klasse=…`). Sobald die Klasse ein Finale hat, auf `/finale/:id?klasse=…`.
2. Jeder **Finalzettel** (D2) bekommt zwei QR-Codes: Live-Finalbaum und Eingabe dieses Matches auf dem Tablet (`/eingabe/:id/finale/:match`, gebaut in D3).
3. Die Adresse wählt W4 wie heute aus `/api/system/adressen`.
4. Die Zugriffsregeln aus „Turnierleitung nur am Laptop“ gelten: Finalbaum und Match-Eingabe sind aus dem WLAN erreichbar, die Zettelerfassung nur am Laptop.

**Tests:** Finalzettel enthält zwei Links mit der Match-ID. Eingabe eines Satzes über das Tablet erscheint im Finalbaum.

---

# Phase E: Weitermeldung

## Aufgabe E1: Weitermeldung gewünscht oder nicht

**Geändert am 05.12.2026 (04_Offene_Fragen Nr. 41 bis 46):** Qualifiziert wird nur nach Ringen. Eine Begrenzung nach Plätzen und Nachrücker nach Plätzen gibt es nicht, Punkt 3 und der Test unten gelten so nicht mehr. Dazu kommt ein Limitrechner für die höhere Meisterschaft in W3 Schritt 1. Umsetzung in `fortschritt.md`.

**Fachlich.** Nicht jeder Qualifizierte will zur nächsten Meisterschaft. Wer verzichtet, wird nicht gemeldet. Der Nächste rückt nach.

1. Migration: `teilnehmer.weitermeldung VARCHAR(10)` mit `JA`, `NEIN`, NULL für „nicht gefragt“. Vorschlag JA.
2. W2 fragt bei Meisterschaften „Möchte die Person bei Qualifikation weitergemeldet werden?“. Auch nachträglich in W8 änderbar, mit Protokoll (A2).
3. Fachkern: `Weitermeldung.ermittle(rangliste, limit, verzichte)` liefert die Gemeldeten und die Nachrücker in Reihenfolge. Verzichtende stehen in der Liste mit Vermerk „verzichtet“ und zählen nicht gegen die Plätze.
4. `ErgebnisService.quali` nutzt diese Regel.
5. Bei DBSV gilt die Qualifikation je Start (WKO 1.11.3, 1.12.2). Die Regel bleibt dieselbe. Beim DFBV entscheidet das Limit nur über den Meistertitel (B6), nicht über eine Weitermeldung.

**Tests:** 5 Plätze, Platz 3 verzichtet. Gemeldet sind 1, 2, 4, 5, 6. Platz 7 ist erster Nachrücker.

## Aufgabe E2: Limitzahlen pflegen und einlesen

Die Felder gibt es schon (`klasse.quali_ringe`, `klasse.quali_anzahl`). Es fehlt die bequeme Pflege.

1. W8 neuer Schritt „Limitzahlen der nächsten Meisterschaft“: Tabelle aller Klassen mit Ringzahl und Plätzen, direkt editierbar.
2. Klassen der nächsten Meisterschaft (Funktionslandkarte 18.2) beachten. Die Limitliste der höheren Ebene nennt deren Klassen.
3. Einlesen aus Datei:
   - CSV und Excel mit Spaltenzuordnung wie im Export-Wizard. Excel braucht Apache POI (laut Architektur geplant). **(Entscheidung)** POI jetzt freigeben?
   - PDF und Foto über KI (Aufgabe I). Ohne Internet ist der Knopf ausgegraut mit Hinweis.
4. Jede eingelesene Zahl wird in einer Vorschau gezeigt, Abweichungen und unbekannte Klassen sind markiert. Erst nach Bestätigung speichern.
5. Zuordnung der Klassennamen des Dokuments zu den Klassen des Turniers über Kürzel, Nummer oder Name. Unklare Zeilen fragt die Vorschau ab und merkt sich die Zuordnung für das nächste Mal.

**Tests:** CSV mit 3 Klassen, eine unbekannt. Vorschau zeigt 2 Treffer und eine offene Zeile. Speichern ohne Klärung wird abgewiesen.

## Aufgabe E3: PDF der Gemeldetenliste

1. Mit OpenPDF (A1): Titel, Ebene und Meisterschaft, je Klasse Limit, Gemeldete mit Platz, Name, Verein, Passnummer, Ringe. Darunter Nachrücker und Verzichte.
2. Fußzeile mit Ausrichter, Datum, Unterschriftsfeld.
3. Zusätzlich die vorhandenen Exporte für die Meldekette (04_Offene_Fragen Nr. 3) mit dem Feld Weitermeldung.

---

# Phase F: Rekorde

## Aufgabe F1: Rekorde pflegen

1. Migration erweitert `rekord` um `regelwerk`, `runde`, `klasse_schluessel` (Bogenklasse, Altersgruppe, Geschlecht), `ebene` (KREIS, BEZIRK, LAND, DEUTSCH, WELT, VEREIN), `gebiet` (z. B. Kreis Musterstadt), `inhaber_verein`, `ort`, `gueltig_ab`, `abgeloest_durch`.
2. Stammdaten-Seite „Rekorde“ mit Filter nach Ebene, Gebiet, Runde und Klasse.
3. Einlesen: CSV und Excel (E2), PDF über KI (I). Immer mit Vorschau.
4. Die Rekorde bleiben über alle Turniere erhalten. Ein abgelöster Rekord bleibt sichtbar (Rekordliste alt und neu, Funktionslandkarte 15).
5. Import der Rekorde aus der alten `.mdb` mit dem späteren Jackcess-Import.

## Aufgabe F2: Rekorde automatisch markieren

1. W1 fragt beim Schalter Rekorde „Welche Rekorde zählen hier?“ mit den Ebenen und Gebieten.
2. Fachkern: `Rekordpruefung` mit der `Rekordregel` des Regelwerks. DSB: Deutsche Rekorde nur bei DM und höher, Junioren dürfen Rekorde der Herren bzw. Damen aufstellen (SpO 0.14). WA: mindestens 1 Ring mehr. **(Entscheidung)** Was gilt bei Kreis-, Bezirks- und Landesrekorden? Die Regeln legen die Landesverbände fest. Vorschlag: einstellbar je Ebene „Gleichstand zählt als Rekord ja oder nein“.
3. Ergebnisliste, Monitor und Urkunde markieren mit Kürzel, z. B. KR, BR, LR, DR. Mehrere Ebenen zugleich möglich, das höchste zuerst.
4. Nur vollständige Ergebnisse zählen. Zwischenstände auf dem Monitor zeigen „Rekord möglich“ nicht an.
5. Auch Mannschaftsrekorde.

**Tests:** Landesrekord 580, Ergebnis 581 ergibt LR. Ergebnis 580 nur bei eingestelltem Gleichstand. Junior schlägt Herrenrekord und bekommt die Markierung Herren.

## Aufgabe F3: Neue Rekorde übernehmen

W8 zeigt nach dem Abschluss „Neue Rekorde“ mit Ebene, altem und neuem Wert. Das Büro bestätigt die Übernahme in den Stamm. Rekordliste alt und neu als PDF. Jede Übernahme wird protokolliert (A2).

---

# Phase G: Turnierkonzepte und Stammdaten

## Aufgabe G1: Turnier kopieren und Vorlagen

1. „Turnier wie letztes Jahr anlegen“: kopiert alle Einstellungen aus W1 (Regelwerk, Runde, Klassen, Startgruppen, Texte, Logos, Limitzahlen, Mannschaftsregel, Finalgrößen), nicht die Teilnehmer und Ergebnisse. Datum wird abgefragt.
2. Vorlagen: Einstellungen eines Turniers unter einem Namen speichern („Kreismeisterschaft Halle“). W1 Schritt 1 bietet Vorlagen zuerst an.
3. Vorlagen als Datei exportieren und importieren (JSON), damit ein anderer Verein sie übernehmen kann.
4. Teilnehmer des Vorjahres als Vorschlag anbieten („Diese 34 Schützen waren letztes Jahr dabei. Wer ist wieder gemeldet?“). Die Personen kommen aus dem Schützenstamm.

## Aufgabe G2: Modulares Turnier

**Ziel.** Ein Turnier ist eine Folge von Bausteinen statt fester Schalter.

| Baustein | Beispiel |
|---|---|
| Qualifikation | 2 mal 30 Pfeile Halle |
| Finale Einzel | Satzsystem ab Achtelfinale |
| Finale Mannschaft, Finale Mixed | |
| Mannschaftswertung | aus der Qualifikation |
| Ligaspieltag | siehe H3 |
| Zweite Runde | DBSV 3D Jagd nach 3D Wald, Feld Tag 2 |

1. Fachkern: `Turnierablauf` aus Bausteinen mit Abhängigkeiten (Finale braucht Qualifikation). Die `Ablaufleiste` bildet ihre Stationen daraus.
2. Erst als Entwurf in `02_Wizards.md` beschreiben und mit dem Anwender abstimmen. Vorhandene Turniere werden per Migration in Bausteine übersetzt.

**(Entscheidung)** Wie weit soll das gehen? Vorschlag: G2 erst nach Phase B und H bauen, wenn klar ist, welche Bausteine wirklich gebraucht werden.

---

# Phase H: Turniermodelle

## Aufgabe H1: Mixed-Teams von Hand

**Erledigt mit M7. Seit dem 28.12.2026 gibt es Mixed-Teams nur noch auf Antrag, auch aus zwei Vereinen (04 Nr. 89 bis 91). Was unten zum automatischen Bilden und zum gemeinsamen Verein steht, gilt nicht mehr.**

Steht schon im README als offen. W2 Mannschaften: „Mixed-Team zusammenstellen“ mit einer Frau und einem Mann desselben Vereins und derselben Bogenart. Automatische Bildung bleibt Vorschlag. Von Hand gebildete Teams werden nicht überschrieben.

## Aufgabe H2: Reine Mannschaftsturniere

1. Turniereinstellung „Nur Mannschaftswertung“. Anmeldung als Mannschaft mit 3 bis 4 Schützen. Keine Einzelliste, keine Einzelurkunden.
2. Optional mit Mannschaftsfinale (vorhanden).
3. Scheibenplan setzt eine Mannschaft auf eine Scheibe.

## Aufgabe H3: Liga

**(Entscheidung) vor dem Bau.** „Liga“ meint je nach Verband sehr Verschiedenes:

| Art | Ablauf | Beispiel |
|---|---|---|
| Ringliga | mehrere Wettkampftage, je Tag eine normale Qualifikation, Tabelle aus Ringsummen oder Platzpunkten | DFBV Feldbogenliga, Bowhunterliga, Hallenliga (SpO 6.9) |
| Matchliga Einzelduelle | je Begegnung 4 gegen 4, jeder gegen jeden, 6 Pfeile auf 70 m je Spiel, Spielpunkte, dann Satzpunkte | DBSV Bundesliga (WKO Teil 13) |
| Matchliga Satzsystem | Mannschaften schießen jeder gegen jeden im Satzsystem | DSB-Bundesliga, Ligaordnung des DSB noch nicht gelesen |

Die Ligaordnung des DSB und des eigenen Landesverbands liegt noch nicht vor. Vor dem Bau lesen und eintragen. Danach:

1. Neues Objekt `Liga` mit Saison, Mannschaften, Wettkampftagen und Tabelle. Ein Wettkampftag ist ein Turnier mit Baustein „Ligaspieltag“ (G2).
2. Spielplan jeder gegen jeden mit Scheibenzuordnung, Ergebnis je Match über Tablet.
3. Tabelle mit Gleichstandsregel der Ligaordnung, Liveanzeige auf dem Monitor.

---

# Phase I: KI

## Aufgabe I1: KI-Dienst als optionaler Zusatz

**Grundsätze.**
- Apollon funktioniert vollständig ohne KI. KI-Knöpfe sind ohne Internet oder ohne Schlüssel ausgegraut mit dem Hinweis „Braucht Internet. Bitte von Hand eingeben.“
- Die KI schlägt nur vor. Nichts wird ohne Vorschau und Bestätigung gespeichert.
- Personenbezogene Daten verlassen den Laptop nur nach ausdrücklicher Zustimmung im Dialog („Das Dokument wird zur Auswertung an Anthropic gesendet. Es enthält Namen und Geburtsdaten. Fortfahren?“). Limitlisten ohne Namen brauchen das nicht.

**Server:**
1. Paket `server/ki` mit Schnittstelle `KiDienst.lies(Dokument, Zielschema)`. Umsetzung `ClaudeKiDienst` über `java.net.http.HttpClient` gegen die Anthropic Messages API. Keine neue Bibliothek. PDF und Bilder gehen als Dokument bzw. Bild mit, das Zielschema als JSON-Schema über Tool Use, damit die Antwort sicher strukturiert ist.
2. Schlüssel und Modell in den Einstellungen am Laptop, gespeichert in der lokalen Datenbank, nie im Repo, nie im Log. Proxy-Einstellungen beachten.
3. Prüfung der Erreichbarkeit beim Öffnen der Seite (`/api/ki/status`).
4. Zeitlimit und verständliche Fehler („Die KI hat nicht geantwortet. Bitte von Hand eingeben.“).
5. Die Antwort wird gegen das Zielschema und die Fachregeln geprüft (bekannte Klassen, Ringe im erlaubten Bereich).

**Tests:** mit einem Fake-`KiDienst`. Kein Test ruft das Internet.

## Aufgabe I2: Anwendungsfälle

| Fall | Eingabe | Ziel |
|---|---|---|
| Limitzahlen (E2) | PDF oder Foto der Limitliste | Klasse, Ringzahl, Plätze |
| Rekorde (F1) | PDF der Rekordliste eines Verbands | Rekordsätze |
| Meldungen | PDF, Excel oder E-Mail-Text einer Vereinsmeldung | Teilnehmer mit Klasse, Vorschlag aus dem Schützenstamm |
| Ausschreibung | PDF der Ausschreibung | Vorschlag für W1 (Datum, Runde, Klassen, Startzeiten, Startgeld) |

Weitere Fälle nur nach Rückfrage. Keine KI in der Wertung, im Stechen oder im Finale. Dort gelten nur die Regeln des Fachkerns.

---

# Phase J: Hilfe im Programm

## Aufgabe J1: Anleitungen statt Webseite

1. Route `/hilfe` mit Inhaltsverzeichnis: Schnellstart, je Wizard eine Seite, Turniertag mit Tablets, Fragen und Antworten, Regelwerke kurz erklärt.
2. Jeder Wizard-Schritt bekommt einen „?“-Knopf, der die passende Stelle öffnet.
3. Inhalte als Markdown-Dateien in `apollon-web/src/assets/hilfe/`, gerendert ohne neue Bibliothek (kleiner eigener Umwandler für Überschriften, Absätze, Listen, Bilder) oder als fertiges HTML. **(Entscheidung)** Markdown mit eigenem Umwandler oder HTML von Hand?
4. Bildschirmfotos im Projekt, alles offline.
5. Seite „Über Apollon“ mit Version, Datenverzeichnis, Sicherung und Lizenzen der eingebundenen Bibliotheken und Flaggen.
6. `installer/vorlage/LIESMICH` verweist auf die Hilfe im Programm.
7. Die Hilfe ist vom Tablet aus erreichbar, aber nur der Teil für Helfer.

---

## Offene Entscheidungen auf einen Blick

| Aufgabe | Frage |
|---|---|
| A2 | Wie lange wird das Änderungsprotokoll aufbewahrt? |
| B2 | Kürzel oder laufende Nummer als Klassennummer bei WA, DBSV, IFAA? |
| C | Jetzt auf Server-Sent Events umstellen? |
| C5 | Flaggen aus `flag-icons` (MIT) oder eigener Satz? |
| E2 | Apache POI für Excel jetzt freigeben? |
| F2 | Gilt Gleichstand bei Kreis-, Bezirks- und Landesrekorden als Rekord? |
| G2 | Wie weit soll das modulare Turnier gehen? |
| H3 | Welche Liga (Ringliga oder Matchliga) und nach welcher Ligaordnung? |
| J1 | Hilfe als Markdown mit eigenem Umwandler oder als HTML? |
| B5 | U10 im Feld: von welchem Pflock (fehlt in WKO 7.2.2)? |
| D1 | Darf das Büro einen Zettel ohne Unterschrift mit Begründung annehmen? |
| D3 | Darf die nächste Finalrunde mit einem vorläufigen Sieger beginnen? |
