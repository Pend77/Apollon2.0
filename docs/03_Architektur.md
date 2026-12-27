# Architektur (Entwurf)

## Betriebsbild am Turniertag

```
                 ┌──────────────────────────────┐
                 │ Laptop (Windows)             │
                 │ Apollon Neu (ein Programm)   │
                 │  Spring Boot + Angular       │
                 │  H2-Datenbank als Datei      │
                 └──────────────┬───────────────┘
                                │ WLAN ohne Internet
             (Fritzbox, Reise-Router oder Laptop-Hotspot)
        ┌───────────────┬───────┴───────┬────────────────┐
  Handy/Tablet 1  Handy/Tablet 2    Beamer/TV         Drucker
  Ergebnis-Eingabe  Ergebnis-Eingabe  Monitoransicht   (am Laptop)
```

- Der Laptop startet Apollon Neu per Doppelklick. Der Browser öffnet sich automatisch.
- Tablets verbinden sich über einen QR-Code auf dem Laptop (`http://<laptop-ip>:8080/eingabe`).
- Eingabegeräte brauchen nur einen Browser. Das Betriebssystem ist egal (iOS, Android, Windows). Sie ersetzen die Terminals.
- Ohne weitere Geräte funktioniert alles auf dem Laptop allein.
- Es wird nie Internet benötigt. Alle Schriften, Logos und Bibliotheken sind im Programm enthalten.

## Module

| Modul | Inhalt | Abhängigkeiten |
|---|---|---|
| `apollon-domain` | Fachlogik: Turniertypen, Klassenermittlung, Plausibilität, Rangliste, Stechen/Los, Mannschaften, Scheibenplan, Umgruppieren | nur Java 25 |
| `apollon-server` | Spring Boot: REST-API, Persistenz, PDF, Excel, Import/Export, Live-Updates | Spring Boot 4, H2, Flyway, OpenPDF, Apache POI |
| `apollon-web` | Angular: Ablaufleiste, Wizards, Eingabe für Tablets, Monitoransicht | Angular, wird in das Server-JAR eingebettet |

Der Fachkern ist bewusst frei von Spring. So ist er schnell testbar und die Regeln aus der Sportordnung liegen an genau einer Stelle.

## Technische Entscheidungen

| Thema | Entscheidung | Begründung |
|---|---|---|
| Datenbank | H2 im Dateimodus | Keine Installation. Eine Datei pro Installation. Automatische Sicherung alle 5 Minuten nach einer Änderung und beim Beenden in den Unterordner `sicherungen`, wahlweise zusätzlich auf einen USB-Stick (04 Nr. 66). Zurückspielen über die Seite Sicherung (14 M1). |
| Version der Datenbank | H2 fest auf 2.2.224 | Vorhandene Datenbanken und Sicherungen sind damit geschrieben. Eine neuere Version könnte sie so ändern, dass ein älteres Paket sie nicht mehr öffnet. |
| Schema | Flyway | Updates der Software migrieren die Daten selbst. |
| Gleichzeitige Eingabe | Optimistic Locking je Scheibe (`@Version`) | Zwei Tablets auf derselben Scheibe bekommen eine verständliche Meldung statt stillem Überschreiben. |
| Live-Anzeige | Server-Sent Events | Monitor und Fortschrittsanzeige aktualisieren sich ohne Neuladen. Einfacher als WebSockets. |
| PDF | Serverseitig mit OpenPDF | Unabhängig vom Browser. Gleiches Ergebnis auf jedem Gerät. Die HTML-App lädt pdf-lib aus dem Internet, das scheidet offline aus. |
| Excel | Apache POI | Export im alten Spaltenformat, Import der Namentabelle. |
| Migration Altbestand | Jackcess liest die .mdb direkt, außerdem Import der Archiv-XML | Klassen, Rekorde, Verbände, Namentabelle ohne Access übernehmen. |
| Rollen | Vorbereiter mit PIN, Helfer ohne Anmeldung nur Eingabe | Einfach genug für den Turniertag. |
| Auslieferung | Ein Windows-Paket mit eingebauter Java-Laufzeit (`jpackage`), Java 25 von Eclipse Temurin | Anfänger müssen kein Java installieren. Temurin steht unter GPL 2 mit Classpath-Ausnahme und darf weitergegeben werden. |
| Build | Jenkins mit Maven. Angular wird über das `frontend-maven-plugin` mitgebaut | Passt zur bestehenden Pipeline. Der Build braucht Zugriff auf Maven- und npm-Repository (z. B. Nexus), das fertige Programm nicht. |

## Datenmodell (Kern)

```
Turnier ─┬─ Durchgang (1..6) ── Startplatz (Scheibe/Gruppe + A..D) ── Ergebnis (Ringe, Zähler1, Zähler2, Stechen, Los)
         ├─ Klasse (Nummer, Name, Bogenart, Altersklasse, Geschlecht, SpO-Ziffer, Finalgröße, Startgeld, Quali-Ringzahl)
         ├─ Teilnehmer (Startnummer, Schütze, Klasse, Abmeldung Einzel/Mannschaft)
         ├─ Mannschaft (Name, Klasse, Verein, 2..4 Teilnehmer)
         ├─ Vereinsmannschaftsregel (Mannschaftsklasse, erlaubte Klassen, Anzahl)
         ├─ Finale (Klasse, Größe, Matches)
         └─ Texte (Titel, Urkunde, Einladung, Startkarte, Bank)

Stammdaten: Schütze (Name, Geburtsdatum, Geschlecht, Passnummer, Verein)
            Verein (Name, Nummer, Landesverband)
            Landesverband (Kürzel, Name, Logo)
            Rekord (Turniertyp, Klasse, Einzel/Mannschaft, Ringe, Inhaber, Datum)
```

Unterschied zu Apollon: Schütze und Verein sind dauerhafte Stammdaten. Ein Turnier verweist darauf. Das ersetzt Namentabelle, Vereinstabelle neu erstellen und Vereinsnummer setzen.

## Sicherheit und Datenschutz

Personenbezogene Daten (Geburtsdatum, Passnummer) bleiben auf dem Laptop. Das WLAN des Turniers sollte ein eigenes Passwort haben. Exporte für das Internet enthalten nur Name, Verein, Klasse und Ergebnis.
