# Was noch nicht umgesetzt ist

Stand 26.12.2026, abgeglichen mit dem Code bei Commit 07c10f9. Ersetzt die Reihenfolge in `10_Offene_Aufgaben.md` (dort ist K6 noch offen, ist aber erledigt).
Phase L (`11`) ist hier nicht aufgeführt. Die Anweisungen zu allen Punkten stehen in `14_Phase_M_Offene_Punkte_Anweisungen.md`. Geprüft wurde durch Lesen von Code und Dokumenten, Tests wurden nicht ausgeführt.

## A. Fehlt für den sicheren Betrieb

Diese Punkte stehen zum Teil in keiner bisherigen Aufgabenliste.

| Nr. | Punkt | Befund |
|---|---|---|
| A1 | Sicherung zurückspielen | erledigt mit M1 (Seite `/sicherung`, Tausch beim Neustart) |
| A2 | Automatische Sicherung | erledigt mit M2 (alle 5 Minuten nach Änderung und beim Beenden, 04 Nr. 66) |
| A3 | Turnier nach dem Anlegen ändern | Kein Endpunkt zum Ändern. Ein Tippfehler im Namen oder eine vergessene Klasse heißt neu anlegen |
| A4 | Schützen und Vereine pflegen | Schützen lassen sich nur als Teilnehmer eines Turniers in W2 ändern. Es gibt keine Seite zum Pflegen, Zusammenführen oder Löschen, und der Landesverband eines Vereins lässt sich nirgends eintragen |

## B. Fehlt gegenüber dem alten Apollon

| Nr. | Punkt | Befund |
|---|---|---|
| B1 | Teilnehmer aus Excel ohne KI | W2 nimmt direkt nur CSV. Excel geht nur über die KI, also nicht offline. Limitzahlen und Rekorde lesen Excel direkt |
| B2 | Import der alten .mdb | fehlt, braucht Freigabe für Jackcess |
| B3 | Export mit eigenen Spalten | Fachkern vorhanden, Oberfläche und Vorlagen fehlen. Fest eingebaut ist nur der alte Einzelexport als CSV |
| B4 | Export als Excel, Mannschaften exportieren | fehlt |
| B5 | Urkunden nach alten Vorlagen | einfache Urkunde über den Browserdruck vorhanden, Vorlagen und PDF fehlen |
| B6 | Übrige Drucksachen als Server-PDF | Startliste, Schießzettel, Startkarten, Startgeld nur über den Browserdruck |
| B7 | Meisterschaftspaket | Verbandsliste, Vereinseinladung, Abrechnung mit dem Landesverband und ZIP fehlen |
| B8 | Meldekette | Datei und mehrfacher Import gehen, eine Ansicht zum Zusammenführen fehlt |
| B9 | Klassen der nächsten Meisterschaft | fehlt |
| B10 | Ländervergleich | fehlt |
| B11 | Logos und Wappen | PDF-Baustein kann ein Logo, Hochladen und Verwendung fehlen |
| B12 | Upload der Ergebnisse per FTP | fehlt, HTML-Datei gibt es |

## C. Geplante Aufgaben

| Nr. | Punkt | Wartet auf |
|---|---|---|
| C1 | H1 Mixed-Teams von Hand | nichts |
| C2 | H2 Reine Mannschaftsturniere | nichts |
| C3 | Vereinsmannschaften mit wählbaren Klassen, Start in der Mannschaft einer höheren Klasse | deine Entscheidung |
| C4 | G2 Modulares Turnier | C1, C2 |
| C5 | DSB Feld und 3D: Pflock je Klasse | nichts mehr. Tabelle am 26.12.2026 in der SpO abgelesen, steht in `14`. Bei WA, DBSV und IFAA schon vorhanden |
| C6 | IFAA Mixed Mannschaft und Meistertitel | nur im Fachkern, nicht in Server und Oberfläche |
| C7 | WA Mannschaft im Feld (je ein Schütze jeder Bogenart) | fehlt |
| C8 | J1 Hilfe im Programm, Seite „Über Apollon“ mit Lizenzen | am besten nach dem Design |
| C9 | A3 Neues Design auf allen Seiten | deine Freigabe von `/entwurf` |
| C10 | H3 Liga | Ligaordnungen |

## D. Gebaut, aber nicht richtig ausprobiert

| Nr. | Punkt |
|---|---|
| D1 | KI mit echtem Schlüssel und echten Dokumenten |
| D2 | Rekorde (F1 bis F3) und Vorlagen (G1) nicht im Browser durchgeklickt |
| D3 | Eingabe auf einem echten Tablet und Probelauf mit einer Person ohne Vorwissen |
| D4 | Tablet, nachdem der Zettel schon erfasst wurde |

## E. Kleinere bekannte Lücken

- Änderungen an Limitzahlen, am Schützenstamm und an Rekorden außerhalb eines Turniers werden nicht protokolliert.
- Eine Vorleistung lässt sich ändern, aber nicht leeren.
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

1. Phase L aus `11` (erledigt bis auf das neue Installationspaket aus L7)
2. A1 und A2, dann A3 und A4
3. B1, C1, C2, C5
4. Meisterschaft: B7, B8, B9, C3
5. B2 bis B6
6. C9, dann C8
7. C4, C6, C7, C10

Begründung für Platz 2: Ohne Zurückspielen ist eine Sicherung am Turniertag wertlos. Das wiegt schwerer als jede neue Funktion.
