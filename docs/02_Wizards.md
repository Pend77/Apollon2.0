# Wizard-Abläufe (Entwurf zur Diskussion)

## Leitidee

Der Startbildschirm eines Turniers ist eine **Ablaufleiste** mit 8 Stationen. Jede Station zeigt eine Ampel:
grau = noch nicht dran, gelb = begonnen oder Warnung, grün = erledigt.
Das Programm schlägt immer genau **einen nächsten Schritt** vor ("Als Nächstes: Teilnehmer erfassen").
Erfahrene Nutzer können jede Station direkt öffnen. Anfänger folgen einfach dem Vorschlag.

```
[1 Turnier anlegen] → [2 Teilnehmer] → [3 Scheibenplan] → [4 Drucken] → [5 Turniertag] → [6 Gleichstände] → [7 Finale] → [8 Abschluss]
```

Regeln für alle Wizards:

- Jeder Schritt hat **eine Frage als Überschrift**, nicht einen Fachbegriff. Beispiel: "Wird ein Finale geschossen?" statt "Option Finalauswertung".
- Jede Eingabe hat einen **sinnvollen Vorschlag**. Wer nur "Weiter" klickt, bekommt ein gültiges Vereinsturnier.
- **Fachbegriffe** haben ein (i) mit einem Satz Erklärung.
- Nichts wird ohne Rückfrage gelöscht. Gefährliche Aktionen sind rückgängig machbar.
- Ein Wizard kann jederzeit verlassen werden. Der Stand bleibt gespeichert.
- Stationen, die das Turnier nicht braucht, werden ausgeblendet (z. B. 7 ohne Finale).

## W1 Turnier anlegen (Vorbereiter, auch Anfänger)

| Schritt | Frage | Vorschlag | Pflicht |
|---|---|---|---|
| 1 | Welche Art Turnier? Halle, Im Freien, Feld, 3D | Halle. Kacheln mit Bild und einem Satz Erklärung. | ja |
| 2 | Wie heißt das Turnier? Name, Datum, Ort, Veranstalter, Logo | Gesamttitel und Schießzettel-Titel werden daraus erzeugt | Name, Datum |
| 3 | Wie viele Scheiben stehen zur Verfügung (bei Feld und 3D Ziele)? Wie viele Schützen schießen auf eine Scheibe? Darunter die Plätze im Turnier. Danach Anzahl Startgruppen (max. 6), Durchgänge je Startgruppe, Startzeit je Startgruppe | Scheiben offen, 4 je Scheibe. Die Scheibenzahl gilt für jede Startgruppe (04 Nr. 61), höchstens 60 Scheiben (Feld und 3D 80). Halle 1 Startgruppe mit 2 x 30 Pfeilen | ja |
| 4 | Was gehört dazu? Meisterschaft? Finale? Rekorde prüfen? Mannschaften? Bei Meisterschaften: Auf welcher Ebene wird die Meisterschaft geschossen? Gelten schon die Klassen des folgenden Sportjahres? | Alles nein außer Mannschaften. Die Ebene (Verein, Kreis, Bezirk, Land, Deutsche Meisterschaft) ist bei Meisterschaft Pflicht. Die Frage nach dem folgenden Sportjahr kommt nur unterhalb der Landesmeisterschaft von Oktober bis Dezember und ist dann vorgeschlagen (SpO 0.1.5) | ja |
| 5 | Welche Klassen werden angeboten? | Alle Klassen nach DSB SpO für den Typ vorausgewählt. Abwählen per Haken. Finalgröße je Klasse als Obergrenze, nur wenn Finale = ja. Vorausgewählt sind nur Recurve und Compound der Erwachsenen (Herren höchstens 16, Damen höchstens 8), alle anderen auf „kein Finale“, je Klasse einschaltbar (11 L2). Oben stehen die Klassen mit Finale und die Knöpfe „Vorauswahl wiederherstellen“ und „Alle Klassen mit Finale“. Die genaue Größe folgt in W6 aus der Teilnehmerzahl. Mit Scheibenzahl: „Sollen die Plätze auf die Klassen verteilt werden?“ (vorgewählt, auch bei Vereinsturnieren, 04 Nr. 63), Plätze je Klasse änderbar, oben „Verteilt 152 von 160 Plätzen“, mehr als vorhanden ist eine Warnung. Knöpfe „Vorschlag nach dem Vorjahr wiederherstellen“ (nur aus einer Vorlage mit Meldungen) und „Gleichmäßig verteilen“. „Wie viele Schützen braucht eine Klasse mindestens?“ (Vorschlag 3) | ja |
| 6 | Wie werden Mannschaften gebildet? Nach Sportordnung (3 Schützen, gleicher Verein und Klasse, alle zählen) oder frei wie im alten Apollon (2 bis 4, beste 3 zählen). Zusätzlich automatische Vereinsmannschaften über mehrere Klassen? | Meisterschaft: nach Sportordnung. Sonst frei | nur bei Mannschaften |
| 7 | Meisterschaftsdaten: Startgeld, Quali-Ringzahl, Anzahl Quali-Plätze, Texte Einladung, Bankverbindung, Startkartentext | aus letzter Meisterschaft übernehmen | nur bei Meisterschaft |
| 8 | Zusammenfassung mit "Das ist jetzt eingestellt" und Button "Turnier anlegen" | | |

## W2 Teilnehmer erfassen

Drei Einstiege nebeneinander:

1. **Aus Schützenstamm übernehmen** (frühere Teilnehmer): Suche, Mehrfachauswahl, übernehmen.
2. **Datei importieren**: CSV, Excel, Namentabelle aus Apollon (Namen_v10_1.xlsx), Archiv-XML, Quali-Übergabe.
3. **Neu eingeben**: Vorname, Nachname, Verein (Vorschlagsliste), Bogenart, Geschlecht, Geburtsdatum.

Automatisch und sichtbar:

- Klasse wird vorgeschlagen. Das Sportjahr ist das Kalenderjahr des Turniers (SpO 0.1.5), außer W1 hat die Klassen des folgenden Sportjahres eingestellt.
- Höhermeldung im Ändern-Dialog: "Ist der Schütze für 2027 höher gemeldet?" Sie gilt ein Sportjahr lang für alle Starts des Schützen (SpO 0.7.1.1) und steht im Schützenstamm. Die Liste zeigt "höher gemeldet". Wählbar sind nur die Wechsel aus der Grafik in 0.7.1.1: Junioren zu Herren, Master zu Herren, Senioren zu Master oder Herren. Schüler und Jugend sind festgeschrieben. Abgewiesen wird die Höhermeldung, wenn schon ein Ergebnis da ist, ein Finale der alten oder neuen Klasse begonnen hat oder der Schütze in einer Mannschaft nach SpO oder einem Mixed-Team steht. Beim Wechsel werden Startplatz, Stechen und Los gelöscht.
- Warnung, wenn die Klasse im Turnier nicht angeboten wird. Vorschlag der nächsthöheren Klasse, ist die auch nicht angeboten, der Herren- bzw. Damenklasse (SpO 0.7.1.1).
- Dublettenprüfung (gleicher Name und Geburtsdatum oder gleiche Passnummer).
- Zähler: Teilnehmer je Klasse, noch ohne Startplatz. Mit Plätzen aus W1 „12 von 16“ je Klasse und gesamt (11 L1). Eine volle Klasse ist nur eine Warnung, gemeldet werden kann trotzdem (04 Nr. 64). Hat eine Klasse weniger Meldungen als die Mindestzahl, bietet W2 „Alle in die nächsthöhere Klasse setzen“ an (04 Nr. 63). Die Vorschau zeigt, wer wohin wechselt, wer bleibt und warum. Erst die Bestätigung setzt um. Nennt das Regelwerk keine höhere Klasse oder wird keine angeboten, steht das dort. Mit Klasseneröffnung (DBSV Meisterschaft) verweist W2 auf W3. Einzeln geht es weiter mit „Ändern“.

Unterschritt **Mannschaften** (falls aktiv): "Neue Mannschaft", Name aus Verein vorgeschlagen, Schützen per Suche zuordnen. Nur passende Klassen werden angeboten. Mixed-Teams werden auf Antrag angelegt, hier oder in W6: erst die Frau, dann alle passenden Männer mit Verein, zuerst die aus ihrem Verein (04 Nr. 89).

## W3 Scheibenplan

| Schritt | Frage | Vorschlag |
|---|---|---|
| 1 | Wie viele Schützen pro Scheibe? Bei Meisterschaften Limitrechner mit Scheiben über alle Startgruppen, vorbelegt aus W1 (Scheiben mal Startgruppen). Sind in W1 Plätze je Klasse verteilt, sind sie der Vorschlag, sonst der Anteil der Meldungen | 4 (Feld: 4 je Gruppe) |
| 2 | Wie sollen sie verteilt werden? Auslosen mit Vereinen getrennt, nach Meldereihenfolge, von Hand. Schützen mit gleicher Entfernung und Auflage teilen sich Scheiben (SpO 6.4.1.2.1, 6.5.1.2.1) | Auslosen |
| 3 | Vorschau mit Scheiben, Auflagen und Entfernungen. Drag and Drop zum Tauschen. Warnung, wenn mehr Scheiben gebraucht werden als in W1 angegeben | |
| 4 | Materialbedarf: Anzahl Auflagen je Art | |

## W4 Drucken vor dem Turnier

Eine Checkliste mit Häkchen und jeweils "PDF öffnen":
Startliste, Vereinsliste, Startliste alphabetisch, Schießzettel (Option doppelt), Mannschaftsliste.
Bei Meisterschaft zusätzlich das Paket: Teilnehmerliste, Startkarten, Verbandsliste, Vereinseinladungen, LV-Abrechnung, Startgeld je Verein.
Vor dem Druck zeigt eine Vollständigkeitsampel, was fehlt (z. B. "3 Teilnehmer ohne Landesverband").

## W5 Turniertag (Helfer)

Für Helfer ist das die **einzige** Ansicht, die sie sehen. Jedes Gerät mit Browser im WLAN der Fritzbox kann eingeben (Handy, Tablet, Laptop). Start per QR-Code am Laptop. Das ersetzt die Terminals des alten Apollon.

1. Durchgang wählen (vorbelegt mit dem laufenden).
2. Scheibe oder Gruppe wählen. Große Kacheln, Farbe zeigt den Status.
3. Je Schütze: Ringe, dann 10er und 9er (Halle), 10er und X (Freiluft), 6er und 5er (Feld), 11er und 10er (3D).
4. Prüfung sofort beim Tippen. Fehler werden erklärt ("Mit 12 Zehnern sind mindestens 120 Ringe nötig").
5. "Speichern und nächste Scheibe".

Für den Vorbereiter zusätzlich: Fortschritt, Korrektur mit Protokoll, Monitoransicht öffnen, Feld-Umgruppierung für Tag 2.

## W6 Gleichstände klären

Das System findet selbst:

- **Stechen** nötig: Gleiche Ringzahl genau an der Grenze zum Finaleinzug. Alle ergebnisgleichen Schützen stechen, unabhängig von 10ern, 9ern oder X (SpO 6.4.3.1.1 und 6.5.3.1.1). Geht es um mehrere Plätze, kommen so viele weiter, wie Plätze frei sind.
- **Los** nötig: Völlig gleiche Werte in Klassen mit Finale. In der Ergebnisliste bleiben diese Schützen gleichwertig und teilen den Platz. Nur für die Setzposition in der Finaltabelle entscheidet das Los (SpO 6.4.3.1.1 und 6.5.3.1.1). Das Programm lost **per Zufall selbst** und zeigt das Ergebnis an. Die Auslosung wird mit Zeitpunkt protokolliert und kann einmal wiederholt werden, solange das Finale noch nicht begonnen hat.

Beim Stechen zeigt der Wizard die Beteiligten, druckt Stechzettel und fragt nur "Wer kommt weiter? (n Plätze frei)". Es müssen genau so viele angehakt werden, wie Plätze frei sind. Das Stechen entscheidet nur das Weiterkommen. Innerhalb der Weitergekommenen und der Ausgeschiedenen gelten wieder die Zähler, für die Setzposition das Los.

Wird ein Ergebnis nach Stechen oder Los korrigiert, gelten beide für die Klasse nicht mehr. W6 zeigt "Ein Ergebnis wurde nach Stechen oder Los geändert. Bitte neu klären." und legt die Fälle neu vor. Ändert sich nur das Ergebnis eines Unbeteiligten, bleibt alles stehen. Hat das Finale schon begonnen, bleibt die Setzliste und W6 und W7 zeigen nur eine Warnung.
Danach optional: Vereinsmannschaften automatisch bilden.

## W7 Finale

Nur bei Halle und im Freien. Finalbaum je Klasse (4, 8, 16, 32) nach der Finaltabelle im Anhang der SpO, einschließlich Scheibenzuordnung. Setzung aus der Qualifikation. Die Größe kommt aus W6 (größte passende nach Teilnehmerzahl, vom Büro änderbar). Bei 2 oder 3 Schützen fragt W6, ob mit Freilos geschossen wird. Fehlende Plätze ergeben Freilose, in jeder Runde und auch um Platz 3: Bei 3 Schützen im Viererfeld ist der Verlierer des Halbfinales ohne Match Dritter, amtlich mit seinem Halbfinale. Bei 2 Schützen entfällt das Match um Platz 3 (04 Nr. 87). Tritt ein Gegner nicht an, trägt das Büro das im Zettel des Matches ein, solange kein Pfeil eingetragen ist (04 Nr. 88). Verlierer einer Runde werden nach ihrem Quali-Platz sortiert (Viertelfinale Platz 5 bis 8). Finalzettel als PDF je Runde, ein Blatt je Match, auf Papier zwei Exemplare (07 D2). Ersetzt das separate Final Apollon.

| Wettbewerb | Format (SpO) | Eingabe je Passe |
|---|---|---|
| Einzel Recurve, Blank, Lang | Sätze zu 3 Pfeilen, max. 5 Sätze, Sieg bei 6 Satzpunkten (6.4.3.2.5, 6.5.3.2.5) | Ringe beider Schützen, Satzpunkte rechnet das Programm |
| Einzel Compound | 5 Passen zu 3 Pfeilen kumulativ (6.4.3.2.6, 6.5.3.2.6) | Ringe beider Schützen |
| Mannschaft Recurve | Sätze zu 6 Pfeilen, max. 4 Sätze, Sieg bei 5 (6.5.3.3) | Ringe beider Teams |
| Mixed Recurve | Sätze zu 4 Pfeilen, sonst wie Mannschaft | Ringe beider Teams |
| Mannschaft und Mixed Compound | 4 Passen kumulativ (6.5.3.3.8) | Ringe beider Teams |

Ist das Match nach der letzten Passe offen, meldet das Programm "Stechen nötig" und fragt nur: "Wessen Pfeil liegt näher am Zentrum?" Der Sieger erhält einen Satzpunkt. Wer zum Stechen nicht antritt, verliert.

### Mannschafts- und Mixed-Finale (06_Umsetzung_Review Aufgabe 7)

Nur im Freien. Teil 6.4 der SpO (Halle) kennt kein Mannschaftsfinale. Voraussetzung im Turnier: Finale und Mannschaftswertung eingeschaltet.

**Wettbewerbe.** Neben dem Einzel gibt es je Klasse das Mannschaftsfinale und je Bogenart und Altersklasse das Mixed-Finale.

- **Mannschaft:** alle gemeldeten Mannschaften der Klasse, die gewertet werden (nicht geplatzt). Automatische Vereinsmannschaften schießen kein Finale.
- **Mixed:** Teams gibt es nur auf Antrag. Das Büro stellt sie in W2 oder W6 zusammen, eine Frau und ein Mann (6.5.3.3.2) mit gleicher Bogenart und gleicher Altersklasse, auch aus verschiedenen Vereinen und ohne Verein. Bei einer Meisterschaft nach DSB weist Apollon dann auf SpO 0.7.2.2 hin (04 Nr. 89). Beide Vereine stehen überall, wo ein Verein steht. Ohne Mixed-Team gibt es kein Mixed-Finale, und keine Station wartet darauf. Auflösen geht, bis das Mixed-Finale begonnen hat.
- **Nur volle Teams im Finale (06_Umsetzung_Review Aufgabe 8):** Am Finale nehmen nur Mannschaften mit 3 gewerteten Schützen und Mixed-Teams mit 2 teil (SpO 6.5.3.3). Eine Zweiermannschaft der freien Regel steht in der Ergebnisliste, aber nicht in Setzliste, Stechen und Los. W6 zeigt dazu: "1 Mannschaft hat keine 3 gewerteten Schützen und nimmt nicht am Finale teil."
- **Größe:** die größte von 4, 8 und 16, die zur Zahl der gewerteten Teams passt. Unter 4 Teams gibt es kein Mannschaftsfinale. Annahme, die SpO nennt keine Größe.
- **Setzliste:** nach dem Mannschaftsergebnis (Summe der gewerteten Schützen, dann Zähler) wie im Einzel. Gleichstand an der Finalgrenze wird gestochen, völlig Gleiche für die Setzposition gelost. W6 zeigt diese Fälle unter dem Namen des Wettbewerbs, zum Beispiel "Recurve Herren Mannschaft".

**Stechen im Match** (6.5.3.3.8): Jedes Teammitglied schießt einen Pfeil. W7 fragt "Welche Ringe hat jeder Pfeil?" je Team. Die höhere Summe gewinnt. Bei gleicher Summe fragt W7 "Wessen Pfeil liegt näher am Zentrum?".

**Ergebnisliste:** Die Mannschaftsliste der Klasse und die Mixed-Liste bekommen die Plätze aus dem Finale wie im Einzel. Verlierer einer Runde nach Setzposition.

**Uhrzeit** (13 B5): W7 fragt je Finalrunde freiwillig nach der geplanten Uhrzeit. Sie steht auf den Finalzetteln und im Finalbaum und sperrt nichts.

## W8 Abschluss

1. Ergebnislisten prüfen (Filter: Durchgang, Klasse, Land, Einzel/Mannschaft).
2. Siegerehrung: Liste bis Platz X, Urkunden (Vorlage, bis Platz, eine je Mannschaftsmitglied).
3. Veröffentlichen: PDF, HTML-Datei, Excel im alten Spaltenformat, optional FTP.
3a. Export an andere Systeme (DSB Sportlerdatenbank, David, Verband) über den **Export-Wizard** (siehe unten).
4. Meisterschaft: Abmeldungen, Prüfung Klassen der nächsten Meisterschaft, Weitermeldung exportieren.
5. Archivieren: Vollsicherung als Datei. Schützen und Ergebnisse wandern in den Schützenstamm.

## Export- und Import-Wizard (Spalten zuordnen)

Weil die Formate der Zielsysteme nicht bekannt sind, legt der Benutzer sie einmal selbst fest. Danach ist der Export ein Klick.

| Schritt | Frage | Vorschlag |
|---|---|---|
| 1 | Wohin soll exportiert werden? Vorlage wählen oder neue anlegen | Mitgeliefert: "Apollon Ergebnisse Einzel" mit den alten Excel-Spalten |
| 2 | Wie sieht die Datei aus? Trennzeichen, Kopfzeile ja/nein, Zeichensatz | Semikolon, Kopfzeile, Windows-Zeichensatz (passt zu deutschem Excel) |
| 3 | Welche Spalten in welcher Reihenfolge? Links die verfügbaren Felder, rechts die Spalten der Datei. Ziehen, umbenennen, feste Werte, Datumsformat | |
| 4 | Vorschau mit den ersten 5 echten Zeilen | |
| 5 | Unter welchem Namen speichern? | |

Hat man eine Beispieldatei des Zielsystems, kann man sie in Schritt 3 hochladen. Der Wizard liest die Kopfzeile und schlägt passende Felder vor.
Derselbe Wizard dient umgekehrt in W2 zum **Import** von Teilnehmerlisten aus fremden Dateien.

## Meldekette (14 Aufgabe M9, freigegeben und gebaut am 27.12.2026)

Stand 27.12.2026, gebaut mit M9. Abweichung vom Entwurf: Die eingelesenen Werte stehen in einer eigenen Tabelle `meldung` statt am Teilnehmer. So bleiben bei doppelt Gemeldeten beide Meldungen bekannt.

### Ansicht „Meldungen der unteren Meisterschaften“ in W2

Nur bei Meisterschaften über der Vereinsebene. Je Datei eine Zeile:

| Herkunft | Stand der Datei | Gemeldet | Davon nicht gestartet | |
|---|---|---|---|---|
| Kreis Hamm | 12.01.2027, 18:40 | 42 | 1 | Neue Datei einlesen, Entfernen |

Die Herkunft fragt Apollon beim ersten Einlesen: „Von welcher Meisterschaft kommt diese Datei?“. Vorschlag ist der Name des Turniers. Dafür bekommt `meldung.csv` drei Spalten am Ende (Herkunft, Turnier, Stand). Alte Dateien und Excel-Listen ohne diese Spalten gehen weiter, dann trägt das Büro die Herkunft ein.

### Beispiel 1: Kreise an den Bezirk

Zum Bezirk gehören die Kreise Hamm und Unna.

1. Das Büro liest die Datei aus Hamm ein: 42 Schützen, alle neu.
2. Es liest die Datei aus Unna ein: 35 Schützen. Anna Beispiel steht in beiden Dateien, gleicher Bogen, gleiche Klasse, gleicher Pass. Hamm meldet 512 Ringe, Unna 524.
3. Apollon fragt: „Anna Beispiel ist zweimal gemeldet. Welche Meldung gilt?“ Vorgewählt ist Unna mit 524 Ringen. Dazu der Hinweis, dass ein Schütze nicht bei zwei Meisterschaften derselben Stufe starten darf (SpO 0.7.4.1). Das Büro entscheidet, Apollon sperrt niemanden.
4. Ergebnis: 76 Teilnehmer. Der Limitrechner und die Plätze je Klasse rechnen mit diesen 76.

Kreis Hamm schickt danach eine berichtigte Datei. Beim Einlesen mit derselben Herkunft zeigt Apollon nur den Unterschied:

| Was | Schütze | Vorher | Nachher |
|---|---|---|---|
| Neu | Carl Neu, Recurve Herren | | 498 Ringe |
| Geändert | Dora Muster, Recurve Damen | 501 Ringe | 511 Ringe |
| Fällt weg | Emil Probe, Compound Herren | gemeldet | nicht mehr in der Datei |
| Von Hand geändert | Fritz Test, Klasse Master | Büro: Herren | Datei: Master |

Vorgewählt sind „Neu“ und „Geändert“. „Fällt weg“ braucht einen eigenen Haken, weil der Teilnehmer dabei gelöscht wird. „Von Hand geändert“ bleibt, wie das Büro es eingetragen hat, bis jemand die Datei ausdrücklich wählt. Wer schon ein Ergebnis hat, wird nie gelöscht.

### Beispiel 2: Bezirk an das Land

Die Bezirksmeisterschaft im November 2026 läuft nach dem Sportjahr 2026, die Landesmeisterschaft im Februar 2027 nach 2027.

1. Der Bezirk legt in W8 je Klasse fest, in welcher Klasse weitergemeldet wird. Vorschlag ist dieselbe. Ist sie beim Land nicht ausgeschrieben, wählt das Büro eine andere, vorgeschlagen nach SpO 0.7.1.1 die nächsthöhere, sonst Herren oder Damen. Beispiel: Compound Senioren wird als Compound Master gemeldet.
2. Das Sportjahr wechselt. Apollon rechnet die Altersklasse für 2027 neu. Ein Jugendlicher, der 2027 Junior ist, wird als Junior vorgeschlagen und in der Liste gekennzeichnet: „wechselt mit dem Sportjahr von Jugend zu Junioren“.
3. Die Vorleistung bleibt immer das geschossene Ergebnis. War die Entfernung oder die Auflage eine andere als in der neuen Klasse, steht ein Hinweis daneben, denn die Ringe sind dann nicht vergleichbar.
4. Das Land liest die Dateien aller Bezirke ein wie in Beispiel 1.

### Umsetzung

- Tabelle `meldung_herkunft` (Turnier, Name, Stand, eingelesen am) und am Teilnehmer die Herkunft mit den zuletzt eingelesenen Werten. Nur so lässt sich erkennen, was von Hand geändert wurde.
- Vergleich im Fachkern (`domain/meldung/Meldeabgleich`), gleiche Person über Passnummer, sonst Name, Verein und Geburtsdatum.
- `klasse.weitermeldung_als` für die Klasse der nächsten Meisterschaft.

### Fragen

1. Passt der Ablauf in beiden Beispielen?
2. Soll die höhere Vorleistung vorgeschlagen werden, auch wenn sie aus der älteren Datei kommt? Vorschlag: ja.
3. Die Klasse der nächsten Meisterschaft: Legt sie die meldende Stufe fest (W8) oder die empfangende (W2)? Vorschlag: die meldende, W2 warnt nur bei nicht angebotenen Klassen.

## Bewusste Vereinfachungen gegenüber Apollon (bitte prüfen)

1. **Sortierung bei Gleichstand** nach SpO: Ringe, Stechen (nur an der Finalgrenze), dann Halle 10er und 9er, im Freien X und dann 10er inklusive X, Feld 6er und 5er, 3D 11er und 10er. Danach gleichwertig. Gelost wird nur für die Setzliste und zwar automatisch. In Apollon musste man Loswerte selbst eintragen, auch für Schützen mit mehr Zehnern (Beispiel 73B im Handbuch).
2. **Keine aktuelle Gruppe** mehr als Zustand. Das war die häufigste Fehlerquelle laut Handbuch ("vorher Gruppe 1 laden").
3. **Mannschaften über mehrere Durchgänge** sind der Normalfall und brauchen keine eigene Maske.
4. **Monitor und Finale** sind integriert. Es gibt keine Dateiübergabe mehr.

## Entwurf: Modulares Turnier (07 Aufgabe G2, zur Abstimmung)

Stand 05.12.2026. Nur ein Entwurf. Gebaut wird erst nach Phase H und nach Abstimmung mit dem Anwender (04_Offene_Fragen Nr. 29). Die offenen Fragen stehen am Ende und in 04_Offene_Fragen Nr. 48 bis 53.

### Idee

Heute bestimmen feste Schalter aus W1 Schritt 4 (Finale, Mannschaften, Meisterschaft) und die Runde, welche Stationen ein Turnier hat. Künftig ist ein Turnier eine Folge von **Bausteinen**. Jeder Baustein bringt seine Stationen in die Ablaufleiste mit, seine Fragen in W1 und seine Listen in W4 und W8. Wer nur „Weiter“ klickt, bekommt weiter ein Vereinsturnier mit einem Baustein Qualifikation.

### Bausteine

| Baustein | Braucht | Stationen | Fragen in W1 | Heute |
|---|---|---|---|---|
| Qualifikation | nichts, jedes Turnier hat genau eine erste | 2 Teilnehmer, 3 Scheibenplan, 4 Drucken, 5 Turniertag, 6 Gleichstände | Runde, Startgruppen, Durchgänge, Klassen | Grundform jedes Turniers |
| Mannschaftswertung | eine Qualifikation | in 2 (Mannschaften bilden) und 8 (Liste) | Mannschaftsregel, Vereinsmannschaften | Schalter „Mannschaften“ |
| Finale Einzel | eine Qualifikation, Runde mit Finale | 7 Finale | Finalgröße je Klasse | Schalter „Finale“ |
| Finale Mannschaft | Mannschaftswertung nach SpO, Finale Einzel | 7 Finale | keine | `Teamfinale.aktiv` |
| Finale Mixed | Mannschaftswertung, Finale Einzel | 7 Finale | keine | `Teamfinale.aktiv` |
| Zweite Runde | eine Qualifikation | eigene Stationen 3 bis 6 hinter der ersten | Runde, Tag, Wertung | fehlt (DBSV 3D Jagd nach 3D Wald, Feld Tag 2) |
| Ligaspieltag | eine Liga (H3) | Spielplan statt 3, Begegnungen statt 5 bis 7 | Liga, Spieltag | fehlt, wartet auf H3 |

Meisterschaft, Rekorde, Weitermeldung und international bleiben Eigenschaften des Turniers, keine Bausteine. Sie ändern Regeln, aber keine Stationen.

### Abhängigkeiten

```
Qualifikation ──► Mannschaftswertung ──► Finale Mannschaft
      │                    └───────────► Finale Mixed
      ├──────────► Finale Einzel ───────► (Finale Mannschaft, Finale Mixed)
      └──────────► Zweite Runde
Liga (H3) ───────► Ligaspieltag
```

Der Fachkern prüft die Abhängigkeiten (`Turnierablauf.pruefe`). Wer in W1 einen Baustein abwählt, verliert die abhängigen mit Rückfrage. Ob ein Finale möglich ist, sagt weiter das Regelwerk (`Runde.finaleMoeglich`, Teamfinale nur im Freien).

### Ablaufleiste

Die Ablaufleiste reiht die Stationen der Bausteine in ihrer Reihenfolge. Station 1 und 8 hat jedes Turnier. Beispiel Landesmeisterschaft im Freien mit Finale:

```
[1 Turnier] → [2 Teilnehmer] → [3 Scheibenplan] → [4 Drucken] → [5 Turniertag] → [6 Gleichstände] → [7 Finale] → [8 Abschluss]
```

Beispiel DBSV 3D mit Jagd am zweiten Tag:

```
[1 Turnier] → [2 Teilnehmer] → [3 Scheibenplan Wald] → [4 Drucken] → [5 Tag 1 Wald] → [6 Gleichstände] → [3 Scheibenplan Jagd] → [5 Tag 2 Jagd] → [8 Abschluss]
```

Die Ampeln rechnet weiter `Ablaufleiste`, aber je Baustein. Der nächste Schritt ist die erste nicht grüne Station über alle Bausteine.

### W1

Schritt 4 „Was gehört zum Turnier dazu?“ zeigt die Bausteine als Kacheln mit einem Satz Erklärung. Vorgeschlagen sind Qualifikation und Mannschaftswertung. Mögliche Bausteine kommen vom Server (`/api/wizard/turnier/bausteine?regelwerk=&runde=`), keine Regel steht in Angular. Für eine Zweite Runde fragt W1 „Was wird am zweiten Tag geschossen?“ und „Zählen beide Runden zusammen?“.

### Datenmodell (Vorschlag)

- Tabelle `baustein` mit `turnier_id`, `nummer` (Reihenfolge), `art`, `runde` (nur Zweite Runde), `einstellungen` (JSON) und `startgruppen`.
- `turnier.finale` und `turnier.mannschaften` bleiben als abgeleitete Werte, bis alle Stellen auf Bausteine umgestellt sind.
- Migration: jedes Turnier bekommt Qualifikation, mit `mannschaften` die Mannschaftswertung, mit `finale` das Finale Einzel, mit aktivem Teamfinale die Bausteine Finale Mannschaft und Finale Mixed. Ergebnisse, Finalmatches und Stechen gehören zum Baustein, aus dem sie stammen. Bei alten Turnieren ist das immer der erste.
- Vorlagen (G1) speichern die Bausteine mit. Das Format der Datei steigt dann auf 2, Vorlagen im Format 1 werden beim Einlesen übersetzt.

### Offene Fragen an den Anwender

1. Reicht eine feste Reihenfolge (Qualifikation, Zweite Runde, Finale), oder soll das Büro Bausteine frei ordnen?
2. Zweite Runde: Gibt es eine gemeinsame Rangliste aus beiden Runden (Summe), je Runde eine eigene oder beides?
3. Zweite Runde: Startet jeder in beiden Runden, oder melden sich Schützen je Runde an?
4. Zählen Mannschaften auch in der Zweiten Runde, und dann getrennt oder gemeinsam?
5. Welche Turniere außer DBSV 3D Wald und Jagd und Feld an zwei Tagen brauchen zwei Runden?
6. Soll ein laufendes Turnier noch Bausteine bekommen können (z. B. Finale nachträglich), oder nur vor dem ersten Ergebnis?

Empfehlung: Bis zur Entscheidung bleiben die Schalter. G1 (Vorlagen) und Phase H bauen auf ihnen auf und lassen sich später übersetzen.
