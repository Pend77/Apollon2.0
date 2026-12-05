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
| `docs/07_Neue_Anforderungen.md` | Neue Anforderungen vom 04.12.2026 als Aufgaben in Phasen A bis J, mit offenen Entscheidungen |
| `docs/08_Regelwerke.md` | Regeln von World Archery, DBSV und IFAA (DFBV) mit Fundstellen, Grundlage für Phase B |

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
- OpenPDF 3 (Paket `org.openpdf.text`, nicht mehr `com.lowagie`) mit `openpdf-fonts-extra` für die eingebettete Schrift Liberation Sans
- Später: Apache POI (Excel), Jackcess (Import der .mdb). Auslieferung per `jpackage`

Zusammenspiel der Module:

- `apollon-domain` (`de.apollon.domain`) ist reines Java ohne Spring und ohne Persistenz. Die Logik arbeitet auf eigenen Werttypen (`model.Ergebnis`, `wertung.Wertungseintrag` usw.) und statischen Berechnungen wie `Rangliste.berechne(Wertungsschema, eintraege)`. Pakete nach Fachgebiet: `ablauf`, `klassen`, `wertung`, `mannschaft`, `finale`, `planung`, `export`. `ablauf.Ablaufleiste` entscheidet Ampeln, ausgeblendete Stationen und den nächsten Schritt, jeder Wizard meldet dafür seinen `Fortschritt` in `server/ablauf/FortschrittService`. Tests liegen alle flach in `de.apollon.domain` je Fachgebiet.
- `apollon-server` (`de.apollon.server`) übersetzt zwischen JPA-Entities und dem Fachkern und stellt REST bereit (`api/`). Pakete je Wizard mit Service und Entities: `turnier` (W1), `stamm` und `teilnehmer` (W2), `planung` (W3), `druck` (W4), `ergebnis` (W5), `gleichstand` (W6), `finale` (W7), `abschluss` (W8). `ergebnis/Auswertung` ist die gemeinsame Quelle für Stände und Ranglisten (vollständig = alle Distanzen des Teilnehmers erfasst, Schüler C schießen weniger). Controller unter `/api/...`, je Wizard ein eigener Controller (z. B. `/api/wizard/turnier`). Fehler laufen zentral über `Fehlerbehandlung` und kommen als `ProblemDetail` mit deutschem `detail` zurück, nie mit Java-Meldungen. Texte für Pflichtfelder stehen als Frage im `message` der Validierungs-Annotation.
- Server-Tests sind `@SpringBootTest` mit MockMvc und überschreiben `spring.datasource.url` auf H2 im Speicher. So läuft auch dort das echte Flyway-Schema. `TestTurnier` baut ein Turnier über die echte API bis zum Turniertag auf. Antworten mit `getContentAsString(UTF_8)` lesen, sonst werden Umlaute falsch.
- Gleichzeitige Eingabe: `Ergebnis` und `Finalmatch` haben `@Version`, der Client schickt die gelesene Version mit. Konflikte werden zu 409 mit verständlichem Text.
- Zugriffsschutz (`web/Zugriffsschutz`): Alles unter `/api/` ist nur vom Laptop erreichbar (Loopback oder eine eigene Adresse des Rechners, `Zugriffsschutz.laptop`). Tablets und Handys dürfen nur, was in der Liste `WLAN` steht: Turnierliste, Eingabe einer Scheibe, Prüfen, Monitor lesen, `/api/system/zugriff`. Wer für Tablets einen neuen Endpunkt braucht, trägt ihn dort ein. Angular schützt die Seiten der Turnierleitung mit dem Guard `zugriff/nurLaptop`. MockMvc-Tests laufen als 127.0.0.1, ein Tablet simuliert `setRemoteAddr`.
- `web/SpaWeiterleitung` leitet die Angular-Routen (`/eingabe`, `/turnier/**`, `/monitor/**`, `/druck/**`, `/nur-laptop`) auf `index.html`. `/eingabe`, `/monitor` und `/druck` zeigen keine Kopfleiste.
- Designsystem (Aufgabe A3, Entwurf): `apollon-web/src/design.css` mit Token und Bausteinen, alles unter der Klasse `.ds`, damit die alten Seiten mit `styles.css` unberührt bleiben. Angular-Bausteine in `src/app/design` (`ds-segment`, `ds-schalter`, `ds-ring`, `ds-blatt`), Icons als eigene SVG-Dateien in `public/icons`, eingefärbt per CSS-Maske (`ds-icon i-<name>`). Seitenleiste oder Tab-Leiste per Container-Abfrage auf `.ds-app`. Kontrasttabelle in `apollon-web/README.md`, neue Farben dort nachrechnen. Die Entwurfsseite `/entwurf` (lazy geladen, ohne Kopfleiste) fällt nach der Umstellung weg.
- Drucksachen (W4, W8) sind Angular-Seiten unter `/druck/:id/:dokument` mit Druck-CSS. PDF entsteht über den Druckdialog des Browsers. Neue Angular-Hauptrouten müssen dort und in `app.routes.ts` ergänzt werden.
- PDF aus dem Server (Aufgabe A1): `GET /api/turnier/{id}/pdf/{dokument}` (`api/PdfController`), bisher nur `ERGEBNISLISTE` (mit `?durchgang=n`), andere Dokumente geben 400. Bausteine in `server/pdf`: `PdfDokument.erzeuge(Kopf, inhalt)` setzt A4 mit Kopf (Titel, Untertitel, optional Logo) und Fußzeile "Seite x von y, Stand". Es setzt zweimal, damit die Gesamtseitenzahl als echter Text im PDF steht. `PdfTabelle` wiederholt Titel und Spaltenköpfe auf jeder Seite, `PdfQr` zeichnet `util/QrCode` als Vektor, `PdfSchrift` bettet Liberation Sans ein (Umlaute). Inhalte je Dokument als eigener Service, z. B. `abschluss/ErgebnislistePdf`, die Daten kommen aus denselben Services wie die Druckansicht. Tests lesen den Text mit `PdfTextExtractor` zurück. Die Druckansicht der Ergebnisliste hat einen Knopf "Als PDF-Datei öffnen". Weitere Dokumente: `AENDERUNGEN` (quer, mit `?art=` und `?person=`) und `FINALZETTEL` (07 D2, `finale/FinalzettelPdf`, mit `?klasse=`, `wettbewerb=`, `runde=` und `papier=`, ein Blatt je Match, Aufbau aus `finale.Finalzettel`, Knöpfe in W7). Blätter mit eigenem Kopf je Seite setzt `PdfDokument.erzeugeBlaetter`. `PdfDokument.erzeuge(kopf, true, inhalt)` setzt A4 quer.
- Änderungshistorie (Aufgabe A2, Paket `server/protokoll`, Fachregeln in `domain/protokoll`): Tabelle `aenderung` (V16) ohne Fremdschlüssel, jeder Eintrag trägt eine SHA-256-Prüfsumme über seine Felder und die des Vorgängers (`Pruefkette`). `GET /api/turnier/{id}/aenderungen` liefert Einträge und Prüfung, es gibt bewusst keinen Weg zum Ändern oder Löschen. Die Dienste rufen `AenderungService.protokolliere(...)` selbst auf, keine JPA-Listener und kein Envers. Für Teilnehmer, Startplätze und Mannschaften vergleicht `bild(turnierId)` vorher und `vergleiche(t, vorher)` nachher, wer neue Felder protokollieren will, ergänzt sie dort. Protokolliert wird erst ab dem ersten Ergebnis. Begründung und Bestätigung kommen als Header `X-Apollon-Grund` (URL-kodiert) und `X-Apollon-Bestaetigt`, `Aenderungskontext` (Filter) legt sie mit Adresse und Rolle des Geräts in ein ThreadLocal. Fehlt die Begründung, antwortet der Server mit 428 und `begruendung` (`BEGRUENDUNG` oder `BESTAETIGUNG`). Der Interceptor `wizard/shared/begruendung.ts` fragt dann im Dialog und schickt die Anfrage noch einmal, keine Seite braucht dafür eigenen Code. `ergebnis_protokoll` bleibt, alte Einträge hat V17 (Java-Migration) übernommen. V18 ist `regelwerk` (07 B1 nannte V17).
- Regelwerke (07 Phase B): `Turnier.regelwerk` (V18, DSB, WA, DBSV, IFAA). Alle Regeln fragt der Server über `Regelwerksdefinition` (`domain/regelwerk`), Zugang über `Turnier.regeln()`, `Turnier.runde()`, `Turnier.gleichstand()` und `Klasse.kennung()`. Klassen heißen dort regelwerksneutral `Klassenkennung(bogenklasse, altersgruppe, geschlecht)`, beim DSB sind die Schlüssel die Namen der Enums `Bogenart` und `Altersklasse`. `DsbRegelwerk` ruft die vorhandenen DSB-Klassen auf (`Klassenermittlung`, `KlassenKatalog`, `Wettkampfvorgabe`, `Rundenvorgabe`, `Finaltabelle`, `Teamfinale`). Ranglisten, Mannschaften und Mixed vergleichen über `Ergebnisvergleich` (umgesetzt von `Wertungsschema` und `Gleichstandsregel`). Seit B2 (V19) speichern `turnier.runde` und `klasse.regelwerk`, `runde`, `bogenklasse`, `altersgruppe` Schlüssel des Regelwerks. `klasse.bogenart` und `altersklasse` sind nur beim DSB gefüllt und veraltet, `turnier.typ` ist die Grundform der Runde (`Runde.grundform`). Die API nimmt Schlüssel (`bogenklasse`, `altersgruppe`, W2 `bogen`), die alten Feldnamen `bogenart` und `altersklasse` gehen weiter. `Schuetze.bogenart` ist ein Schlüssel als Text. Import erkennt Bögen über `Regelwerksdefinition.bogenklasseAusText`. Höhermeldung bleibt beim DSB-Enum `Altersklasse`. Neue Regeln nie mehr an `Turniertyp`, `Bogenart` oder `Altersklasse` hängen. Seit B3 trägt `Rundenvorgabe` die `Gleichstandsregel`, die `Eingabeart` (`PFEILWERTE` oder `TREFFER_NACH_PFEIL` mit `Zonenwertung` je Distanz) und die erlaubten Werte. Zähler füllt `Gleichstandsregel.zaehle` je Distanz, bis zu drei (`ergebnis.zaehler3`, V20). Die Oberfläche liest Namen und Zahl der Zähler aus `zaehlerFelder` und prüft Summen über `POST /eingabe/pruefen`. Ein Pfeilwert ist die Zahl am Anfang (`10X` = 10, `X` = 10, `M` = 0). K.O.-Runde (IFAA) ist `Gleichstandsfall.Art.KO_RUNDE`, das Ergebnis steht in den Stechwerten. Seit B4 gibt es `WaRegelwerk` (`regelwerk/wa`). Finalgrößen kommen aus dem Regelwerk (`Turnier.finalgroessen()`, `pruefeFinalgroesse`), `Finaltabelle` und `Finalbaum` kennen Felder mit Freilosen (WA 24 im Baum für 32, 104 im Baum für 128). Feld und 3D bei WA schießen das Finale über Ziele (`Matchformat.PARCOURS_*`, in den Finalrunden 4 statt 6). Pflöcke über `Regelwerksdefinition.pflock`, gleicher Pflock heißt gleiche Gruppe. Höhermeldung gilt nur beim DSB. Seit B5 gibt es `DbsvRegelwerk` (`regelwerk/dbsv`). `Rundenvorgabe.jeDistanz` und `distanz(n)` geben Vorgaben je Durchgang (FeWa: Feldziele, dann Waldziele), Server und Eingabe fragen immer `distanz(n)`. Klasseneröffnung (V21, `KlasseneroeffnungService`, W3 Schritt 1) nur bei Meisterschaften. Im DBSV-Parcours gibt es kein Finale je Klasse, sondern `Wettbewerb.GESAMT` über alle Bogenklassen (`Turnier.gesamtfinale()`, `ergebnis/Gesamtfinale`, Anker ist die erste Klasse). Wer eine Mannschaft bilden darf, sagt `Regelwerksdefinition.mannschaftsgruppe`. Die Einspruchsfrist (`einspruchsfrist()`) steht ab dem ersten Aushang auf der Ergebnisliste. Seit B6 gibt es `IfaaRegelwerk` (`regelwerk/ifaa`), alle vier Regelwerke sind verfügbar. Alter am ersten Wettkampftag (`IfaaRegelwerk.alter`), Entfernungen in Yards (`Runde.einheit`, Scheibenplan und Druckdaten liefern `entfernungEinheit`, nie „m“ fest in die Oberfläche schreiben). Mixed Mannschaft (`IfaaMixedmannschaft`) und Limit für den Meistertitel (`IfaaMeistertitel`) stehen nur im Fachkern. `teilnehmer.gaststarter` (V22). Seit B7 fragt W1 zuerst nach Regelwerk und Runde (`/api/wizard/turnier/regelwerke`, `/typen?regelwerk=`). Alle Vorschläge von W1 nehmen `regelwerk` und `runde` als Parameter, ohne Angabe gilt der DSB wie bisher. Ohne Mannschaftsregel gilt die des Regelwerks. Die Wahl einer älteren Klasse (DBSV, IFAA) ist die Klasse des Teilnehmers in diesem Turnier. Fortschritt in `docs/fortschritt.md`.
- Wizards im Frontend: Die Oberfläche sammelt alle Schritte in einem Entwurf (reine Funktionen in `entwurf.ts`, im localStorage gemerkt) und speichert erst im letzten Schritt mit einem POST. Vorschläge (Klassen, Mannschaftsregel, Finalgrößen) holt sie vom Server, damit keine Fachregel in Angular steht.
- Schema nur über Flyway (`db/migration/V<n>__name.sql`). Ausnahme: Java-Migration unter `apollon-server/src/main/java/db/migration/`, nur wenn SQL nicht reicht (Beispiel V14, Unique-Schlüssel ohne festen Namen). Die Nummern laufen über SQL und Java gemeinsam. Hibernate steht auf `ddl-auto: validate`, jede Entity-Änderung braucht also eine neue Migration. Bestehende Migrationen nie ändern.
- Monitor (07 Phase C, Paket `server/monitor`, `domain/monitor`): `MonitorService` baut die Anzeige, `MonitorStrom` schickt sie per Server-Sent Events (`GET /monitor/strom`, alle 2 s neu gerechnet, nur bei Änderung geschickt, spätestens alle 30 s). Die Seite fragt selbst alle 10 s ab, wenn 35 s nichts kam. `Monitoransicht.ermittle` wählt Vorlauf, Ergebnisse oder Finale, das Büro legt Ansicht, Meldung, Laufgeschwindigkeit und Ankündigung der nächsten Startgruppe in Station 5 fest (`turnier.monitor_*`, V23, `/monitor/einstellung`). Countdown und Uhrzeit rechnen mit der Serverzeit (`monitor/zeit.ts`), nie mit der Uhr des Fernsehers. Die Startzeit je Startgruppe ist `durchgang.startzeit`, W3 ändert sie. Positionswechsel (C2): `Platzverlauf` im Fachkern, verglichen wird mit dem Stand nach n minus 1 Passen, wenn alle Begonnenen der Startgruppe n Passen fertig haben (`Auswertung.nachPassen`). Bei „Nur Summen“ hält `MonitorService` die vorige abweichende Platzliste im Speicher. Laufen (C3): `monitor/lauf.ts`, nur `.monitor-lauf` läuft, Position aus dem eigenen Laufstand, nie aus `scrollTop` zurücklesen. Laufleiste (C4): `FinaleService.laufendeRunden`, Texte in `domain/monitor/Laufleiste`, Rundennamen `Finalbaum.medaillenname`. `finalmatch.begonnen_am` und `entschieden_am` (V24) setzt `Finalmatch` selbst. Flaggen (C5): `model.Nationen` (IOC zu ISO), `schuetze.nation` und `turnier.international` (V25). Das Land geht nur über `Turnier.nation(schuetze)` hinaus, das bei nationalen Turnieren null liefert. SVG-Dateien in `apollon-web/public/flaggen` (flag-icons, Lizenz daneben), Anzeige mit `shared/flagge.ts`. Im PDF zeichnet `pdf/PdfFlagge` nur Flaggen aus Streifen, Kreuz oder Scheibe, sonst steht das Kürzel allein. Die Eingabe-Übersicht fragt weiter alle 10 bis 15 Sekunden ab.
- Neue Fremdbibliotheken (npm oder Maven) nur nach Rückfrage. OpenPDF und `openpdf-fonts-extra` sind freigegeben (docs/04_Offene_Fragen.md 16) und eingebunden. Apache POI (Nr. 27) und die SVG-Dateien von `flag-icons` (Nr. 26) sind am 04.12.2026 freigegeben. Der QR-Code ist selbst gebaut und mit einem echten Handy getestet (Punkt 17).

## Stand

Alle acht Wizards sind gebaut und im Browser durchgeklickt. Alle offenen Fragen sind am 03.12.2026 mit dem Anwender entschieden, Entscheidungen und daraus folgende Aufgaben stehen in `docs/04_Offene_Fragen.md`.

| Modul | Stand |
|---|---|
| `apollon-domain` | Fachkern, 198 Tests. Regelwerke in `regelwerk` (DSB, WA, DBSV und IFAA). Regeln der SpO stehen nur hier. Eigener QR-Kodierer in `util/QrCode`. Begründungspflicht und Prüfkette in `protokoll`. Ansicht des Monitors in `monitor`. Status, Zettelregel und Aushangfrist der Papierzettel in `zettel`. |
| `apollon-server` | Flyway V1 bis V27 (V14, V17 und V27 als Java-Migration, V14 weil H2 den alten Unique-Schlüssel von `finalmatch` ohne festen Namen anlegt, V17 übernimmt das alte Ergebnisprotokoll mit Prüfsummen), alle Wizard-APIs, Zettelkontrolle, Monitor, CSV-Export, Vollsicherung, Löschen, `/api/qr.svg`, Ergebnisliste und Änderungsprotokoll als PDF (`server/pdf`), Änderungshistorie (`server/protokoll`), Monitor mit Server-Sent Events (`server/monitor`), Landesflaggen, Zugriffsschutz, Papierzettel als führendes Ergebnis mit Aushangfrist, Finalzettel als PDF. 119 Tests. |
| `apollon-web` | Startseite, Ablaufleiste, W1 bis W8, Helfer-Eingabe, Monitor, Druckansichten, Seite Änderungen, Begründungsdialog, Monitor mit Vorlauf, Countdown, Positionswechsel, ruhigem Laufen und Laufleiste, Landesflaggen, Hinweisseite für Tablets. Entwurf des Designsystems unter `/entwurf`. 50 Tests. |

**Begriffe (wichtig, Code und Oberfläche weichen ab):**

| In der Oberfläche | Im Code und in der Datenbank | Bedeutung |
|---|---|---|
| Startgruppe | `durchgang`, `durchgaenge`, Tabelle `durchgang`, `Teilnehmer.durchgang` | Gruppe, die gemeinsam schießt, z. B. Freitag 18 Uhr |
| Durchgang | `distanz`, `distanzen`, `Ergebnis.distanz` | Teil einer Startgruppe, z. B. 30 Pfeile vor der Pause |

Neue Texte in der Oberfläche und in Fehlermeldungen immer mit den Begriffen der linken Spalte schreiben.

Fachliche Eckpunkte aus Rückmeldungen des Anwenders:
- Der Papierzettel ist führend (07 D1, 04 Nr. 37 bis 40). Auch bei elektronischer Erfassung wird er am Laptop erfasst (`ergebnis/ZettelService`, Seite `/turnier/:id/zettel`), erst blind abtippen, dann vergleichen. Bei Abweichung gilt immer der Zettel (`Zettelregel`: DSB Halle und Freiluft Summe der Pfeilwerte, sonst die niedrigere Summe), das Tablet bleibt in `ergebnis.tablet_*` gemerkt. Amtlich erst mit beiden Unterschriften (`zettel.Ergebnisstatus`), ohne sie kann das Büro nur „beanstandet“ setzen, das Ergebnis zählt dann nicht (`Auswertung.Stand.beanstandet`). Nach dem Erfassen ändert nur noch das Büro am Laptop. Stechen, Los und Finale erstellen sind gesperrt, bis alles amtlich ist, die amtliche Liste aushängt (`aushang.amtlich`) und die Frist abgelaufen ist (`ergebnis/Freigabe`, `zettel.Aushangfrist`, `Turnier.aushangfrist()`, Vorgabe aus `Regelwerksdefinition.aushangfrist`, änderbar in W6). Zwischen Finalrunden keine Frist. Station 5 ist erst grün, wenn alles amtlich ist. Server-Tests rufen dafür `TestTurnier.amtlich()` auf. Begründung nach Aushang bei Stechen, Los, Finale und Mannschaften nur, wenn nach ihrer letzten Änderung ausgehängt wurde (`Begruendungspflicht.ausgehaengt`).
- Abgeschlossene Turniere lassen sich löschen (`abschluss/TurnierLoeschService`, feste Reihenfolge per SQL). Schützenstamm und Vereine bleiben.
- Ein Schütze darf mehrfach starten (anderer Bogen, anderer Durchgang). Dublette heißt nur: dieselbe Person in derselben Klasse.
- Meisterschaften verteilen Klassen auf Durchgänge an verschiedenen Tagen (`klasse.durchgang`, `durchgang.datum`). Teilnehmer folgen dem Durchgang ihrer Klasse.
- Schießzettel: ein A4-Blatt je Scheibe und Distanz mit allen Positionen. Papier = 2 Blätter (Schreiber AB und CD), elektronisch = 1 Blatt zur Kontrolle.
- Elektronische Erfassung ist Pfeil für Pfeil (`ergebnis.pfeile`). Ringe und Zähler rechnet `wertung.Pfeilwertung` im Fachkern, die Summen im Tablet sind nur Anzeige. Eine Distanz ist erst vollständig, wenn alle Pfeile da sind (`Auswertung.Stand.unfertig`), vorher ist es ein Zwischenstand für die Live-Ergebnisse. "Nur Summen" bleibt als Ausweichweg.
- Auflage je Teilnehmer (`teilnehmer.auflage`, null = Vorgabe der Klasse). Welche wählbar sind, entscheidet `Wettkampfvorgabe.wahl` (Halle Recurve: 40er oder Spot, Jugend und Senioren 40er oder Las Vegas. Compound immer Spot. Langbogen 40, 60 oder 80 cm). `teilnehmer/Auflagen` liefert die tatsächliche Auflage, die `Einheit` enthält sie, damit 40er und Spot nie auf einer Scheibe landen. Wechselt die Auflage, verliert der Teilnehmer seinen Startplatz.
- Drucksachen `AUFLAGENPLAN` (für die Helfer: welche Auflage auf welche Scheibe) und `QRCODES` (je Scheibe ein Link auf `/eingabe/:id/:startgruppe/:scheibe`, Adresse wählt W4 aus `/api/system/adressen`).
- Freiluft-Zettel und Pfeil-Eingabe zeigen höchstens 3 Pfeile je Reihe, eine Passe mit 6 Pfeilen hat 2 Reihen, jede mit eigenem Σ- und Ges.-Feld.
- Finalgröße: W1 legt nur die Obergrenze fest (`klasse.final_einzel`, Vorschlag 32 = "so vielen wie passen"). Die tatsächliche Größe rechnet `Finaltabelle.effektiv` nach Teilnehmerzahl, das Büro ändert sie in W6 (`klasse.final_festgelegt`). Bei 2 oder 3 Schützen fragt W6. Stechen und Setzliste richten sich nach der tatsächlichen Größe.
- Verlierer einer Finalrunde werden in der Ergebnisliste nach Quali-Setzposition sortiert (`Endplatzierung`).
- Pfeile je Distanz, Pfeile je Passe und erlaubte Pfeilwerte gelten je Teilnehmer und Auflage (`planung.Rundenvorgabe`, im Server `Auflagen.rundenvorgabe`). Spot und Las Vegas 10 bis 6, Feld 36 und 3D 24 Pfeile je Distanz. Nie mehr am Turniertyp allein ablesen.
- Stechen entscheidet nur, wer weiterkommt. W6 fragt "Wer kommt weiter? (n Plätze frei)", Stechwert 2 = weiter, 1 = ausgeschieden (`Gleichstandspruefung.stechenWerte`). Danach gelten wieder die Zähler.
- Stechen und Los merken sich die Summe, für die sie galten (`teilnehmer.gleichstand_*`). Wird ein Ergebnis danach korrigiert, gelten sie für die ganze Klasse nicht mehr (`Auswertung.gleichstandUeberholt`) und W6 zeigt einen Hinweis. Nach Finalbeginn bleibt alles, es gibt nur eine Warnung.
- Freie Mannschaftsregel: gewertet werden min(3, Größe) Ergebnisse, die Mannschaft platzt erst, wenn weniger da sind. Nach SpO platzt sie bei jedem fehlenden Ergebnis.
- Sportjahr = Kalenderjahr (SpO 0.1.5). `turnier.folgendes_sportjahr` schaltet auf die Klassen des nächsten Jahres. Erlaubt und vorgeschlagen nur unterhalb der Landesmeisterschaft von Oktober bis Dezember (`turnier.ebene`, `model.Ebene`, bei Meisterschaft Pflicht, ältere Meisterschaften NULL). Höhermeldung je Schütze und Sportjahr (`hoehermeldung`, Sparte Bogen, nicht je Bogenart) geht der Altersregel vor und wird in W2 gesetzt. Erlaubt nur nach der Grafik in 0.7.1.1: Junioren zu Herren, Master zu Herren, Senioren zu Master oder Herren, Schüler und Jugend nie (Tabelle in `docs/05_SpO_Regeln.md`). Im Turnier nur vor dem ersten Ergebnis, vor Finalbeginn und nicht in einer Mannschaft nach SpO oder einem Mixed-Team (`TeilnehmerService.hoehermeldungSetzen`). Ist eine Klasse nicht angeboten, schlägt `Klassenwahl` die nächsthöhere vor, sonst Herren bzw. Damen (eigene Regel in 0.7.1.1).
- Mannschafts- und Mixed-Finale (`finale.Wettbewerb` EINZEL, MANNSCHAFT, MIXED) gibt es nur im Freien mit Finale und Mannschaften (`finale.Teamfinale`, SpO 6.5.3.3). `ergebnis/Teamauswertung` liefert die Teams und ihre Summen für W6, W7 und die Ergebnisliste. Größe 4, 8 oder 16 nach Zahl der gewerteten Teams, unter 4 kein Finale. Automatische Vereinsmannschaften schießen kein Finale. Finalfähig sind nur Teams mit genau 3 (Mixed 2) gewerteten Schützen (`Teamfinale.finalfaehig`, `Teamauswertung.Wettkampf.finalfaehig`), Zweiermannschaften der freien Regel bleiben nur in der Ergebnisliste. W6 meldet das in `KlassenStand.ohneFinale`, nicht in `hinweis` (der sperrt das Erstellen in W7). Mixed-Teams sind `Mannschaft` mit `art = MIXED` (`mannschaft.Mixedbildung`: beste Frau und bester Mann je Verein, Bogen und Altersklasse, gruppiert nach Vereins-ID wie auch `Vereinsmannschaften`, Anker ist die Klasse der Männer) und erscheinen nicht in `alleImTurnier`. `finalmatch`, `auslosung` und die Stech- und Losfelder der Mannschaft tragen den Wettbewerb. Stechen im Teamfinale: ein Pfeil je Mitglied, die Summe gewinnt, bei Gleichheit der Pfeil näher am Zentrum.
- Nach jedem Durchgang wird eine Ergebnisliste ausgehängt (`/druck/:id/ERGEBNISLISTE?durchgang=n`), live gibt es `/monitor/:id`.
- Aushang (04 Nr. 33): Drucken oder PDF der Ergebnisliste fragt „Wird diese Liste ausgehängt?“, Ja schreibt `aushang` (Startgruppe oder NULL für die Gesamtliste). Begründung (04 Nr. 34, `Begruendungspflicht.stufe`) nur bei Korrekturen einer ausgehängten Startgruppe und nur für Arten mit Wirkung auf die Ergebnisliste (`Aenderungsart.wirktAufErgebnisliste`, nicht Startplatz, Auflage, Zettel). Nach dem Abschluss braucht jede Änderung Begründung und Bestätigung, auch das Wiederöffnen. Die erste Änderung nach dem Abschluss setzt `turnier.geaendert_nach_abschluss`, Ergebnisliste und W8 zeigen dann einen Vermerk.
- Filter „Person“ im Änderungsprotokoll ist der betroffene Schütze (`aenderung.betrifft`, 04 Nr. 35). Gerät ist „Laptop“ (Zugriff von 127.0.0.1) oder Rolle und Adresse im WLAN.
- Löschen eines Turniers schreibt vorher das Änderungsprotokoll als PDF nach `<datenverzeichnis>/protokolle` (04 Nr. 36), sonst wird nicht gelöscht. Tests setzen deshalb `apollon.datenverzeichnis=target/testdaten/...`.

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
3. Aufgaben aus `docs/07_Neue_Anforderungen.md` in der dortigen Reihenfolge. A1 (PDF mit OpenPDF, Ergebnisliste) und A2 (Änderungshistorie) sind erledigt. Phase B (Regelwerke B1 bis B7) ist erledigt, offene Punkte je Aufgabe in `docs/fortschritt.md`. Phase C (Liveanzeige C1 bis C5) ist erledigt. Phase D: D1 (Papierzettel) und D2 (Finalzettel) sind erledigt. A3 (Designsystem): Der Entwurf unter `/entwurf` wartet auf die Freigabe durch den Anwender, erst danach alle Seiten umstellen. Die übrigen Drucksachen folgen als PDF in den Aufgaben, die sie brauchen. Urkunden und Startkarten nach den Berichten der .mdb.
4. Meldekette Kreis, Bezirk, Land, DSB: Ergebnisse exportieren, mehrere untere Meisterschaften importieren, Qualifikationsringzahl je Klasse aus den Plätzen ermitteln (ersetzt Apollon Quali).
5. Import der .mdb mit allen Turnieren. Vereinsmannschaften mit einstellbaren Klassengruppen. Feld und 3D nach Pflockfarbe (Tabelle aus der SpO fehlt noch).
6. Weitere fehlende Teile: Export-Wizard mit eigenen Spalten, Rekorde, Landesverbände und LV-Abrechnung, Ländervergleich, Anbindung bogenfax.de (Format unklar).
