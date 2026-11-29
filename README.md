# Apollon Neu

Ablösung der Access-Anwendung Apollon 11.4 (Auswertung von Bogenturnieren) durch eine
Offline-Anwendung mit Spring Boot und Angular. Bedienung über Wizards, auch für Anfänger.

## Inhalt

| Ordner | Inhalt | Stand |
|---|---|---|
| `docs/01_Funktionslandkarte.md` | Jede Apollon-Funktion mit ihrem neuen Platz | Entwurf |
| `docs/02_Wizards.md` | Die 8 Wizards Schritt für Schritt | Entwurf zur Diskussion |
| `docs/03_Architektur.md` | Betriebsbild, Module, Technikentscheidungen, Datenmodell | Entwurf |
| `docs/04_Offene_Fragen.md` | Entschiedenes und noch Offenes | bitte beantworten |
| `docs/05_SpO_Regeln.md` | Alle für Apollon relevanten Regeln der SpO 2027 mit Fundstellen | Referenz |
| `apollon-domain/` | Fachkern ohne Framework: Klassen, Plausibilität, Rangliste nach SpO-Gleichstandsregeln, Stechen, Los per Zufall für die Setzliste, Mannschaften, Finalmatches und Finaltabelle nach SpO-Anhang, Entfernung und Auflage je Klasse, Scheibenplan, Umgruppieren Feld, CSV-Export nach Vorlage | kompiliert, 44 Tests grün |
| `apollon-server/` | Spring Boot Gerüst: H2-Datei-DB, Flyway-Grundschema, Wizard-1-API, Plausibilitäts-API | **ungeprüft**, siehe unten |
| `apollon-web/` | Angular, geplante Struktur | noch kein Code |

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

## Wichtiger Hinweis zum Stand

Der Fachkern wurde mit `javac` (Java 21) kompiliert und alle Tests liefen erfolgreich.
Für `apollon-server` stand in der Erstellungsumgebung kein Maven-Central-Zugriff zur Verfügung.
Der Code ist daher **nicht kompiliert**. Beim ersten `mvn verify` in IntelliJ bitte mit Kleinkorrekturen rechnen.

## Todo

### Sicherheit: Turnierleitung nur am Laptop

Bisher kann jedes Gerät im WLAN alles aufrufen, auch die Wizards. Ziel:

- Die Turnierleitung (Startseite, alle Wizards unter `/turnier/**`, Drucksachen unter `/druck/**`, Sicherung, Löschen und alle zugehörigen APIs) ist nur vom Laptop selbst erreichbar (`localhost` bzw. `127.0.0.1`).
- Aus dem WLAN erreichbar sind nur:
  - der Monitor (`/monitor/**` und die Monitor-API, nur lesend)
  - die Pfeileingabe der Helfer (`/eingabe/**` und die Eingabe-API, nur Ergebnisse der eigenen Scheibe)
  - die statischen Dateien der Oberfläche (`index.html`, JS, CSS, Schriften)
- Umsetzung serverseitig prüfen (Filter auf die Absenderadresse), nicht nur in Angular ausblenden.
- Ein Aufruf der Turnierleitung von einem Tablet bekommt eine verständliche Seite statt eines Fehlers.
- Tests: Anfrage mit fremder Absenderadresse auf eine Wizard-API wird abgewiesen, Monitor und Eingabe funktionieren weiter.

### Fehlerbehebung und Design

- Diverse Fehler beheben, die beim Durchklicken auffallen.
- Design überarbeiten: einheitliche Abstände, Schriftgrößen und Knöpfe in allen Wizards, Darstellung auf Tablet und Handy, Druckansichten.

## Nächste Schritte (Vorschlag)

1. Offene Fragen klären, vor allem Frage 1 (nur Tablet ohne Laptop?).
2. Wizard-Abläufe mit einer Person testen, die noch nie ein Turnier ausgewertet hat. Dafür als Erstes einen klickbaren Prototyp von W1 und W5 bauen.
3. Stammdaten aus `Apollon_11_4.mdb` per Jackcess auslesen (Klassen, Rekorde, Verbände, Namentabelle).
4. Angular-Projekt anlegen und W1 umsetzen.
