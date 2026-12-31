# Apollon Neu

Ablösung der Access-Anwendung Apollon 11.4 (Auswertung von Bogenturnieren) durch eine
Offline-Anwendung mit Spring Boot und Angular. Bedienung über Wizards, auch für Anfänger.
Jeder Interessierte Mensch ist eingeladen an diesem Projekt gerne weiter zu Arbeiten und es zu Verbessern.

## Inhalt

| Ordner | Inhalt | Stand |
|---|---|---|
| `docs/01_Funktionslandkarte.md` | Jede Apollon-Funktion mit ihrem neuen Platz | Entwurf |
| `docs/02_Wizards.md` | Die 8 Wizards Schritt für Schritt | entspricht dem gebauten Stand |
| `docs/03_Architektur.md` | Betriebsbild, Module, Technikentscheidungen, Datenmodell | Entwurf |
| `docs/04_Offene_Fragen.md` | Entscheidungen und daraus folgende Aufgaben | entschieden, offen sind nur Rückfragen nach außen (bogenfax.de, Detlev Ahlers, DBSV) |
| `docs/05_SpO_Regeln.md` | Alle für Apollon relevanten Regeln der SpO 2027 mit Fundstellen | Referenz |
| `docs/06_Umsetzung_Review.md` | Anweisungen zur Umsetzung der Reviews gegen die SpO | Aufgaben 1 bis 12 erledigt |
| `docs/07_Neue_Anforderungen.md` | Neue Anforderungen vom 04.12.2026 als Aufgaben in den Phasen A bis J | erledigt, G2 als kleine Lösung (zweite Runde) |
| `docs/08_Regelwerke.md` | Regeln von World Archery, DBSV und IFAA (DFBV) mit Fundstellen | Referenz |
| `docs/09_Phase_K_Auflagen_und_Zettel.md` | Phase K: Auflagen je Scheibenhälfte, Auflagenplan, Zettel ohne Tablet | erledigt |
| `docs/11_Phase_L_Scheiben_Finale_Ausschreibung_KI.md` | Phase L: Scheiben und Plätze je Klasse, Finalklassen, Ausschreibung, KI-Verbindung | erledigt |
| `docs/12_KI_Anbindung.md` | KI-Anbindung für Anwender und Entwickler | Referenz |
| `docs/13_Offene_Punkte.md` | Was noch offen ist, mit Reihenfolge | Stand 31.12.2026 |
| `docs/14_Phase_M_Offene_Punkte_Anweisungen.md` | Phase M: Anweisungen zu den offenen Punkten | erledigt, M0 bis M24 |
| `docs/15_Import_mdb.md` | Was die alte `.mdb` enthält und wie sie zugeordnet wird | gebaut, mit echtem Archiv noch nicht geprüft |
| `docs/16_Freigaben_Phase_M.md` | Vorlagen zur Freigabe für Phase M | erledigt |
| `docs/17_Checkliste_Probelauf.html` | Checkliste zum Ausdrucken: Tablet, Person ohne Vorwissen, Liga | Probelauf steht aus |
| `docs/18_Abschlussauftrag.md` | Auftrag und Bericht des Abschlusslaufs mit allen Annahmen | erledigt |
| `docs/19_Liga.md` | Regeln und Bauplan der Liga nach RSB und DSB | gebaut |
| `docs/22_Stile.md` | Eigener Stil für Oberfläche und Monitor | gebaut |
| `docs/fortschritt.md` | Verlauf mit Einzelheiten und Annahmen je Aufgabe | laufend |
| `apollon-domain/` | Fachkern ohne Framework: Klassen, Plausibilität, Rangliste nach SpO-Gleichstandsregeln, Stechen, Los per Zufall für die Setzliste, Mannschaften, Finalmatches und Finaltabelle nach SpO-Anhang, Entfernung und Auflage je Klasse, Scheibenplan, Umgruppieren Feld, CSV-Export nach Vorlage, QR-Kodierer, Begründungspflicht und Prüfkette des Änderungsprotokolls, Regelwerke DSB, WA, DBSV und IFAA, Ansicht des Monitors, Status und Aushangfrist der Papierzettel, Aufbau der Finalzettel, Auflagen je Scheibenhälfte und ihr Schema, Bedarf und Umbau der Auflagen, Entfernungen zur Schießleitung hin sortiert, Plätze und Limits je Klasse, Ausschreibung, Exportvorlagen, Urkunden, Ligaregeln | 386 Tests grün |
| `apollon-server/` | Spring Boot: H2-Datei-DB, Flyway V1 bis V67, alle Wizard-APIs, Zettelkontrolle mit Papierzettel als führendem Ergebnis, Monitor, CSV-Export, Vollsicherung, Löschen, QR-Codes, Einzel-, Mannschafts- und Mixed-Finale, Ergebnisliste, Änderungsprotokoll und Finalzettel als PDF mit OpenPDF, Änderungshistorie mit Prüfsummen, Monitor mit Server-Sent Events, Weitermeldung, Rekorde, Vorlagen, KI-Dienst, Auflagenplan als PDF, Zettelkontrolle ohne Tablet, Schießleitung, Diagnose der KI-Verbindung, Sicherung zurückspielen, automatische Sicherung, alle Drucksachen und Urkunden als PDF, Druckpaket, Export mit eigenen Spalten, Logos, Import der alten `.mdb`, Meldekette, Hochladen per FTPS, zweite Runde, Liga, eigener Stil, Foto des Papierzettels | 466 Tests, 465 grün, eine Messung läuft nur auf Wunsch |
| `apollon-web/` | Angular: Startseite, Ablaufleiste, Wizards W1 bis W8, Helfer-Eingabe, Monitor, Druckansichten, Änderungsprotokoll, Begründungsdialog, Monitor mit Vorlauf, Countdown, Positionswechsel, ruhigem Laufen und Laufleiste, Landesflaggen, Zugriff nur am Laptop, Rekorde, Vorlagen, Einstellungen, Schema der Auflagen, Schießleitung, Sicherung, Hilfe, Schützen und Vereine, Urkunden, Logos, altes Apollon, Export, Liga, Stil | 169 Tests grün |

## Starten

Doppelklick auf `start.cmd`. Beim ersten Mal wird das Programm gebaut, danach startet der Server in einem
eigenen Fenster und der Browser öffnet sich. Das Server-Fenster zeigt die Adresse für Handys und Tablets im WLAN.
Fenster schließen beendet Apollon Neu.

| Aufruf | Wirkung |
|---|---|
| `start.cmd` | Server starten und Browser öffnen |
| `start.cmd neu` | vorher neu bauen |
| `start.cmd entwicklung` | zusätzlich `ng serve` auf Port 4200, lädt bei Änderungen an der Oberfläche neu |

## Installationspaket für den Turnier-Laptop

```
installer\installer-bauen.cmd
```

Ergebnis ist `installer\ausgabe\ApollonNeu-0.1.0-Windows.zip`. Darin liegen das Programm mit eingebautem Java
(auf dem Laptop muss nichts installiert sein), `installieren.cmd`, `deinstallieren.cmd` und `LIESMICH.txt`.
Auf dem Laptop das ZIP entpacken und `installieren.cmd` doppelklicken. Es kopiert das Programm nach
`%LOCALAPPDATA%\Programs\ApollonNeu`, legt Verknüpfungen auf Desktop und im Startmenü an und gibt Port 8080
für die Tablets frei (fragt dafür einmal nach Administratorrechten). Die Turnierdaten liegen getrennt in
`%USERPROFILE%\ApollonNeu\daten` und bleiben bei einer neuen Version erhalten.

Zum Bauen wird nur das JDK 25 von Eclipse Temurin gebraucht, `JAVA_HOME` zeigt darauf. Node lädt der Maven-Build selbst.

## Bauen

```
mvnw clean verify
java -jar apollon-server/target/apollon-neu.jar
```

## Stand

Alle drei Module bauen mit `mvnw clean verify`, alle Tests sind grün. Die Wizards W1 bis W8 und die Liga sind gebaut und durchgeklickt. Die Phasen A bis M sind fertig (Stand 31.12.2026).

Vom Anwender geprüft: Tablet, Drucker, Fernseher, eine Person ohne Vorwissen, die KI und die Installation. Noch nicht geprüft: ein echtes Archiv des alten Apollon, ein echter Webserver zum Hochladen und das Foto des Papierzettels mit einer echten Kamera. Einzelheiten in `docs/13_Offene_Punkte.md`.

Die Ordner `target/` sind seit Commit 2cea615 nicht mehr eingecheckt und stehen in der `.gitignore`. `start.cmd` baut beim ersten Start selbst.

## Was gebaut ist

### Phase L und M (`docs/11`, `docs/14`)

- Erledigt L1 bis L5: Scheibenzahl und Plätze je Klasse, Vorauswahl der Finalklassen, Ausschreibung als Text und Word, Diagnose der KI-Verbindung, mehrere KI-Anbieter.
- Erledigt M0 bis M24: Sicherung, Turnier nachträglich ändern, Schützen und Vereine pflegen, Import aus Excel und der alten `.mdb`, Pflock, Mixed-Teams von Hand, Mannschaftsturniere, Meldekette, Drucksachen, Vereinsmannschaften mit wählbaren Klassen, Export, Logos, Urkunden, Hochladen, neues Design, Hilfe, zweite Runde und Liga.
- Klassen unter der Mindestzahl lassen sich in W2 geschlossen in die nächsthöhere Klasse setzen, mit Vorschau (04 Nr. 63). Der Limitrechner in W3 schlägt die Plätze je Klasse aus W1 vor.

### Phase K: Auflagen je Scheibenhälfte und Zettel ohne Tablet (`docs/09_Phase_K_Auflagen_und_Zettel.md`)

- Erledigt K1: Je Scheibenhälfte eine Auflage, links A und C, rechts B und D (SpO 6.4.1.2, WA Book 3 11.1.2). Der Scheibenplan legt Reste zweier Einheiten gleicher Entfernung auf eine Scheibe.
- Erledigt K2: W3 und Nachmeldungen mit der neuen Belegung. Umsetzen von Hand wird geprüft, W3 zeigt je Scheibe ein kleines Schema.
- Erledigt K3: Auflagenplan für die Helfer als Ansicht und PDF, mit Schema je Scheibe, Bedarf je Startgruppe und Umbau.
- Erledigt K4: Zettelkontrolle ohne Tablet am Laptop. Der Zettel-Dialog war vom Hintergrund verdeckt (grau), behoben.
- Erledigt K5: Zettelerfassung nur mit der Tastatur.
- Erledigt K6: Entfernungen zur Schießleitung hin sortiert, links oder rechts, in der Halle wählbar (04 Nr. 60).

### Korrektheit nach SpO

Grundlage sind immer die Daten der SpO (`docs/05_SpO_Regeln.md`), nicht das alte Apollon.

Erledigt aus dem zweiten Review (`docs/06_Umsetzung_Review.md`, Aufgaben 8 bis 12):

- Mannschaftsfinale nur mit Teams aus 3 gewerteten Schützen (Mixed 2). Zweiermannschaften bleiben in der Ergebnisliste.
- Höhermeldung abgesichert: nur vor dem ersten Ergebnis, vor Finalbeginn und nicht in einer Mannschaft nach SpO oder einem Mixed-Team.
- Höhermeldung nach der Grafik in SpO 0.7.1.1: Junioren zu Herren, Master zu Herren, Senioren zu Master oder Herren. Schüler und Jugend sind festgeschrieben. Ausweichen bei nicht angebotener Klasse: nächsthöhere, sonst Herren bzw. Damen.
- Ebene der Meisterschaft am Turnier (V15). "Klassen des folgenden Sportjahres" nur unterhalb der Landesmeisterschaft von Oktober bis Dezember.
- Hinweistext "Ein Ergebnis wurde nach Stechen oder Los geändert. Bitte neu klären." Mixed-Teams und Vereinsmannschaften nach Vereins-ID.

Erledigt mit Phase M:

- M11, SpO 0.7.1.1: Starten Schützen in einer Mannschaft einer leistungsstärkeren Klasse, zählt ihr Einzelergebnis in ihrer eigenen Klasse.
- M6: Pflock je Klasse bei Feld und 3D des DSB aus der SpO. Gleicher Pflock heißt gleiche Gruppe (04 Nr. 10). Nennt die SpO keinen, legt ihn das Büro in W3 fest.

Erledigt (06_Umsetzung_Review Aufgaben 2 bis 7):

- Feld 36 und 3D 24 Pfeile je Distanz nach SpO 6.6.2 und 6.7.2.
- Pfeile je Distanz und je Passe sowie erlaubte Pfeilwerte je Teilnehmer und Auflage an einer Stelle (`planung/Rundenvorgabe`).
- Las Vegas als eigene Auflage für Recurve Jugend und Senioren in der Halle (6.4.1.2.1).
- Stechen und Los an die Summe gebunden, die beim Entscheiden galt. Nach einer Korrektur ist der Fall wieder offen.
- Stechen entscheidet nur, wer weiterkommt ("Wer kommt weiter?"), danach gelten wieder die Zähler (6.4.3.1.1, 6.5.3.1.1).
- Sportjahr = Kalenderjahr (0.1.5), Einstellung "Klassen des folgenden Sportjahres", Höhermeldung (0.7.1.1).

### Mannschaften

- Erledigt: Freie Regel (2 bis 4 Schützen, beste 3 zählen, Zweier zählen beide) platzt erst, wenn weniger Ergebnisse da sind, als gewertet werden.
- Regel nach SpO 0.7.2.2 bleibt wählbar: 3 Schützen, alle zählen, nur komplette Mannschaften.
- Erledigt: Mannschafts- und Mixed-Finale im Freien mit Setzliste, Gleichstand in W6 und Stechen nach SpO 6.5.3.3.8.
- Erledigt (M7, 04 Nr. 89 bis 91): Mixed-Teams legt das Büro auf Antrag an, auch aus zwei Vereinen. Von selbst bildet Apollon keine.
- Erledigt (M11): Einstellbar, welche Klassen zusammen eine Vereinsmannschaft bilden. Vorschlag nach den Gruppen der DM 2026.
- Erledigt (M8): reine Mannschaftsturniere.

### Sicherheit: Turnierleitung nur am Laptop

Umgesetzt (`web/Zugriffsschutz`, Test `ZugriffsschutzTest`). Laptop ist der Rechner, auf dem der Server läuft, egal ob über `localhost` oder seine eigene Adresse im WLAN. Andere Geräte bekommen bei allen übrigen APIs 403 mit dem Text „Das geht nur am Laptop der Turnierleitung.“ Die Oberfläche fragt `/api/system/zugriff` und schickt Tablets von der Startseite in die Eingabe, auf anderen Seiten der Turnierleitung zeigt sie `/nur-laptop`. Beim Entwickeln mit `ng serve` kommt alles über den Proxy von localhost und gilt als Laptop.

Regeln:

- Die Turnierleitung (Startseite, alle Wizards unter `/turnier/**`, Drucksachen unter `/druck/**`, Sicherung, Löschen und alle zugehörigen APIs) ist nur vom Laptop selbst erreichbar (`localhost` bzw. `127.0.0.1`).
- Aus dem WLAN erreichbar sind nur:
  - der Monitor (`/monitor/**` und die Monitor-API, nur lesend)
  - die Pfeileingabe der Helfer (`/eingabe/**` und die Eingabe-API, nur Ergebnisse der eigenen Scheibe)
  - die statischen Dateien der Oberfläche (`index.html`, JS, CSS, Schriften)
- Umsetzung serverseitig prüfen (Filter auf die Absenderadresse), nicht nur in Angular ausblenden.
- Ein Aufruf der Turnierleitung von einem Tablet bekommt eine verständliche Seite statt eines Fehlers.
- Tests: Anfrage mit fremder Absenderadresse auf eine Wizard-API wird abgewiesen, Monitor und Eingabe funktionieren weiter.

### Design

- A3 (neues Design) ist auf allen Seiten umgesetzt (14 M17). Token und Bausteine in `apollon-web/src/design.css`, gemeinsame Klassen in `styles.css`.
- Einheitliche Abstände, Schriftgrößen und Knöpfe in allen Wizards, Darstellung auf Tablet und Handy, Druckansichten.
- Logos und Wappen je Turnier (M13), im Programm unter `/logos`.

### Regelwerke (07_Neue_Anforderungen Phase B)

Stand je Aufgabe in `docs/fortschritt.md`.

- Erledigt B1: Regelwerk als Begriff im Fachkern (`domain/regelwerk`), der Server fragt alle Regeln über `Regelwerksdefinition`.
- Erledigt B2: Runden, Bogenklassen und Altersgruppen als Daten. Turnier und Klasse speichern Regelwerk, Runde, Bogenklasse und Altersgruppe als Schlüssel (V19). W1 und W2 arbeiten mit den Schlüsseln.
- Erledigt B3: Wertung und Gleichstand allgemein über die Rundenvorgabe. Zähler nach der Gleichstandsregel des Regelwerks, bis zu drei (V20). Eingabe „Treffer nach Pfeil“ mit Zonentabelle, K.O.-Runde in W6.
- Erledigt B4: World Archery mit 18 m, 72 Pfeilen, 1440 Runde (frei), Feld und 3D. Klassen nach dem Jahr des Geburtstags, Kürzel wie `RU18W`, Pflöcke im Feld und 3D, Finale bis 104 mit Freilosen, Feld- und 3D-Finale über Ziele.
- Erledigt B5: DBSV mit 144er, 720er, 900er, Halle, Feld, Wald, FeWa und 3D. Vorgaben je Durchgang (FeWa), Klasseneröffnung in W3, Finale im Parcours über alle Bogenklassen nach Bogenfaktor, Einspruchsfrist auf der Ergebnisliste, Mannschaften nach Altersstufe.
- Erledigt B6: IFAA nach der DFBV-Sportordnung mit Halle, Flint, Feld, Jagd, Tierbild, 3D Drei-Pfeil, Hunter, Doppelhunter, Field Hunter mixed und International. Alter am ersten Wettkampftag, ältere Klasse wählbar, Entfernungen in Yards, Gleichstand nach Treffern, Mixed Mannschaft und Limit für den Meistertitel (seit M19 auch in der Oberfläche), Kennzeichen Gaststarter.
- Erledigt B7: W1 fragt zuerst nach dem Regelwerk, dann nach der Runde. Klassen, Finalgrößen, Mannschaftsregel und Sportjahr kommen mit dem Regelwerk vom Server. Höhermeldung nur beim DSB, ältere Klasse bei DBSV und IFAA je Start.

### Weitere Bausteine (aus 04_Offene_Fragen)

- Erledigt (07_Neue_Anforderungen A1): Der Server erzeugt PDF mit OpenPDF, die Schrift Liberation Sans ist eingebettet. Bausteine in `server/pdf` (Kopf, Fußzeile mit Seite x von y, Tabellen, QR-Code als Vektor). Seit M10 gibt es alle Drucksachen als PDF.
- Erledigt (07_Neue_Anforderungen A2): Änderungshistorie ab dem ersten Ergebnis mit Prüfsummenkette, Seite „Änderungen“ in W8 mit Filter nach Art und Schütze und als PDF. Beim Drucken der Ergebnisliste fragt Apollon nach dem Aushang, danach brauchen Korrekturen eine Begründung, nach dem Abschluss zusätzlich eine Bestätigung. Beim Löschen eines Turniers bleibt das Protokoll als PDF im Datenordner.
- Änderungen am Schützenstamm werden seit M4 und M23 protokolliert. Auch das Löschen der letzten Einträge direkt in der Datenbank erkennt die Prüfung (13 B10).
- Erledigt (M10): alle Drucksachen als PDF, dazu das Paket als ZIP. Vorher schon: Finalzettel (D2) aus W7, Gemeldetenliste (E3) aus W8, Rekordliste (F3), Auflagenplan (K3).
- Erledigt (07 Phase E, Tests grün mit `mvnw clean verify`): Weitermeldung nur nach Ringen mit Verzicht je Start (W2, W8), Limitrechner der höheren Meisterschaft in W3 Schritt 1 (Vorleistung, Scheiben nach Anteil, Grenzfall, Abmelden unter dem Limit), Limitzahlen in W8 pflegen und aus CSV oder Excel einlesen (Apache POI), Gemeldetenliste als PDF und Meldedatei `meldung.csv`. Einzelheiten und Annahmen in `docs/fortschritt.md`.
- Erledigt (M10, M14): Startkarten und Urkunden mit eigenen Vorlagen.
- Erledigt (M15): altes Apollon einlesen (`docs/15_Import_mdb.md`). Mit einem echten Archiv noch nicht geprüft.
- Erledigt (M9): Meldekette Kreis, Bezirk, Land, DSB mit Abgleich berichtigter Dateien.
- Erledigt (M21): Liga nach `docs/19_Liga.md`. Seit M24 nach der Ausschreibung des RSB, mit Meldezetteln und Startnummern.
- Erledigt (M18): Hilfe im Programm unter `/hilfe`, „Über Apollon“ mit Lizenzen.

## Lizenz und Mitmachen

Apollon Neu ist offen und steht unter der Lizenz [MIT-0](LICENSE) (MIT No Attribution). Jeder darf das Programm nutzen,
ändern und weitergeben, auch ohne Nennung der Urheber. Es gibt keine Gewähr.

Wer mitmachen will, schickt seinen Beitrag als Pull Request. Beiträge stehen unter derselben Lizenz wie das Programm.

Bibliotheken, Schriften und andere fremde Teile behalten ihre eigenen Lizenzen. Welche das sind, steht in
`apollon-web/public/anleitung/lizenzen.md` und im Programm unter „Über Apollon“. Das Installationspaket enthält die
Lizenztexte aller Bibliotheken im Ordner `ApollonNeu\lizenzen` und in `QUELLTEXTE.txt` die Adressen der Quelltexte.

## Nächste Schritte

1. Test bei einem Kaderlehrgang (`docs/17_Checkliste_Probelauf.html`), dabei auch das Foto des Papierzettels.
2. Danach Detlev Ahlers einbinden. Mit ihm wird auch die Anbindung an bogenfax.de geklärt (Format und Art).

Alles Weitere steht in `docs/13_Offene_Punkte.md`.
