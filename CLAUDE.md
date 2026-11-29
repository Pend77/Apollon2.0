# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

# Apollon Neu

Ablösung der Access-Anwendung Apollon 11.4 (Auswertung von Bogenturnieren nach DSB-Sportordnung).
Die Originale liegen eine Ebene höher: `../Apollon_11_4.mdb`, `../Benutzeranleitung_Apollon v11_1.pdf`, `../Wettkampf App.html` (früherer HTML-Versuch).

## Ziel

- Läuft vollständig **offline**. Ein Laptop ist Server, Handys und Tablets geben per Browser über das WLAN einer Fritzbox ein. Kein Docker, keine Cloud, kein CDN.
- Bedienung über **Wizards**, auch für Anfänger. Jeder Schritt ist eine Frage mit sinnvollem Vorschlag.
- Ersetzt alle Funktionen von Apollon, auch Monitor, Final-Apollon und Terminals.

## Pflichtlektüre vor Änderungen

| Datei | Inhalt |
|---|---|
| `docs/01_Funktionslandkarte.md` | Jede Apollon-Funktion und ihr neuer Platz |
| `docs/02_Wizards.md` | Die 8 Wizards W1 bis W8 Schritt für Schritt, Export-Wizard |
| `docs/03_Architektur.md` | Betrieb, Module, Technikentscheidungen, Datenmodell |
| `docs/04_Offene_Fragen.md` | Entschiedenes und noch Offenes |
| `docs/05_SpO_Regeln.md` | Verbindliche Regeln der SpO 2027 mit Fundstellen |

## Befehle

Maven Wrapper (Maven 3.9.16) liegt im Wurzelverzeichnis, unter Windows `mvnw.cmd`. Java 21.

```
./mvnw verify                                         # alles bauen und testen
./mvnw -pl apollon-domain test                        # nur Fachkern testen
./mvnw -pl apollon-domain test -Dtest=RanglisteTest   # eine Testklasse
./mvnw -pl apollon-domain test -Dtest=RanglisteTest#voelligGleicheTeilenDenPlatz   # ein Test
./mvnw -pl apollon-server -am test -Dtest=TurnierWizardControllerTest -Dsurefire.failIfNoSpecifiedTests=false
start.cmd                                             # Doppelklick: bauen falls nötig, Server starten, Browser öffnen
start.cmd neu                                         # vorher neu bauen
start.cmd entwicklung                                 # zusätzlich ng serve auf 4200
java -jar apollon-server/target/apollon-neu.jar       # gebautes JAR starten
java -jar apollon-server/target/apollon-neu.jar --apollon.datenverzeichnis=<ordner>   # mit eigener Testdatenbank
```

Nur den Server neu bauen geht nur mit `-am` (`./mvnw -pl apollon-server -am clean package`), sonst fehlt das `apollon-web`-JAR.
Immer mit `clean`: Ändert sich nur die Oberfläche oder der Fachkern, hält das Jar-Plugin `apollon-neu.jar` für aktuell und Spring Boot packt es still nicht neu (das Log sagt trotzdem "Replacing main artifact").
Ein laufender Server sperrt das JAR unter Windows. Vor `./mvnw clean verify` den Server beenden.
Installationspaket: `installer\installer-bauen.cmd` (JDK 21 mit `jpackage` nötig, WiX nicht). Erzeugt mit `jpackage --type app-image` einen Programmordner mit eingebautem Java und packt ihn mit `installer\vorlage\*` (installieren, deinstallieren, LIESMICH) nach `installer\ausgabe\*.zip`. `installieren.cmd` spiegelt nur in leere Ordner oder frühere Installationen. Das installierte Programm öffnet den Browser selbst (`apollon.browser-oeffnen=true`), ein zweiter Start öffnet nur den Browser.
Auf diesem Rechner ist `NoDefaultCurrentDirectoryInExePath=1` gesetzt: In `.cmd`-Skripten andere Skripte immer mit vollem Pfad aufrufen (`call "%~dp0mvnw.cmd"`), sonst findet `cmd` sie nicht.
`java` im PATH ist der Oracle-Starter aus `javapath`, der die echte JVM startet und sofort endet. Wer den Server per PID beenden will, nimmt den Prozess, der Port 8080 belegt.

Frontend in `apollon-web` (Befehle und Aufbau in `apollon-web/README.md`):

```
npm start                    # ng serve auf 4200, /api per Proxy an den Server auf 8080
npm test -- --watch=false    # Vitest einmal
```

Der Server lauscht auf `0.0.0.0:8080`. Die H2-Datenbank liegt in `~/ApollonNeu/daten/apollon` (Eigenschaft `apollon.datenverzeichnis` in `application.yml`).

## Technik und Architektur

- Java 21, Spring Boot 3.3 (Parent im Wurzel-POM), Maven Multi-Modul, H2 im Dateimodus, Flyway
- Angular 22 in `apollon-web` (Standalone, Signals, OnPush, eigenes CSS ohne UI-Bibliothek). Eigenes Maven-Modul: `frontend-maven-plugin` baut nach `apollon-web/target/classes/static`, der Server bindet das JAR ein, Spring Boot liefert `classpath:/static` aus. Reihenfolge im Reactor: domain, web, server.
- H2 läuft mit `WRITE_DELAY=0`. Ohne das gingen bei hartem Abbruch die letzten Eingaben verloren (nachgestellt). Nicht entfernen.
- Später: OpenPDF (PDF), Apache POI (Excel), Jackcess (Import der .mdb), Auslieferung per `jpackage`

Zusammenspiel der Module:

- `apollon-domain` (`de.apollon.domain`) ist reines Java ohne Spring und ohne Persistenz. Die Logik arbeitet auf eigenen Werttypen (`model.Ergebnis`, `wertung.Wertungseintrag` usw.) und statischen Berechnungen wie `Rangliste.berechne(Wertungsschema, eintraege)`. Pakete nach Fachgebiet: `ablauf`, `klassen`, `wertung`, `mannschaft`, `finale`, `planung`, `export`. `ablauf.Ablaufleiste` entscheidet Ampeln, ausgeblendete Stationen und den nächsten Schritt, jeder Wizard meldet dafür seinen `Fortschritt` in `server/ablauf/FortschrittService`. Tests liegen alle flach in `de.apollon.domain` je Fachgebiet.
- `apollon-server` (`de.apollon.server`) übersetzt zwischen JPA-Entities und dem Fachkern und stellt REST bereit (`api/`). Pakete je Wizard mit Service und Entities: `turnier` (W1), `stamm` und `teilnehmer` (W2), `planung` (W3), `druck` (W4), `ergebnis` (W5), `gleichstand` (W6), `finale` (W7), `abschluss` (W8). `ergebnis/Auswertung` ist die gemeinsame Quelle für Stände und Ranglisten (vollständig = alle Distanzen des Teilnehmers erfasst, Schüler C schießen weniger). Controller unter `/api/...`, je Wizard ein eigener Controller (z. B. `/api/wizard/turnier`). Fehler laufen zentral über `Fehlerbehandlung` und kommen als `ProblemDetail` mit deutschem `detail` zurück, nie mit Java-Meldungen. Texte für Pflichtfelder stehen als Frage im `message` der Validierungs-Annotation.
- Server-Tests sind `@SpringBootTest` mit MockMvc und überschreiben `spring.datasource.url` auf H2 im Speicher. So läuft auch dort das echte Flyway-Schema. `TestTurnier` baut ein Turnier über die echte API bis zum Turniertag auf. Antworten mit `getContentAsString(UTF_8)` lesen, sonst werden Umlaute falsch.
- Gleichzeitige Eingabe: `Ergebnis` und `Finalmatch` haben `@Version`, der Client schickt die gelesene Version mit. Konflikte werden zu 409 mit verständlichem Text.
- `web/SpaWeiterleitung` leitet die Angular-Routen (`/eingabe`, `/turnier/**`, `/monitor/**`, `/druck/**`) auf `index.html`. `/eingabe`, `/monitor` und `/druck` zeigen keine Kopfleiste.
- Drucksachen (W4, W8) sind Angular-Seiten unter `/druck/:id/:dokument` mit Druck-CSS. PDF entsteht über den Druckdialog des Browsers. Neue Angular-Hauptrouten müssen dort und in `app.routes.ts` ergänzt werden.
- Wizards im Frontend: Die Oberfläche sammelt alle Schritte in einem Entwurf (reine Funktionen in `entwurf.ts`, im localStorage gemerkt) und speichert erst im letzten Schritt mit einem POST. Vorschläge (Klassen, Mannschaftsregel, Finalgrößen) holt sie vom Server, damit keine Fachregel in Angular steht.
- Schema nur über Flyway (`db/migration/V<n>__name.sql`). Hibernate steht auf `ddl-auto: validate`, jede Entity-Änderung braucht also eine neue Migration. Bestehende Migrationen nie ändern.
- Monitor und Eingabe-Übersicht aktualisieren sich per Abfrage alle 10 bis 15 Sekunden. Server-Sent Events sind laut Architektur geplant.
- Neue Fremdbibliotheken (npm oder Maven) nur nach Rückfrage. OpenPDF wartet auf Freigabe (docs/04_Offene_Fragen.md 16). Der QR-Code ist selbst gebaut (Punkt 17).

## Stand

Alle acht Wizards sind gebaut und im Browser durchgeklickt. Annahmen und Lücken stehen in `docs/04_Offene_Fragen.md` ab Punkt 10.

| Modul | Stand |
|---|---|
| `apollon-domain` | Fachkern, 83 Tests. Regeln der SpO stehen nur hier. Eigener QR-Kodierer in `util/QrCode`. |
| `apollon-server` | Flyway V1 bis V9, alle Wizard-APIs, Zettelkontrolle, Monitor, CSV-Export, Vollsicherung, Löschen, `/api/qr.svg`. 42 Tests. |
| `apollon-web` | Startseite, Ablaufleiste, W1 bis W8, Helfer-Eingabe, Monitor, Druckansichten. 19 Tests. |

**Begriffe (wichtig, Code und Oberfläche weichen ab):**

| In der Oberfläche | Im Code und in der Datenbank | Bedeutung |
|---|---|---|
| Startgruppe | `durchgang`, `durchgaenge`, Tabelle `durchgang`, `Teilnehmer.durchgang` | Gruppe, die gemeinsam schießt, z. B. Freitag 18 Uhr |
| Durchgang | `distanz`, `distanzen`, `Ergebnis.distanz` | Teil einer Startgruppe, z. B. 30 Pfeile vor der Pause |

Neue Texte in der Oberfläche und in Fehlermeldungen immer mit den Begriffen der linken Spalte schreiben.

Fachliche Eckpunkte aus Rückmeldungen des Anwenders:
- Auch bei elektronischer Erfassung wird der Kontroll-Zettel am Laptop erfasst (`ergebnis/ZettelService`, Seite `/turnier/:id/zettel`). Erst blind abtippen, dann vergleichen. Bei Abweichung entscheidet das Büro (Zettel gilt oder Tablet gilt), protokolliert. Station 5 ist erst grün, wenn alle Zettel stimmen.
- Abgeschlossene Turniere lassen sich löschen (`abschluss/TurnierLoeschService`, feste Reihenfolge per SQL). Schützenstamm und Vereine bleiben.
- Ein Schütze darf mehrfach starten (anderer Bogen, anderer Durchgang). Dublette heißt nur: dieselbe Person in derselben Klasse.
- Meisterschaften verteilen Klassen auf Durchgänge an verschiedenen Tagen (`klasse.durchgang`, `durchgang.datum`). Teilnehmer folgen dem Durchgang ihrer Klasse.
- Schießzettel: ein A4-Blatt je Scheibe und Distanz mit allen Positionen. Papier = 2 Blätter (Schreiber AB und CD), elektronisch = 1 Blatt zur Kontrolle.
- Elektronische Erfassung ist Pfeil für Pfeil (`ergebnis.pfeile`). Ringe und Zähler rechnet `wertung.Pfeilwertung` im Fachkern, die Summen im Tablet sind nur Anzeige. Eine Distanz ist erst vollständig, wenn alle Pfeile da sind (`Auswertung.Stand.unfertig`), vorher ist es ein Zwischenstand für die Live-Ergebnisse. "Nur Summen" bleibt als Ausweichweg.
- Auflage je Teilnehmer (`teilnehmer.auflage`, null = Vorgabe der Klasse). Welche wählbar sind, entscheidet `Wettkampfvorgabe.wahl` (Halle Recurve und Compound: 40er oder Spot). `teilnehmer/Auflagen` liefert die tatsächliche Auflage, die `Einheit` enthält sie, damit 40er und Spot nie auf einer Scheibe landen. Wechselt die Auflage, verliert der Teilnehmer seinen Startplatz.
- Drucksachen `AUFLAGENPLAN` (für die Helfer: welche Auflage auf welche Scheibe) und `QRCODES` (je Scheibe ein Link auf `/eingabe/:id/:startgruppe/:scheibe`, Adresse wählt W4 aus `/api/system/adressen`).
- Freiluft-Zettel und Pfeil-Eingabe zeigen höchstens 3 Pfeile je Reihe, eine Passe mit 6 Pfeilen hat 2 Reihen und ein gemeinsames Σ- und Ges.-Feld (rowspan).
- Nach jedem Durchgang wird eine Ergebnisliste ausgehängt (`/druck/:id/ERGEBNISLISTE?durchgang=n`), live gibt es `/monitor/:id`.

## Regeln für die Arbeit

- Fachregeln (Wertung, Gleichstand, Klassen, Finale, Mannschaften) gehören in `apollon-domain`, nie in Controller oder Angular.
- Jede Fachregel bekommt einen Test und im Kommentar die SpO-Fundstelle.
- Bezeichner, Texte und Kommentare auf Deutsch. Oberflächentexte als Fragen formulieren, ohne Fachjargon.
- Keine Gedankenstriche und keine Semikolons in Oberflächentexten und Doku.
- Alle Schriften, Icons und Bibliotheken lokal einbinden, nichts aus dem Internet laden.
- Nichts ohne Rückfrage löschen. Ergebniskorrekturen werden protokolliert.

## Nächste Schritte

1. Mit einer Person testen, die noch nie ein Turnier ausgewertet hat, und auf einem echten Tablet.
2. W1 nachträglich ändern können (Station 1 zeigt bisher nur die Einstellungen). Logo in Schritt 2.
3. Fehlende Teile: Mannschafts- und Mixed-Finale, Export-Wizard mit eigenen Spalten, Rekorde, Landesverbände und LV-Abrechnung, Ländervergleich, Import der .mdb.
