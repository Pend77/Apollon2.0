# Offene Fragen und Annahmen

Stand: vierte Runde, alle Fragen am 03.12.2026 mit dem Anwender durchgegangen.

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

## Entscheidungen der vierten Runde (03.12.2026)

Die Nummern entsprechen den früheren offenen Fragen.

| Nr. | Thema | Entscheidung |
|---|---|---|
| 1 | Nutzerkreis | Erst nur der eigene Verein. Ziel ist der Einsatz im Landesverband und im DSB, wenn es sich bewährt. Eine Anbindung an bogenfax.de ist erwünscht, Art und Format sind noch unklar. |
| 2 | Detlev Ahlers | Soll angefragt werden, vor allem wegen der Verbreitung im Verband. |
| 3 | Apollon Quali | Wird abgelöst. Meisterschaften melden stufenweise weiter: Kreis an Bezirk, Bezirk an Landesverband, Landesverband an DSB. Die höhere Meisterschaft importiert die Ergebnisse aller unteren Meisterschaften und ermittelt aus den verfügbaren Plätzen (Scheiben) je Klasse eine Qualifikationsringzahl. |
| 4 | Urkunden und Startkarten | Vorlage sind die Berichte der alten `Apollon_11_4.mdb` (Tabellen `Urkunde_*`, `UrkundenText`, `Report_Startkarte`). |
| 5 | Build | Lokal mit Maven Wrapper reicht. Kein Jenkins, kein Nexus. |
| 6 | Migration | Alles übernehmen, auch alte Turniere mit Ergebnissen. |
| 7 | Schüler C | Nummern 24 und 25 bleiben. Das alte Apollon nutzt dieselben (Recurve 24/25, Compound 124/125, Blank 224/225, Langbogen 324/325). |
| 8 | Langbogen Halle | Das alte Apollon kennt nur 18 m und keine Auflage. Der Veranstalter wählt die Auflage selbst (40 cm, 60 cm oder 80 cm), Vorschlag 40 cm. |
| 9 | Schüler B und C | Compound und Blank wie Recurve. |
| 10 | Feld und 3D, Gruppen | Gruppen nach gleicher Pflockfarbe. Innerhalb davon die Vereine möglichst mischen. |
| 11 | Kleines Finalfeld | Sind weniger Schützen da als Finalplätze, fragt der Wizard das Büro, ob das Feld verkleinert wird oder ob es kein Finale gibt. |
| 12 | Finalgröße | Vorschlag nach Teilnehmerzahl: die größte Größe aus 4, 8, 16, 32, die nicht über der Teilnehmerzahl liegt. Das Büro kann sie ändern. |
| 13 | Vereinsmannschaften | Einstellbar machen wie im alten Apollon: festlegen, welche Klassen zusammen eine Vereinswertung bilden. |
| 14 | Plätze nach dem Finale | Verlierer einer Runde werden nach ihrer Platzierung in der Qualifikation sortiert (Viertelfinale Platz 5 bis 8). |
| 15 | Mannschafts- und Mixed-Finale | Bald bauen. |
| 16 | PDF | OpenPDF ist freigegeben. Der Server soll PDF-Dateien selbst erzeugen. |
| 17 | QR-Code | Mit einem echten Handy getestet, funktioniert. |
| 18 | Auflage Halle | Compound schießt in der Halle immer Spot. Nur Recurve wählt zwischen 40er und Spot, bei Meisterschaften gilt der Spot fest. |
| 19 | Freiluft-Zettel | Höchstens 3 Pfeile je Reihe. Jede Reihe bekommt ihre eigene Summe. |

## Daraus folgende Aufgaben

Ohne Änderung bestätigt: 5, 7, 9, 17. Die übrigen stehen in der Tabelle.

| Nr. | Aufgabe | Stand |
|---|---|---|
| 8 | Langbogen Halle: Auflage wählbar 40, 60, 80 cm | erledigt |
| 10 | Feld und 3D: Gruppen nach Pflock, Vereine mischen | offen. Vereine trennen kann W3 schon. Es fehlt die Tabelle, welche Klasse von welchem Pflock schießt (SpO Teil Feld und 3D), sie steht noch nicht in 05_SpO_Regeln.md |
| 11 | Kleines Finalfeld: Büro fragen | erledigt (W6 fragt bei 2 oder 3 Schützen) |
| 12 | Finalgröße nach Teilnehmerzahl vorschlagen | erledigt (W1 legt die Obergrenze fest, W6 zeigt und ändert die Größe) |
| 14 | Endplätze nach dem Finale nach Quali auflösen | erledigt |
| 18 | Compound Halle immer Spot | erledigt |
| 19 | Freiluft-Zettel und Tablet: Summe je Reihe | erledigt (Σ und Ges. je Reihe) |
| 3 | Import und Export für die Meldekette Kreis, Bezirk, Land, DSB mit Qualifikationsringzahl je Klasse | offen, größerer Baustein |
| 6 | Import der .mdb mit allen Turnieren (Jackcess) | offen, größerer Baustein |
| 4 | Urkunden und Startkarten nach den Berichten der .mdb | offen |
| 13 | Vereinsmannschaften: Klassen zusammenfassen einstellbar | offen |
| 15 | Mannschafts- und Mixed-Finale | offen |
| 16 | Drucksachen als PDF mit OpenPDF | offen |
| 1 | bogenfax.de: Format und Art der Anbindung klären | offen, wartet auf Klärung |
| 2 | Detlev Ahlers anfragen | offen, Aufgabe des Anwenders |
