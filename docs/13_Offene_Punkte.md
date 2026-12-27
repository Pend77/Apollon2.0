# Was noch nicht umgesetzt ist

Stand 26.12.2026, abgeglichen mit dem Code bei Commit 07c10f9. Ersetzt die Reihenfolge in `10_Offene_Aufgaben.md` (dort ist K6 noch offen, ist aber erledigt).
Phase L (`11`) ist hier nicht aufgeführt. Die Anweisungen zu allen Punkten stehen in `14_Phase_M_Offene_Punkte_Anweisungen.md`. Geprüft wurde durch Lesen von Code und Dokumenten, Tests wurden nicht ausgeführt.

## A. Fehlt für den sicheren Betrieb

Diese Punkte stehen zum Teil in keiner bisherigen Aufgabenliste.

| Nr. | Punkt | Befund |
|---|---|---|
| A1 | Sicherung zurückspielen | erledigt mit M1 (Seite `/sicherung`, Tausch beim Neustart) |
| A2 | Automatische Sicherung | erledigt mit M2 (alle 5 Minuten nach Änderung und beim Beenden, 04 Nr. 66) |
| A3 | Turnier nach dem Anlegen ändern | erledigt mit M3 (Station 1, „Einstellungen ändern“) |
| A4 | Schützen und Vereine pflegen | erledigt mit M4 (Seiten `/schuetzen` und `/vereine`) |

## B. Fehlt gegenüber dem alten Apollon

| Nr. | Punkt | Befund |
|---|---|---|
| B1 | Teilnehmer aus Excel ohne KI | erledigt mit M5. Offen bleibt die alte Namentabelle `Namen_v10_1.xlsx`, dafür fehlt ein Muster |
| B2 | Import der alten .mdb | erledigt mit M15 (Seite `/altes-apollon`). Offen: Probe mit einem echten Ordner `Archivfiles`, siehe `15` |
| B3 | Export mit eigenen Spalten | erledigt mit M12 |
| B4 | Export als Excel, Mannschaften exportieren | erledigt mit M12 |
| B5 | Urkunden nach alten Vorlagen | einfache Urkunde über den Browserdruck vorhanden, Vorlagen und PDF fehlen |
| B6 | Übrige Drucksachen als Server-PDF | Startliste, Schießzettel, Startkarten, Startgeld nur über den Browserdruck |
| B7 | Meisterschaftspaket | Verbandsliste, Vereinseinladung, Abrechnung mit dem Landesverband und ZIP fehlen |
| B8 | Meldekette | Datei und mehrfacher Import gehen, eine Ansicht zum Zusammenführen fehlt |
| B9 | Klassen der nächsten Meisterschaft | fehlt |
| B10 | Ländervergleich | fehlt |
| B11 | Logos und Wappen | erledigt mit M13 |
| B12 | Upload der Ergebnisse per FTP | fehlt, HTML-Datei gibt es |

## C. Geplante Aufgaben

| Nr. | Punkt | Wartet auf |
|---|---|---|
| C1 | H1 Mixed-Teams von Hand | erledigt mit M7 |
| C2 | H2 Reine Mannschaftsturniere | erledigt mit M8 |
| C3 | Vereinsmannschaften mit wählbaren Klassen, Start in der Mannschaft einer höheren Klasse | deine Entscheidung |
| C4 | G2 Modulares Turnier | C1, C2 |
| C5 | DSB Feld und 3D: Pflock je Klasse | erledigt mit M6 |
| C6 | IFAA Mixed Mannschaft und Meistertitel | erledigt mit M19. Unklare Stellen im Regeltext stehen in `fortschritt.md` |
| C7 | WA Mannschaft im Feld (je ein Schütze jeder Bogenart) | erledigt mit M19, auch im 3D |
| C8 | J1 Hilfe im Programm, Seite „Über Apollon“ mit Lizenzen | am besten nach dem Design |
| C9 | A3 Neues Design auf allen Seiten | Startseite umgestellt (M17), Rückmeldung dazu, dann die übrigen Seiten |
| C10 | H3 Liga | Ligaordnungen |

## D. Gebaut, aber nicht richtig ausprobiert

| Nr. | Punkt |
|---|---|
| D1 | KI mit echtem Schlüssel und echten Dokumenten |
| D2 | Rekorde (F1 bis F3) und Vorlagen (G1): erledigt mit M22. Funde P1 bis P14 in `fortschritt.md` behoben bis auf P4 (Kürzel bei mehreren neuen Rekorden, der Anwender entscheidet) |
| D3 | Eingabe auf einem echten Tablet und Probelauf mit einer Person ohne Vorwissen. Checkliste: `17_Checkliste_Probelauf.html` |
| D4 | Tablet, nachdem der Zettel schon erfasst wurde: erledigt mit M22, Fund P3 behoben |

## E. Kleinere bekannte Lücken

- Erledigt mit M23: Limitzahlen und Rekorde werden protokolliert, eine Vorleistung lässt sich leeren.
- Startbündel der Oberfläche 675 kB, Warnung ab 500 kB (Stand G1).
- Erledigt mit M0: README und `04_Offene_Fragen.md` führten Erledigtes noch als offen (z. B. Nr. 15 und Nr. 27).
- Der Ordner `.claude/` ist nicht eingecheckt und nicht ignoriert. So gewollt (Anwender am 26.12.2026, M0).

## F. Nur du kannst das erledigen

- Entwurf unter `/entwurf` ansehen und freigeben.
- Ligaordnung des DSB und des Landesverbands besorgen.
- DBSV fragen, von welchem Pflock U10 im Feld schießt.
- bogenfax.de und Detlev Ahlers.
- Hälftenregel bestätigen: links A und C, rechts B und D (04 Nr. 56).

## Empfohlene Reihenfolge

1. Phase L aus `11` (erledigt, Installationspaket vom 27.12.2026)
2. A1 und A2, dann A3 und A4
3. B1, C1, C2, C5
4. Meisterschaft: B7, B8, B9, C3
5. B2 bis B6
6. C9, dann C8
7. C4, C10

Begründung für Platz 2: Ohne Zurückspielen ist eine Sicherung am Turniertag wertlos. Das wiegt schwerer als jede neue Funktion.
