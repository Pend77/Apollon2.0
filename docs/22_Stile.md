# 22 Eigener Stil für Oberfläche und Monitor (Aufgabe N1)

Stand 28.12.2026, Grundlage Commit e13be7c. **Schlanke Fassung**, der Anwender will hier wenig Aufwand.

## Wunsch

- Jeder Verein nutzt seine eigene Kopie von Apollon und stellt sich seinen Stil ein, auch für die Monitore.
- Der Stil wird gespeichert und gilt gleich beim Start.
- Der jetzige Stil bleibt als „Standard“ immer wählbar.
- Ausdrucke sind nicht betroffen. Logos kommen weiter von der Seite „Logos“.

## Verhalten

1. Es gibt genau zwei Stile: „Standard“ (fest) und „Eigener Stil“. Keine Liste, keine Vorlagen, keine Dateien.
2. Seite „Stil“ auf der Startseite unter Stammdaten, nur am Laptop. Zwei Karten: „Oberfläche“ und „Monitor“. Je Karte die Wahl „Standard“ oder „Eigener Stil“, darunter die Werte und eine kleine Vorschau.
3. „Auf Standard zurücksetzen“ füllt die Werte des eigenen Stils wieder mit denen des Standards.

| Karte | Einstellbar |
|---|---|
| Oberfläche (Laptop und Tablets) | Farbe für Knöpfe und Links, Hintergrund (nur helle Töne), Schriftart, Schriftgröße in drei Stufen |
| Monitor (auch Finalbaum auf dem Monitor und Liga) | Hintergrund, Karten, Text, Überschriften, Hervorhebung, Schriftgröße in drei Stufen |

4. Die Oberfläche bleibt hell. Eine dunkle Oberfläche ist nicht Teil dieser Aufgabe. Beim Monitor sind die Farben frei.
5. Alles andere bleibt fest, vor allem Ringfarben, Pflöcke, Auflagen, Flaggen und die Bedeutung von Rot, Grün und Gelb.
6. Lesbarkeit: Schrift auf Knöpfen wird von selbst schwarz oder weiß. Ist ein Text schlechter als 4,5:1 zu lesen, nennt die Seite das und lässt nicht speichern.

## Technik

1. Nur die Farben umstellen, die einstellbar sind. Das sind die Token `--ds-akzent`, `--ds-fuellung`, `--ds-auf-fuellung`, `--ds-getoent`, `--ds-grund` und die daran hängenden festen Werte, dazu die Farben ab `.monitor` in `styles.css`, der Finalbaum auf dem Monitor (`--fb-…`) und `.ds-monitor`. Die übrigen festen Farben bleiben, wie sie sind.
2. Migration (nächste freie Nummer): eine Tabelle mit einer Zeile, Werte in einzelnen Spalten. Damit steht der Stil in jeder Sicherung.
3. Der Server liefert `/stil.css` nur mit Token, eingebunden in `index.html` nach dem eigenen CSS und mit `media="screen"`. So blitzt beim Start nichts auf, und der Druck bleibt fest. Beim Standard ist die Datei leer.
4. Druckansichten und die HTML-Datei der Ergebnisse behalten auch am Bildschirm den Standard.
5. Angenommen werden nur Farben als `#rrggbb`, Schriftarten aus einer festen Liste und Stufen. Ändern geht nur am Laptop, lesen dürfen alle Geräte.
6. Tablets und Monitore zeigen den neuen Stil nach dem nächsten Laden der Seite.
7. Keine neue Bibliothek, nichts aus dem Internet.

## Tests

- Standard: `/stil.css` ist leer. Startseite, ein Wizard, Tablet, Monitor, Finalbaum und Liga sehen aus wie vorher (Bilder vergleichen)
- Eigener Stil gilt nach einem Neustart und nach Sichern und Zurückspielen
- Oberfläche und Monitor lassen sich getrennt umschalten
- Eine Druckansicht und eine HTML-Datei der Ergebnisse sind mit buntem Stil gleich wie vorher. PDF kommen vom Server und kennen den Stil nicht, eine Stichprobe reicht
- Falsche Werte und schlecht lesbare Farben werden abgelehnt, Tablet bekommt beim Ändern 403
