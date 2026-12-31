# Regelwerke für Apollon Neu

Stand 04.12.2026, gegen die Originale geprüft. Grundlage für die Auswahl des Regelwerks am Anfang (`07_Neue_Anforderungen.md`, Phase B).
Die DSB-Regeln stehen weiter verbindlich in `05_SpO_Regeln.md`. Diese Datei ergänzt World Archery, DBSV und IFAA mit DFBV.

## Quellen

Die Originale liegen in `C:\Arbeit\AI\Apollon\Regelwerke` (vom Repo-Wurzelverzeichnis `ApollonNeu` aus `../Regelwerke`, nicht ins Git, die Texte sind urheberrechtlich geschützt).
Ins Repo kommen nur Werte mit Fundstelle, nie ganze Textpassagen.

| Regelwerk | Datei | Stand |
|---|---|---|
| World Archery | `WA/EN-Book_2_-_2026-08-15_Version.pdf` (Events, Klassen, Runden, Auflagen, Rekorde) | 15.08.2026 |
| World Archery | `WA/EN-Book_3_-_2026-08_15_Version.pdf` (Scheibe, Wertung, Gleichstand, Finale) | 15.08.2026 |
| World Archery | `WA/EN-Book_4_-_2026-09-14_Version.pdf` (Feld und 3D) | 14.09.2026 |
| DBSV | `DBSV/Gesamt_WKO_Stand_2026-1_AK-komprimiert1-komprimiert.pdf` | WKO 2026-1 |
| DFBV (IFAA in Deutschland) | `DFBV/Gesamt_WKO_Stand_2026-1_AK-komprimiert1-komprimiert.pdf`. **Achtung:** Der Dateiname ist falsch, der Inhalt ist die Sportordnung des DFBV, Fassung September 2026. Bitte umbenennen | 01.09.2026 |
| DFBV | `DFBV/Synopse_2025-2026.pdf`, Änderungen der SpO 2025 zur Fassung Januar 2026. Alle Änderungen sind in der Fassung September 2026 schon enthalten. Ausnahme 8.1.3: Laut Synopse entfiel Anfang 2026 die Sperre nach internationalem Start für einen anderen Verband (vorher 12 Monate), die Fassung September 2026 enthält sie wieder mit 18 Monaten. Es gilt die Fassung September 2026 | 23.01.2026 |
| IFAA | `IFAA/2021-Book-of-Rules.pdf`, `IFAA/2021-Archers-Handbook.pdf`, `IFAA/IFAA-Executive-Clarifications_FINAL.01_20260601.pdf` | 2021, Klarstellungen 01.06.2026 |

Text auslesen: `pdftotext -layout`. Tabellen als Bild (z. B. DBSV Bogenfaktoren) nur über die Seitenansicht. PDF-Seitenzahlen unten beziehen sich auf die Datei, nicht auf die gedruckte Seitenzahl.

**Hinweis für die Umsetzung:** Für Deutschland ist bei IFAA die DFBV-Sportordnung maßgeblich. Sie ist neuer als das IFAA Book of Rules 2021 und weicht in Wertung und Gleichstand ab. Apollon bietet deshalb „IFAA (DFBV)“ an. Wo der DFBV nichts regelt, gilt das Book of Rules.

---

## 1. World Archery (WA)

Die DSB-SpO baut auf WA auf. WA hat die wenigsten Abweichungen.

### Klassen (Book 2, Art. 4.2)

| Klasse | Regel |
|---|---|
| U15 | Wettkampf bis einschließlich dem Jahr des 14. Geburtstags |
| U18 | bis einschließlich dem Jahr des 17. Geburtstags |
| U21 | bis einschließlich dem Jahr des 20. Geburtstags |
| Women, Men | alle |
| 50+ | ab dem Jahr des 50. Geburtstags |

Je Wettkampf nur eine Klasse. Unterschied zum DSB: Rechnung nach dem Jahr des Geburtstags, keine Klasse ab 66.

### Bogenarten je Disziplin (Book 2, Art. 4.3)

| Bogenart | Scheibe | Feld | 3D |
|---|---|---|---|
| Recurve | ja | ja | nein |
| Compound | ja | ja | ja |
| Barebow | ja | ja | ja |
| Longbow | nein | nur Freizeitrunden (Fußnote zu 4.5.2.2) | ja |
| Traditional | nein | nur Freizeitrunden | ja |

Kategoriekürzel (Art. 4.4): Bogen plus Klasse plus Geschlecht, z. B. `RW`, `RU21M`, `C50W`, `BU15M`. Longbow und Traditional nur `LW`, `LM`, `TW`, `TM` ohne Altersklassen.

### Qualifikation Scheibe (Book 2, Art. 4.5.1.1)

| Entfernung | Halle oder Freiluft | Auflage | Bogenart und Klasse | Pfeile |
|---|---|---|---|---|
| 18 m | beides | 40 cm Recurve-Dreifach | Recurve, Barebow | 60 |
| 18 m | beides | 40 cm Compound-Dreifach | Compound | 60 |
| 30 m | Freiluft | 122 cm | Barebow U15 | 72 |
| 40 m | Freiluft | 122 cm | Recurve U15 | 72 |
| 40 m | Freiluft | 80 cm | Compound U15 | 72 |
| 50 m | Freiluft | 122 cm | Barebow | 72 |
| 50 m | Freiluft | 80 cm | Compound | 72 |
| 60 m | Freiluft | 122 cm | Recurve U18 und 50+ | 72 |
| 70 m | Freiluft | 122 cm | Recurve | 72 |

Außerhalb internationaler Turniere darf der Veranstalter Einfach- oder Dreifachauflage bzw. Einfach- oder 6-Ring-Auflage frei wählen, auch gemischt in einer Kategorie (Fußnoten 1 und 2).
Rekordrunden zusätzlich (Art. 5.3.1.1): 1440 Runde (144 Pfeile, Teilentfernungen 90, 70, 60, 50, 40, 30 m zu je 36 Pfeilen), Doppelrunden, 25 m (60 Pfeile). Welche Klasse welche vier 1440-Entfernungen schießt, steht nicht in Book 2. **Offen**, bei Bedarf in Book 6 suchen oder als freie Runde anlegen.

### Auflagen auf der Scheibe (Book 2, 7.2.3 und Appendix 4, Book 3, 11.1.2, gelesen am 06.12.2026)

- Book 3 11.1.2: Bei vier Auflagen schießt A oben links, B oben rechts, C unten links, D unten rechts. Bei vier vertikalen Dreifachauflagen A Spalte 1, B Spalte 3, C Spalte 2, D Spalte 4. Zwei Schützen auf zwei Auflagen: A links, B rechts. Die linke Hälfte gehört also A und C (wie SpO, 05 Abschnitt „Auflagen auf der Scheibe“).
- Book 2 7.2.3: 18 m mit 4 oder 2 vollen 40ern, 4 oder 2 vertikalen Dreifachauflagen, „2 vertical triples & 2 full“ (gemischt, Image 20), Dreiecksauflagen. 50 m Compound 3 oder 4 Auflagen 80 cm 6-Ring. 122 cm eine je Scheibe.

### Wertung (Book 2, Art. 8.1)

- 122 und 80 cm: 10 bis 1, innere 10 als X.
- 40 und 60 cm: Compound wertet nur die innere 10 als 10, der Rest des Gelb ist 9. Recurve und Barebow die normale 10. Wie beim DSB.
- Linie berührt zählt höher. Außerhalb M (Book 3, 12.2).

### Scorecards und Einspruch (Book 3, 12.1.1 und 12.4, Book 2, 3.12.3, gelesen am 05.12.2026)

- Zwei Scorecards je Scheibe, eine darf elektronisch sein. Bei Abweichung gilt die Papierkarte (12.1.1, 12.4.1).
- Schreiber und Athlet unterschreiben. Schießt der Schreiber selbst, unterschreibt ein anderer Athlet der Scheibe (12.4).
- Zwei Papierkarten weichen ab: Es gilt der niedrigere Pfeilwert (12.4.1).
- Summenfehler: Ist die Summe auf der Karte niedriger als die richtige Summe, gilt die niedrigere. Ist sie höher, gilt die richtige Summe. Fehlen auf der Papierkarte 10er und X, werden keine gezählt (12.4.1).
- Fehlende Unterschrift oder Summe: Der Veranstalter darf vor der nächsten Wettkampfphase um Berichtigung bitten (12.4.1).
- Einspruch gegen Ergebnisse, die das Weiterkommen betreffen: Absicht binnen 5 Minuten nach Ende der Runde oder des Matches (Book 2, 3.12.3.1). Aushangfrist vor Stechen und Finale in Apollon Neu deshalb 5 Minuten.

### Gleichstand (Book 3, 12.5.1 und 12.5.2)

| Fall | Reihenfolge |
|---|---|
| Lange Entfernung | mehr X, dann mehr 10er |
| Kurze Entfernung | mehr 10er, dann mehr 9er |
| Danach | gleichrangig. Nur für die Setzung im Finalbaum entscheidet ein Münzwurf |
| Einzug in die Finalrunde oder die besten 8 | Stechen. Einzel ein Pfeil, näher am Zentrum. Team ein Pfeil je Mitglied (Mixed 2), Gleichheit dann bester, dann zweitbester Pfeil |

Ob „10er“ die X einschließt, sagt der Text nicht ausdrücklich. Der Schießzettel führt 10er und X getrennt (Book 3, 12.4). Vorschlag: wie DSB (10er einschließlich X) und als Annahme im Javadoc vermerken.

### Finale Scheibe (Book 2, 4.5.1.2 und Book 3, 12.1.4)

| Bogenart | Einzel | Mixed | Team |
|---|---|---|---|
| Recurve, Barebow | 5 Sätze zu 3 Pfeilen, Sieg bei 6 | 4 Sätze zu 4 Pfeilen, Sieg bei 5 | 4 Sätze zu 6 Pfeilen, Sieg bei 5 |
| Compound | 5 Passen zu 3 Pfeilen kumulativ | 4 Passen zu 4 Pfeilen | 4 Passen zu 6 Pfeilen |

Ein Match mit Freilos findet nicht statt, der Vorhandene kommt weiter (Book 2, 4.5.1.2). Wer zu Beginn des Matches da ist, gewinnt gegen einen Gegner, der nicht antritt, ohne Pfeile (Book 3, 11.4.2).

Größe des Finalbaums 8, 16, 24, 32, 64 oder 104 mit Freilosen. Halle Einzel ab 32, Team und Mixed ab 16. Team 3 Schützen gleichen Geschlechts, Mixed eine Frau und ein Mann, je Mitglied 2 Pfeile.

### Feld (Book 2, 4.5.2.2 und Book 4)

24 Ziele zu 3 Pfeilen in Einheiten zu 12. Bekannt, unbekannt oder gemischt (dann unbekannt am ersten Tag). Qualifikation 2 Runden an aufeinanderfolgenden Tagen.

| Pflock | Kategorien |
|---|---|
| Gelb | Barebow U18, Longbow (Freizeit) |
| Blau | Recurve U18, Compound U18, Barebow, Barebow U21, Traditional (Freizeit) |
| Rot | Recurve, Recurve U21, Compound, Compound U21 |

| Auflage | Gelb bekannt | Blau bekannt | Rot bekannt | Gelb unbekannt | Blau unbekannt | Rot unbekannt |
|---|---|---|---|---|---|---|
| 20 cm | 5, 10, 15 m | 5, 10, 15 m | 10, 15, 20 m | 5 bis 10 m | 5 bis 10 m | 10 bis 15 m |
| 40 cm | 10, 15, 20 m | 15, 20, 25 m | 20, 25, 30 m | 10 bis 15 m | 10 bis 20 m | 15 bis 25 m |
| 60 cm | 20, 25, 30 m | 30, 35, 40 m | 35, 40, 45 m | 15 bis 25 m | 15 bis 30 m | 20 bis 35 m |
| 80 cm | 30, 35, 40 m | 40, 45, 50 m | 50, 55, 60 m | 20 bis 35 m | 30 bis 45 m | 35 bis 55 m |

Je Einheit 3 Ziele je Auflage (bekannt) bzw. 2 bis 4 (unbekannt). Wertung 6 bis 1 (Art. 8.2.1.2).
Gleichstand (Book 4, 22.3.1): mehr 6er, dann mehr 5er, dann gleichrangig. Um den Einzug in die Elimination wird gestochen (22.3.2).
Elimination die besten 24 (Freilose für die besten 8), Matches über 6 Ziele zu 3 Pfeilen. Halbfinale und Medaillen über 4 Ziele zu 3 Pfeilen (4.5.2.5 und 4.5.2.6).
Team: je ein Schütze jeder Bogenart desselben Geschlechts, ein Pfeil je Ziel (im 3D 4 Schützen, Book 2, 5.1.4 und Book 4, 20.3.2). Mixed: Mann und Frau einer Bogenart, je Ziel 2 Pfeile. Die besten 8 Teams schießen Matches über 4 Ziele (4.5.2.7).

### 3D (Book 2, 4.5.2.3 und 8.2.2)

24 Ziele zu 2 Pfeilen, alle unbekannt. Compound rot 5 bis 45 m. Barebow, Longbow, Traditional blau 5 bis 30 m.
Wertung 11, 10, 8, 5. Gleichstand mehr 11er, dann mehr 10er. Elimination wie Feld mit 6 Zielen zu 2 Pfeilen, Finale 4 Ziele zu 2 Pfeilen.

### Rekorde (Book 2, Art. 5)

Mindestens 1 Ring mehr. Bei voller Ringzahl ab 30 m mindestens ein X mehr. Gleichstand am selben Tag ergibt gemeinsame Halter.

---

## 2. DBSV (Deutscher Bogensport-Verband 1959), WKO 2026-1

Gegenüber der WKO 2025 neu: **Klasse U21**, Damen und Herren erst ab 22, eigene Teile für **FeWa** (kombinierte Feld- und Waldrunde), **Bundesliga** und **Verbandspokal**. Kb heißt **Kompositbogen**.

### Sportjahr (WKO 1.9)

Sportjahr ist das Kalenderjahr. Vorgeschaltete Meisterschaften dürfen in der Halle ab Oktober, bei Feld, Wald und 3D nach der letzten DM des Vorjahres stattfinden. Dann gilt die Klasse am 1. Januar des folgenden Sportjahres.
Anders als beim DSB gibt es keine Einschränkung auf Ebenen unterhalb der Landesmeisterschaft. Im Fachkern daher eine eigene Regel je Regelwerk.

### Altersklassen (WKO 1.11), jeweils männlich und weiblich

| Klasse | Alter, das im Sportjahr vollendet wird |
|---|---|
| U10 | bis 10, nur bis Landesmeisterschaft |
| U12 | 11 und 12 |
| U15 | 13 bis 15 |
| U18 | 16 bis 18 |
| U21 | 19 bis 21 |
| Damen, Herren | 22 bis 50 |
| Ü50 | 51 bis 65 |
| Ü65 | ab 66 |
| Ü35 | 36 bis 50, nur Bogenlaufen |

Höhere Klasse auf Wunsch erlaubt (1.11.3). Höchste Klasse ist Damen bzw. Herren, abgestuft dann Ü50 und Ü65 bzw. U21, U18, U15, U12.

### Klasseneröffnung (WKO 1.11.2)

Bei Meisterschaften wird eine Klasse nur gewertet, wenn mindestens 5 Schützen gemeldet sind, bei U12 bis U21 mindestens 3. Mannschaftswertung ab 3 Mannschaften.
Nicht eröffnet: Start in der nächsthöheren Klasse bis zur höchsten. Geht auch das nicht, Einordnung in dieselbe Altersklasse des anderen Geschlechts. Schießt die höhere Klasse andere Entfernungen oder Auflagen, erhalten die zwei Besten der nicht eröffneten Klasse auf Wunsch eine Wildcard für die höhere Klasse.
Landesverbände dürfen bei der Klasseneröffnung abweichen (1.10.3). Also einstellbar machen.

### Bogenklassen (WKO Teil 2)

| Kürzel | Bogen | Gruppe | Faktor Feld-, Wald- und 3D-Finale |
|---|---|---|---|
| Cu | Compound unlimited | mit Visier (BmV) | 0,67 |
| Rc | Recurve | mit Visier (BmV) | 0,70 |
| Cb | Compound blank | ohne Visier (BoV) | 0,75 |
| Bb | Blankbogen | ohne Visier (BoV) | 0,75 |
| Jb | Jagdbogen | ohne Visier (BoV) | 0,80 |
| Lb | Langbogen | ohne Visier (BoV) | 0,90 |
| Pb | Primitivbogen | ohne Visier (BoV) | 1,00 |
| Kb | Kompositbogen | ohne Visier (BoV) | 1,00 |

Faktoren aus der Tabelle in 7.5.1, 8.6.1, 9.5 und 10.8.1 (Bild, PDF-Seiten 89, 100, 112, 122).

### Mannschaften (WKO 1.13)

3 Schützen eines Vereins, gleicher Pflock bzw. gleiche Auflage, gleiche Bogenklasse und eine der Altersstufen U12 bis U21, Damen und Herren, Ü50 und Ü65. Abweichungen regelt die Ausschreibung.
Feld: Mannschaften je Bogenklasse, U-Klassen dürfen bei den Erwachsenen mitschießen, keine eigene U-Wertung (7.1.3).
Mannschaftsfinale nur ab 4 Mannschaften (3.8.2, 4.8.2, 5.8.2, 6.8.2).

### 144er Runde im Freien (WKO Teil 3)

4 Entfernungen zu je 36 Pfeilen. Passen zu 3 oder 6 Pfeilen, 2 bzw. 4 Minuten. Auch halbe Runde (18 Pfeile je Entfernung) und Short Metric (die zwei kürzesten Entfernungen).
Gleichstand (3.7): mehr 10er einschließlich X, dann mehr X, dann gleichrangig.

Entfernungen und Auflagen (Tabelle 3.1.1, Spalten aus `pdftotext -layout` zugeordnet). Die erste Entfernung wird mit 3 Pfeilen je Passe geschossen.

| Klasse | 1. | 2. | 3. | 4. |
|---|---|---|---|---|
| U10 Rc, Cu (Eintagesturnier) | 20 m 80 cm | 20 m 122 cm | | |
| U12 Rc, Cu (Eintagesturnier) | 20 m 80 cm | 30 m 122 cm | | |
| U12 Rc, Cu (Zweitagesturnier) | 20 m 80 cm | 20 m 80 cm | 30 m 122 cm | 30 m 122 cm |
| U15 Rc, Cu | 20 m 80 Spot | 30 m 80 cm | 40 m 122 cm | 50 m 122 cm |
| U18 w und m, Ü50 w Rc und Cu, Ü65 m Rc und Cu | 30 m 80 Spot | 40 m 80 cm | 50 m 122 cm | 60 m 122 cm |
| U21 w und m, Damen, Ü50 m Rc und Cu | 30 m 80 Spot | 50 m 80 cm | 60 m 122 cm | 70 m 122 cm |
| Herren Rc und Cu | 30 m 80 Spot | 50 m 80 cm | 70 m 122 cm | 90 m 122 cm |
| Ü65 w Rc und Cu | 20 m 80 Spot | 30 m 80 cm | 40 m 122 cm | 50 m 122 cm |
| U10 alle BoV | wie U10 Rc | | | |
| U12 alle BoV | wie U12 Rc | | | |
| U15 alle BoV, U18 bis Ü65 Pb und Kb | 20 m 80 cm | 20 m 80 cm | 30 m 122 cm | 30 m 122 cm |
| U18 bis Ü65 Cb, Bb, Jb, Lb | 20 m 80 cm | 30 m 80 cm | 40 m 122 cm | 50 m 122 cm |

Die letzte Zeile ist am PDF (Teil 3, Seite 1) bestätigt. Der Spot ist eine 80-cm-Auflage mit Werten 10 bis 5.

### Halle (WKO Teil 4)

Auflagen auf der Scheibe (WKO 4.1.3, gelesen am 06.12.2026): Mehrere Auflagen je Scheibe wie bei WA. „Es ist zulässig, Bogensportler A und C auf im Block angebrachte Auflagen und Bogensportler B und D auf senkrecht angebrachte Dreifachauflagen schießen zu lassen und umgekehrt.“ Bei zwei Auflagen nebeneinander schießen die links vom Pflock stehenden auf die linke Auflage (WKO 8.4).


60 Pfeile in 2 Durchgängen zu 30, Passe 3 Pfeile, ein Tag, 18 m oder 25 m. Cu wertet als 10 nur den kleinen Innenring (4.3.1).
Gleichstand (4.7): mehr 10er, dann mehr 9er, dann gleichrangig.

| Klasse | 18 m | 25 m |
|---|---|---|
| U10, U12 Rc und Cu | 80 cm | 122 cm |
| U15 Rc | 60 cm | 80 cm |
| U15 Cu | 60er Spot | 80 cm |
| U18 Rc, Ü50 Rc, Ü65 Rc | 40 cm | 60 cm |
| Damen und Herren Rc und Cu, U18 Cu, U21 Rc und Cu, Ü50 Cu, Ü65 Cu | 3er Spot | 60er Spot |
| U10, U12 alle BoV, U15 Jb, Lb, Pb, Kb | 80 cm | 122 cm |
| U15 Cb, Bb, ab U18 Jb, Lb, Pb, Kb | 60 cm | 80 cm |
| ab U18 Cb, Bb | 40 cm | 60 cm |

Sonderscheibenbilder bei Meldefehlern oder Nachrückern, höchstens 2 Scheiben je Gruppe, im Turnierbericht vermerken (4.1.3.1). Passt zur Auflage je Teilnehmer in Apollon.

### 720er Runde (WKO Teil 5)

72 Pfeile in 2 Durchgängen zu 36, Passe 6 Pfeile, 122 cm. Gleichstand wie 144er (5.7).
Rc und Cu: U10 20 m, U12 30 m, U15 40 m, U18 60 m, U21 70 m, Damen und Herren 70 m, Ü50 60 m, Ü65 50 m.
Bögen ohne Visier (am PDF Teil 5, Seite 1 geprüft): U10, U12 alle BoV 20 m. U15 alle BoV und U18 bis Ü65 Pb, Kb 30 m. U18 bis Ü65 Cb, Bb, Jb, Lb 40 m.

### 900er Runde (WKO Teil 6)

3 Entfernungen zu je 30 Pfeilen, Passe 6 Pfeile, die kürzeste auch mit 3 Pfeilen. 122 cm. Gleichstand wie 144er (6.7).

| Klasse | 1. | 2. | 3. |
|---|---|---|---|
| U15 Rc, Cu | 40 m | 30 m | 20 m |
| ab U18 bis Ü65 Rc, Cu | 60 m | 50 m | 40 m |
| ab U15 bis Ü65 Cb, Bb, Jb, Lb | 40 m | 30 m | 20 m |
| ab U15 bis Ü65 Pb, Kb | 30 m | 30 m | 20 m |

### Finale Scheibe und Halle (WKO 3.8, 4.8, 5.8, 6.8)

Einzel im Satzsystem, 3 Pfeile, Sieg bei 6, bei 5:5 ein Pfeil. Mannschaft 3 Schützen, bis 4 Sätze, Sieg bei 5, bei 4:4 ein Pfeil je Mitglied. Mannschaftsfinale ab 4 Mannschaften.

### Feldrunde (WKO Teil 7)

Einheiten zu 4 Ständen (80, 60, 40, 20 cm). Qualifikation und DM 24 Stände, außer DM auch 12, die nach dem ersten Durchgang umgestellt werden. Mindestens 3 Einheiten bekannt und 3 unbekannt. Passe 3 Pfeile. Wertung 6 bis 1.

Pflöcke (7.2.2, am PDF Seite 84 geprüft):

| Pflock | Bogenklassen |
|---|---|
| Rot | Rc, Cu ab U21 bis Ü65 |
| Blau | Rc, Cu U18. Cb, Bb, Jb, Lb ab U21 bis Ü65 |
| Weiß | Cb, Bb, Jb, Lb U18. Pb, Kb ab U18 bis Ü65 |
| Gelb | alle Bogenklassen U12 und U15 |

U10 steht nicht in der Tabelle. Apollon nimmt Gelb (vom Anwender bestätigt, 04 Nr. 32). Pflöcke dürfen kombiniert werden.

Entfernungen bekannt (7.2.6) und unbekannt (7.2.5, PDF Seite 85 geprüft), Gelb, Weiß, Blau, Rot in Metern:

| Auflage | bekannt | unbekannt |
|---|---|---|
| 20 cm | 5-10-15, 5-10-15, 5-10-15, 10-15-20 | 5 bis 10, 5 bis 10, 5 bis 10, 5 bis 15 |
| 40 cm | 10-15-20, 10-15-20, 15-20-25, 20-25-30 | 10 bis 15, 10 bis 20, 10 bis 20, 15 bis 25 |
| 60 cm | 10-20-25, 15-25-30, 30-35-40, 35-40-45 | 10 bis 20, 15 bis 25, 15 bis 30, 20 bis 35 |
| 80 cm | 15-25-30, 25-30-35, 40-45-50, 50-55-60 | 15 bis 25, 20 bis 35, 30 bis 45, 35 bis 55 |

Gleichstand (7.4.5): mehr 5er und 6er zusammen, dann mehr 6er, dann gleichrangig. **Anders als WA und DSB.**

### Waldrunde (WKO Teil 8)

28 unbekannte Stände (außer DM auch 14), je 7 Ziele in 4 Größen. Bis 3 Pfeile, der erste Treffer zählt, Pfeile nach Nummer in aufsteigender Reihenfolge.

| Treffer | 1. Pfeil | 2. Pfeil | 3. Pfeil |
|---|---|---|---|
| Innere Killzone | 15X | 10X | 5X |
| Äußere Killzone | 15 | 10 | 5 |
| Körper | 12 | 7 | 2 |

Gleichstand (8.5.5): mehr 15er einschließlich 15X, dann mehr X, dann gleichrangig.

### FeWa (WKO Teil 9)

Kombinierte Feld- und Waldrunde, am PDF gelesen (Teil 9, Seiten 1 bis 12). Alle Ziele auf unbekannte Entfernung.

- Eine Einheit hat vier Stände mit Feldauflagen 80, 60, 40 und 20 cm und Tierbildern der Kategorien 1 bis 4 im Wechsel (9, Einleitung). Qualifikation und DM 24 Stände, außer DM auch 12, die nach dem ersten Durchgang geändert werden (9.2).
- Klassen und Bogenklassen wie Teil 1 und 2 (9.1.1, 9.1.2). Mannschaften je Bogenklasse, U-Klassen dürfen bei den Erwachsenen mitschießen (9.1.3).
- Pflöcke wie im Feld (9.2.2).
- Passen zu 3 Pfeilen (9.3.2).
- Feldziele: alle Pfeile zählen, 6 bis 1 (9.4.2). Waldziele: der erste zählende Treffer wie in der Waldrunde, 15X, 10X, 5X, 15, 10, 5, 12, 7, 2 (9.4.1.2).
- Gleichstand (9.4.5): Feldauflagen mehr 5er und 6er, dann mehr 6er. Waldauflagen mehr 15er einschließlich 15X, dann mehr X. Danach gleichrangig. In welcher Reihenfolge Feld- und Waldzähler gelten, sagt der Text nicht. Apollon nimmt Feld vor Wald und kann nur drei Zähler führen, die X der Waldziele fehlen (Annahme).
- Finale über alle Bogenklassen ab U18 wie im Feld (9.5), Stände mit 20er und 40er Auflagen und Tieren der Kategorien 1 und 2 (9.5.2).
- Apollon erfasst die 12 Feldziele als 1. Durchgang und die 12 Waldziele als 2. Durchgang (Annahme, weil Feld- und Waldziele verschieden eingegeben werden).

### 3D Wald- und Jagdrunde (WKO Teil 10)

Einheiten zu 4 Tieren der Kategorien 1 bis 4. Waldrunde bis 3 Pfeile, der erste Treffer zählt. Jagdrunde 1 Pfeil. Qualifikationsergebnis aus beiden Runden desselben Turniers (1.12.2).

| Treffer | Wald 1. Pfeil | Wald 2. Pfeil | Wald 3. Pfeil | Jagd |
|---|---|---|---|---|
| Innere Killzone | 15 | 10 | 5 | 15 |
| Äußere Killzone | 15 | 10 | 5 | 12 |
| Körper | 12 | 7 | 2 | 7 |

Im 3D gibt es anders als in der Waldrunde **kein X** (10.5). Nur die dem Schützen zugewandte Killzone zählt.
Gleichstand (10.7.4): höhere Punktzahl der Jagdrunde, dann mehr 15er der Waldrunde, dann gleichrangig.

### Finale Feld, Wald, FeWa, 3D (WKO 7.5, 8.6, 9.5, 10.8)

Freiwillig, für U18 bis Ü65 **über alle Bogenklassen** gemeinsam.
1. Ergebnis jeder Person mal Bogenfaktor (Tabelle oben), bei Frauen zusätzlich mal 1,1.
2. Die 16 Besten nach diesem Wert.
3. Paarung 1-16, 9-8, 5-12, 13-4, 3-14, 11-6, 7-10, 15-2. Sieger Match 1 gegen Sieger Match 2 usw. Großes und kleines Finale.
4. Je Match 4 Pfeile, ein Pfeil je Stand, in 2 Minuten. Der Bessere aus der Qualifikation wählt die Zielgruppe.
5. Gleichstand: ein Pfeil in 30 s auf die weiteste Entfernung, näher an der Mitte gewinnt.

### Bundesliga (WKO Teil 13)

Matchliga mit 10 Vereinsmannschaften. Hinrunde und Rückrunde an je einem Wochenende, jeder gegen jeden. Je Satz (Begegnung zweier Mannschaften) treten 4 gegen 4 Schützen an, jeder gegen jeden (16 Spiele). Je Spiel 6 Pfeile in 4 Minuten auf 70 m, 122 cm. Gewonnenes Spiel 1 Spielpunkt. Ab 9 Spielpunkten 2 Satzpunkte, bei 8:8 je 1. Höchstens 3 Herren oder U21 m (19 bis 50 Jahre) je Spiel. Gleichstand im Spiel: ein Pfeil, dann Abstand zum Zentrum. Kader 4 bis 10 Schützen, höchstens 2 Wechsel je Satz. Tabelle in 13.4.

### Ergebnisse und Meisterschaften

- Einspruchsfrist endet 15 Minuten nach dem ersten Aushang, das Ende steht auf Seite 1 der Ergebnisliste (1.10.4).
- Wertungskarten (1.6.7, gelesen am 05.12.2026): Zwei Karten, die handschriftliche gilt. Geht eine Karte verloren, kann das Ergebnis verfallen. Unvollständige oder nicht unterschriebene Karten muss der Veranstalter nicht annehmen. Bei Unstimmigkeit im Gesamtergebnis gilt das niedrigere. Offensichtliche Fehler darf der Veranstalter berichtigen.
- Für die DM braucht jeder Start ein eigenes Qualifikationsergebnis. Ein Verein je Wettbewerb und Sportjahr (1.12).
- Rekorde regelt die WKO nicht.

---

## 3. IFAA mit DFBV

Für Deutschland gilt die Sportordnung des DFBV (Fassung September 2026). Werte unten aus der DFBV-SpO, Abweichungen zum IFAA Book of Rules 2021 sind vermerkt.

### Stilarten (DFBV 3, IFAA Book of Rules F)

| Code | Kürzel | Stil |
|---|---|---|
| 0 | LB | Longbow |
| 1 | FU | Freestyle Unlimited |
| 2 | FS-R | Freestyle Limited Recurve |
| 3 | FS-C | Freestyle Limited Compound |
| 4 | BB-R | Barebow Recurve |
| 5 | BB-C | Barebow Compound |
| 6 | BH-R | Bowhunter Recurve |
| 7 | BH-C | Bowhunter Compound |
| 8 | BU | Bowhunter Unlimited |
| 9 | BL | Bowhunter Limited |
| A | HB | Historical Bow |
| B | TRB | Traditioneller Recurvebogen |

### Altersklassen (DFBV 4)

**Maßgeblich ist das am ersten Wettkampftag vollendete Lebensjahr**, nicht das Sportjahr. In Ligen der erste Tag des Finales.

| Code | Klasse | Alter | Wahl |
|---|---|---|---|
| 1, 2 | Erwachsene Herren, Damen (AM, AF) | 21 bis vor 55 | |
| 3, 4 | Junge Erwachsene (YAM, YAF) | 17 bis vor 21 | oder Erwachsene |
| 5, 6 | Junioren (JM, JF) | 13 bis vor 17 | oder Junge Erwachsene oder Erwachsene, Entfernung dann der Klasse |
| 7, 8 | Schüler (CM, CF) | bis vor 13 | |
| A, B | Junge Senioren (VM, VF) | 55 bis vor 65 | oder Erwachsene |
| C, D | Senioren (SM, SF) | ab 65 am ersten Tag | oder Junge Senioren oder Erwachsene |
| M, F | Profis | nur Freestyle | |

Wettbewerbsklasse ist Stilart plus Altersklasse, z. B. Longbow Herren `01` (DFBV 5.1). Die Wahl der Klasse gilt nur für dieses Turnier.
Leistungsklassen A, B, C (IFAA) kennt der DFBV nur über die Score Records und Classification Card (6.10). Für Apollon vorerst nicht umsetzen.

### Runden und Wertung

| Runde | Aufbau | Wertung | Fundstelle |
|---|---|---|---|
| Halle (DM) | 2 Tage, je 2 Runden zu 6 Passen zu 5 Pfeilen (je Tag 60). 20 yd (18,30 m), Schüler 10 yd. 4 Minuten je Passe. Paare AB unten, CD oben, nach 6 Passen über Kreuz | Vollscheibe 40 cm 5 bis 1. Spotscheibe (5 Spots zu 16 cm) 5 und 4, Wahl je Teilnehmer bei der Anmeldung, zwei Pfeile in einem Spot: der höhere zählt nicht | DFBV 6.6.1 bis 6.6.8 |
| Flint | 2 Einheiten zu 7 Passen zu 4 Pfeilen, 6 Entfernungen von 20 ft bis 30 yd, 20 und 35 cm, Schüler 35 und 50 cm | 5, 4, 3 | 6.6.10 |
| Verkürzte Flint | 7 Passen zu 4 Pfeilen, zweimal. 50, 20, 60, 40, 45, 30 ft und Walk-up 60 bis 30 ft | 5, 4, 3 | 6.6.11 |
| Feld | Einheit 14 Ziele, 4 Pfeile je Ziel, Auflagen 65, 50, 35, 20 cm, Entfernungen in Yards (Tabelle 6.7.3.1) | 5, 4, 3 | 6.7.3 |
| Jagd | Einheit 14 Ziele, 4 Pfeile, Auflage schwarz mit weißem Zielpunkt (Tabelle 6.7.4.1) | 5, 4, 3 | 6.7.4 |
| Tierbild bekannt | Einheit 14 Ziele, bis 3 Pfeile, der erste Treffer zählt (Tabelle 6.7.5.1) | Bild in 6.7.6.7. IFAA: Kill 20, 16, 12. Wound 18, 14, 10 | 6.7.5, 6.7.6 |
| 3D Drei-Pfeil (unbekannt) | Einheit 14 Ziele, bis 3 Pfeile | Kill 20, 14, 8. Vital 18, 12, 6. Wound 16, 10, 4 (1., 2., 3. Pfeil) | 6.7.8 |
| 3D Hunter (Ein-Pfeil) | Einheit 14 Ziele, 1 Pfeil | Bild in 6.7.9.4. IFAA: Kill 20, Vital 16, Wound 10 | 6.7.9 |
| 3D Doppelhunter (Zwei-Pfeil) | Einheit 14 Ziele, 2 Pfeile, beide zählen | je Pfeil Kill 10, Vital 8, Wound 5 | 6.7.10 |
| Field Hunter mixed | 4 Entfernungen je Feld, Jagd, Tierbild | wie die Teilrunden | 6.7.6.8 |
| International | Jagdauflagen | 5, 4, 3 | 6.8.1 |

Achtung: Die 3D-Drei-Pfeil-Wertung des DFBV hat drei Zonen und andere Werte als die IFAA-Tierbildrunde. Die Bilder in 6.7.6.7 und 6.7.9.4 vor dem Bau ansehen.

Pflöcke: Feld Erwachsene, Junge Erwachsene, Senioren weiß, Junioren blau, Schüler schwarz. Jagd rot, blau, schwarz. Tierbild und 3D gelb, blau, schwarz. Junioren und Schüler bekommen einen Zusatzmarker in der Farbe der Erwachsenen.
Entfernungen der Feld-, Jagd- und Tierbildrunde stehen in den Tabellen 6.7.3.1, 6.7.4.1 und 6.7.5.1 (Yards, mit Spalten Erwachsene, Junioren, Schüler). Mit `pdftotext -layout` gut lesbar.
Gruppen mindestens 3 Teilnehmer (6.7.1.5). Bei Meisterschaften alle einer Gruppe in derselben Wettbewerbsklasse (6.3.2).

### Auflagen auf der Scheibe (DFBV 6.6.5.5 und 6.7.2, gelesen am 06.12.2026)

Halle: vier Auflagen je Scheibe, Vollscheibe oder Spotscheibe (6.6.5.5). Ob beide auf einer Scheibe hängen dürfen, steht dort nicht. Vom Anwender bestätigt (31.12.2026) gilt die Hälftenregel wie beim DSB (04, Entscheidungen der neunten Runde). Feld 50 cm: bei zwei Auflagen Teilnehmer 1 und 3 links, 2 und 4 rechts (6.7.2.5).

### Gleichstand (DFBV 7.1.4)

| Disziplin | Reihenfolge |
|---|---|
| Halle | mehr getroffene Pfeile, dann mehr X, dann mehr 5er, dann K.O.-Runde |
| Feld und Jagd | mehr getroffene Pfeile, dann mehr X, dann mehr 5er, dann K.O.-Runde |
| Bowhunter | mehr getroffene Pfeile, dann mehr Kill, dann mehr Vital, dann K.O.-Runde |

**Neu für Apollon:** „Zahl der Treffer“ als Kriterium und ein X auf Feldauflagen, das nur für den Gleichstand zählt.
K.O.-Runde (7.2): eine Passe zu 5 Pfeilen (Halle) bzw. 4 Pfeilen, 20 yd (Schüler 10 yd), Spot-Auflage, 4 Minuten. Danach Stechen mit einem Pfeil in 1 Minute, Abstand zur Mitte. Gilt einzeln und für Mannschaften. Erst danach gleichrangig (7.1.5).

### Ergebniskarte und Protest (DFBV 6.3 und 9.6, IFAA Art. 2 B und 18, gelesen am 05.12.2026)

- Nr. 1 der Gruppe ist Target Captain, Nr. 2 und 3 sind Schreiber (DFBV 6.3.3.1). Mehrheitsentscheid über einen Pfeilwert ist endgültig (6.3.5).
- Beide Schreiber tragen die Punkte in die Ergebniskarte ein, führen die laufende Summe und vergleichen (6.3.18, 6.3.19). IFAA Art. 18 schreibt das Formular der Scorecard vor.
- Unterschrift und Summenfehler regeln DFBV und IFAA nicht. Es gilt die Regel des Anwenders (07 Phase D): Der Papierzettel führt, ohne beide Unterschriften kein amtliches Ergebnis (04 Nr. 37). Für Summenfehler nimmt Apollon Neu wie bei WA die niedrigere Summe, wenn sie auf dem Zettel steht, sonst die richtige.
- Protest schriftlich in der offiziellen Protestzeit, sie endet eine Stunde nach Abgabe der letzten Score Karte (DFBV 9.6). IFAA: spätestens eine Stunde nach Ende des Schießens des Tages (Art. 2 B). Aushangfrist in Apollon Neu deshalb 60 Minuten.

### Mannschaften (DFBV 7.1)

- **Stilartmannschaft:** 3 Teilnehmer eines Vereins derselben Stilart. Wertung Junge Erwachsene bis Senioren bzw. Schüler und Junioren, jeweils männlich und weiblich. Summe der Einzelergebnisse.
- **Mixed Mannschaft (7.1.2):** 5 Teilnehmer, auch aus verschiedenen Vereinen (7.1.2.1), vor Ort gebildet, mindestens 3 Stilarten und mindestens 2 Visierstile, ab Junge Erwachsene. Schüler und Junioren eigene Wertung. Jedes Einzelergebnis wird mit einem Multiplikator gewichtet: Mittelwert der ersten 5 Plätze der besten Wettbewerbsklasse geteilt durch den Mittelwert der eigenen Klasse, auf 2 Nachkommastellen.
- **Profimannschaft:** für die Pro Archery Tour.
- Ehrung ab 2 Mannschaften (8.2.2).

### Meistertitel, Limit, Rekorde (DFBV 2, 8)

- In Halle und Feld und Jagd wird ein **Einzelstarter** nur Deutscher Meister, wenn er das **Limit** seiner Wettbewerbsklasse erreicht (ausgenommen Schüler, 8.1.2). Zwei Starter Gold und Silber, drei Gold, Silber, Bronze.
- Wer in den letzten 18 Monaten international für einen anderen IFAA-Verband gestartet ist, wird gewertet, aber nicht Deutscher Meister.
- Rekorde nur bei RM und DM Halle sowie RM und DM Feld und Jagd, für alle Wettbewerbsklassen. Werden Scheiben aus der Wertung genommen, zählt ein Rekord nur, wenn er auch ohne sie besteht. Höhere internationale Ergebnisse von DFBV-Startern gelten auch als nationaler Rekord.
- Teilnahme an der DM nur mit 2 Eintragungen in der Score Card aus den letzten 24 Monaten zum Zeitpunkt der Anmeldung (außer Schüler, 6.1.3).
- Ergebnisse von Ligen und Meisterschaften zählen nur mit gültiger Mitgliedsnummer zum Zeitpunkt des Turniers, nachgetragen wird nichts (6.10.3). Gaststarter werden in den Ligen nicht eingetragen (6.10.2). Für Apollon: Mitgliedsnummer am Schützen (Feld `passnummer` reicht) und Kennzeichen „Gaststarter“ am Start. Die Ergebnisliste weist Gaststarter aus.

### Ligen (DFBV 6.9)

Ringligen, keine Matchligen: Feldbogenliga (2 Standardrunden Field Hunter mixed), Bowhunterliga (Doppelhunter, zwei Durchgänge, 450 yd je Einheit), Hallenliga (verkürzte Flint, zwei Durchgänge). Die Ergebnisse zählen für die Qualifikation zur DM.

### Finale

Der DFBV kennt keine K.O.-Finals wie DSB und WA. Die K.O.-Runde dient nur der Auflösung von Gleichständen.

---

## 4. Was das für den Fachkern bedeutet

| Thema | Heute (DSB) | Nötig |
|---|---|---|
| Runden | 4 feste Typen | Runden je Regelwerk, z. B. DBSV 144er, 900er, Wald, FeWa, 3D Jagd. DFBV Flint, Tierbild, Doppelhunter |
| Altersklassen | DSB-Enum | eigene Altersregel je Regelwerk: WA Jahr des Geburtstags, DBSV Alter im Sportjahr, DFBV Alter am ersten Wettkampftag |
| Wahl der Altersklasse | Höhermeldung je Sportjahr | DBSV höhere Klasse auf Wunsch. DFBV Wahl einer älteren Klasse nur für dieses Turnier |
| Bogenarten | DSB-Enum | je Regelwerk und Disziplin (WA Longbow nur 3D) |
| Gleichstand | zwei Zähler | Liste von Kriterien: Anzahl Werte (auch zusammengefasst wie DBSV 5+6), **Anzahl Treffer** (DFBV), Summe einer anderen Runde (DBSV 3D), **K.O.-Runde** als Sonderverfahren (DFBV) |
| Pfeilwert | ein Wert je Pfeil | zusätzlich Zone und Pfeilnummer mit Abbruch beim ersten Treffer (DBSV Wald und 3D, DFBV Tierbild und 3D Drei-Pfeil). X nur für den Gleichstand (DFBV Feld, Halle) |
| Spot-Regeln | Auflage je Teilnehmer | DFBV: Spot frei wählbar, zwei Pfeile in einem Spot zählen den niedrigeren |
| Finale | Satzsystem, kumulativ | zusätzlich DBSV-Finale über alle Bogenklassen mit Bogenfaktor und Damenfaktor 1,1. DFBV kein Finale |
| Klasseneröffnung | keine | DBSV mindestens 5 bzw. 3, Aufrücken, dann anderes Geschlecht, Wildcard |
| Mannschaft | SpO und freie Regel | DFBV Mixed Mannschaft zu 5 mit Multiplikator je Klasse |
| Meistertitel | keine Bedingung | DFBV Limit für Einzelstarter |
| Liga | keine | DBSV Bundesliga als Matchliga. DFBV Ringligen |
| Entfernungseinheit | Meter | DFBV und IFAA Yards und Feet |
| Schusszettel | Zettel gilt bei Abweichung | Status je Ergebnis (vorläufig, Zettel erfasst, amtlich, beanstandet), Zettelregel für Summenfehler je Regelwerk, Aushangfrist vor Stechen und Finale: DSB 20, WA 5, DBSV 15, IFAA 60 Minuten |
