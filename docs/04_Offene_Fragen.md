# Offene Fragen und Annahmen

Stand: elfte Runde (26.12.2026). Nr. 1 bis 66 sind entschieden, Nr. 67 bis 70 (Phase M) werden zu Beginn ihrer Aufgabe gefragt. Die Entscheidungen zu `07_Neue_Anforderungen.md` sind am 04.12.2026 mit dem Anwender durchgegangen.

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
| 10 | Feld und 3D: Gruppen nach Pflock, Vereine mischen | erledigt mit M6 (27.12.2026), DSB in `DsbRegelwerk.pflock`. WA, DBSV und IFAA hatten ihre Pflöcke schon. |
| 11 | Kleines Finalfeld: Büro fragen | erledigt (W6 fragt bei 2 oder 3 Schützen) |
| 12 | Finalgröße nach Teilnehmerzahl vorschlagen | erledigt (W1 legt die Obergrenze fest, W6 zeigt und ändert die Größe) |
| 14 | Endplätze nach dem Finale nach Quali auflösen | erledigt |
| 18 | Compound Halle immer Spot | erledigt |
| 19 | Freiluft-Zettel und Tablet: Summe je Reihe | erledigt (Σ und Ges. je Reihe) |
| 3 | Import und Export für die Meldekette Kreis, Bezirk, Land, DSB mit Qualifikationsringzahl je Klasse | erledigt. Meldedatei, Import mit Vorleistung und Limitrechner seit Phase E, Zusammenführen mehrerer Meisterschaften und Klasse der nächsten Meisterschaft mit M9 |
| 6 | Import der .mdb mit allen Turnieren (Jackcess) | erledigt mit M15 (27.12.2026), Seite `/altes-apollon`. Mit einem echten Archiv noch nicht geprüft |
| 4 | Urkunden und Startkarten nach den Berichten der .mdb | erledigt mit M14 (Urkunden mit eigenen Vorlagen) und M10 (Startkarten), 27.12.2026 |
| 13 | Vereinsmannschaften: Klassen zusammenfassen einstellbar | erledigt mit M11 (27.12.2026). Vorschlag nach den Gruppen der DM 2026, je Klasse änderbar (Nr. 76) |
| 15 | Mannschafts- und Mixed-Finale | erledigt (`finale.Teamfinale`, `ergebnis/Teamauswertung`, Wettbewerb MANNSCHAFT und MIXED in W6 und W7). Mixed-Teams von Hand folgen in M7 |
| 16 | Drucksachen als PDF mit OpenPDF | teilweise. Bausteine und Ergebnisliste erledigt (07 Aufgabe A1). Für die eingebettete Schrift ist zusätzlich `openpdf-fonts-extra` am 04.12.2026 freigegeben. Seitdem auch Änderungsprotokoll (A2), Finalzettel (D2), Gemeldetenliste (E3), Rekordliste (F3) und Auflagenplan (K3). Die übrigen folgen in M10 |
| 1 | bogenfax.de: Format und Art der Anbindung klären | offen, wartet auf Klärung |
| 2 | Detlev Ahlers anfragen | offen, Aufgabe des Anwenders |

## Entscheidungen der fünften Runde (04.12.2026)

Grundlage ist `07_Neue_Anforderungen.md`. Die Spalte Aufgabe verweist auf die Aufgabe dort.

| Nr. | Aufgabe | Thema | Entscheidung |
|---|---|---|---|
| 20 | I | KI | Nur als optionaler Zusatz mit Internet (Cloud-API). Ohne Netz läuft alles mit manueller Eingabe weiter. |
| 21 | B | Regelwerke | Auswählbar sind DSB (SpO), World Archery, DBSV und IFAA (DFBV). |
| 22 | J | Webseite | Keine eigene Webseite. Anleitungen und Hilfe kommen ins Programm. |
| 23 | A2 | Aufbewahrung des Änderungsprotokolls | Bis zum Löschen des Turniers. Vor dem Löschen wird das Protokoll als PDF gesichert. |
| 24 | B2 | Klassennummer bei WA, DBSV, IFAA | Das Kürzel des Regelwerks steht auf Startkarte und Liste (WA `RU18W`, DBSV `Rc-U15-w`, DFBV `01`). Keine laufende Nummer. |
| 25 | C | Server-Sent Events | Jetzt umstellen, mit `SseEmitter` von Spring. Die Abfrage bleibt als Rückfall. |
| 26 | C5 | Flaggen | SVG-Dateien aus `flag-icons` (MIT-Lizenz) mit Lizenzhinweis, keine Laufzeitbibliothek. |
| 27 | E2 | Apache POI | Freigegeben für Import und Export von Excel. |
| 28 | F2 | Gleichstand bei Kreis-, Bezirks- und Landesrekorden | Einstellbar je Ebene („Gleichstand zählt als Rekord“ ja oder nein). |
| 29 | G2 | Modulares Turnier | Erst nach Phase B und H bauen, wenn klar ist, welche Bausteine gebraucht werden. Vorher Entwurf in `02_Wizards.md` mit dem Anwender abstimmen. |
| 30 | H3 | Liga | Entschieden am 27.12.2026. Die Ligaordnung des RSB liegt in `../Regelwerke/Ligaordnung`, der Bauplan in `19_Liga.md` ist freigegeben und geht `07` H3 vor. |
| 31 | J1 | Format der Hilfe | Markdown-Dateien mit eigenem kleinen Umwandler, keine neue Bibliothek. |
| 32 | B5 | DBSV Feld, Pflock für U10 | Gelb. Vom Anwender bestätigt (31.12.2026). |
| 33 | A2 | Wann gilt eine Ergebnisliste als ausgehängt? | Beim Drucken und beim Öffnen des PDFs der Ergebnisliste fragt Apollon „Wird diese Liste ausgehängt?“. Ja merkt sich Zeitpunkt und Startgruppe (Tabelle `aushang`), ohne Startgruppe gilt es für die Gesamtliste. |
| 34 | A2 | Wann ist eine Begründung Pflicht? | Nur bei Korrekturen: ein vorhandener Wert ändert sich und seine Startgruppe oder die Gesamtliste hängt aus. Neue Einträge und Änderungen ohne Wirkung auf die Ergebnisliste (Startplatz, Auflage, Zettel mit „Tablet gilt“) brauchen keine. Nach dem Abschluss braucht jede Änderung Begründung und Bestätigung. Protokolliert wird ab dem ersten Ergebnis immer. |
| 35 | A2 | Filter „Person“ im Änderungsprotokoll | Der betroffene Schütze oder die Mannschaft (eigene Spalte `betrifft`). Das Gerät wird angezeigt, aber nicht gefiltert. |
| 36 | A2 | Protokoll beim Löschen des Turniers | Der Server schreibt es vorher automatisch als PDF in den Datenordner (Unterordner `protokolle`). Geht das nicht, wird nicht gelöscht. Der Löschdialog nennt den Ordner, W8 bietet das PDF vorher zum Herunterladen an. |

## Daraus folgende Aufgaben der fünften Runde

| Nr. | Aufgabe | Stand |
|---|---|---|
| 26 | Lizenzhinweis für `flag-icons` auf der Seite „Über Apollon“ (J1) | erledigt mit M18 |
| 27 | Apache POI in `apollon-server/pom.xml` aufnehmen, wenn E2 gebaut wird | erledigt mit E2 (`poi-ooxml` 5.5.1, `datei/Tabellendatei`) |
| 30 | Ligaordnung des DSB und des Landesverbands beschaffen | Ligaordnung des RSB liegt vor (27.12.2026). Die Ausschreibung des DSB 2026/27 ist gelesen, es fehlt die des RSB |
| 32 | DBSV fragen, von welchem Pflock U10 im Feld schießt | erledigt, Gelb (Anwender, 31.12.2026) |

## Entscheidungen der sechsten Runde (05.12.2026)

| Nr. | Aufgabe | Frage | Entscheidung |
|---|---|---|---|
| 37 | D1 | Darf das Büro einen Zettel trotz fehlender Unterschrift annehmen? | Nein. Ohne beide Unterschriften (Schütze und Schreiber) wird das Ergebnis nie amtlich. Der Zettel geht zur Unterschrift zurück. Das Büro kann nur „Zettel fehlt oder nicht unterschrieben“ festhalten (`BEANSTANDET`). |
| 38 | D3 | Darf die nächste Finalrunde mit einem vorläufigen Sieger beginnen? | Nein. Die nächste Runde erst, wenn das Match amtlich ist (Zettel erfasst und von allen unterschrieben). Ändert der Zettel später den Sieger, warnt W7 und das Büro entscheidet mit Begründung. |
| 39 | D1, D3 | Aushangfrist vor Stechen und Finale | Das amtliche Ergebnis der Qualifikation muss eine Frist lang aushängen, damit Einsprüche möglich sind. Erst danach sind Stechen, Los und „Finale erstellen“ möglich. Die Frist kommt aus dem Regelwerk: DSB 20 Minuten (SpO 6.3.6.1.7), WA 5 Minuten (Book 2, 3.12.3.1), DBSV 15 Minuten (WKO 1.10.4), IFAA 60 Minuten (DFBV 9.6). Ohne Angabe 15 Minuten. Das Büro kann sie je Turnier ändern. Sie beginnt mit dem Aushang einer amtlichen Liste (Nr. 33), eine vorläufige Liste zählt nicht. |
| 40 | D3 | Gilt die Frist auch zwischen den Finalrunden? | Nein. Zwischen den Finalrunden reicht ein amtliches Match. |

Nr. 34 nennt noch „Zettel mit „Tablet gilt““. Seit D1 gibt es „Tablet gilt“ nicht mehr, bei Abweichung gilt immer der Zettel.

## Entscheidungen der siebten Runde (05.12.2026)

| Nr. | Aufgabe | Frage | Entscheidung |
|---|---|---|---|
| 41 | E1 | Wer ist für die nächste Meisterschaft qualifiziert? | Nur nach Ringen. Qualifiziert ist, wer die Limitzahl erreicht und nicht verzichtet. Haben mehrere genau die Limitzahl, sind alle qualifiziert. Eine Begrenzung nach Plätzen und Nachrücker nach Plätzen gibt es nicht (weicht von 07 E1 ab). |
| 42 | E1 | Wie entsteht die Limitzahl? | Die höhere Meisterschaft rechnet sie, wenn alle Meldungen da sind. Aus der Zahl der Scheiben, dem Anteil der Klasse an den Meldungen und den Schützen je Scheibe ergeben sich die Plätze der Klasse, zum Beispiel 50 Scheiben, 10 Prozent Junioren, 4 Schützen je Scheibe, also 20 Plätze. Die Limitzahl sind die Ringe des letzten, der noch einen Platz bekommt. Wer verzichtet, zählt nicht mit. Haben mehrere genau diese Ringzahl, plant der Verantwortliche eine Scheibe mehr oder setzt die Ringzahl eins höher. Apollon zeigt beides. Der Rechner wird in Phase E gebaut. |
| 43 | E1 | Was wird aus „Anzahl Quali-Plätze“ (`klasse.quali_anzahl`)? | Bleibt als Angabe „verfügbare Plätze der nächsten Meisterschaft“, schneidet die Liste der Qualifizierten aber nicht mehr ab. |
| 44 | E2 | Wie weit geht das Einlesen der Limitzahlen? | Limit je Klasse dieses Turniers. Zeilen des Dokuments werden eigenen Klassen zugeordnet. CSV und Excel (Apache POI, Nr. 27), PDF und Foto erst mit Phase I. Ein eigenes Klassenmodell der nächsten Meisterschaft (Funktionslandkarte 18.2) folgt später. |
| 45 | E1 | Was passiert mit Gemeldeten unter dem errechneten Limit? | Sie werden abgemeldet und als „unter dem Limit“ gemerkt. Sinkt das Limit später, meldet Apollon sie wieder an. Wer keine Vorleistung hat, bleibt angemeldet und erscheint als Hinweis (Annahme). |
| 46 | E1 | Wo steht der Limitrechner? | In W3 Schritt 1 neben der Klasseneröffnung, vor dem Scheibenplan. |
| 47 | Build | Wer baut und testet? | Der Anwender startet `mvnw clean verify` in VS Code mit Claude Code. |

## Entscheidungen der achten Runde (05.12.2026)

Modulares Turnier (G2): Entwurf in `02_Wizards.md`, Abschnitt „Entwurf: Modulares Turnier“. Gebaut wird nach Phase H (Nr. 29). Nr. 48 bis 53 sind alle wie vorgeschlagen entschieden.

| Nr. | Aufgabe | Frage | Entscheidung |
|---|---|---|---|
| 48 | G2 | Feste Reihenfolge der Bausteine oder frei ordnen? | Fest: Qualifikation, Zweite Runde, Finale. |
| 49 | G2 | Zweite Runde: gemeinsame Rangliste aus beiden Runden, je Runde eine eigene oder beides? | Beides, gemeinsame Liste als Endergebnis. |
| 50 | G2 | Zweite Runde: Startet jeder in beiden Runden oder Meldung je Runde? | Jeder startet in beiden. |
| 51 | G2 | Mannschaften in der Zweiten Runde getrennt oder gemeinsam gewertet? | Gemeinsam über beide Runden. |
| 52 | G2 | Welche Turniere außer DBSV 3D Wald und Jagd und Feld an zwei Tagen brauchen zwei Runden? | Keine weiteren. |
| 53 | G2 | Bausteine nachträglich hinzufügen, auch nach dem ersten Ergebnis? | Nur bis zum ersten Ergebnis, danach nur Finale nach Rückfrage. |
| 54 | D3 | Gelten die Annahmen aus D3 (`fortschritt.md`, Abschnitt D3, Punkte 1 bis 6)? | Ja, alle bestätigt. |
| 55 | H3 | Welche Art von Liga zuerst? | Rheinlandliga, Landesoberliga und Landesliga Bogen des RSB mit Matches und Satzsystem nach DSB (`19_Liga.md`, 27.12.2026). |

## Entscheidungen der neunten Runde (05.12.2026)

Auflagen je Scheibenhälfte und Zettelkontrolle ohne Tablet (Phase K, `09_Phase_K_Auflagen_und_Zettel.md`).

| Nr. | Aufgabe | Frage | Entscheidung |
|---|---|---|---|
| 56 | K1 | Dürfen auf einer Scheibe verschiedene Auflagen hängen? | Je Scheibenhälfte eine Auflage. Die Hälften dürfen sich unterscheiden, die Schützen einer Hälfte nicht untereinander. Berichtigt am 06.12.2026 nach SpO und WA: Die linke Hälfte gehört A und C, die rechte B und D (SpO 6.4.1.2.1 bis 6.4.1.2.3, WA Book 3 11.1.2, DBSV WKO 4.1.3, DFBV 6.7.2.5). A und B schießen gleichzeitig nebeneinander. Die Beschreibung „AB links, CD rechts“ in `09` war ein Versehen. Vom Anwender bestätigt am 27.12.2026. |
| 57 | K5 | Wie werden die Unterschriften bei der Zettelerfassung eingegeben? | Eigenes Tastaturfeld je Zeile, keine Haken oder Schalter. |
| 58 | K4 | Was wird vom Zettel ohne Tablet abgetippt? | Summe und die Zähler des Regelwerks (z. B. 10er und X). Pfeil für Pfeil nur bei Bedarf. |
| 59 | K1 | Wie werden Grenzfälle eingeordnet? | 60er Spot und 80er Spots: jeder Schütze eine eigene Auflage (SpO 6.4.1.2.3, vier im Quadrat). 80 cm in der Halle und im Freien: ganze Scheibe (SpO 6.6 „je eine pro Scheibe“). Eine Scheibe hat genau eine Entfernung. IFAA wie DSB je Hälfte eine Auflage. |
| 60 | K6 | Gilt die Sortierung der Entfernungen zur Schießleitung hin auch in der Halle? | Ja, in der Halle wählbar und vorgeschlagen (06.12.2026). W1 fragt in der Halle „links bei Scheibe 1“, „rechts bei der letzten Scheibe“ oder „nicht sortieren“, Vorschlag links. Im Freien nur links oder rechts, Vorschlag links. Bei Feld, Wald und 3D wird nicht gefragt. |

Fundstelle zu K6: SpO 6.5.2.5 „Empfohlene Anlage des Wettkampffeldes“ zeigt in der Skizze den Stand des Schießleiters (8) am Ende der Schießlinie auf der Seite der 90-m-Scheiben. Text gibt es dazu nicht. WA Book 2 7.2.5.8 verlangt nur eine erhöhte Plattform mit freier Sicht, WA Book 3 sagt zum Aufbau des Feldes nichts. Dass die Entfernungen über alle Scheiben sortiert liegen und die Schießleitung links oder rechts stehen kann, ist eine Anforderung des Anwenders.

Offen: Ob bei der IFAA Vollscheibe und Spotscheibe auf einer Scheibe hängen dürfen (DFBV 6.6.5.5 nennt nur 4 Auflagen je Scheibe), ist nicht geregelt. Bis zur Klärung gilt die Hälftenregel wie beim DSB.

## Offene Fragen der zehnten Runde (Phase L, 26.12.2026)

Aus `11_Phase_L_Scheiben_Finale_Ausschreibung_KI.md`. Werden zu Beginn der jeweiligen Aufgabe gefragt und hier mit der Antwort eingetragen.

| Nr. | Aufgabe | Frage | Vorschlag | Antwort |
|---|---|---|---|---|
| 61 | L1 | Gilt die Scheibenzahl je Startgruppe oder für das ganze Turnier? | Je Startgruppe, weil dieselben Scheiben mehrfach benutzt werden. Je Startgruppe änderbar | Für das ganze Turnier, eine Zahl für alle Startgruppen (26.12.2026) |
| 62 | L1 | Wonach werden die Plätze verteilt, solange es keine Meldungen gibt? | Nach den Meldungen des Vorjahres, wenn das Turnier daraus angelegt wurde. Sonst trägt das Büro die Plätze je Klasse ein. Später nach den echten Meldungen | Wie vorgeschlagen (26.12.2026) |
| 63 | L1 | Sollen auch Vereinsturniere Plätze je Klasse haben? | Nur Gesamtplätze. Aufteilung auf Klassen einschaltbar, bei Meisterschaften vorgewählt | Auch Vereinsturniere teilen die Plätze auf die Klassen auf. Hat eine Klasse zu wenige Schützen (weniger als 3 oder 5), wird sie nicht angeboten und man meldet sich in die nächsthöhere Klasse. Die Mindestzahl wird einstellbar, Vorschlag 3 (26.12.2026) |
| 64 | L1 | Was passiert, wenn eine Klasse voll ist? | W2 warnt, sperrt aber nicht | W2 warnt, sperrt aber nicht (26.12.2026) |
| 65 | L3 | Welche Formate für die Ausschreibung? | Textdatei (.txt) und Word (.docx). Word geht mit dem freigegebenen Apache POI | Textdatei (.txt) und Word (.docx) (26.12.2026) |

## Offene Fragen der elften Runde (Phase M, 26.12.2026)

Aus `14_Phase_M_Offene_Punkte_Anweisungen.md`. Werden zu Beginn der jeweiligen Aufgabe gefragt und hier mit der Antwort eingetragen.

| Nr. | Aufgabe | Frage | Vorschlag | Antwort |
|---|---|---|---|---|
| 66 | M2 | Wie oft und wohin wird automatisch gesichert? | Alle 10 Minuten, wenn sich etwas geändert hat, und beim Beenden. Unterordner `sicherungen`. Die letzten 20 und je Tag eine für 30 Tage. Zusätzlicher Ordner wählbar, z. B. USB-Stick | Alle 5 Minuten, wenn sich etwas geändert hat, sonst wie der Vorschlag (beim Beenden, Unterordner `sicherungen`, die letzten 20 und je Tag eine für 30 Tage, Zweitordner wählbar). Entschieden am 26.12.2026 |
| 67 | M4 | Dürfen Schützen ganz gelöscht werden? | Nur ohne Start in einem Turnier. Sonst ausblenden | Ja, ganz löschen muss immer möglich sein (DSGVO). In alten Turnieren steht dann „Gelöschter Schütze“ oder „Gelöschte Schützin“ (27.12.2026) |
| 68 | M6 | Von welchem Pflock schießen Klassen, die in der Tabelle der SpO fehlen? | Schüler A Blank und Compound sowie Schüler B und C gelb, als Annahme markiert | Kein Pflock. Apollon zeigt für diese Klassen keinen, das Büro legt ihn fest (27.12.2026) |
| 69 | M8 | Braucht ein Mannschaftsturnier Ersatzschützen und Wechsel zwischen Durchgängen? | Nein, 3 bis 4 feste Schützen | Nein, 3 bis 4 feste Schützen (27.12.2026) |
| 70 | M16 | Wird der Upload der Ergebnisse noch gebraucht? | Nein, die HTML-Datei reicht. Entfällt dann | Ja, der Upload wird gebaut (27.12.2026) |
| 71 | M7 | Mixed-Team von Hand: Was gilt bei verschiedenen Altersklassen? | Nicht erlauben | Nicht erlauben, beide aus derselben Altersklasse (27.12.2026). Gilt weiter, der gemeinsame Verein ist seit Nr. 89 keine Bedingung mehr |
| 72 | M15 | Darf Jackcess (Apache-Lizenz 2.0) für den Import der .mdb eingebunden werden? | Ja | Ja, freigegeben (27.12.2026) |
| 73 | M17 | Ist der Entwurf unter `/entwurf` freigegeben? | | Ja, freigegeben. Nach der ersten Seite ein Bildschirmfoto zeigen (27.12.2026) |

## Entscheidungen der zwölften Runde (Phase M, 27.12.2026)

Befund und Vorschläge stehen in `16_Freigaben_Phase_M.md`, M9 in `02_Wizards.md`, M15 in `15_Import_mdb.md`.

| Nr. | Aufgabe | Frage | Vorschlag | Antwort |
|---|---|---|---|---|
| 74 | M9 | Passt der Ablauf der Meldekette in beiden Beispielen? | Ja, die meldende Stufe legt die Klasse der nächsten Meisterschaft fest | Ja, wie vorgeschlagen. Die höhere Vorleistung wird vorgeschlagen, auch wenn sie aus der älteren Datei kommt (27.12.2026) |
| 75 | M10 | In welcher Reihenfolge kommen die Drucksachen? | Wie in der Liste unten | Wie vorgeschlagen, Schießzettel zuerst (27.12.2026) |
| 76 | M11 | Welche Klassen bilden zusammen eine Vereinsmannschaft? | Gruppen wie in der Datei der DM 2026, änderbar | Wie vorgeschlagen (27.12.2026) |
| 77 | M14 | Welche Urkunden werden gebraucht? | „Schlicht“, „Vordruck“ und eigene Vorlagen | Wie vorgeschlagen (27.12.2026) |
| 78 | M15 | Passt die Zuordnung, und gibt es ein Archiv zum Testen? | | Zuordnung: Ja (27.12.2026). Ein Archiv zum Testen fehlt noch |
| 79 | M16 | Wie wird der Ländervergleich gerechnet? | Beste n je Klasse und Verband | Wie vorgeschlagen (27.12.2026) |
| 80 | M16 | Darf für den Upload Apache Commons Net eingebunden werden? | Ja, sonst geht das Passwort unverschlüsselt über das Netz | Ja, freigegeben (27.12.2026) |
| 81 | M20 | Kleine Lösung für die zweite Runde oder Umbau auf Bausteine? | Kleine Lösung | Kleine Lösung (27.12.2026) |
| 82 | M22 Fund P4 | Wer trägt das Rekordkürzel, wenn mehrere über dem alten Rekord liegen? | Nur das beste Ergebnis | Nur das beste Ergebnis, bei gleichen Ringen alle Besten (27.12.2026) |
| 83 | M17 | Passt die Startseite im neuen Design? | | Ja, die übrigen Seiten folgen (27.12.2026) |
| 84 | Lizenzen | Wörtliche Stellen aus den Sportordnungen in der Doku kürzen oder umschreiben? | | Sie bleiben (27.12.2026) |
| 85 | Lizenzen | Reicht es, dass die Lizenztexte der XML-Schemadateien von Tomcat (CDDL, EPL) beiliegen, ohne eigenen Eintrag in `QUELLTEXTE.txt`? | | Ja (27.12.2026) |
| 86 | Lizenzen | Logback legt nur einen Hinweis bei. Dürfen die vollen Texte von der Eclipse Foundation und von GNU kommen? | | Ja (27.12.2026) |

## Finale ohne Gegner (28.12.2026)

| Nr. | Aufgabe | Frage | Vorschlag | Antwort |
|---|---|---|---|---|
| 87 | Finale mit Freilosen | Was passiert, wenn auf eine Seite eines Matches niemand mehr kommen kann, z. B. um Platz 3 bei 3 Schützen im Viererfeld? | | Der andere kommt ohne Match weiter, egal in welcher Runde. Um Platz 3 ist er Dritter, amtlich wird das mit dem Halbfinale, aus dem er kommt. Kann niemand kommen, entfällt das Match (Vorgabe des Anwenders, 28.12.2026) |
| 88 | Finale, Gegner nicht angetreten | Wer gewinnt, wenn einer zum Finalmatch nicht antritt? | Der Anwesende ohne Zettel, der andere bekommt den Platz des Verlierers | Wie vorgeschlagen (Vorgabe des Anwenders, 28.12.2026). World Archery regelt es so (Book 3, 11.4.2). Das gilt bei allen Verbänden (vom Anwender bestätigt, 31.12.2026). Die SpO 2027 nennt für das Finalmatch keine Regel, nur für das Stechen gilt, wer nicht antritt, als Verlierer (6.4.3.1.1, 6.4.3.2.5.1, 6.4.3.2.6.1, 6.5.3.1.1, 6.5.3.2.5.1, 6.5.3.2.6.1) |

## Mixed-Teams auf Antrag (28.12.2026)

| Nr. | Aufgabe | Frage | Vorschlag | Antwort |
|---|---|---|---|---|
| 89 | Mixed-Teams | Wer bildet Mixed-Teams, und müssen beide aus demselben Verein kommen? | | Nur noch von Hand, auf Antrag oder Nachfrage. Das automatische Bilden entfällt. Beide dürfen aus verschiedenen Vereinen kommen, auch Schützen ohne Verein dürfen mitschießen. Es bleiben: eine Frau und ein Mann, gleiche Bogenart, gleiche Altersklasse (Nr. 71), niemand in zwei Teams. Ohne Mixed-Team gibt es kein Mixed-Finale, und keine Station fragt danach. Bei einer Meisterschaft nach DSB weist Apollon auf SpO 0.7.2.2 hin, sperrt aber nicht. Vorhandene Teams bleiben, auch automatisch gebildete, und lassen sich auflösen (Vorgabe des Anwenders, 28.12.2026) |
| 90 | Mixed-Teams | Welcher Verein steht bei einem Team aus zwei Vereinen? | | Beide, überall, wo ein Verein steht, auch im Namensvorschlag („SV Nord / SV Süd Recurve Mixed“) und nach dem Abschluss (Vorgabe des Anwenders, 28.12.2026) |
| 91 | Mixed-Teams | Kann ein Team aus zwei Vereinen einen Mannschaftsrekord schießen? | | Nein (SpO 0.14.2, Vorgabe des Anwenders, 28.12.2026). Das gilt auch bei World Archery, DBSV und DFBV (vom Anwender bestätigt, 31.12.2026). Das Startgeld ändert sich nicht |

## Restpunkte B1 bis B11 und Fragen an die Verbände (31.12.2026)

Vom Anwender entschieden: Beim DFBV dürfen Vollscheibe und Spotscheibe auf einer Scheibe hängen, je Hälfte eine Art. Bei der Mixed Mannschaft des DFBV bleibt alles wie gebaut (Multiplikator auf zwei Stellen gerundet, niemand in zwei Teams, bei Gleichheit die Zähler ohne Gewichtung, danach der gleiche Platz).

Die Antworten 92 bis 95 waren Annahmen, weil die Ordnungen nichts dazu sagen. Der Anwender hat alle vier am 31.12.2026 bestätigt.

| Nr. | Aufgabe | Frage | Antwort |
|---|---|---|---|
| 92 | B3 | Wer kommt ins DBSV-Finale aller Bogenklassen, wenn an der Grenze alles gleich ist? | Verglichen wird das gewichtete Ergebnis, dann das ungewichtete, dann die Zähler. Danach sind die Schützen gleichrangig (WKO 7.4.5). An der Grenze stechen sie wie im Match mit einem Pfeil auf die weiteste Entfernung, bei gleichen Ringen zählt der Abstand zur Mitte (WKO 7.5.3, 8.6.3). Innerhalb des Felds entscheidet das Los über die Setzposition. Auf die Plätze in der Klasse wirkt beides nicht |
| 93 | B4 | Wer sind beim DBSV „die beiden Besten“, die eine Wildcard bekommen (WKO 1.11.2)? | Die mit der höchsten Vorleistung. Bei gleicher oder fehlender Vorleistung wählt das Büro. Höchstens zwei je Klasse. Verzichtet einer, rückt niemand nach |
| 94 | B7 | In welcher Klasse zählt ein Mannschaftsrekord, wenn die Mannschaft die Bogenarten mischt (World Archery Feld und 3D)? | In der eigenen Rekordklasse „Alle Bogenarten“ je Altersklasse und Geschlecht. Weltrekorde gibt es dort nicht (Book 2, 5.3.1.1). Die Mixed Mannschaft des DFBV hat keine Rekordklasse. Vereinsmannschaften, die Apollon bildet, zählen in ihrer Klasse (SpO 0.14.2) |
| 95 | B9 | Was darf ein Foto des Papierzettels, und wer sieht es? | Es ist ein Beleg und ändert kein Ergebnis. Tablets laden nur hoch, ansehen und löschen darf nur das Büro. Höchstens 6 je Zettel. Es liegt in der Datenbank, steht damit in jeder Sicherung und verschwindet mit dem Turnier. Wird ein Schütze gelöscht, gehen alle Fotos mit, auf denen er steht |

## Entscheidung zu L5 Punkt 11 (26.12.2026)

Die Sicherung lässt die Schlüssel der KI weg. Beim Zurückspielen bleibt der Schlüssel des Laptops (14 M1 Punkt 6).
