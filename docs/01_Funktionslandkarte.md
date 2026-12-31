# Funktionslandkarte Apollon 11 → Apollon Neu

Quelle: Benutzeranleitung Apollon 11.1 (Stand Februar 2023) und die vorhandene `Wettkampf App.html`.
Ziel: Jede Funktion des alten Apollon hat im neuen System einen festen Platz. Nichts fällt stillschweigend weg.

Legende Spalte "Neu":
**W1 bis W8** = Wizard (siehe 02_Wizards.md). **ST** = Stammdaten (Expertenbereich). **AUTO** = passiert automatisch und braucht keine Bedienung mehr. **ENTFÄLLT** = wird durch die neue Architektur überflüssig.

## 1. Installation und Vorbereitung

| Apollon (Kapitel) | Neu | Bemerkung |
|---|---|---|
| Installation, Verzeichnis C:\Apolldat mit Unterordnern (1) | AUTO | Ein Installer. Datenordner wird automatisch angelegt. |
| Pro Turnier eine neue Apollon-Kopie anlegen (3) | W1 | Ein Programm verwaltet beliebig viele Turniere. Kopieren entfällt. |
| Gruppe 1 laden vor Neuanlage (3.1) | ENTFÄLLT | Kein "aktuelle Gruppe"-Zustand mehr. Alles ist immer sichtbar. |
| Turniertyp Halle, Freiluft, Feld, 3D (3.1) | W1 Schritt 1 | Mit Bild und Erklärung. Typwechsel löscht nichts mehr unbemerkt. |
| (neu) Regelwerk DSB, World Archery, DBSV, IFAA (DFBV) und seine Runden | W1 Schritt 1, erst Regelwerk, dann Runde (07 B7) | Alle Regeln über `Regelwerksdefinition` im Fachkern (07 B1). Runden, Bogenklassen und Altersgruppen sind Daten des Regelwerks, Klassen werden als Schlüssel gespeichert (07 B2). Wertung, Zähler und Gleichstand über die Rundenvorgabe, Eingabe „Treffer nach Pfeil“, K.O.-Runde in W6 (07 B3). Umgesetzt sind DSB, World Archery (07 B4, `regelwerk/wa/WaRegelwerk`), DBSV (07 B5, `regelwerk/dbsv/DbsvRegelwerk`) und IFAA (07 B6, `regelwerk/ifaa/IfaaRegelwerk`). Gaststarter je Start in W2 und auf der Ergebnisliste (07 B6). |
| Anzahl Durchgänge, max. 6 (3.1) | W1 Schritt 3 | |
| Option Meisterschaft (3.1) | W1 Schritt 4 | Als Frage formuliert. Schaltet Geburtsdatum als Pflicht, Abmeldung, Quali-Prüfung. |
| Option Terminals (3.1, 12) | W5 | Ersetzt durch Handys und Tablets im Browser (entschieden). |
| Option Finale (3.1) | W1 Schritt 4 | |
| Option Rekorde (3.1, 3.8) | W1 Schritt 4 + ST | „Welche Rekorde zählen hier?“ mit Gebiet und Gleichstand je Ebene (07 F2). |
| Turnier wie letztes Jahr, Vorlagen (neu, 07 G1) | W1 Schritt 1 + ST | „Soll das Turnier wie ein früheres aussehen?“ Vorlagen pflegen, als Datei weitergeben und einlesen auf `/vorlagen`. Teilnehmer des Vorjahres als Vorschlag in W2. |
| Pfade Archiv, Monitordatei, Finaldatei (3.1) | ENTFÄLLT | Monitor und Finale sind Teil des Systems. Keine Dateipfade mehr. |
| Gesamtüberschrift und Gruppenüberschriften (3.1, 3.4) | W1 Schritt 2 | Vorschlag wird aus Name und Typ erzeugt. Pro Durchgang überschreibbar. |
| FTP-Parameter und HTML-Navigation (3.1) | W8 | Offline zuerst. HTML-Export als Datei. FTP optional, wenn Netz da ist. |
| Gruppe auswählen (3.2) | ENTFÄLLT | Durchgang wird in jeder Maske direkt mitgewählt. |
| Gruppe oder nur Ringe löschen (3.3) | W5 | "Testdaten verwerfen" mit Rückfrage und Wiederherstellung. |
| Logos klein und groß (3.5) | W1 Schritt 2 | Upload statt Pfad (M13). Geschützte Logos von Verbänden werden nicht mitgeliefert, das Büro lädt sie selbst hoch. |
| Klassen mit Nummer, Name, Mannschaftsname, Finalgröße, SpO-Ziffer je Disziplin, Distanzüberschriften (3.6) | W1 Schritt 5 + ST | Klassen sind nach DSB SpO vorbelegt. Anfänger wählen nur ab. Doppelte Nummern prüft das System. |
| Klassen an Monitor übergeben (3.6) | ENTFÄLLT | Monitor nutzt dieselben Daten. |
| Klassen für Vereinsmannschaften und Teilnehmerzahl (3.7) | W1 Schritt 6 | |
| Rekorde je Klasse Einzel und Mannschaft (3.8) | ST | Import und Pflege auf der Seite `/rekorde` (07 F1). Wird über Turniere hinweg behalten. Abgelöste Rekorde bleiben sichtbar. |

## 2. Teilnehmer und Startliste

| Apollon (Kapitel) | Neu | Bemerkung |
|---|---|---|
| Manuelle Eingabe Name, Verein, Klasse, Geburtsdatum, Pass-Nr, Vereins-Nr, Land (4.1) | W2 | Klasse wird aus Bogen, Geschlecht und Geburtsdatum vorgeschlagen. |
| Namensformat "Nachname, Vorname" für Urkunden (4.1) | AUTO | Vor- und Nachname getrennte Felder. Urkunde formatiert selbst. |
| Vereinsstarterliste (4.2) | W4 | |
| Startliste alphabetisch (4.3) | W4 | |
| Startliste für Monitor (4.4) | W5 Monitor | Live im Browser auf beliebigem Bildschirm. |
| Namentabelle speichern, laden, löschen, anfügen (4.5.1) | ST "Schützenstamm" + W2 Import | Dauerhafter Stamm über alle Turniere. Kein Löschen vor jedem Turnier nötig. |
| Namentabelle pflegen (4.5.2) | ST | |
| Setzen aus Namentabelle per Klick (4.5.3) | W2 + W3 | Suchen und übernehmen. "Nicht gesetzt" und "Starter pro Klasse" sind ständig sichtbare Zähler. |
| Automatisches Setzen klassenweise (4.6) | W3 | Algorithmus aus der HTML-App. Vereine werden verteilt. |
| NEU Auflagen je Scheibenhälfte (09 K1) | W3 | Je Hälfte eine Auflage, links A und C, rechts B und D. 40er und Spot dürfen sich eine Scheibe teilen, 122 cm und 80 cm brauchen die ganze Scheibe. Die Automatik legt Reste gleicher Entfernung zusammen. Umsetzen von Hand wird geprüft und mit Klartext abgewiesen (K2). W3 zeigt je Scheibe ein kleines Schema. |
| NEU Auflagenplan für die Helfer (09 K3) | W3, W4, Turniertag | Je Startgruppe eine Seite mit dem Schema jeder Scheibe und den Buchstaben der Schützen, vorne der Bedarf je Auflage, dazu was zwischen den Startgruppen umgebaut wird. Als Druckansicht und als PDF, nur am Laptop. |
| NEU Entfernungen zur Schießleitung hin (09 K6) | W1 Schritt 3, W3, Auflagenplan, Monitor | W1 fragt, ob die Schießleitung links bei Scheibe 1 oder rechts bei der letzten Scheibe steht, in der Halle auch „nicht sortieren“. Der Scheibenplan legt die größte Entfernung auf ihre Seite. Bricht eine Nachmeldung die Reihe, warnt W3 und bietet „Scheibenplan neu sortieren“ an. |
| Teilnehmer ändern (5) | W2 | |
| Teilnehmer löschen inkl. Ergebnisse (6) | W2 | Mit Rückfrage. Löschen per Doppelklick entfällt. |
| Scheibenbereich von bis (7.1) | W4 | Als Filter in jeder Druckausgabe. |
| Startliste mit Kennzeichen M für Mannschaft (7.2) | W4 | |

## 3. Mannschaften

| Apollon (Kapitel) | Neu | Bemerkung |
|---|---|---|
| Feste Mannschaften 2 bis 4 Schützen, bester 3 zählen, geplatzt bei fehlendem Ergebnis (8, 8.1) | W2 Schritt Mannschaften | Auswahl per Suche statt Startnummern tippen. |
| Einzel-Quali "Nein" bei Meisterschaft (8.1) | W2 | Warnhinweis direkt am Schützen. |
| Leere Mannschaftsnummer suchen (8.2) | ENTFÄLLT | Button "Neue Mannschaft". |
| Mannschaft löschen, Liste (8.3, 8.4) | W2, W4 | |
| Mannschaften über mehrere Durchgänge (8.5, 13.2) | AUTO | Keine Sonderbehandlung mehr. Jede Mannschaft darf Schützen aus allen Durchgängen enthalten. |
| Vereinsmannschaften automatisch ermitteln (13.2.1) | W6 | Nach Regeln aus W1 Schritt 6. |

## 4. Turniertag

| Apollon (Kapitel) | Neu | Bemerkung |
|---|---|---|
| Schießzettel je Distanz, Feld und 3D Varianten, 2. Distanz ohne Gruppennummer (9) | W4 | PDF. Doppelt aufschreiben als Option "2 Exemplare je Scheibe" statt Druckdialog-Trick. |
| Ergebniseingabe Halle und Freiluft je Scheibe mit 10er/9er bzw. X (10.1) | W5 | Parallel auf mehreren Tablets. Plausibilitätsprüfung sofort. |
| Nur Ringe eingeben (10.1) | W5 Option | |
| Ergebniseingabe Feld und 3D je Gruppe mit 6er/5er bzw. 11er/10er (10.2) | W5 | |
| Check1 Statusreport grau, rot, grün (10.2) | W5 | Dauerhafte Fortschrittsanzeige "x von y Scheiben fertig". |
| Kontrollfeld Ergebnis korrigieren (11) | W5 | Jede Korrektur wird protokolliert. Hängt die Liste der Startgruppe schon aus, fragt Apollon „Warum wird das geändert?“. |
| Kontrolle über den Papierzettel (neu, 07 D1) | W5 Zettel | Der unterschriebene Zettel ist führend. Erst mit beiden Unterschriften ist ein Ergebnis amtlich. Stechen, Los und Finale erst nach dem amtlichen Aushang und der Frist des Regelwerks. Ohne Tablets ist der Zettel die einzige Quelle, alle Blätter kommen aus dem Scheibenplan (09 K4). Abtippen nur mit der Tastatur, Unterschrift als ein Zeichen, Enter springt zum nächsten offenen Zettel (09 K5). |
| Stechen und Los eintragen (11, 16.1) | W6 | System erkennt die Fälle selbst. Stechen wird abgefragt, Los entscheidet das Programm per Zufall. |
| Terminal-Buttons (12) | ENTFÄLLT | Eingabe direkt im Browser. |
| Umgruppieren Feld für 2. Tag, Rücksetzen (20) | W5 Feld | Automatisch nach Rangliste Tag 1, danach manuell anpassbar. Rücksetzen bleibt. |

## 5. Auswertung, Finale, Abschluss

| Apollon (Kapitel) | Neu | Bemerkung |
|---|---|---|
| Ergebnislisten je Klasse, je Durchgang, gesamt, Einzel und Mannschaft (13, 13.1) | W8 | Eine Liste mit Filtern statt drei Buttons. Als PDF-Datei aus dem Server (gesamt oder je Startgruppe) oder über den Druckdialog des Browsers. |
| Kennzeichen DR für Rekord (13.1) | AUTO | KR, BR, LR, DR in Ergebnisliste und Monitor, Ebenen wählt W1 Schritt 4 (07 F2). |
| Score und Monitorausgabe (13.1) | W5 Monitor | Live-Anzeige im Browser. Ersetzt Apollon Monitor. |
| Liste bis Platz für Siegerehrung (13.1) | W8 | |
| Ländervergleich (13.1) | W8 | |
| Ergebnisliste je Land, Titelblatt (13.2.2) | W8 | |
| HTML-Ausgabe und FTP-Upload (13.2.3) | W8 | |
| Excel-Export Einzel und Mannschaft mit festen Spalten (13.2.4) | W8 | Spalten 1:1 übernehmen, weil nachgelagerte Programme sie erwarten könnten. |
| Urkunden in 7 Schritten, Vorlagen, Exemplare je Mannschaftsmitglied (14) | W8 | Ein Dialog. "1 Urkunde pro Mannschaftsmitglied" als Haken. Vorlagen ohne Access-Kenntnisse anpassbar. |
| Rekordliste alt und neu (15) | W8 | Karte „Neue Rekorde“ mit Übernahme in den Stamm und PDF `REKORDE` (07 F3). |
| Stechen und Losen prüfen, Stechzettel (16.1) | W6 | |
| Übergabe an Final Apollon, Zusatzklassen, Mixed (16.2) | W7 | Finale ist integriert. Keine Übergabe mehr. Mixed-Teams legt das Büro auf Antrag in W2 oder W6 an, auch aus zwei Vereinen (04 Nr. 89). |
| Finalzettel je Match (neu, 07 D2) | W7 | PDF, ein Blatt je Match mit beiden Seiten, Zeilen nach dem Matchformat, Stechen und drei Unterschriften. Auf Papier zwei Exemplare. Leerzettel für Runden ohne Paarung. |
| Archiv auslagern und laden, XML (17) | W8 + ST | Vollsicherung als eine Datei. Import der alten Archiv-XML für die Migration. |
| NEU Änderungsprotokoll (07 A2) | W8 Seite „Änderungen“ | Jede Änderung ab dem ersten Ergebnis mit Zeitpunkt, Gerät, vorher, nachher und Begründung. Filter nach Art und Schütze, als PDF. Gegen nachträgliche Änderung durch eine Prüfsummenkette gesichert. Beim Löschen des Turniers bleibt es als PDF im Datenordner. |
| NEU Designsystem (07 A3) | alle Seiten | Umgesetzt mit M17, das Programm ist hell: große Titel, gruppierte Listen, Segmentsteuerung, Schalter, Blatt, Fortschrittsring. Ablaufleiste als Seitenleiste am Laptop und als Tab-Leiste am Tablet, Monitor mit eigenem dunklem Thema. |
| NEU Aushang der Ergebnisliste (07 A2) | W4 und W8 Druckansicht | Beim Drucken fragt Apollon „Wird diese Liste ausgehängt?“. Danach brauchen Korrekturen eine Begründung, nach dem Abschluss zusätzlich eine Bestätigung und die Ergebnisliste trägt einen Vermerk. |
| NEU Ansichten des Monitors (07 C1) | W5 Monitor, Station 5 | Vor dem ersten Ergebnis Scheibenplan der Startgruppe mit Startzeit, ab 60 Minuten vorher Countdown nach der Uhr des Laptops. Danach Ergebnisse, während eines Finales das Finale. Das Büro kann die Ansicht festlegen und eine Meldung einblenden. Der Monitor bekommt den Stand per Server-Sent Events. |
| NEU Positionswechsel (07 C2) | W5 Monitor | Pfeil nach oben, nach unten oder Strich neben dem Platz, verglichen mit dem Stand nach der vorherigen Passe der Startgruppe. Form und Farbe, ab zwei Plätzen mit Zahl. |
| NEU Ruhiges Laufen (07 C3) | W5 Monitor | Lange Listen laufen gleichmäßig hoch und runter, Geschwindigkeit in Station 5. Klassenüberschriften bleiben oben stehen. Bei reduzierter Bewegung seitenweise. |
| NEU Laufleiste (07 C4) | W5 Monitor, Station 5 | Unten durchlaufend: welche Finalrunde auf welchen Scheiben läuft, ab wann die nächste Runde dran ist, die Meldung des Büros und auf Wunsch die nächste Startgruppe. |
| NEU Landesflaggen (07 C5) | W1, W2, Monitor, Startliste, Ergebnisliste | W1 fragt, ob Schützen für verschiedene Länder starten. Dann zeigen Listen und Monitor das Land nach IOC mit Flagge, das PDF der Ergebnisliste zeichnet einfache Flaggen als Vektor. |

## 6. Meisterschaftsfunktionen

| Apollon (Kapitel) | Neu | Bemerkung |
|---|---|---|
| Altersgrenzen je Klasse, falsche Klasse nach Alter, Sportjahr ab Oktober (18.1) | AUTO in W2 | Prüfung läuft bei jeder Eingabe. |
| Klassen der nächsten Meisterschaft, ungültige Klassen (18.2) | W8 Meldung | |
| Abmeldung Einzel und Mannschaft (18.3) | W2 + W8 | |
| Ergebnisliste mit Pass- und Vereinsnummer, Abgemeldete durchgestrichen (18.3) | W8 | |
| Export Weitermeldung (Archivdateien) (18.3) | W8 | Meldedatei `meldung.csv` mit Vorleistung und Weitermeldung, Gemeldetenliste als PDF (07 E3). Verzicht je Start in W2 und W8 (07 E1). |
| Limitzahlen der nächsten Meisterschaft | W8 | Direkt eintragen oder aus CSV und Excel einlesen, Zuordnung der Klassen wird gemerkt (07 E2). Qualifiziert nur nach Ringen (04 Nr. 41). |
| Limit der eigenen Meisterschaft aus Scheiben und Anteil (ersetzt Apollon Quali) | W3 Schritt 1 | Limitrechner mit Vorleistung je Teilnehmer, unter dem Limit wird abgemeldet (04 Nr. 42, 45). |
| Export DSB Sportlerdatenbank / David (18.3) | W8 Export-Wizard | Spalten frei zuordenbar, Vorlage speicherbar. |
| Startdaten je Klasse: Startgeld, Quali-Ringzahl, Anzahl, Startzeiten (19.1) | W1 Schritt 7 (nur bei Meisterschaft) | |
| Texte Vereinseinladung, Bankverbindung, Mannschaftsstartgeld (19.2) | W1 Schritt 7 | |
| Verbände und Kurzbezeichnungen (19.3) | ST | Vorbelegt mit den 20 Landesverbänden. |
| Vereinsnummer setzen, Vereinstabelle neu erstellen (19.4) | ST "Vereine" | Vereine sind eigene Stammdaten. Nachtragen entfällt weitgehend. |
| Text für Startkarten (19.5) | W1 Schritt 7 | |
| Prüfung Landkürzel, Teilnehmer ohne Land (19.6) | AUTO | Vollständigkeitsampel vor jedem Druck statt Fehlermaske. |
| Teilnehmerliste (Alphaliste), Startkarten mit Layouts, gesamte Startliste, Verbandsliste, Vereinseinladung, LV-Abrechnung, Startgeld Vereine, jeweils als PDF je Verein oder Land (19.7 bis 19.13) | W4 Paket "Meisterschaftsunterlagen" | Ein Klick erzeugt alle PDFs mit den alten Dateinamen als ZIP. |

## Zusammenfassung

Etwa 90 Funktionen. Rund 15 davon entfallen, weil sie nur wegen der Access-Architektur nötig waren (Gruppe laden, Pfade, Monitordatei, Finaldatei, Kopie je Turnier, leere Mannschaftsnummer suchen). Der Rest verteilt sich auf 8 Wizards und einen Stammdatenbereich.
