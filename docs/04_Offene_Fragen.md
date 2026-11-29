# Offene Fragen und Annahmen

Stand: dritte Runde, nach Lektüre der SpO (siehe 05_SpO_Regeln.md).

## Entschieden

| Thema | Entscheidung |
|---|---|
| Betrieb | Laptop ist immer Server. Alle anderen Geräte per Browser über das WLAN der Fritzbox. |
| Terminals | Ersetzt durch Handys und Tablets im Browser. |
| DSB / David Export | Export-Wizard mit frei zuordenbaren Spalten (CSV). |
| Compound Halle | Äußere 10 zählt 9. 10er und 9er reichen für alle Bogenarten (SpO 6.3.6.1). |
| Ergebnisgleichheit | Halle 10er, 9er. Freiluft X, 10er. Feld 6er, 5er. 3D 11er, 10er. Danach gleichwertig. Los nur für die Finaltabelle, automatisch per Zufall. |
| Stechen | Um den letzten Finalplatz, alle ergebnisgleichen. |
| Finale | Nur Halle und Freiluft. Formate und Finaltabelle nach SpO Anhang. |
| Compound Mannschaft | 4 Passen kumulativ, Team 6 Pfeile, Mixed 4 Pfeile (SpO 6.5.3.3.5). |
| 3D | 24 Ziele, 2 Pfeile je Ziel, Gruppen bis 6. |
| SpO-Ziffern | Alle vier Typen aus SpO 6.1.1. |
| Mannschaften | Zwei Regeln wählbar: nach SpO 0.7.2.2 (3 Schützen, gleicher Verein und Klasse) oder frei wie Apollon (2 bis 4, beste 3). |
| Vereinsmannschaften | In der SpO nicht geregelt. Bleibt als Apollon-Funktion: je Verein Mannschaft I, II usw. aus den Besten. |
| Entfernung und Auflage | Je Klasse aus SpO 6.4.1.2.1 und 6.5.1.2.1. Grundlage für den Scheibenplan. |

## Noch offen

1. **Wer nutzt das?** Nur euer Verein, ein Landesverband oder öffentlich wie bisher über bogenfax.de?
2. **Detlev Ahlers** ist als Autor des alten Apollon genannt. Ist er eingebunden?
3. **Apollon Quali**: Ablösen oder nur dessen Dateien lesen?
4. **Urkunden- und Startkartenvorlagen**: Gibt es Muster als PDF?
5. **Build-Umgebung**: Jenkins mit Nexus (Maven Central, npm) verfügbar? Das Server-Gerüst ist noch ungeprüft.
6. **Migration**: Alte Turniere vollständig übernehmen oder nur Stammdaten?
7. **Schüler C Klassennummer**: Ich habe 24 und 25 vergeben. Habt ihr im Landesverband eine feste Nummer?
8. **Langbogen Halle**: Steht nicht in der SpO-Tabelle. Soll er als Vereinsklasse (18 m, 40 cm) bleiben?
9. **Schüler B und C für Compound und Blank**: Die SpO nennt nur Recurve. Ich nehme dieselbe Entfernung und Auflage an.

## Annahmen beim Bau der Wizards 2 bis 8 (bitte prüfen)

10. **Feld und 3D, Gruppenbildung**: Ohne Auflagen teilen sich Schützen mit gleicher Bogenart und Altersklasse eine Gruppe.
11. **Kleines Finalfeld**: Sind weniger Schützen da als Finalplätze, wird das Feld verkleinert (z. B. 3 Schützen bei Finalgröße 8 ergeben ein Viererfeld mit einem Freilos).
12. **Finalgröße 8 als Vorschlag**: Keine SpO-Vorgabe, nur eine übliche Größe.
13. **Vereinsmannschaften**: Je Verein und Bogenart über alle Altersklassen, 3 Schützen, alle zählen. Die Regeln aus Apollon 3.7 (welche Klassen zusammen) sind noch nicht einstellbar.
14. **Plätze nach dem Finale**: Verlierer einer Runde teilen sich den Platz (Viertelfinale Platz 5, Achtelfinale Platz 9). Die übrigen behalten ihren Quali-Platz.
15. **Mannschaftsfinale und Mixed**: Noch nicht gebaut, nur Einzelfinale.
16. **PDF**: Drucksachen sind druckfertige Seiten, PDF entsteht über "Als PDF speichern" im Browser. OpenPDF (serverseitig) wäre eine neue Bibliothek und braucht eine Freigabe.
17. **QR-Code für Tablets**: Ohne Fremdbibliothek gelöst. Eigener Kodierer in `apollon-domain` (`util/QrCode`), Ausgabe als SVG über `/api/qr.svg`. Druck in W4 als "QR-Codes für die Scheiben". Mit bekannten Prüfwerten getestet, das Scannen mit einem echten Handy steht noch aus.
18. **Auflage 40er oder Spot**: In der Halle wählen Recurve und Compound zwischen 40er und Spot, wenn die Klasse 40 cm vorsieht. Bei Meisterschaften gilt die Auflage der Klasse fest (Spot, wo die SpO Spot vorschreibt). Bitte prüfen, ob das so stimmt.
19. **Freiluft-Zettel**: Höchstens 3 Pfeile je Reihe. Eine Passe mit 6 Pfeilen steht in 2 Reihen mit einem gemeinsamen Summen- und Gesamtfeld. Die Eingabe am Tablet zeigt es genauso.
