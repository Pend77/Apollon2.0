# Offene Aufgaben nach Phase K (Stand 06.12.2026)

Erledigt sind die Phasen A bis G1, I und K1 bis K5. Turnier ohne Tablets am 06.12.2026 im Browser durchgeklickt.
Jeder Block unten ist ein Befehl für Claude Code (in VS Code in das Eingabefeld kopieren). Reihenfolge von oben nach unten.

## Reihenfolge

| Nr. | Aufgabe | Quelle | Voraussetzung |
|---|---|---|---|
| 1 | K6 Entfernungen zur Schießleitung sortiert | `09` K6 | Entscheidung Nr. 60 |
| 2 | Dokumente abgleichen (veraltete Einträge in `04`) | `04`, `README` | keine |
| 3 | H1 Mixed-Teams von Hand | `07` H1 | keine |
| 4 | H2 Reine Mannschaftsturniere | `07` H2 | keine |
| 5 | Mannschaften: Klassen zusammenfassen, Start in höherer Klasse | `04` Nr. 13, SpO 0.7.1.1 | Entscheidung |
| 6 | G2 Modulares Turnier bauen | `02_Wizards` Entwurf, `04` Nr. 48 bis 53 | nach H1, H2 |
| 7 | Feld und 3D: Pflock je Klasse | `04` Nr. 10 | SpO Teil Feld und 3D, DBSV U10 (Nr. 32) |
| 8 | Meldekette: mehrere untere Meisterschaften zusammenführen | `04` Nr. 3 | keine |
| 9 | Urkunden und restliche Drucksachen als PDF | `04` Nr. 4 und 16 | keine |
| 10 | Import der alten .mdb | `04` Nr. 6 | Freigabe Jackcess (neue Bibliothek) |
| 11 | J1 Hilfe im Programm | `07` J1 | am Ende, wenn die Oberfläche steht |
| 12 | A3 Design auf alle Seiten | `07` A3 | Freigabe des Entwurfs `/entwurf` durch den Anwender |
| 13 | H3 Liga | `07` H3 | Ligaordnungen DSB und Landesverband (Nr. 30) |

## Aufgaben des Anwenders (nicht Claude Code)

- Entwurf A3 unter `/entwurf` ansehen und freigeben oder Änderungen nennen.
- Ligaordnung DSB und Landesverband besorgen und in `Regelwerke/` ablegen (Nr. 30).
- Sportordnung des DSB als PDF in `Regelwerke/DSB/` ablegen, falls noch nicht geschehen.
- DBSV fragen, von welchem Pflock U10 im Feld schießt (Nr. 32).
- bogenfax.de und Detlev Ahlers (Nr. 1 und 2).
- Phase E auf dem eigenen Rechner testen, KI einmal mit echtem Schlüssel und echten Dokumenten probieren.
- Prüfen: Nr. 56 wurde von Claude Code am 06.12.2026 berichtigt. Linke Hälfte A und C, rechte Hälfte B und D (A und B schießen gleichzeitig nebeneinander). Stimmt das mit der Praxis im Verein überein? Ja, vom Anwender bestätigt am 27.12.2026.

---

## Befehle für Claude Code

### Befehl 1: K6 Schießleitung

```
Lies docs/09_Phase_K_Auflagen_und_Zettel.md Aufgabe K6 und setze sie um.
Frag mich vorher die Entscheidung Nr. 60 (Sortierung auch in der Halle?) und trag die Antwort in docs/04_Offene_Fragen.md ein.
Schau in SpO und WA Book 3 nach einer Fundstelle zum Aufbau des Feldes und zur Position der Schießleitung. Gibt es keine, kennzeichne es als Anforderung des Anwenders.
Danach mvnw clean verify, committen, fortschritt.md, CLAUDE.md, 01_Funktionslandkarte.md und README nachziehen.
Zum Schluss im Browser W3 mit einem Freiluftturnier mit 70, 60, 50 und 30 m einmal mit LINKS und einmal mit RECHTS durchklicken und den Auflagenplan ansehen.
```

### Befehl 2: Dokumente abgleichen

```
Gleich docs/04_Offene_Fragen.md, README.md (Todo), CLAUDE.md und docs/01_Funktionslandkarte.md mit dem Code ab.
Einträge, die als offen stehen, aber erledigt sind, auf erledigt setzen mit Verweis auf Phase oder Commit. Beispiele zum Prüfen: Nr. 15 Mannschafts- und Mixed-Finale, Nr. 27 Apache POI, Nr. 16 Drucksachen als PDF, Nr. 26 Lizenzhinweis.
Nichts am Code ändern. Am Ende eine kurze Liste, was wirklich noch offen ist, unten in docs/10_Offene_Aufgaben.md ergänzen.
Committen.
```

### Befehl 3: H1 Mixed-Teams von Hand

```
Setze Aufgabe H1 aus docs/07_Neue_Anforderungen.md um (Mixed-Teams in W2 von Hand zusammenstellen).
Eine Frau und ein Mann desselben Vereins und derselben Bogenart. Die automatische Bildung bleibt Vorschlag, von Hand gebildete Teams werden nie überschrieben.
Änderungen protokollieren (A2). Tests im Fachkern, Server und Oberfläche.
Danach mvnw clean verify, committen, Dokumente nachziehen, im Browser durchklicken.
```

### Befehl 4: H2 Reine Mannschaftsturniere

```
Setze Aufgabe H2 aus docs/07_Neue_Anforderungen.md um.
Prüfe vorher, wie das mit dem Entwurf G2 in docs/02_Wizards.md (Baustein Mannschaftswertung) zusammenpasst, und baue so, dass G2 später darauf aufsetzen kann.
Scheibenplan: eine Mannschaft auf eine Scheibe, Hälftenregel aus K1 und Sortierung aus K6 beachten.
Offene Fragen vor dem Bau stellen und in docs/04_Offene_Fragen.md eintragen.
Danach mvnw clean verify, committen, Dokumente nachziehen, im Browser durchklicken.
```

### Befehl 5: Mannschaften, Klassen zusammenfassen

```
Kläre mit mir 04_Offene_Fragen Nr. 13 (Vereinsmannschaften: Klassen zusammenfassen einstellbar) und den offenen Punkt aus SpO 0.7.1.1 im README (Schütze startet in der Mannschaft einer höheren Klasse, Einzelergebnis zählt in der eigenen Klasse).
Lies die Stellen in der SpO nach, mach einen Vorschlag mit Fundstelle und frag mich, bevor du baust. Danach umsetzen mit Tests, committen, Dokumente nachziehen.
```

### Befehl 6: G2 Modulares Turnier

```
Baue G2 nach dem Entwurf in docs/02_Wizards.md (Abschnitt "Entwurf: Modulares Turnier") und den Entscheidungen Nr. 48 bis 53 in docs/04_Offene_Fragen.md.
Teile die Arbeit in einzelne Schritte, jeder für sich baubar und getestet: Datenmodell und Migration der vorhandenen Turniere, Bausteine im Fachkern, Ablaufleiste, Fragen in W1, Vorlagen Format 2.
Bestehende Turniere müssen nach der Migration unverändert funktionieren. Nach jedem Schritt mvnw clean verify und committen.
```

### Befehl 7: Feld und 3D, Pflock je Klasse

```
Bearbeite 04_Offene_Fragen Nr. 10: Tabelle, welche Klasse von welchem Pflock schießt, für DSB (SpO Feld und 3D), DBSV, IFAA und WA, mit Fundstellen in docs/05_SpO_Regeln.md und docs/08_Regelwerke.md.
Fehlt ein Regelwerk als PDF oder ist eine Stelle unklar (z. B. DBSV U10, Nr. 32), frag mich und bau den Rest.
Danach Gruppenbildung in W3 nach Pflock mit gemischten Vereinen, Tests, committen, Dokumente nachziehen.
```

### Befehl 8: Meldekette

```
Bearbeite 04_Offene_Fragen Nr. 3: eine Ansicht, die die Meldedateien mehrerer unterer Meisterschaften (Kreis, Bezirk) für die höhere Meisterschaft zusammenführt, mit Doppelten, Limitzahlen und Vorleistung.
Baue auf der Meldedatei und dem Import aus Phase E auf. Vorschlag zuerst als Text, dann nach meiner Freigabe bauen, testen, committen.
```

### Befehl 9: Urkunden und Drucksachen

```
Bearbeite 04_Offene_Fragen Nr. 4 und Nr. 16: Liste alle Drucksachen auf, die noch nicht als PDF mit OpenPDF entstehen, und welche Berichte die alte .mdb dafür hat (Urkunden, Startkarten usw.).
Zeig mir die Liste, dann baue sie nacheinander als PDF. Je Drucksache ein Commit mit Test.
```

### Befehl 10: Import der alten .mdb

```
Bearbeite 04_Offene_Fragen Nr. 6: Import der alten Apollon_11_4.mdb (liegt im Ordner über dem Repo).
Das braucht wahrscheinlich Jackcess als neue Bibliothek. Frag mich vorher nach der Freigabe und nenne Lizenz und Größe.
Zuerst nur lesen und eine Zuordnung der Tabellen der .mdb zum neuen Datenmodell in docs vorschlagen. Erst nach meiner Freigabe bauen.
```

### Befehl 11: J1 Hilfe im Programm

```
Setze Aufgabe J1 aus docs/07_Neue_Anforderungen.md um (Markdown mit eigenem kleinem Umwandler, Entscheidung Nr. 31).
Inhalte für alle Wizards, den Turniertag mit und ohne Tablets, die Zettelerfassung per Tastatur, den Auflagenplan und die Schießleitung (K6).
Seite "Über Apollon" mit Lizenzen (auch flag-icons, Nr. 26). Danach testen, committen, Dokumente nachziehen.
```

### Befehl 12: A3 Design (erst nach meiner Freigabe)

```
Ich habe den Entwurf unter /entwurf freigegeben [oder: mit folgenden Änderungen ...].
Stell alle Seiten auf das neue Design um, führe styles.css auf die neuen Token zurück und entferne die Seite /entwurf.
Seite für Seite, nach jeder Seite Tests und Commit. Achte auf die Startbündelgröße (Warnung ab 500 kB).
```

### Befehl 13: H3 Liga (erst wenn die Ligaordnungen vorliegen)

```
Die Ligaordnungen liegen in Regelwerke/. Lies sie und bearbeite Aufgabe H3 aus docs/07_Neue_Anforderungen.md.
Schreib zuerst einen Entwurf mit den offenen Fragen (welche Ligaart zuerst, Gleichstand, Spielplan) und frag mich. Erst nach der Entscheidung bauen.
```
