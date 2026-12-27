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

## Designsystem (07 A3, 14 M17)

Stil nach den Apple Human Interface Guidelines, ohne Apple-Schriften und ohne Apple-Icons. `system-ui` zeigt auf Apple-Geräten San Francisco.

- `src/design.css`: Token (Farben hell und dunkel, Abstände in 4er-Schritten `--ds-1` bis `--ds-16`, Radius 12 und 20 px, Schatten in zwei Stufen, Schriftgrößen von `--ds-grosser-titel` bis `--ds-fussnote`) und Bausteine mit dem Vorsatz `ds-`. Die Token gelten überall. `src/styles.css` baut darauf auf und gestaltet die gemeinsamen Klassen der Seiten (`knopf`, `karte`, `feld`, `tabelle`, `reiter`, `dialog`), keine eigenen Farben dort.
- Rot (`knopf gefahr`) nur für Löschen und Verwerfen.
- Das Programm bleibt hell (`data-thema="hell"` auf jedem `.ds`). Die dunklen Token sind vorhanden, werden aber nicht benutzt. `prefers-reduced-motion` schaltet Bewegungen ab.
- `src/app/design/bausteine.ts`: `ds-segment` (Segmentsteuerung, Tastatur wie eine Radiogruppe), `ds-schalter` (role switch), `ds-ring` (Fortschrittsring statt Ampelpunkt), `ds-blatt` (Dialog auf Basis von `<dialog>`, auf dem Tablet von unten). Knöpfe, gruppierte Listen und Karten sind reine CSS-Klassen (`ds-knopf gefuellt|getoent|schlicht`, `ds-gruppe`, `ds-liste`, `ds-zeile`, `ds-karte`).
- Icons sind eigene SVG-Dateien in `public/icons`. `<span class="ds-icon i-finale">` färbt sie über eine CSS-Maske mit der Textfarbe ein.
- `ablauf/turnier-rahmen.ts`: Rahmen aller Seiten unter `/turnier/:id`. Stationen als Seitenleiste, unter 900 px Fensterbreite als Leiste am unteren Rand. Den Stand hält `AblaufStand`, ein Interceptor lädt ihn nach jedem Speichern neu.
- Alle Seiten außer der Startseite werden bei Bedarf geladen. Das Startbündel bleibt unter 500 kB.
- Monitor: `.ds.ds-monitor` mit eigenem dunklem Thema und großer Schrift. Druck bleibt schwarz auf weiß.

Kontrast nach WCAG AA (Text mindestens 4,5:1, Bedienelemente und Grafik mindestens 3:1):

| Paar | Hell | Dunkel | Monitor |
|---|---|---|---|
| Text auf Fläche | 17,0 | 15,6 | 17,9 |
| Zweite Textfarbe auf Fläche | 6,3 | 6,6 | 7,0 |
| Zweite Textfarbe auf Grund bzw. zweiter Fläche | 5,7 | 5,4 | 7,8 |
| Akzent auf Fläche | 5,8 | 6,5 | 8,6 |
| Akzent auf getönter Fläche | 4,9 | 5,8 | |
| Weiß auf gefülltem Knopf | 5,8 | 5,2 | |
| Grün, Orange, Rot auf Fläche | 5,3 / 5,3 / 5,7 | 8,9 / 9,2 / 6,1 | |
| Rand von Eingabefeld und leerem Ring | 3,3 | 4,1 | |
| Text im Umschalter, gewählt und nicht gewählt | 5,8 / 13,6 | | |
| Hinweis gelb, grün, rot auf eigenem Grund | 7,1 / 6,8 / 5,0 | | |

## UI-Grundsätze

- Touch-tauglich: Schaltflächen mindestens 44 px, Zifferntastatur bei Ringeingabe (`inputmode="numeric"`).
- Keine Fachbegriffe als Überschrift, sondern Fragen.
- Jede Seite funktioniert auf 10-Zoll-Tablet und Laptop.
- Alle Schriften und Icons lokal im Bundle, kein CDN.
