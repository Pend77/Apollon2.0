# Phase M: Offene Punkte umsetzen (Anweisungen für Claude Code)

Stand 26.12.2026. Freigegeben vom Anwender am 26.12.2026. Grundlage ist `13_Offene_Punkte.md` und der Code bei Commit 64ce773. Alles davon ist erledigt. Die Nummern in der Spalte „Punkt aus `13`“ meinen den damaligen Stand von `13`.
Phase M beginnt **nach Phase L**. Ausnahme: M1 und M2 (Sicherung) dürfen vorgezogen werden, sie berühren Phase L nicht.

Es gelten die Regeln aus `CLAUDE.md` und der Abschnitt „Regeln für alle Aufgaben“ in `07_Neue_Anforderungen.md`. Migrationen bekommen die nächste freie Nummer.

## Übersicht und Reihenfolge

| Block | Aufgabe | Punkt aus `13` | Vorher zu klären |
|---|---|---|---|
| 1 Sicherheit | M1 Sicherung zurückspielen | A1 | nichts |
| | M2 Automatische Sicherung | A2 | Nr. 66 |
| 2 Pflege | M3 Turnier nachträglich ändern | A3 | nichts |
| | M4 Schützen und Vereine pflegen | A4 | Nr. 67 |
| 3 Schnelle Gewinne | M5 Excel in W2 ohne KI | B1 | nichts |
| | M6 Pflock beim DSB in Feld und 3D | C5 | Nr. 68 |
| | M7 Mixed-Teams von Hand | C1 | nichts |
| | M8 Reine Mannschaftsturniere | C2 | Nr. 69 |
| | M23 Kleine Lücken | E | nichts |
| 4 Meisterschaft | M9 Meldekette und Klassen der nächsten Meisterschaft | B8, B9 | Entwurf |
| | M10 Unterlagen als Paket | B6, B7 | Liste |
| | M11 Vereinsmannschaften und höhere Klasse | C3 | Entwurf |
| 5 Altes Apollon | M12 Export mit eigenen Spalten, Excel | B3, B4 | nichts |
| | M13 Logos und Wappen | B11 | nichts |
| | M14 Urkunden | B5 | Muster |
| | M15 Import der .mdb | B2 | Freigabe Jackcess |
| | M16 Ländervergleich, Upload | B10, B12 | Nr. 70 |
| 6 Oberfläche | M17 Neues Design | C9 | Freigabe `/entwurf` |
| | M18 Hilfe im Programm | C8 | nach M17 |
| 7 Ausbau | M19 IFAA und WA vervollständigen | C6, C7 | nichts |
| | M20 Modulares Turnier | C4 | nach M7 und M8 |
| | M21 Liga | C10 | Ligaordnungen |
| Begleitend | M0 Aufräumen, M22 Probelauf | D, E | nichts |

## Entscheidungen vor dem Bau

Claude Code fragt sie zu Beginn der Aufgabe und trägt die Antwort in `04_Offene_Fragen.md` ein.

| Nr. | Aufgabe | Frage | Vorschlag |
|---|---|---|---|
| 66 | M2 | Wie oft und wohin wird automatisch gesichert? | Alle 10 Minuten, wenn sich etwas geändert hat, und beim Beenden. Unterordner `sicherungen`. Die letzten 20 und je Tag eine für 30 Tage. Zusätzlicher Ordner wählbar, z. B. USB-Stick |
| 67 | M4 | Dürfen Schützen ganz gelöscht werden? | Nur ohne Start in einem Turnier. Sonst ausblenden |
| 68 | M6 | Von welchem Pflock schießen Klassen, die in der Tabelle der SpO fehlen? | Schüler A Blank und Compound sowie Schüler B und C gelb, als Annahme markiert |
| 69 | M8 | Braucht ein Mannschaftsturnier Ersatzschützen und Wechsel zwischen Durchgängen? | Nein, 3 bis 4 feste Schützen |
| 70 | M16 | Wird der Upload der Ergebnisse noch gebraucht? | Nein, die HTML-Datei reicht. Entfällt dann |

---

# Block 1: Sicherheit

## M1: Sicherung zurückspielen

**Heute:** `ErgebnisService.sicherung` schreibt mit `BACKUP TO` ein ZIP der ganzen Datenbank. Zurück geht es nur von Hand im Dateisystem.

**Ziel:** Fällt der Laptop aus, läuft das Turnier in wenigen Minuten auf einem anderen weiter.

1. Seite `/sicherung` (nur Laptop), Link auf der Startseite unter Stammdaten. Auch ohne Turnier erreichbar, denn ein neuer Laptop hat keines. In Station 8 bleibt der Knopf zum Herunterladen.
2. Ablauf: Datei wählen, prüfen, Inhalt zeigen (Turniere mit Datum, Zahl der Schützen, Stand der Sicherung), ausdrücklich bestätigen.
3. **Prüfen vor dem Tauschen.** Sicherung in einem eigenen Ordner auspacken, öffnen, mit Flyway auf den aktuellen Stand bringen und lesen. Nur Datenbankdateien annehmen, Pfade im ZIP nie ungeprüft übernehmen. Eine Sicherung aus einer neueren Programmversion mit Klartext ablehnen.
4. **Nie ohne Rückweg.** Vor dem Tauschen wird der heutige Stand automatisch gesichert. Scheitert ein Schritt, bleibt die alte Datenbank unverändert.
5. Getauscht wird beim nächsten Start: Die geprüfte Datei wird vorgemerkt, Apollon beendet sich nach Rückfrage und tauscht vor dem Öffnen der Datenbank. H2 sperrt die Datei im Betrieb. Dabei prüfen, dass sich `start.cmd` und das installierte Programm gleich verhalten.
6. Der gespeicherte Schlüssel der KI bleibt der des Laptops, wenn die Sicherung nach L5 keinen enthält.
7. Es wird immer alles ersetzt. Ein einzelnes Turnier zurückzuholen ist nicht Teil dieser Aufgabe. Die Oberfläche sagt das deutlich.

**Tests:** Sichern, Daten ändern, zurückspielen, alter Stand ist da. Beschädigtes ZIP und fremdes ZIP werden abgelehnt, die Daten bleiben. Sicherung mit altem Schema wird angehoben. Sicherung mit neuerem Schema wird abgelehnt. ZIP mit `../` im Namen wird abgelehnt. Tablet bekommt 403.

## M2: Automatische Sicherung

1. Dienst mit `@Scheduled` nach Nr. 66, gleicher Weg wie die Sicherung von Hand. Erst in eine vorläufige Datei schreiben, dann umbenennen.
2. Nur sichern, wenn sich seit der letzten etwas geändert hat.
3. Beim Beenden sichern. Das Fenster wird oft einfach geschlossen, dann reicht die Zeit vielleicht nicht. Deshalb zählt die letzte regelmäßige Sicherung, nicht die beim Beenden.
4. Alte nach der Regel löschen, nie die letzte vorhandene.
5. Seite `/sicherung` zeigt die Liste mit Datum und Größe, von dort direkt zurückspielen (M1).
6. Scheitert eine Sicherung (Platz, Stick abgezogen), zeigt die Startseite und Station 5 einen Hinweis. Die Eingabe läuft weiter.
7. Während der Sicherung darf die Eingabe am Tablet nicht spürbar warten. Mit einer Datenbank realer Größe messen.

**Tests:** ohne Änderung keine neue Datei. Aufbewahrung nach Regel. Fehlender Zweitordner gibt einen Hinweis, die Hauptsicherung klappt.

---

# Block 2: Pflege

## M3: Turnier nachträglich ändern

**Heute:** Nach dem Anlegen gibt es keinen Weg zum Ändern. In der Ablaufleiste steht dazu nur ein Kommentar.

Was wann geändert werden darf:

| Angabe | Ohne Teilnehmer | Mit Teilnehmern | Ab dem ersten Ergebnis |
|---|---|---|---|
| Name, Ort, Ausrichter, Texte | ja | ja | ja |
| Datum | ja | ja, mit neuer Prüfung der Altersklassen | nein |
| Startzeiten, Schießleitung, Scheibenzahl (L1) | ja | ja | nur Startzeiten |
| Startgruppe hinzufügen | ja | ja | ja |
| Startgruppe entfernen | ja | nur wenn leer | nur wenn leer |
| Klasse hinzufügen | ja | ja | ja |
| Klasse entfernen | ja | nur wenn leer | nur wenn leer |
| Finale, Finalgröße | ja | ja | bis zum Beginn des Finales |
| Mannschaftswertung und Regel | ja | nur ohne gebildete Mannschaften | nein |
| Rekorde, international | ja | ja | ja |
| Regelwerk, Runde, Durchgänge, Meisterschaft, Ebene | ja | nein | nein |

1. Die Regeln stehen im Fachkern (`domain/ablauf/Aenderbarkeit`) und liefern je Angabe „ja“ oder den Grund. Angular graut nur aus und zeigt den Grund.
2. Oberfläche: W1 im Änderungsmodus, vorbelegt aus dem Turnier, Einstieg über „Einstellungen ändern“ in Station 1. Der gemerkte Entwurf für ein neues Turnier darf dabei nicht überschrieben werden.
3. **Achtung `Turnier.setAblauf`:** Sie leert den Durchgangsplan und legt ihn neu an. Für Änderungen eigene Methoden bauen, die vorhandene Startgruppen behalten.
4. **Achtung Klassennummern:** `klasse.nummer` bestimmt Reihenfolge und Verweise, z. B. gedruckte QR-Codes. Neue Klassen hinten anhängen, vorhandene nie umnummerieren.
5. Datum ändern: Vorschau, wer dadurch die Klasse wechselt, dann bestätigen.
6. `Turnier` hat `@Version`. Zwei offene Fenster ergeben eine verständliche Meldung.
7. Ab dem ersten Ergebnis protokollieren (A2). Nach dem Abschluss mit Begründung und Bestätigung.
8. Sind Drucksachen schon abgehakt und betroffen, Hinweis „Bitte neu drucken“.

**Tests:** je Zeile der Tabelle erlaubt und abgewiesen. Klasse nachträglich hinzufügen, vorhandene Nummern bleiben. Startgruppe hinzufügen, Startplätze bleiben. Namensänderung nach dem ersten Ergebnis steht im Protokoll.

## M4: Schützen und Vereine pflegen

1. Seite `/schuetzen`: suchen, filtern (Verein, länger nicht gestartet), ändern, zusammenführen, ausblenden, löschen nach Nr. 67.
2. Seite `/vereine`: Name, Vereinsnummer, Landesverband ändern, zusammenführen, löschen wenn ohne Schützen. Für Vereinsnummer und Landesverband gibt es heute nirgends eine Eingabe, die Spalten im Export bleiben deshalb leer.
3. Die 20 Landesverbände des DSB als Auswahlliste mit Kürzel. Quelle nennen, bei Unsicherheit den Anwender fragen.
4. **Zusammenführen** ist der wichtigste Teil. Vorschläge macht `klassen/Dubletten`. Vorher zeigen, was verschoben wird: Teilnahmen, Höhermeldungen, Verweise. Beim Verein auch Schützen und Mannschaften. Danach gibt es kein Zurück, deshalb vorher automatisch sichern (M2).
5. Nicht zusammenführen, wenn beide im selben Turnier in derselben Klasse starten. Den Grund nennen.
6. **Klären, was mit alten Turnieren passiert:** Teilnehmer zeigen auf den Schützen. Ändert sich Name oder Verein, ändern sich auch alte Ergebnislisten. Bei abgeschlossenen Turnieren soll der Stand von damals bleiben. Dafür Name und Verein beim Abschluss am Teilnehmer festhalten. Ältere abgeschlossene Turniere bei der Migration mit dem heutigen Stand füllen.
7. Änderungen am Stamm in ein eigenes Protokoll schreiben, es gehört zu keinem Turnier.
8. Datenschutz: Auskunft zu einem Schützen als Datei. Beim Löschen auf Wunsch bleiben Ergebnisse abgeschlossener Turniere bestehen, darauf hinweisen.

**Tests:** Zusammenführen zweier Schützen mit drei Teilnahmen. Abgelehnt bei gleicher Klasse im selben Turnier. Verein umbenennen ändert ein abgeschlossenes Turnier nicht. Export enthält Vereinsnummer und Landesverband.

---

# Block 3: Schnelle Gewinne

## M5: Teilnehmer aus Excel ohne KI

**Heute:** W2 nimmt nur CSV, obwohl `Tabellendatei` Excel schon liest. Excel geht nur über die KI, also nicht offline.

1. Import auf `Tabellendatei.lies` umstellen, Datei hochladen statt Text schicken. Der Weg über Text bleibt für die KI. `TeilnehmerImport` arbeitet auf Zeilen, die doppelte CSV-Zerlegung entfällt.
2. Kopfzeile suchen, wenn darüber Titelzeilen stehen (erste 10 Zeilen).
3. Werden Spalten nicht erkannt, von Hand zuordnen wie bei den Limitzahlen.
4. Datumszellen richtig lesen, auch amerikanisch formatierte. Zweistellige Jahre nur mit Rückfrage.
5. Alte Namentabelle von Apollon unterstützen, sobald der Anwender ein Muster liefert (`Namen_v10_1.xlsx`). Vorher nicht raten.
6. Leere Vorlage zum Herunterladen für Vereine, als Excel mit Auswahllisten für Bogen und Geschlecht.

**Tests:** xlsx, xls und csv ergeben dasselbe. Titelzeile darüber stört nicht. Datumszelle in amerikanischem Format wird richtig gelesen.

## M6: Pflock beim DSB in Feld und 3D

Die Zuordnung ist geklärt. Abgelesen am 26.12.2026 im Seitenbild der SpO 2027.

**Feld, SpO 6.6.1.1, Teil 6 Seite 39 (PDF-Seite 311):**

| Klasse | Gelb | Blau | Rot |
|---|---|---|---|
| Schüler A | Recurve | | |
| Jugend | Blank | Recurve, Compound | |
| Alle anderen | | Blank | Recurve, Compound |

**3D, SpO 6.7.1.1 und 6.7.1.2, PDF-Seite 320, alle Klassen:**

| Blau | Rot |
|---|---|
| Blankbogen, Langbogen, Traditioneller Bogen | Recurve, Compound |

1. `DsbRegelwerk.pflock` umsetzen, fehlende Klassen nach Nr. 68. Die Tabellen mit Fundstelle in `05_SpO_Regeln.md` eintragen und den Satz „sie fehlt noch“ dort entfernen.
2. W3 bildet Gruppen nach Pflock und mischt die Vereine (04 Nr. 10). Heute trennt die Einheit nach Bogenart und Altersklasse, es entstehen also zu viele kleine Gruppen.
3. Pflock auf Startliste, Schießzettel und in W3 zeigen, mit Wort und Farbe.
4. Vorhandene Turniere behalten ihre Einteilung, bis das Büro neu verteilt.
5. Umgruppieren für den zweiten Tag (`Umgruppierung`) mit der neuen Regel prüfen.

**Tests:** Jugend Blank gelb, Jugend Recurve blau, Herren Blank blau, Herren Compound rot. 3D Langbogen blau. Recurve Herren und Compound Master dürfen im Feld in eine Gruppe.

## M7: Mixed-Teams von Hand

**Seit dem 28.12.2026 überholt:** Das automatische Bilden gibt es nicht mehr, und beide dürfen aus verschiedenen Vereinen kommen (04 Nr. 89 bis 91).

Aufgabe H1 aus `07`. Ergänzend:

1. Ort ist W2 Mannschaften und zusätzlich W6, dort werden Mixed-Teams heute gebildet.
2. Kennzeichen am Team, ob von Hand oder automatisch. „Mixed-Teams bilden“ ersetzt nur automatische und lässt die Schützen der von Hand gebildeten aus.
3. Geprüft wird: eine Frau, ein Mann, gleicher Verein, gleiche Bogenart. Die Altersklasse bestimmt das Finale, bei gemischten Altersklassen den Anwender fragen.

**Tests:** Team von Hand überlebt die automatische Bildung. Zwei Frauen werden abgelehnt. Schütze in zwei Teams wird abgelehnt.

## M8: Reine Mannschaftsturniere

Aufgabe H2 aus `07`. Ergänzend:

1. Schalter „Nur Mannschaftswertung“ in W1 Schritt 4. Listen, Monitor, Urkunden und Export zeigen dann keine Einzelwertung.
2. Anmeldung in W2 als Mannschaft in einem Dialog mit 3 bis 4 Schützen.
3. W3 setzt eine Mannschaft auf eine Scheibe. Auflagen je Hälfte (K1), Schießleitung (K6) und Scheibenzahl (L1) gelten weiter.
4. Schützen ohne Mannschaft meldet W2 deutlich.
5. So bauen, dass M20 den Schalter später als Baustein übersetzen kann.

**Tests:** Mannschaft zu vier belegt genau eine Scheibe. Ergebnisliste ohne Einzelplätze. Schütze ohne Mannschaft erzeugt eine Warnung.

## M23: Kleine Lücken

1. Vorleistung in W2 lässt sich leeren, nicht nur ändern.
2. Änderungen an den Limitzahlen in W8 stehen im Änderungsprotokoll (A2).
3. Änderungen an Rekorden außerhalb eines Turniers kommen in das Protokoll der Stammdaten aus M4.

**Tests:** Vorleistung geleert, der Limitrechner zählt den Schützen als „ohne Vorleistung“. Geänderte Limitzahl steht mit altem und neuem Wert im Protokoll.

---

# Block 4: Meisterschaft

## M9: Meldekette und Klassen der nächsten Meisterschaft

1. Zuerst Entwurf mit zwei Beispielen (Kreis an Bezirk, Bezirk an Land), Freigabe abwarten.
2. Ansicht „Meldungen der unteren Meisterschaften“ in W2: mehrere Dateien `meldung.csv` einlesen, je Datei Herkunft, Zahl und Stand zeigen.
3. Gleiche Person aus zwei Dateien erkennen, höhere Vorleistung vorschlagen, das Büro entscheidet.
4. Erneutes Einlesen derselben Herkunft ersetzt die alte Meldung und zeigt den Unterschied. Von Hand geänderte Teilnehmer nie still überschreiben.
5. Klassen der nächsten Meisterschaft (Funktionslandkarte 18.2): je Klasse festlegen, in welcher Klasse weitergemeldet wird. Standard ist dieselbe. Wechselt das Sportjahr zwischen den Meisterschaften, prüft Apollon die Altersklasse neu.
6. Limitrechner und Plätze (L1) nutzen die zusammengeführten Meldungen.

## M10: Unterlagen als Paket

1. Zuerst die Liste: welche Drucksachen gibt es nur im Browser (Startliste, alphabetisch, Vereinsliste, Mannschaftsliste, Schießzettel, QR-Codes, Startkarten, Startgeld, Siegerehrung), was hatte das alte Apollon zusätzlich (Verbandsliste, Vereinseinladung, Abrechnung mit dem Landesverband). Reihenfolge vom Anwender bestätigen lassen.
2. Je Drucksache ein Service mit `server/pdf`, ein Commit, ein Test, der den Text zurückliest. Schießzettel zuerst, weil sie am Turniertag zählen.
3. Paket: ein Knopf erzeugt alle PDF als ZIP, je Verein bzw. Landesverband ein Dokument. Braucht M4 (Landesverband).
4. Fehlt etwas (Verein ohne Landesverband), nennt die Ampel in W4 die Namen, nicht nur die Zahl.

## M11: Vereinsmannschaften und Start in höherer Klasse

1. SpO 0.7.1.1 und 0.7.2.2 nachlesen, Vorschlag mit Fundstelle, Freigabe abwarten.
2. Je Turnier Gruppen von Klassen festlegen, die zusammen eine Vereinswertung bilden. Die Tabelle `vereinsmannschaft_regel` gibt es seit V1. Prüfen, ob sie passt.
3. Schütze in der Mannschaft einer höheren Klasse: Einzelergebnis zählt in der eigenen Klasse, das Mannschaftsergebnis in der höheren.
4. Vergleich von Ergebnissen mit verschiedener Entfernung oder Auflage ist nicht gerecht. W1 weist darauf hin, sperrt aber nicht.

---

# Block 5: Altes Apollon

## M12: Export mit eigenen Spalten

Nach `02_Wizards.md`, Abschnitt Export- und Import-Wizard. Der Fachkern ist da (`ExportVorlage`, `Feldkatalog`, `CsvExport`).

1. Vorlagen speichern (Tabelle), ausliefern: „Apollon Einzel“ und „Apollon Mannschaft“.
2. Assistent mit Datei, Spalten, Vorschau mit fünf echten Zeilen, Name.
3. Ausgabe als CSV oder Excel (POI, freigegeben Nr. 27). Texte, die mit `=`, `+`, `-` oder `@` beginnen, als Text schreiben, damit Excel sie nicht als Formel ausführt.
4. Mannschaftsexport mit Mitgliedern.
5. Prüfen: Der Feldkatalog bietet Felder an (Geschlecht, Abmeldungen), die der heutige Export nicht füllt.

## M13: Logos und Wappen

1. Hochladen in den Stammdaten (Verein, Kreis, Bezirk, Landesverband), Auswahl in W1 Schritt 2. PNG und JPEG, am Inhalt geprüft, auf Druckgröße verkleinert. SVG nur, wenn Skripte sicher entfernt werden, sonst ablehnen.
2. Anzeige auf Startseite, Monitor, PDF und Druckansichten.
3. Keine geschützten Logos mitliefern. Der Anwender lädt sie selbst hoch.

## M14: Urkunden

1. Muster aus der .mdb lesen (`Urkunde_*`, `UrkundenText`) und dem Anwender zeigen, bevor gebaut wird.
2. Vorlagen mit Platzhaltern ({Name}, {Verein}, {Klasse}, {Platz}, {Ringe}, {Rekord}), Hintergrundbild, Vorschau.
3. PDF für Einzel, Mannschaft (wahlweise eine je Mitglied) und Finale. Auch Druck auf vorgedrucktes Papier, dafür Abstände in Millimetern.
4. Meistertitel nach SpO 0.14 mit Klasse, bei Herren und Damen ohne.
5. Rekordkürzel aus F2. Die einfache Urkunde bleibt als Vorlage „Schlicht“.

## M15: Import der alten .mdb

1. Freigabe für Jackcess einholen, Lizenz und Größe nennen.
2. Nur lesen, auf einer Kopie. Zuordnung der Tabellen in `docs/15_Import_mdb.md` beschreiben, Freigabe abwarten.
3. Reihenfolge: Vereine und Verbände, Schützen (mit Zusammenführen aus M4), Rekorde, dann Turniere mit Ergebnissen.
4. Vorher automatisch sichern (M2). Probelauf mit Bericht, erst danach übernehmen. Zweiter Lauf legt nichts doppelt an.
5. Alte Turniere kommen als abgeschlossen. Was nicht passt, steht im Bericht, nichts wird still weggelassen.
6. Probe: Summen und Plätze eines alten Turniers gegen das alte Apollon vergleichen. Abweichungen erklären, z. B. durch andere Gleichstandsregeln.

## M16: Ländervergleich und Upload

1. Ländervergleich je Landesverband (braucht M4) und bei internationalen Turnieren je Nation. Regel des alten Apollon im Handbuch Kapitel 13.1 nachlesen, Vorschlag zeigen.
2. Upload nur, wenn Nr. 70 mit Ja beantwortet ist.

---

# Block 6: Oberfläche

## M17: Neues Design

Aufgabe A3 aus `07`, erst nach Freigabe von `/entwurf`. Seite für Seite mit eigenem Commit. Seiten für Tablets und Monitor zuerst auf echten Geräten prüfen. Nebenbei das Startbündel unter 500 kB bringen, indem Seiten bei Bedarf geladen werden. Am Ende `/entwurf` entfernen.

## M18: Hilfe im Programm

Aufgabe J1 aus `07`. Ergänzend: `12_KI_Anbindung.md` Teil 1 als Hilfeseite, Sicherung und Zurückspielen (M1), Checkliste „Was tun, wenn der Laptop ausfällt?“ zum Ausdrucken, Seite „Über Apollon“ mit Lizenzen.

---

# Block 7: Ausbau

## M19: IFAA und WA vervollständigen

1. `IfaaMixedmannschaft` und `IfaaMeistertitel` an Server und Oberfläche anbinden. Regeln in `08_Regelwerke.md` Abschnitt 3.
2. Mixed Mannschaft zu fünft in W2 bilden, Multiplikator und gewichtetes Ergebnis in der Liste zeigen.
3. Limit je Klasse für den Meistertitel erfassen. Nicht mit den drei Zahlen aus L1 vermischen.
4. WA Mannschaft im Feld nach Book 2, 4.5.2.7.

## M20: Modulares Turnier

Entwurf in `02_Wizards.md`, Entscheidungen Nr. 48 bis 53. In Schritten: Datenmodell und Migration, Fachkern, Ablaufleiste, W1, Vorlagen. Vorher prüfen, ob es sich noch lohnt: Gebraucht wird es nur für zwei Turnierarten (Nr. 52). Ist eine kleine Lösung für die zweite Runde deutlich billiger, dem Anwender beide Wege mit Aufwand nennen.

## M21: Liga

Wartet auf die Ligaordnungen. Danach Entwurf nach `07` H3, Freigabe, dann bauen.

---

# Befehle für Claude Code

Je Block einmal in das Eingabefeld in VS Code kopieren, von oben nach unten. M0 zuerst: Es trägt die Regeln für Testen, Committen und Nachziehen in `CLAUDE.md` ein, deshalb wiederholen die übrigen Befehle sie nicht.

### Befehl M0: Vorbereitung und Aufräumen

```
Lies docs/13_Offene_Punkte.md und docs/14_Phase_M_Offene_Punkte_Anweisungen.md.
Trag 14 in die Pflichtlektüre in CLAUDE.md ein und die Fragen Nr. 66 bis 70 als offen in docs/04_Offene_Fragen.md.
Ergänze in CLAUDE.md unter „Regeln für die Arbeit“: Nach jeder Aufgabe mvnw clean verify, im Browser durchklicken, committen, docs/fortschritt.md, CLAUDE.md und docs/13_Offene_Punkte.md nachziehen. Nie an der echten Datenbank testen, immer mit eigenem apollon.datenverzeichnis.
Setz veraltete Einträge in README.md und docs/04_Offene_Fragen.md auf erledigt, mit Verweis auf Phase oder Commit (z. B. Nr. 15 und Nr. 27).
Frag mich, ob .claude/ in die .gitignore soll. Nichts am Code ändern. Committen.
```

### Befehl M1: Sicherung zurückspielen

```
Setze Aufgabe M1 aus docs/14_Phase_M_Offene_Punkte_Anweisungen.md um.
Beschreib mir vorher in wenigen Sätzen, wie der Tausch beim Neustart abläuft und was bei einem Stromausfall mittendrin passiert. Warte auf mein Ja.
Spiel am Ende eine Sicherung auf einem leeren Datenordner zurück und zeig, dass alle Turniere da sind.
```

### Befehl M2: Automatische Sicherung

```
Setze Aufgabe M2 aus docs/14_Phase_M_Offene_Punkte_Anweisungen.md um. Frag mich zuerst Nr. 66.
Miss, wie lange eine Sicherung mit 200 Teilnehmern und allen Pfeilen dauert und ob die Eingabe dabei wartet. Nenn mir die Zahlen.
```

### Befehl M3: Turnier nachträglich ändern

```
Setze Aufgabe M3 aus docs/14_Phase_M_Offene_Punkte_Anweisungen.md um.
Prüf die Tabelle zuerst gegen den Code und sag mir, wo sie nicht passt. Danach drei Schritte, jeder committet: Fachkern mit Regeln, Server, Oberfläche.
```

### Befehl M4: Schützen und Vereine pflegen

```
Setze Aufgabe M4 aus docs/14_Phase_M_Offene_Punkte_Anweisungen.md um. Frag mich zuerst Nr. 67.
Drei Schritte, jeder committet: 1. Name und Verein beim Abschluss festhalten, mit Migration. 2. Vereine. 3. Schützen mit Zusammenführen.
```

### Befehl M5: Excel in W2

```
Setze Aufgabe M5 aus docs/14_Phase_M_Offene_Punkte_Anweisungen.md um.
Zeig zuerst mit einem Test, was eine Datumszelle in amerikanischem Format heute ergibt.
```

### Befehl M6: Pflock beim DSB

```
Setze Aufgabe M6 aus docs/14_Phase_M_Offene_Punkte_Anweisungen.md um. Frag mich zuerst Nr. 68.
Sieh dir die beiden Tabellen selbst im Seitenbild an (../Regelwerke/SpO, PDF-Seiten 311 und 320) und bestätige sie. Der ausgelesene Text allein reicht nicht.
```

### Befehl M7: Mixed-Teams von Hand

```
Setze Aufgabe M7 aus docs/14_Phase_M_Offene_Punkte_Anweisungen.md zusammen mit H1 aus docs/07_Neue_Anforderungen.md um.
Frag mich vorher, was bei verschiedenen Altersklassen im Team gilt.
```

### Befehl M8: Reine Mannschaftsturniere

```
Setze Aufgabe M8 aus docs/14_Phase_M_Offene_Punkte_Anweisungen.md zusammen mit H2 aus docs/07_Neue_Anforderungen.md um. Frag mich zuerst Nr. 69.
```

### Befehl M23: Kleine Lücken (nach M4)

```
Setze Aufgabe M23 aus docs/14_Phase_M_Offene_Punkte_Anweisungen.md um. Je Punkt ein Test und ein Commit.
```

### Befehl M9: Meldekette

```
Schreib für Aufgabe M9 aus docs/14_Phase_M_Offene_Punkte_Anweisungen.md zuerst den Entwurf mit den zwei Beispielen in docs/02_Wizards.md und zeig ihn mir. Noch kein Code.
Nach meinem Ja umsetzen, mit Test für erneutes Einlesen derselben Herkunft.
```

### Befehl M10: Unterlagen als Paket

```
Beginn Aufgabe M10 aus docs/14_Phase_M_Offene_Punkte_Anweisungen.md mit der Liste der Drucksachen und warte auf meine Reihenfolge.
Danach je Drucksache ein Commit mit Test. Sieh dir jedes PDF als Bild an, nicht nur den Text.
```

### Befehl M11: Vereinsmannschaften

```
Lies für Aufgabe M11 aus docs/14_Phase_M_Offene_Punkte_Anweisungen.md die SpO-Stellen nach und mach mir einen Vorschlag mit Fundstellen. Erst nach meinem Ja bauen.
```

### Befehl M12: Export

```
Setze Aufgabe M12 aus docs/14_Phase_M_Offene_Punkte_Anweisungen.md um. Der vorhandene Export „Apollon Einzel“ muss bitgleich bleiben, sichere das zuerst mit einem Test.
```

### Befehl M13: Logos

```
Setze Aufgabe M13 aus docs/14_Phase_M_Offene_Punkte_Anweisungen.md um. Logos gehen in die Sicherung mit, Größe begrenzen.
```

### Befehl M14: Urkunden

```
Lies für Aufgabe M14 aus docs/14_Phase_M_Offene_Punkte_Anweisungen.md die Urkunden aus der alten .mdb und zeig mir, was du gefunden hast. Lassen sie sich nicht lesen, frag mich nach einem Muster als PDF oder Foto. Erst danach bauen.
```

### Befehl M15: Import der .mdb

```
Beginn Aufgabe M15 aus docs/14_Phase_M_Offene_Punkte_Anweisungen.md. Frag mich zuerst nach der Freigabe für Jackcess mit Lizenz und Größe.
Danach nur lesen und die Zuordnung in docs/15_Import_mdb.md beschreiben. Bauen erst nach meinem Ja. Die Originaldatei nie verändern.
```

### Befehl M16: Ländervergleich

```
Setze Aufgabe M16 aus docs/14_Phase_M_Offene_Punkte_Anweisungen.md um. Frag mich zuerst Nr. 70 und zeig mir die Regel aus dem alten Handbuch.
```

### Befehl M17: Design (erst nach deiner Freigabe)

```
Ich habe den Entwurf unter /entwurf freigegeben [oder: mit folgenden Änderungen ...].
Setze Aufgabe M17 aus docs/14_Phase_M_Offene_Punkte_Anweisungen.md um, Seite für Seite, je Seite ein Commit. Zeig mir nach der ersten Seite ein Bildschirmfoto und warte.
```

### Befehl M18: Hilfe

```
Setze Aufgabe M18 aus docs/14_Phase_M_Offene_Punkte_Anweisungen.md zusammen mit J1 aus docs/07_Neue_Anforderungen.md um.
Knopfnamen und Meldungen in der Hilfe müssen mit der Oberfläche übereinstimmen, prüf das am laufenden Programm.
```

### Befehl M19: IFAA und WA

```
Setze Aufgabe M19 aus docs/14_Phase_M_Offene_Punkte_Anweisungen.md um. Lies die Regeln vorher in ../Regelwerke nach und nenn mir Stellen, die unklar sind.
```

### Befehl M20: Modulares Turnier

```
Prüf für Aufgabe M20 aus docs/14_Phase_M_Offene_Punkte_Anweisungen.md zuerst, ob eine kleine Lösung für die zweite Runde reicht. Nenn mir beide Wege mit Aufwand und Risiko für vorhandene Turniere. Bauen erst nach meiner Entscheidung.
```

### Befehl M21: Liga (erst wenn die Ligaordnungen vorliegen)

```
Die Ligaordnungen liegen in ../Regelwerke. Lies sie und schreib für Aufgabe M21 einen Entwurf nach H3 aus docs/07_Neue_Anforderungen.md mit offenen Fragen. Erst nach meiner Entscheidung bauen.
```

### Befehl M22: Probelauf (nach Block 3 und am Ende)

```
Mach einen Probelauf mit leerer Testdatenbank und den Dateien aus beispieldaten: ein Vereinsturnier Halle und eine Kreismeisterschaft im Freien mit Finale, jeweils von W1 bis W8 im Browser.
Klick auch durch, was laut docs/fortschritt.md nie im Browser geprüft wurde: Rekorde (F1 bis F3), Vorlagen (G1), Tablet nach erfasstem Zettel.
Schreib gefundene Fehler mit Schritten zum Nachstellen in docs/fortschritt.md und frag mich, welche du beheben sollst.
Erstell mir eine Checkliste zum Ausdrucken für den Test auf einem echten Tablet und mit einer Person ohne Vorwissen.
```

## Nur der Anwender

| Was | Gebraucht für |
|---|---|
| Entwurf `/entwurf` freigeben | M17, M18 |
| Ligaordnung des DSB und des Landesverbands | M21 |
| Muster einer Urkunde und der alten Namentabelle | M14, M5 |
| Hälftenregel bestätigen (links A und C, rechts B und D). Bestätigt am 27.12.2026 | Scheibenplan |
| Schlüssel der KI eintragen und Text der Meldung nachliefern | L4 |
| DBSV fragen, Pflock U10 | DBSV Feld |
