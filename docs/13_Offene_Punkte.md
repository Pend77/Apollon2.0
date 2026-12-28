# Was noch nicht umgesetzt ist

Stand 27.12.2026 nach dem Abschlusslauf (`18`). Phase L (`11`) und Phase M (`14`) sind gebaut. Offen ist nur noch, was unter D und F steht oder in B und C ausdrücklich „Offen“ heißt.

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
| B5 | Urkunden nach alten Vorlagen | erledigt mit M14 |
| B6 | Übrige Drucksachen als Server-PDF | erledigt mit M10 |
| B7 | Meisterschaftspaket | erledigt mit M10 |
| B8 | Meldekette | erledigt mit M9 |
| B9 | Klassen der nächsten Meisterschaft | erledigt mit M9 (W8) |
| B10 | Ländervergleich | erledigt mit M16 |
| B11 | Logos und Wappen | erledigt mit M13 |
| B12 | Upload der Ergebnisse per FTP | erledigt mit M16, an einem echten Webserver noch nicht geprüft |

## C. Geplante Aufgaben

| Nr. | Punkt | Wartet auf |
|---|---|---|
| C1 | H1 Mixed-Teams von Hand | erledigt mit M7 |
| C2 | H2 Reine Mannschaftsturniere | erledigt mit M8 |
| C3 | Vereinsmannschaften mit wählbaren Klassen, Start in der Mannschaft einer höheren Klasse | erledigt mit M11 |
| C4 | G2 Modulares Turnier | erledigt mit M20 als kleine Lösung: zweite Runde als verbundenes Turnier |
| C5 | DSB Feld und 3D: Pflock je Klasse | erledigt mit M6 |
| C6 | IFAA Mixed Mannschaft und Meistertitel | erledigt mit M19. Unklare Stellen im Regeltext stehen in `fortschritt.md` |
| C7 | WA Mannschaft im Feld (je ein Schütze jeder Bogenart) | erledigt mit M19, auch im 3D |
| C8 | J1 Hilfe im Programm, Seite „Über Apollon“ mit Lizenzen | erledigt mit M18 |
| C9 | A3 Neues Design auf allen Seiten | erledigt mit M17 |
| C10 | H3 Liga | erledigt mit M21 und M24 (`19`), nach der Ausschreibung des RSB vom 06.02.2026 |

## D. Gebaut, aber nicht richtig ausprobiert

| Nr. | Punkt |
|---|---|
| D1 | KI mit echtem Schlüssel und echten Dokumenten |
| D2 | Rekorde (F1 bis F3) und Vorlagen (G1): erledigt mit M22. Funde P1 bis P14 in `fortschritt.md` behoben, auch P4 (das Kürzel trägt nur das beste Ergebnis, 04 Nr. 82) |
| D3 | Eingabe auf einem echten Tablet und Probelauf mit einer Person ohne Vorwissen, dazu eine kleine Liga mit echtem Drucker. Checkliste: `17_Checkliste_Probelauf.html` |
| D4 | Tablet, nachdem der Zettel schon erfasst wurde: erledigt mit M22, Fund P3 behoben |

## E. Kleinere bekannte Lücken

- Erledigt am 28.12.2026: Eigener Stil für Oberfläche und Monitor (`22`, N1), auf dem Branch `stil`. Offen: Probe auf einem echten Tablet und einem echten Fernseher.
- Offen, gefunden am 28.12.2026: Einzelne Server-Tests scheitern gelegentlich (`FinalpfeileTest`, `FinaleControllerTest`, `GleichstandControllerTest`), weil die Aushangfrist von 0 Minuten im selben Augenblick noch als laufend gilt. Der Zeitpunkt des Aushangs wird beim Speichern auf Mikrosekunden gerundet, oft nach oben, und die Uhr des Rechners steht zeitweise einige Millisekunden still. Im Betrieb ist niemand so schnell. Vorschlag: den Zeitpunkt vor dem Speichern abschneiden (`AenderungService.aushang`), wie es das Änderungsprotokoll schon tut.
- Erledigt am 28.12.2026: Finale mit Freilosen wird fertig, auch um Platz 3, und „Gegner nicht angetreten“ gibt es in W7 (04 Nr. 87 und 88). Offen: Bestätigung durch den DSB, dass der Anwesende gewinnt, die SpO nennt dazu nichts.
- Erledigt mit M23: Limitzahlen und Rekorde werden protokolliert, eine Vorleistung lässt sich leeren.
- Erledigt mit M17: Startbündel der Oberfläche 385 kB (vorher 816 kB).
- Erledigt am 27.12.2026: W2 setzt eine Klasse unter der Mindestzahl geschlossen in die nächsthöhere (04 Nr. 63), der Limitrechner schlägt die Plätze aus W1 vor. Die Hälftenregel (links A und C, rechts B und D, 04 Nr. 56) hat der Anwender bestätigt.
- Erledigt mit M0: README und `04_Offene_Fragen.md` führten Erledigtes noch als offen (z. B. Nr. 15 und Nr. 27).
- Der Ordner `.claude/` ist nicht eingecheckt und nicht ignoriert. So gewollt (Anwender am 26.12.2026, M0).

## F. Nur du kannst das erledigen

- DBSV fragen, von welchem Pflock U10 im Feld schießt.
- bogenfax.de und Detlev Ahlers.
- Lizenzen, geprüft am 27.12.2026 (Einzelheiten in `fortschritt.md`). Alles entschieden:
  - Erledigt am 27.12.2026: Im Paket liegt Java von Eclipse Temurin 25 (GPL 2 mit Classpath-Ausnahme) statt Oracle Java.
  - Erledigt am 27.12.2026: Alle Bibliotheken haben ihren Lizenztext im Paket, 13 davon aus dem Quellprojekt geholt (`installer/lizenztexte`).
  - Erledigt am 27.12.2026: `QUELLTEXTE.txt` im Paket nennt die Quelltexte von Java und den Bibliotheken unter LGPL, EPL und MPL.
  - Erledigt am 27.12.2026: Eigenes Logo statt des Logos von Angular (`installer/apollon.ico`, `installer/apollon-logo.svg`).
  - Tomcat bringt XML-Schemadateien unter CDDL 1.0 und EPL 2.0 mit (Text liegt bei). Sie stecken lesbar im Programm, sind also selbst der Quelltext. In `QUELLTEXTE.txt` und `lizenzen.md` stehen sie nicht eigens, dort zählt die Lizenz der Bibliothek (Apache 2.0). Bleibt so (04 Nr. 85).
  - Wörtliche Stellen aus den Sportordnungen in der Doku bleiben (04 Nr. 84).

## Empfohlene Reihenfolge

1. D3: Test auf einem echten Tablet und mit einer Person ohne Vorwissen, Checkliste `17`
2. B2: Probe mit einem echten Ordner `Archivfiles`
3. B12 und D1: Hochladen auf den eigenen Webserver, KI mit echtem Schlüssel
