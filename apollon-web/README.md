# apollon-web (Angular)

Angular 22, Standalone-Komponenten mit Signals, ohne UI-Bibliothek. Tests mit Vitest.
Fertig: Startseite (Turnierliste), W1 "Turnier anlegen", Ablaufleiste. Stationen 2 bis 8 zeigen einen Platzhalter.

## Entwickeln

```
npm install
npm start                       # ng serve auf http://localhost:4200, /api geht an den Server auf 8080 (proxy.conf.json)
npm test -- --watch=false       # Unit-Tests einmal
npm run build                   # nach target/classes/static
```

Der Server muss dafür laufen (`java -jar apollon-server/target/apollon-neu.jar`).

## Struktur

```
src/app/
  ablauf/            (fertig) Startseite, Ablaufleiste mit 8 Stationen und Ampeln, Platzhalter für Stationen
  wizard/
    shared/          (fertig) Wizard-Rahmen: Schrittanzeige, Weiter/Zurück, (i)-Hilfen
    turnier-anlegen/ (fertig) W1, Schritte 1 bis 8. Zwischenstand im localStorage (entwurf.ts)
    teilnehmer/      W2 inkl. Import und Mannschaften
    scheibenplan/    W3
    drucken/         W4
    gleichstaende/   W6
    finale/          W7
    abschluss/       W8
  eingabe/           W5 für Tablets: große Kacheln, nur Ergebnisse, kein Menü
  monitor/           Live-Anzeige für Beamer/TV (Server-Sent Events)
  stammdaten/        Schützen, Vereine, Landesverbände, Rekorde, Klassenvorlagen
  api/               (fertig) handgeschriebene Services und Typen für /api/...
```

## Einbindung in den Build

`apollon-web` ist ein eigenes Maven-Modul. Das `frontend-maven-plugin` lädt Node v24 nach `apollon-web/node`,
führt `npm ci`, `npm run build` und in der Test-Phase die Unit-Tests aus (`-DskipTests` überspringt sie).
Angular schreibt nach `target/classes/static`. Das entstehende JAR bindet der Server als Abhängigkeit ein,
Spring Boot liefert `classpath:/static` aus. So entsteht ein einziges Programm.
Der Build braucht Zugriff auf nodejs.org und npm (z. B. über Nexus). Das fertige Programm braucht kein Internet.

## UI-Grundsätze

- Touch-tauglich: Schaltflächen mindestens 44 px, Zifferntastatur bei Ringeingabe (`inputmode="numeric"`).
- Keine Fachbegriffe als Überschrift, sondern Fragen.
- Jede Seite funktioniert auf 10-Zoll-Tablet und Laptop.
- Alle Schriften und Icons lokal im Bundle, kein CDN.
