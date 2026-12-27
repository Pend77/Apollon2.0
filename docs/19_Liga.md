# 19 Liga (Aufgabe M21)

Stand 27.12.2026. Der Anwender will die Liga im Abschlusslauf aus `18_Abschlussauftrag.md` mitbauen, ohne Zwischenstopp. Dieses Dokument geht `07` H3 und `14` M21 vor. „Ligaspieltag“ als Baustein aus `02` entfällt, weil M20 als kleine Lösung gebaut wird.

## Quellen

| Kürzel | Dokument | Stand |
|---|---|---|
| RSB | `../Regelwerke/Ligaordnung/rhl_lol_ligaordnung_2026.pdf`, Ligaordnung des Rheinischen Schützenbundes für Rheinlandliga, Landesoberliga und Landesliga Bogen | 08.03.2026 |
| DSB | Ausschreibung Bundes- und Regionalliga Bogen 2026/2027, https://bundesliga.dsb.de/fileadmin/DSB.DE/BUNDESLIGA/BL_2026/BL_Ausschreibung_Bogen_2026-2027_04.05.2026.pdf | 04.05.2026 |
| fehlt | RSB Ausschreibung RhL, LOL, LL Bogen (Regeln zur Durchführung, RSB 6.6) | |

Die RSB Ligaordnung regelt Organisation, Startrecht und Gebühren, **nicht den Wettkampf**. Wo RSB nichts sagt, gelten nach RSB 1.1 die Ligaordnung und die Ausschreibung des DSB und die SpO.

Die Regeln aus DSB unten stammen aus der Ausschreibung des DSB vom 04.05.2026 und sind am 27.12.2026 an ihrem Wortlaut geprüft. Weiter fehlt die Ausschreibung des RSB. Liegt sie vor, gilt sie bei RSB Ligen vor der des DSB, dann alles hier noch einmal abgleichen.

## Regeln

| Thema | Regel | Fundstelle |
|---|---|---|
| Ligen | Bogen: Rheinlandliga, Landesoberliga, Landesliga, je Recurve, Blank und Compound | RSB 1.1, 1.4 |
| Größe | in der Regel 8 Mannschaften, je Verein und Disziplin eine Mannschaft je Liga | RSB 3.1 |
| Saison | 1. Oktober bis zum Ende der Aufstiegswettkämpfe, in der Regel 31. März | RSB 4.1 |
| Meldeliste | bis zu 8 Schützen mit der Meldung, Nachmeldung während der Saison möglich | RSB 3.8 |
| Startrecht | Mitglied im Verein bis 30.09., je Saison und Disziplin nur für einen Verein | RSB 3.4 |
| Ausländer | höchstens ein Schütze „A“ je Mannschaft und Match | RSB 3.5 |
| Mannschaft | 3 Schützen je Match, Wechsel von Match zu Match, höchstens 6 Schützen je Wettkampftag | DSB 1.1 |
| Wettkampftage | 4, je Tag 7 Matches, jeder gegen jeden | DSB 2.6 |
| Match | bis zu 5 Sätze, je Satz 6 Pfeile (2 je Schütze) in 2 Minuten, Ende bei 6 Satzpunkten | DSB 2.5 |
| Auflage | zwei senkrechte Dreifachauflagen je Mannschaft | DSB 2.5 |
| Satzpunkte | gewonnener Satz 2, gleiche Ringe je 1 | DSB 8.1.2, 8.1.3 |
| Matchpunkte | Sieg 2:0, bei 5:5 Satzpunkten 1:1. Kein Stechen im Match | DSB 2.2 |
| Tabelle | Matchpunkte, dann Satzpunktdifferenz, dann direkter Vergleich über alle bisherigen Wettkampftage, dann Stechen (nur am 4. Wettkampftag) | DSB 2.3 |
| Setzplatz | Tag 1 nach der Platzierung der Vorsaison, Tage 2 bis 4 nach der aktuellen Tabelle | DSB 1.3, 1.4 |
| Nicht angetreten, unvollständig oder nicht startberechtigt | Gegner bekommt 2:0 Matchpunkte und 6:0 Satzpunkte | DSB 2.4, RSB 3.5 |
| Unrechtmäßiger Start | 0:6 und 0:2, der Schütze ist für den Rest der Saison disqualifiziert | DSB 1.7 |
| Zu spät angetreten | Match verloren mit 0:6 und 0:2 | DSB 3.3 |
| Startnummer | gilt die ganze Saison | DSB 3.5 |
| Ringabzug | je Verstoß 10 Ringe im Satz | DSB 10.1, 10.2 |
| Zu viele Pfeile | die höchsten zählen nicht. Das Büro trägt die gewertete Summe ein | DSB 10.3 |
| Abzug am Tagesende | ein Satzpunkt durch den Kampfrichter | DSB 10.6 |
| Austritt nach Beginn | alle Ergebnisse mit dieser Mannschaft werden gestrichen | RSB 3.9 |
| Mehr als zweimal nicht angetreten | Ausschluss, letzter Platz, alle Ergebnisse gestrichen | RSB 5.2.1 c |
| Abbruch der Saison | Ab zwei vollständigen Wettkampftagen mit je 7 Matches gilt die Tabelle als Abschluss, sonst wird die Saison gestrichen | RSB 3.16 |

### Paarungen (DSB 1.6)

Die Zahlen sind Setzplätze.

| Match | Scheiben 1/2 | 3/4 | 5/6 | 7/8 |
|---|---|---|---|---|
| 1 | 5 : 4 | 2 : 7 | 1 : 8 | 3 : 6 |
| 2 | 3 : 5 | 8 : 4 | 7 : 1 | 6 : 2 |
| 3 | 4 : 7 | 1 : 6 | 2 : 5 | 8 : 3 |
| 4 | 8 : 2 | 7 : 3 | 6 : 4 | 1 : 5 |
| 5 | 7 : 6 | 5 : 8 | 3 : 2 | 4 : 1 |
| 6 | 1 : 3 | 4 : 2 | 8 : 6 | 5 : 7 |
| 7 | 2 : 1 | 6 : 5 | 4 : 3 | 7 : 8 |

## Was gebaut wird

Eine Liga ist ein eigenes Objekt neben den Turnieren, kein Turnier. Vorhandene Turniere, Ablaufleiste und Auswertungen bleiben unberührt.

1. **Fachkern** `domain/liga`: Regelsatz als Daten (Zahl der Mannschaften, Wettkampftage, Sätze, Pfeile, Punkte, Paarungen), Matchwertung, Tabelle, Setzliste, Prüfung der Aufstellung. Vorhandenes aus `domain/finale` (`Matchformat`, `Matchwertung`, `Teamfinale`) wiederverwenden, wo die Regeln gleich sind. Achtung: Im Finale gibt es ein Stechen, in der Liga ein Unentschieden.
2. **Datenbank**: neue Migration mit Liga und Saison, Mannschaft, Meldeliste, Wettkampftag, Begegnung, Satz und Aufstellung. Schützen und Vereine kommen aus dem Stamm. Löschen und Zusammenführen aus M4 müssen die neuen Tabellen mit abdecken, auch der Löschtest für den Datenschutz.
3. **Liga anlegen**: kurzer Assistent mit Name, Saison, Stufe, Bogenart, Mannschaften mit Setzplatz, Wettkampftagen mit Datum, Ort und Ausrichter. „Neue Saison aus der letzten anlegen“ übernimmt Mannschaften und schlägt die Setzplätze aus der Abschlusstabelle vor.
4. **Meldeliste je Mannschaft**: Schützen aus dem Stamm, Kennzeichen „A“, gemeldet am. Hinweis bei Meldung über 8, nach dem 30.09. und wenn jemand in derselben Saison und Bogenart schon für einen anderen Verein steht. Warnen, nicht sperren.
5. **Wettkampftag**: Spielplan mit Scheiben aus der Setzliste, Aufstellung je Match, Eingabe je Satz am Laptop und am Tablet (Summe oder Pfeile), nicht angetreten, nächstes Match. Das Match endet von selbst bei 6 Satzpunkten. Papier führt wie bei den Turnieren.
6. **Tabelle** mit Platz, Satzpunktdifferenz, Satzpunkten und Matchpunkten, dazu gestrichene Mannschaften. Stechen am letzten Tag trägt das Büro ein.
7. **Drucken und zeigen**: Spielplan, Matchzettel, Ergebnis des Wettkampftages und Tabelle als PDF, Tabelle und laufende Matches auf dem Monitor, HTML-Datei wie bei Turnieren.
8. **Protokoll und Sicherung**: Änderungen an fertigen Matches stehen mit altem und neuem Wert im Protokoll. Die Sicherung enthält die Liga ohne Zusatzarbeit, trotzdem mit Test.
9. **Hilfe (M18)** und Startseite bekommen einen Eintrag „Liga“. Seiten gleich im neuen Design bauen.

## Annahmen, in `18` eintragen

- Blank und Compound rechnen wie Recurve im Satzsystem. Ob die RSB Ausschreibung für Compound anders wertet, ist nicht bekannt. Beim Anlegen steht dazu ein Hinweis.
- Weniger als 8 Mannschaften: Der freie Setzplatz ist spielfrei und bringt keine Punkte.
- Mehr als 8 Mannschaften werden nicht unterstützt.
- Direkter Vergleich von drei oder mehr Mannschaften: kleine Tabelle nur aus ihren Begegnungen, erst Matchpunkte, dann Satzpunktdifferenz.
- Auf- und Abstieg wird nicht gerechnet. Die Regeln stehen in der fehlenden RSB Ausschreibung (RSB 3.16).

## Nicht enthalten

Aufstiegswettkämpfe, Finale der Bundesliga, Gebühren, Kaution und Bußgelder, Luftgewehr und Luftpistole, Ligen anderer Verbände (DBSV Bundesliga, Ringligen des DFBV).

## Tests

- Jede Mannschaft trifft an einem Tag jede andere genau einmal, keine steht in einem Match zweimal
- 6:0 nach drei Sätzen beendet das Match, 5:5 nach fünf Sätzen gibt 1:1
- Tabelle mit gleichen Matchpunkten, dann gleicher Differenz, dann direktem Vergleich
- Nicht angetreten ergibt 2:0 und 6:0, Austritt streicht alle Begegnungen, dritter Ausfall schließt aus
- Zweiter Wettkampftag setzt nach der Tabelle des ersten
- Zwei Schützen „A“ im selben Match ergeben eine Warnung
- Ganzer Durchlauf im Browser: 8 Mannschaften, ein Wettkampftag mit 28 Begegnungen, zweiter Tag mit neuer Setzliste
