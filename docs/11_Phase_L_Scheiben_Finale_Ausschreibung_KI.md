# Phase L: Scheibenzahl, Finalvorauswahl, Ausschreibung und KI-Anbieter (Anweisungen für Claude Code)

Stand 26.12.2026. Grundlage ist der Code bei Commit 07c10f9 (Flyway V39).
Es gelten die Regeln aus `CLAUDE.md` und der Abschnitt „Regeln für alle Aufgaben“ in `07_Neue_Anforderungen.md`.

## Bestandsaufnahme

| Aufgabe | Anforderung | Heute im Code |
|---|---|---|
| L1 | Scheibenzahl früh angeben, daraus Limit je Klasse | W1 fragt nicht nach Scheiben. Nur der Limitrechner in W3 kennt sie (`turnier.limit_scheiben`), und nur bei Meisterschaften |
| L2 | Finale nur bei Recurve und Compound Herren und Damen vorwählen, 16 und 8 | W1 setzt bei Finale jede Klasse auf 32 („so viele wie passen“). WA setzt 104 |
| L3 | Ausschreibung als Text herunterladen | fehlt. Apollon kann nur eine fremde Ausschreibung einlesen |
| L4 | KI-Verbindung prüfen und reparieren | Ursache nicht belegt, die Fehlermeldungen verdecken sie |
| L5 | Auch ChatGPT, Gemini und andere | nur Anthropic (`ClaudeKiDienst`) |
| L6 | Beschreibung der KI-Anbindung | liegt als `12_KI_Anbindung.md` vor, muss nach dem Bau abgeglichen werden |

## Entscheidungen vor dem Bau

Claude Code fragt sie zu Beginn der jeweiligen Aufgabe ab und trägt die Antwort in `04_Offene_Fragen.md` ein.

| Nr. | Aufgabe | Frage | Vorschlag |
|---|---|---|---|
| 61 | L1 | Gilt die Scheibenzahl je Startgruppe oder für das ganze Turnier? | Je Startgruppe, weil dieselben Scheiben mehrfach benutzt werden. Je Startgruppe änderbar |
| 62 | L1 | Wonach werden die Plätze verteilt, solange es keine Meldungen gibt? | Nach den Meldungen des Vorjahres, wenn das Turnier daraus angelegt wurde. Sonst trägt das Büro die Plätze je Klasse ein. Später nach den echten Meldungen |
| 63 | L1 | Sollen auch Vereinsturniere Plätze je Klasse haben? | Nur Gesamtplätze. Aufteilung auf Klassen einschaltbar, bei Meisterschaften vorgewählt |
| 64 | L1 | Was passiert, wenn eine Klasse voll ist? | W2 warnt, sperrt aber nicht |
| 65 | L3 | Welche Formate für die Ausschreibung? | Textdatei (.txt) und Word (.docx). Word geht mit dem freigegebenen Apache POI |

---

## Aufgabe L1: Scheibenzahl in W1 und Plätze je Klasse

### Drei Zahlen, die nicht vermischt werden dürfen

| Begriff | Bedeutung | Bekannt ab | Feld |
|---|---|---|---|
| Plätze je Klasse | So viele Schützen dürfen in der Klasse starten | Anlage des Turniers | neu |
| Limit in Ringen für dieses Turnier | Ab so vielen Ringen darf man hier starten | wenn Meldungen mit Vorleistung da sind | `klasse.zulassung_ringe` |
| Limit der nächsten Meisterschaft | Ab so vielen Ringen geht es weiter | wenn die höhere Ebene es mitteilt | `klasse.quali_ringe` |

Aus Scheiben und Verteilung folgen bei der Anlage nur die **Plätze**. Eine Ringzahl kann Apollon dort nicht rechnen, weil es noch keine Vorleistungen gibt (04 Nr. 42).

### Rechnung

- Plätze gesamt = Summe über alle Startgruppen aus Scheiben mal Schützen je Scheibe.
- Beispiel: 20 Scheiben, 2 Startgruppen, 4 Schützen je Scheibe ergibt 160 Plätze. Eine Klasse mit 10 Prozent bekommt 16 Plätze.
- Eine Klasse mit fester Startgruppe bekommt nur Plätze aus dieser Startgruppe. Freie Klassen teilen sich den Rest.
- Verteilt wird nach größten Resten wie in `Limitrechner.scheibenVorschlag`. Die Summe stimmt immer.
- In W1 werden Plätze verteilt, keine ganzen Scheiben. Bei 15 Scheiben und 40 Klassen reicht es sonst nicht für eine Scheibe je Klasse.

### Umsetzung

1. Migration mit der nächsten freien Nummer (ab V40): `turnier.scheiben`, `turnier.schuetzen_je_scheibe`, `turnier.plaetze_je_klasse` (Schalter), `durchgang.scheiben` (leer = Wert des Turniers), `klasse.plaetze`. Alles darf leer sein, alte Turniere verhalten sich wie bisher.
2. Fachkern `domain/meldung/Platzverteilung` mit Rechnung und Prüfung. Keine Rechnung in Angular.
3. W1 Schritt 3 fragt als Erstes „Wie viele Scheiben stehen zur Verfügung?“ und „Wie viele Schützen schießen auf eine Scheibe?“ (Vorschlag 4). Bei Feld und 3D heißt es Ziele, das Wort kommt vom Server. Höchstens `Runde.maxScheiben` je Startgruppe. Darunter steht sofort die Zahl der Plätze.
4. W1 Schritt 5 zeigt je gewählter Klasse die Plätze, änderbar. Oben steht „Verteilt 152 von 160 Plätzen“. Mehr verteilt als vorhanden ist eine Warnung. Ein Knopf stellt den Vorschlag wieder her.
5. W2 zeigt je Klasse „12 von 16 Plätzen“ und gesamt. Verhalten bei voller Klasse nach Nr. 64.
6. Limitrechner in W3: Scheiben und Schützen je Scheibe sind aus W1 vorbelegt. **Dabei prüfen:** `limit_scheiben` rechnet heute ohne Startgruppen. Der Vorbelegungswert muss die Summe über alle Startgruppen sein, sonst fehlen bei zwei Startgruppen die Hälfte der Plätze. Beschriftung entsprechend ändern. Bestätigte Limits werden nie still geändert.
7. W3 Scheibenplan warnt, wenn mehr Scheiben gebraucht werden als vorhanden, nicht erst bei `Runde.maxScheiben`.
8. Vorlagen: Felder in `Turniervorlage`, `ausTurnier`, `anwenden` und Vorbelegung ergänzen. Alte Vorlagen ohne die Felder bleiben lesbar.
9. Die gelesene Ausschreibung (`KiLesen.ausschreibung`) darf Scheibenzahl und Plätze vorschlagen, wenn sie im Dokument stehen.

### Tests

- 20 Scheiben, 2 Startgruppen, 4 je Scheibe ergibt 160. Hat die zweite Startgruppe nur 10 Scheiben, sind es 120.
- Klasse mit 10 Prozent Anteil bekommt 16 von 160 Plätzen.
- 15 Scheiben und 40 Klassen: die Summe ist genau 60, keine Klasse negativ.
- Klasse fest in Startgruppe 1 bekommt nie Plätze aus Startgruppe 2.
- Limitrechner übernimmt 40 Scheiben (2 mal 20) aus W1.
- Altes Turnier ohne Angaben: keine Warnung, W1 bis W8 wie bisher.

---

## Aufgabe L2: Vorauswahl der Finalklassen

### Regel

Ist „Finale“ gewählt, sind nur diese Klassen vorbelegt:

| Klasse | Finalgröße |
|---|---|
| Recurve Herren | 16 |
| Recurve Damen | 8 |
| Compound Herren | 16 |
| Compound Damen | 8 |

Alle anderen Klassen stehen auf „kein Finale“, bleiben aber je Klasse einschaltbar. Das ist eine Vorgabe des Anwenders, keine Regel der SpO. So im Javadoc kennzeichnen.

### Umsetzung

1. `Regelwerksdefinition.finalgroesseVorschlag(Runde, Klassenkennung)` liefert die Größe, 0 heißt kein Finale. Erwachsene heißen je Regelwerk anders: DSB Altersgruppe `HERREN` mit Geschlecht, WA Men und Women, DBSV Damen und Herren mit Rc und Cu.
2. Der Vorschlag kommt je Klasse mit `KlassenVorschlag` zu W1. Angular kennt keine Klassennamen.
3. **Ausnahme DBSV Parcours:** Das Finale läuft über alle Bogenklassen (`gesamtfinale`). Hier gilt die Vorauswahl nicht, das Verhalten bleibt unverändert.
4. WA Feld und 3D kennt nur 16 und 24. Die 8 der Damen passt dort nicht. Dann die kleinste erlaubte Größe nehmen.
5. Alle Stellen ändern, die heute eine einheitliche Größe setzen: `klassenSetzen` in `entwurf.ts`, `TurnierWizardController.anlegen` (ohne Klassen und ohne Finalgröße), `KiLesen.ausschreibung`.
6. **Fehler dabei beheben:** `klassenSetzen` behandelt eine Vorlagenklasse mit Finalgröße 0 wie „keine Angabe“ und setzt den Standard. „Kein Finale“ aus einer Vorlage geht so verloren. Die 0 muss erhalten bleiben, wenn die Vorlage ein Finale hatte. Hatte sie keines und das Finale wird neu eingeschaltet, gilt die Vorauswahl.
7. Die Größe bleibt eine Obergrenze. Bei 10 Recurve Herren schießen weiter 8 (`Finaltabelle.effektiv`). Beschriftung „höchstens 16“ beibehalten.
8. Mannschafts- und Mixed-Finale dürfen nicht verschwinden, nur weil eine Klasse kein Einzelfinale hat. Prüfen und mit einem Test absichern.
9. In Schritt 5 oben zeigen, welche Klassen ein Finale haben, mit Knöpfen „Vorauswahl wiederherstellen“ und „Alle Klassen mit Finale“.
10. Tests, die sich auf 32 oder 104 für alle Klassen verlassen, geben die Größe künftig selbst an. Keine Prüfung abschwächen.

### Tests

- DSB Halle und Freiluft: genau vier Klassen mit Finale, 16, 8, 16, 8. Master, Junioren und Blankbogen haben 0.
- WA und DBSV Scheibe ebenso. DBSV Parcours unverändert.
- Vorlage mit Recurve Herren auf 0 bleibt auf 0.
- Schüler A von Hand auf 8 gesetzt wird so gespeichert.

---

## Aufgabe L3: Ausschreibung herunterladen

„Turnier fertig“ heißt hier: fertig **angelegt** (W1 abgeschlossen). Die Ausschreibung geht vor dem Turnier an die Vereine.

### Inhalt nach SpO 0.7.6.1 (Teil 0)

| Punkt der SpO | Quelle in Apollon |
|---|---|
| Name und Anschrift der ausschreibenden Stelle | Ausrichter vorhanden, Anschrift und Ansprechpartner **neu** |
| Wer ist angesprochen | **neu**, Vorschlag aus der Ebene, z. B. „Alle Vereine des Kreises“ |
| Zeit und Ort | Datum, Ort und Startgruppen vorhanden, Anschrift der Sportstätte **neu** |
| Wettbewerbe, Schusszahl, Schießzeit, Scheiben, Klassen | Runde, Klassen, Entfernung und Auflage vorhanden. Schießzeit nur aus dem Regelwerk mit Fundstelle, sonst weglassen |
| Startgeld, Einspruchsgebühr, Ummeldegebühr | Startgeld nur bei Meisterschaft vorhanden, übrige **neu**. Vorschlag Einspruchsgebühr beim DSB 50 Euro (SpO 0.13) |
| Meldeschluss | **neu** |
| Auszeichnung und Ehrung | **neu** |
| Vorbehalt und Änderungen | **neu**, kurzer Vorschlagstext |
| Verweis auf die Sportordnung | aus dem Regelwerk |

Dazu: Plätze gesamt und je Klasse (L1), Limit in Ringen nur wenn bestätigt, Finale je Klasse (L2), Mannschaftsregel, Meldeweg, Bankverbindung, vorhandener Einladungstext.

### Umsetzung

1. Eigene Seite `/turnier/:id/ausschreibung` (nur Laptop), erreichbar nach dem Anlegen, aus Station 1 und aus W4. Eine eigene Seite ist nötig, weil W1 nach dem Anlegen nicht mehr änderbar ist.
2. Die Seite fragt die neuen Angaben ab, zeigt eine Vorschau und nennt fehlende Pflichtangaben. Fehlt etwas, steht im Text „noch offen“ und die Seite warnt. Herunterladen geht trotzdem.
3. Migration: Tabelle `ausschreibung` mit einer Zeile je Turnier. Beim Löschen des Turniers mitlöschen (`TurnierLoeschService`).
4. Fachkern baut aus den Daten eine Folge von Abschnitten. Daraus schreiben zwei kleine Ausgaben die Textdatei und die Word-Datei. So bleiben beide gleich.
5. `GET /api/turnier/{id}/ausschreibung.txt` (UTF-8 mit BOM und Windows-Zeilenenden, damit der Editor Umlaute zeigt) und `.docx`. Sprechender Dateiname.
6. Klassen mit gleicher Entfernung und Auflage zusammenfassen. Keine 40 Zeilen mit demselben Text.
7. Geburtsdaten, Passnummern und Namen von Schützen stehen nie in der Ausschreibung.
8. Anschrift, Ansprechpartner, Gebühren und Texte gehen in Vorlagen mit, der Meldeschluss nicht.
9. **Keine KI nötig.** Die Ausschreibung entsteht aus festen Bausteinen und geht offline.

### Tests

- Turnier mit allen Angaben: jeder Punkt der Tabelle steht im Text.
- Fehlender Meldeschluss ergibt „noch offen“ und eine Warnung.
- .txt und .docx enthalten dieselben Abschnitte, Umlaute stimmen (docx mit POI zurücklesen).
- Tablet bekommt 403.

---

## Aufgabe L4: KI-Verbindung prüfen und reparieren

### Was am Code schon geprüft ist

- Adresse, Header `anthropic-version: 2026-10-21`, strukturierte Ausgabe und Fallback stehen so in der Dokumentation von Anthropic. Hier ist nichts zu ändern.
- Das Installationspaket enthält das Java-Modul `jdk.crypto.ec`. Daran scheitert HTTPS nicht.
- Mit einem echten Schlüssel wurde es nie ausprobiert (`fortschritt.md`, I1).

**Die Ursache ist nicht bekannt.** Sie lässt sich heute auch schwer finden, weil diese Mängel sie verdecken:

| Nr. | Mangel | Folge |
|---|---|---|
| 1 | Jede `IOException` wird zu „Braucht Internet“ | Zertifikatsfehler durch Virenscanner oder Firmenproxy, DNS-Fehler und falscher Proxy sehen gleich aus |
| 2 | `pruefen` schreibt bei Fehlern nichts ins Log | Der Status zeigt nur einen allgemeinen Satz |
| 3 | 400 wird immer zu „kann dieses Dokument nicht lesen“ | Ein erreichtes Ausgabenlimit wird falsch gemeldet, die API nutzt dafür auch 400 |
| 4 | 402 (Abrechnung) hat keinen Text | Fehlendes Guthaben erscheint als „hat nicht geantwortet“ |
| 5 | Der Status fragt nur das Modell ab | „Bereit“ heißt nicht, dass eine Auswertung bezahlt werden kann |
| 6 | Der Status gilt 60 Sekunden, auch nach „Speichern und prüfen“ mit gleichen Werten | Eine behobene Störung wird weiter angezeigt |
| 7 | Java nutzt seinen eigenen Zertifikatsspeicher | Der Browser geht, Apollon nicht, wenn ein Virenscanner oder Proxy HTTPS aufbricht |
| 8 | Bei `null` mit `enum` steht `type: ["string","null"]` | Die Dokumentation empfiehlt dafür `anyOf`. Betrifft Meldung und Ausschreibung. Ob es sonst abgelehnt wird, ist nicht belegt |
| 9 | Der Header `anthropic-workspace-id` fehlt | Schlüssel mit Scope „Organization“ brauchen ihn bei jeder Anfrage (platform.claude.com, Get your Claude API key). **Naheliegender Verdacht**, weil der Status dann vermutlich schon mit 400 scheitert und den falschen Text „kann dieses Dokument nicht lesen“ zeigt |

### Umsetzung

1. **Zuerst nachstellen.** Die Ursache mit Ausgabe belegen, soweit das ohne den Fehlertext des Anwenders geht. Er liefert ihn später nach, darauf nicht warten. Ohne Schlüssel lässt sich schon prüfen, ob Java die Adresse erreicht. Eine Antwort 401 heißt, dass das Netz in Ordnung ist.
2. Ursachen trennen und in Klartext melden: kein Netz, Name nicht gefunden, Proxy, Zertifikat, Schlüssel falsch, keine Berechtigung, Guthaben oder Ausgabenlimit, Modell unbekannt, überlastet, Zeitlimit.
3. Fehlerart, HTTP-Code und Fehlertext des Anbieters ins Log. Nie Schlüssel, nie Dokumentinhalt.
4. Zertifikate: Unter Windows zusätzlich zum Java-Speicher den Windows-Speicher nutzen (`Windows-ROOT`). Die Prüfung der Zertifikate wird **nie** abgeschaltet.
5. Knopf „Verbindung testen“ in den Einstellungen mit vier Schritten und Ergebnis je Schritt: Adresse erreichbar, Schlüssel gültig, Modell vorhanden, kleine Testfrage beantwortet. Die Testfrage kostet einen sehr kleinen Betrag, das steht daneben. Der Test umgeht den gemerkten Status.
6. Schemata mit `enum` und `null` auf `anyOf` umstellen. `Schemapruefung` muss `anyOf` dann kennen.
7. Freiwilliges Feld „Workspace-ID“ für Claude. Ist es gefüllt, geht der Header `anthropic-workspace-id` mit. Fehlt es und der Anbieter verlangt es, sagt die Meldung genau das und nennt als Ausweg einen Schlüssel mit einem einzelnen Workspace. Den Fehlertext der API dafür in der Dokumentation nachsehen, nicht raten.
8. `start.cmd` und das installierte Programm müssen sich gleich verhalten. Sie nutzen dieselbe Datenbank, aber ein anderes Java (das des Rechners bzw. das eingebaute 21). Beide Wege prüfen, auch die Zertifikate.

### Tests

- `FakeApi` liefert 400, 401, 402, 403, 404, 429, 529 und bricht ab: je eine eigene Meldung.
- Fehlerhaftes Zertifikat (lokaler HTTPS-Server mit eigenem Zertifikat) ergibt die Zertifikatsmeldung, nicht „Braucht Internet“.
- Weder Schlüssel noch Dokument stehen im Log.
- „Verbindung testen“ fragt neu, auch innerhalb von 60 Sekunden.

---

## Aufgabe L5: Mehrere KI-Anbieter

| Anbieter | Schnittstelle | Struktur der Antwort | PDF |
|---|---|---|---|
| Claude (Anthropic) | Messages API, wie heute | `output_config.format` | direkt |
| ChatGPT (OpenAI) | Responses API `POST /v1/responses` | `text.format` mit `json_schema` | `input_file` als Base64 |
| Gemini (Google) | `generateContent` | JSON-Schema in der Generierungskonfiguration, Schreibweise in der aktuellen Doku nachsehen | `inline_data` |
| Andere (OpenAI-kompatibel) | `POST {adresse}/chat/completions` | `response_format` mit `json_schema`, sonst Schema im Text und Prüfung in Apollon | nur Text, Apollon liest ihn vorher aus |

„Andere“ deckt Anbieter wie Mistral ab und auch Modelle auf dem eigenen Rechner (Ollama, LM Studio). Dann verlässt kein Dokument den Laptop.

### Umsetzung

1. `KiDienst` bleibt die Schnittstelle für die Anwendung. Dahinter `KiAnbieter` mit Anfrage bauen, Antwort auslesen, Modelle auflisten und Fehler zuordnen. Netz, Proxy, Zertifikate, Wiederholung und Log liegen einmal gemeinsam. `KiLesen` und die Vorschau bleiben unverändert.
2. Migration: Tabelle `ki_zugang` je Anbieter mit Schlüssel, Modell und Adresse. Der gewählte Anbieter und der Proxy liegen in `ki_einstellung`. Der vorhandene Schlüssel wird als Anthropic übernommen.
3. Einstellungen: Anbieter als Kacheln, je Anbieter eigener Schlüssel, Link zur Schlüsselseite, Verbindungstest aus L4. Wechseln löscht keinen Schlüssel.
4. **Modellnamen nicht fest einbauen.** Sie wechseln alle paar Monate. Die Liste beim Anbieter abfragen (`/v1/models` bzw. `/v1beta/models`), ein freies Feld bleibt. Ein Vorschlag je Anbieter steht in `application.yml` und wird beim Bau gegen die Dokumentation geprüft.
5. Alle Texte mit „Anthropic“ (Zustimmungsfrage, `KiLesen.zustimmung`, Einstellungen) nennen den gewählten Anbieter. Die Oberfläche schickt mit der Zustimmung den genannten Anbieter mit. Der Server lehnt ab, wenn inzwischen ein anderer eingestellt ist.
6. Kein automatischer Wechsel zu einem anderen Anbieter bei Fehlern. Die Zustimmung gilt nur für den genannten.
7. Eigene Adresse: nur `https`, außer bei `localhost`. Bei `localhost` entfällt der Hinweis auf Internet, die Zustimmungsfrage sagt „bleibt auf diesem Rechner“.
8. PDF bei „Andere“: Text mit OpenPDF auslesen. Ist kein Text da (Scan), Meldung „Bitte als Foto einlesen oder von Hand eingeben“.
9. Schemata je Anbieter in die erlaubte Form bringen. Jede Antwort läuft weiter durch `Schemapruefung`.
10. Grenzen je Anbieter (Größe von PDF und Bild) nicht mehr fest in `Dokument`, sondern beim Anbieter.
11. Schlüssel gehen nie an die Oberfläche, nie ins Log und nicht in Vorlagen. **Prüfen:** Die Vollsicherung enthält die ganze Datenbank und damit den Schlüssel im Klartext. Der Anwender entscheidet, ob die Sicherung ihn weglassen soll (Vorschlag ja).

### Tests

- Je Anbieter eine nachgebaute API auf localhost: Anfrage mit PDF, Bild und Text, gute Antwort, abgelehnte Antwort, falscher Schlüssel.
- Alle vier Anwendungsfälle aus I2 laufen mit jedem Anbieter gegen die nachgebaute API.
- Migration übernimmt den alten Schlüssel zu Anthropic.
- Nach einem Wechsel des Anbieters ohne neue Zustimmung wird nichts gesendet.
- Kein Test ruft das Internet.

---

# Befehle für Claude Code

Je Block einmal in das Eingabefeld in VS Code kopieren. Von oben nach unten, erst den nächsten, wenn der vorige committet ist.

### Befehl L0: Vorbereitung

```
Lies CLAUDE.md, docs/11_Phase_L_Scheiben_Finale_Ausschreibung_KI.md, docs/12_KI_Anbindung.md und docs/13_Offene_Punkte.md.
Prüfe, ob die Bestandsaufnahme in 11 noch zum Code passt, und nenne mir Abweichungen.
Nimm die drei Dokumente in die Pflichtlektüre in CLAUDE.md auf. Trag die Fragen Nr. 61 bis 65 als offen in docs/04_Offene_Fragen.md ein.
Leg einen neuen Branch phase-l an. Lauf einmal mvnw clean verify und nenne mir die Testzahlen als Ausgangspunkt.
Ändere noch keinen Code. Committen.
```

### Befehl L4: KI-Verbindung

Zuerst, weil L5 darauf aufbaut und du den Fehler jetzt hast.

```
Setze Aufgabe L4 aus docs/11_Phase_L_Scheiben_Finale_Ausschreibung_KI.md um.
Den Fehlertext aus den Einstellungen liefere ich nach, warte nicht darauf. start.cmd und das installierte Programm müssen sich gleich verhalten, prüf beide.
Stell den Fehler nach, soweit es ohne Schlüssel geht, und beleg jede Ursache mit einer Ausgabe. Prüf zuerst Mangel 9 (Workspace) und Mangel 7 (Zertifikate). Frag mich nie nach dem Schlüssel im Chat und lies ihn nicht aus der Datenbank. Den Test mit Schlüssel mache ich selbst in der Oberfläche.
Findest du die Ursache nicht, sag das ausdrücklich. Bau in jedem Fall die Diagnose (Punkte 2, 3 und 5), damit das Programm mir die Ursache künftig selbst nennt.
Schalte nie die Prüfung von Zertifikaten ab.
Danach mvnw clean verify, committen, docs/fortschritt.md nachziehen.
```

### Befehl L5: Mehrere KI-Anbieter

```
Setze Aufgabe L5 aus docs/11_Phase_L_Scheiben_Finale_Ausschreibung_KI.md um.
Lies vorher die aktuelle Dokumentation von Anthropic, OpenAI und Google zu strukturierter Ausgabe, PDF-Eingabe und Modellliste. Schreib Fundstelle und Datum ins Javadoc.
Keine neue Bibliothek, java.net.http.HttpClient wie bisher.
Geh in vier Schritten vor, jeder baubar, getestet und committet: 1. gemeinsame Schicht herauslösen, Claude unverändert. 2. Migration und Einstellungen. 3. OpenAI und Gemini. 4. OpenAI-kompatible Anbieter mit eigener Adresse.
Frag mich vor Schritt 2, ob die Vollsicherung die Schlüssel weglassen soll.
```

### Befehl L6: Beschreibung der KI abgleichen

```
Gleich docs/12_KI_Anbindung.md mit dem gebauten Stand aus L4 und L5 ab. Teil 1 muss für jemanden ohne Technikwissen reichen, Knopfnamen und Meldungen müssen genau stimmen.
Entferne die Kennzeichnung „geplant“, wo es gebaut ist. Verlinke die Anleitung von der Seite Einstellungen, offline und ohne neue Bibliothek.
Committen.
```

### Befehl L2: Finalvorauswahl

```
Setze Aufgabe L2 aus docs/11_Phase_L_Scheiben_Finale_Ausschreibung_KI.md um.
Schreib zuerst den Test für den Fehler aus Punkt 6 (Vorlage mit „kein Finale“) und zeig, dass er fehlschlägt.
Danach mvnw clean verify, committen, CLAUDE.md (fachliche Eckpunkte), docs/02_Wizards.md und docs/fortschritt.md nachziehen.
Klick im Browser W1 mit Finale für DSB Halle, DSB Freiluft, WA und DBSV Feld durch.
```

### Befehl L1: Scheibenzahl und Plätze

```
Setze Aufgabe L1 aus docs/11_Phase_L_Scheiben_Finale_Ausschreibung_KI.md um.
Frag mich zuerst Nr. 61 bis 64 und trag die Antworten in docs/04_Offene_Fragen.md ein.
Geh in drei Schritten vor, jeder baubar, getestet und committet: 1. Fachkern und Migration. 2. W1 und Vorlagen. 3. W2, Limitrechner und Scheibenplan.
Halt Plätze, Limit für dieses Turnier und Limit der nächsten Meisterschaft in Code und Oberfläche getrennt.
Danach CLAUDE.md, docs/02_Wizards.md und docs/fortschritt.md nachziehen. Klick eine Meisterschaft mit 20 Scheiben und 2 Startgruppen von W1 bis W3 im Browser durch.
```

### Befehl L3: Ausschreibung

```
Setze Aufgabe L3 aus docs/11_Phase_L_Scheiben_Finale_Ausschreibung_KI.md um.
Frag mich zuerst Nr. 65. Lies SpO 0.7.6.1 in ../Regelwerke/SpO und prüfe die Tabelle dagegen.
Zeig mir nach dem Fachkern eine fertige Textdatei als Beispiel (Kreismeisterschaft Halle) und warte auf meine Rückmeldung, bevor du die Seite baust.
Danach mvnw clean verify, committen, CLAUDE.md, docs/01_Funktionslandkarte.md, docs/02_Wizards.md und docs/fortschritt.md nachziehen, im Browser durchklicken.
```

### Befehl L7: Abschluss der Phase

```
Phase L ist gebaut. Klick im Browser ein komplettes Turnier durch: W1 mit Scheibenzahl und Finale, Ausschreibung als .txt und .docx, W2 mit einer vollen Klasse, W3 mit Limitrechner.
Prüfe, dass eine Datenbank von vor Phase L nach der Migration startet und alte Turniere unverändert sind. Nimm dafür eine Kopie, nie die echte Datenbank.
Bau das Installationspaket neu und prüfe, dass die Einstellungen der KI auch im installierten Programm gehen.
Zieh docs/13_Offene_Punkte.md nach und nenne mir, was nicht geprüft werden konnte. Committen.
```
