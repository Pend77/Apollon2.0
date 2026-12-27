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
| `docs/04_Offene_Fragen.md` | Entscheidungen und daraus folgende Aufgaben | Nr. 1 bis 60 entschieden, Nr. 61 bis 70 offen (Phase L und M) |
| `docs/05_SpO_Regeln.md` | Alle für Apollon relevanten Regeln der SpO 2027 mit Fundstellen | Referenz |
| `docs/06_Umsetzung_Review.md` | Anweisungen zur Umsetzung der Reviews gegen die SpO | Aufgaben 1 bis 12 erledigt |
| `docs/07_Neue_Anforderungen.md` | Neue Anforderungen vom 04.12.2026 als Aufgaben in den Phasen A bis J | erledigt, G2 als kleine Lösung (zweite Runde) |
| `docs/08_Regelwerke.md` | Regeln von World Archery, DBSV und IFAA (DFBV) mit Fundstellen | Referenz |
| `docs/09_Phase_K_Auflagen_und_Zettel.md` | Phase K: Auflagen je Scheibenhälfte, Auflagenplan, Zettel ohne Tablet | erledigt |
| `docs/11_Phase_L_Scheiben_Finale_Ausschreibung_KI.md` | Phase L: Scheiben und Plätze je Klasse, Finalklassen, Ausschreibung, KI-Verbindung | in Arbeit, L4 gebaut |
| `docs/12_KI_Anbindung.md` | KI-Anbindung für Anwender und Entwickler | Referenz |
| `docs/13_Offene_Punkte.md` | Was noch nicht umgesetzt ist, mit Reihenfolge | Stand 27.12.2026 |
| `docs/14_Phase_M_Offene_Punkte_Anweisungen.md` | Phase M: Anweisungen zu den offenen Punkten | M0 bis M2 erledigt |
| `apollon-domain/` | Fachkern ohne Framework: Klassen, Plausibilität, Rangliste nach SpO-Gleichstandsregeln, Stechen, Los per Zufall für die Setzliste, Mannschaften, Finalmatches und Finaltabelle nach SpO-Anhang, Entfernung und Auflage je Klasse, Scheibenplan, Umgruppieren Feld, CSV-Export nach Vorlage, QR-Kodierer, Begründungspflicht und Prüfkette des Änderungsprotokolls, Regelwerke DSB, WA, DBSV und IFAA, Ansicht des Monitors, Status und Aushangfrist der Papierzettel, Aufbau der Finalzettel, Auflagen je Scheibenhälfte und ihr Schema, Bedarf und Umbau der Auflagen, Entfernungen zur Schießleitung hin sortiert | kompiliert, 261 Tests grün |
| `apollon-server/` | Spring Boot: H2-Datei-DB, Flyway V1 bis V59, alle Wizard-APIs, Zettelkontrolle mit Papierzettel als führendem Ergebnis, Monitor, CSV-Export, Vollsicherung, Löschen, QR-Codes, Einzel-, Mannschafts- und Mixed-Finale, Ergebnisliste, Änderungsprotokoll und Finalzettel als PDF mit OpenPDF, Änderungshistorie mit Prüfsummen, Monitor mit Server-Sent Events, Weitermeldung, Rekorde, Vorlagen, KI-Dienst, Auflagenplan als PDF, Zettelkontrolle ohne Tablet, Schießleitung, Diagnose der KI-Verbindung, Sicherung zurückspielen, automatische Sicherung | kompiliert, 207 Tests grün |
| `apollon-web/` | Angular: Startseite, Ablaufleiste, Wizards W1 bis W8, Helfer-Eingabe, Monitor, Druckansichten, Änderungsprotokoll, Begründungsdialog, Monitor mit Vorlauf, Countdown, Positionswechsel, ruhigem Laufen und Laufleiste, Landesflaggen, Zugriff nur am Laptop, Rekorde, Vorlagen, Einstellungen, Schema der Auflagen, Schießleitung, Sicherung | 87 Tests grün |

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

Zum Bauen wird nur ein JDK 21 gebraucht (mit `jpackage`). Node lädt der Maven-Build selbst.

## Bauen

```
mvnw clean verify
java -jar apollon-server/target/apollon-neu.jar
```

## Stand

Alle drei Module bauen mit `mvnw clean verify`, alle Tests sind grün. Die Wizards W1 bis W8 sind gebaut und durchgeklickt.

Die Ordner `target/` sind seit Commit 2cea615 nicht mehr eingecheckt und stehen in der `.gitignore`. `start.cmd` baut beim ersten Start selbst.

## Todo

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

Noch offen aus SpO 0.7.1.1 (Aufgabe M11): Starten Schützen in einer Mannschaft einer leistungsstärkeren Klasse, wird ihr Einzelergebnis in ihrer eigenen Klasse gewertet.

- Feld und 3D beim DSB: Pflockfarbe je Klasse aus der SpO übernehmen (Aufgabe M6, Tabelle am 26.12.2026 abgelesen). Grundlage für die Gruppenbildung (04_Offene_Fragen Nr. 10).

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
- Erledigt: Mannschafts- und Mixed-Finale im Freien mit Setzliste, Gleichstand in W6 und Stechen nach SpO 6.5.3.3.8. Mixed-Teams bildet W6 aus der besten Frau und dem besten Mann je Verein, Bogen und Altersklasse.
- Offen (Aufgabe M7): Mixed-Teams von Hand zusammenstellen, falls der Verein anders meldet.
- Vereinsmannschaften: einstellbar, welche Klassen zusammen gewertet werden.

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
- Wappen einbinden, wahlweise von Verein, Kreis, Bezirk und Landesverband (Startseite, Monitor, Drucksachen, Urkunden).

### Regelwerke (07_Neue_Anforderungen Phase B)

Stand je Aufgabe in `docs/fortschritt.md`.

- Erledigt B1: Regelwerk als Begriff im Fachkern (`domain/regelwerk`), der Server fragt alle Regeln über `Regelwerksdefinition`. Bisher nur DSB.
- Erledigt B2: Runden, Bogenklassen und Altersgruppen als Daten. Turnier und Klasse speichern Regelwerk, Runde, Bogenklasse und Altersgruppe als Schlüssel (V19). W1 und W2 arbeiten mit den Schlüsseln.
- Erledigt B3: Wertung und Gleichstand allgemein über die Rundenvorgabe. Zähler nach der Gleichstandsregel des Regelwerks, bis zu drei (V20). Eingabe „Treffer nach Pfeil“ mit Zonentabelle, K.O.-Runde in W6.
- Erledigt B4: World Archery mit 18 m, 72 Pfeilen, 1440 Runde (frei), Feld und 3D. Klassen nach dem Jahr des Geburtstags, Kürzel wie `RU18W`, Pflöcke im Feld und 3D, Finale bis 104 mit Freilosen, Feld- und 3D-Finale über Ziele.
- Erledigt B5: DBSV mit 144er, 720er, 900er, Halle, Feld, Wald, FeWa und 3D. Vorgaben je Durchgang (FeWa), Klasseneröffnung in W3, Finale im Parcours über alle Bogenklassen nach Bogenfaktor, Einspruchsfrist auf der Ergebnisliste, Mannschaften nach Altersstufe.
- Erledigt B6: IFAA nach der DFBV-Sportordnung mit Halle, Flint, Feld, Jagd, Tierbild, 3D Drei-Pfeil, Hunter, Doppelhunter, Field Hunter mixed und International. Alter am ersten Wettkampftag, ältere Klasse wählbar, Entfernungen in Yards, Gleichstand nach Treffern, Mixed Mannschaft mit Multiplikator und Limit für den Meistertitel im Fachkern, Kennzeichen Gaststarter.
- Erledigt B7: W1 fragt zuerst nach dem Regelwerk, dann nach der Runde. Klassen, Finalgrößen, Mannschaftsregel und Sportjahr kommen mit dem Regelwerk vom Server. Höhermeldung nur beim DSB, ältere Klasse bei DBSV und IFAA je Start.

### Weitere Bausteine (aus 04_Offene_Fragen)

- Erledigt (07_Neue_Anforderungen A1): Der Server erzeugt PDF mit OpenPDF, die Schrift Liberation Sans ist eingebettet. Bausteine in `server/pdf` (Kopf, Fußzeile mit Seite x von y, Tabellen, QR-Code als Vektor). Bisher nur die Ergebnisliste (`/api/turnier/{id}/pdf/ERGEBNISLISTE`, Knopf in der Druckansicht).
- Erledigt (07_Neue_Anforderungen A2): Änderungshistorie ab dem ersten Ergebnis mit Prüfsummenkette, Seite „Änderungen“ in W8 mit Filter nach Art und Schütze und als PDF. Beim Drucken der Ergebnisliste fragt Apollon nach dem Aushang, danach brauchen Korrekturen eine Begründung, nach dem Abschluss zusätzlich eine Bestätigung. Beim Löschen eines Turniers bleibt das Protokoll als PDF im Datenordner.
- Änderungen am Schützenstamm werden seit M4 und M23 protokolliert. Offen zu A2: Das Löschen des letzten Eintrags direkt in der Datenbank erkennt die Prüfkette nicht.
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
Lizenztexte, die die Bibliotheken mitbringen, im Ordner `ApollonNeu\lizenzen`.

## Nächste Schritte

1. Test auf einem echten Tablet und mit einer Person ohne Vorwissen (`docs/17_Checkliste_Probelauf.html`).
2. Erster Test im eigenen Verein.
3. Danach Detlev Ahlers einbinden. Mit ihm wird auch die Anbindung an bogenfax.de geklärt (Format und Art).

Alles Weitere steht in `docs/13_Offene_Punkte.md`.
