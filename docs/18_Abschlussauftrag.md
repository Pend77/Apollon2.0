# 18 Abschlussauftrag: alles Offene in einem Lauf

Stand 27.12.2026. Alle Entscheidungen sind getroffen (04 Nr. 74 bis 83). Der Anwender will keinen Zwischenstopp. Dieser Auftrag geht den Haltepunkten in `14` und `16` vor („Freigabe abwarten“, „zeig mir“, „warte“, „eine eigene Sitzung“).

## Arbeitsweise

- Die Liste unten von oben nach unten abarbeiten. Nach jeder Zeile sofort mit der nächsten weitermachen.
- Je Zeile: umsetzen mit Test, `mvnw clean verify`, im Browser durchklicken, committen, `docs/fortschritt.md`, `CLAUDE.md` und `docs/13_Offene_Punkte.md` nachziehen, hier abhaken, `phase-l` nach origin schieben.
- Größere Aufgaben in mehrere Commits teilen. Nie mit roten Tests zur nächsten Zeile.
- Wird die Sitzung unterbrochen oder zusammengefasst: diese Datei und `git status` lesen und bei der ersten offenen Zeile weitermachen.
- Kleine Unklarheiten selbst entscheiden, die einfachere Lösung nehmen und unten unter „Annahmen“ eintragen. Regeln einer Sportordnung nie erfinden, immer mit Fundstelle.
- Nur anhalten, wenn Daten verloren gehen könnten, eine weitere Fremdbibliothek nötig wäre oder ein Fehler sich nicht beheben lässt. Lässt sich nur eine Zeile nicht fertigstellen, den Grund eintragen und mit der nächsten weitermachen.
- Nie an der echten Datenbank testen, immer mit eigenem `apollon.datenverzeichnis`. Vorhandene Migrationen nie ändern.
- Was sich nur auf echten Geräten oder mit echten Daten prüfen lässt, als „nicht geprüft“ eintragen, nicht als erledigt melden.

## Liste

### Block A: Fehler aus dem Probelauf (`docs/fortschritt.md`, Abschnitt M22)

Je Fund zuerst ein Test, der den Fehler zeigt, dann die Korrektur.

- [x] Die geänderten Dokumente committen (02, 04, 16, 18, 19)
- [x] P1: Abschluss fragt nach, wenn Finals fehlen, und nennt die Klassen. Siegerehrung und Urkunden dieser Klassen sagen, dass die Qualifikation gilt
- [x] P2: Ohne feste Startgruppe verteilt der Import die Schützen auf alle Startgruppen, höchstens die Plätze je Startgruppe. Steht eine Startgruppe in der Datei, gilt die. Station 3 rät nur dann zu einer weiteren Startgruppe, wenn die vorhandenen voll sind
- [x] P3: Das Tablet zeigt nach erfasstem Zettel einen klaren Hinweis und sperrt die Eingabe
- [x] P5 und P6
- [x] P4: Je Rekord trägt nur das beste Ergebnis das Kürzel, bei gleichen Ringen alle Besten. Gilt für Ergebnisliste, PDF und Monitor, Einzel und Mannschaft (04 Nr. 82)
- [x] P7 bis P14 und die kleinen Punkte darunter

### Block B: Fehlende Funktionen

Einzelheiten in `14`, freigegebene Vorschläge in `16`, die Meldekette in `02`.

- [x] M9 Meldekette, mit Test für erneutes Einlesen derselben Herkunft
- [x] M11 Vereinsmannschaften und Start in höherer Klasse
- [x] M10 Drucksachen als PDF und Paket. Jedes PDF als Bild ansehen, nicht nur den Text prüfen
- [x] M14 Urkunden. Keine Unterschriften und Logos aus der alten Datei übernehmen
- [x] M16 Ländervergleich und Upload. Apache Commons Net ist freigegeben, verschlüsselt (FTPS) ist die Vorgabe. Das Passwort steht nie in Datenbank, Sicherung oder Log. Tests nur gegen einen eigenen Testserver auf diesem Rechner
- [x] M20 Zweite Runde, kleine Lösung mit zwei verbundenen Turnieren (04 Nr. 48 bis 53 beachten)
- [x] M21 Liga nach `19`. Vorher alle PDF in `../Regelwerke/Ligaordnung` lesen und die Regeltabelle in `19` abgleichen. Bei Abweichungen gilt das PDF

### Block C: Oberfläche

- [x] M17 Neues Design auf allen übrigen Seiten, je Seite ein Commit. Tablet und Monitor in passender Fenstergröße prüfen, der Test auf echten Geräten steht in `17`. Startbündel unter 500 kB. Danach `/entwurf` entfernen, das ist freigegeben
- [x] M18 Hilfe im Programm mit J1 aus `07`. Markdown mit dem vorhandenen Umwandler `shared/markdown.ts`. Knopfnamen am laufenden Programm prüfen

### Block D: Abschluss

- [x] Zweiter Probelauf wie M22 auf leerer Datenbank, diesmal auch mit Stechen und Los, Mannschaften nach SpO, Mixed-Finals und den neuen Teilen aus Block B, dazu eine Liga mit 8 Mannschaften und zwei Wettkampftagen. Fehler mit Gewicht hoch oder mittel gleich beheben, kleine nur aufschreiben
- [x] Kopie der echten Datenbank auf den neuen Stand anheben und alle Turniere öffnen. Das Original bleibt unberührt
- [x] README, `CLAUDE.md` („Nächste Schritte“), `13` und `17` auf den Endstand bringen
- [x] Installationspaket neu bauen und prüfen wie in L7. Das bisherige Paket mit Datum im Namen aufheben
- [x] Schlussbericht: was fertig ist, was nicht geprüft wurde, welche Annahmen gelten. Dann fragen, ob `phase-l` nach `main` zusammengeführt wird

## Nicht in diesem Lauf

- M15 mit echtem Archiv, M5 mit der alten Namentabelle: Es fehlen die Dateien
- KI mit echtem Schlüssel, echtes Tablet, Person ohne Vorwissen: Das macht der Anwender

## Annahmen

(trägt Claude Code hier ein)

**M9**

- „Davon nicht gestartet“ zählt die abgemeldeten Teilnehmer der Herkunft.
- Bei doppelt Gemeldeten bleibt die nicht gewählte Meldung gemerkt. Fällt die gewählte weg, ist die andere noch bekannt.
- Das Sportjahr der nächsten Meisterschaft wird ab Oktober als das nächste vorgeschlagen und ist in W8 änderbar.
- Wer einen eingelesenen Teilnehmer von Hand löscht, sieht ihn beim nächsten Einlesen derselben Herkunft wieder unter „Neu“.
- Listen mit fremden Spaltennamen gehen nur über „Datei importieren“, nicht über „Meldungen der unteren Meisterschaften“.

**M11**

- Die Frage stellt W1 nur beim DSB. Bei World Archery, DBSV und DFBV stehen die Gruppen im Regelwerk.
- Ist bei einem Turnier nichts festgelegt, gilt der Vorschlag nach der Tabelle der DM 2026. Turniere, in denen schon Mannschaften von Hand gemeldet sind, behalten eine Wertung je Klasse.
- Wer in W2 eine Mannschaft ausdrücklich für eine Klasse anmeldet (reines Mannschaftsturnier), steht in der Liste dieser Klasse.
- Vereinsmannschaften, die vor M11 gebildet wurden, behalten ihre Liste je Bogen, bis sie neu gebildet werden.
- Automatische Vereinsmannschaften prüft Apollon weiter nicht auf Rekorde.

**M10**

- Verbandsliste, Vereinseinladung und Abrechnung mit dem Landesverband gibt es nur bei Meisterschaften und nur als PDF, nicht als Browseransicht.
- Startgeld je Mannschaft ist neu und gilt für das ganze Turnier, nicht je Klasse. Mixed-Teams und automatisch gebildete Vereinsmannschaften kosten nichts.
- Fehlt der Landesverband, steht der Verein am Ende unter „Ohne Landesverband“. Gedruckt wird trotzdem.
- Im Paket sind Startkarten, Einladung und Startgeld je Verein einzeln, Verbandsliste und Abrechnung je Landesverband. Schießzettel, Auflagenplan und QR-Codes kommen erst dazu, wenn der Scheibenplan steht.
- Startkarten gibt es in einem Aufbau, nicht in den sechs Layouts des alten Apollon.

**M14**

- Einen Meistertitel setzt Apollon nur beim DSB, nur im Einzel und nur auf Platz 1 (SpO 0.14.1). Für Mannschaften und die anderen Verbände steht kein Titel auf der Urkunde. Solange ein Finale offen ist, fehlt er ebenfalls.
- Neue Rekorde stehen als Kürzel auf der Urkunde, zum Beispiel „Rekord: LR“.
- Auf den Urkunden der Mitglieder steht unter dem Namen die Mannschaft.
- Unterschriften und Logos aus der alten Datei sind nicht übernommen.
- Der Test „Diese Drucksache gibt es noch nicht als PDF“ fragte nach URKUNDEN. Weil es sie jetzt gibt, fragt er nach einem unbekannten Dokument. Die geprüfte Meldung ist dieselbe.

**M16**

- Ländervergleich: Ohne eigene Zahl zählen je Klasse so viele Schützen, wie Apollon für diese Klasse vorschlägt. Gaststarter und unvollständige Ergebnisse zählen nicht. Vereine ohne Landesverband werden genannt, aber nicht gezählt.
- Hochgeladen wird dieselbe Seite wie bei „HTML-Datei speichern“, als `ergebnisse-<datum>.html` und nur nach einer Bestätigung.
- SFTP geht nicht, nur FTPS und auf ausdrücklichen Wunsch FTP ohne Verschlüsselung.
- Nicht geprüft: der Webserver eines echten Anbieters. Manche Server verlangen für die Datenverbindung dieselbe TLS-Sitzung, das kann Commons Net nicht.

**M20**

- Eine zweite Runde gibt es beim Feld (DSB, World Archery, DBSV) und beim DBSV als 3D Jagdrunde nach der Waldrunde. Bei der IFAA gibt es sie nicht, weil dafür keine Regel vorliegt. Mehr als zwei Runden gehen nicht.
- Dabei ist nur, wer in der ersten Runde ein vollständiges Ergebnis hat. Wer nachgemeldet wird, bleibt ohne Gesamtergebnis.
- Bei gleicher Ringzahl zählen die Zähler beider Runden zusammen. Beim DBSV ergibt das genau WKO 10.7.4.
- Das Finale wird bei der ersten Runde ausgeschaltet und kommt nach der zweiten. Ist es dort schon erstellt, gibt es keine zweite Runde mehr.
- Einzelrekorde gelten nur für das Ergebnis einer Runde. Mannschaftsrekorde prüft Apollon in der zweiten Runde nicht.
- Startgeld übernimmt die zweite Runde nicht, es ist schon bezahlt.
- Eine Korrektur der ersten Runde verlangt eine Begründung und einen Vermerk, sobald die zweite abgeschlossen ist.

**M21**

- Die Regeln des DSB sind am Wortlaut der Ausschreibung 2026/27 geprüft (öffentliches PDF des DSB). Die Ausschreibung des RSB kam danach, die Abweichungen sind mit M24 (`19`) behoben.
- Blankbogen und Compound rechnen wie Recurve in Sätzen. Der Hinweis dazu steht seit M24 nur noch bei Ligen nach DSB.
- Mit weniger als 8 Mannschaften ist der freie Setzplatz spielfrei und bringt keine Punkte. Mehr als 8 gehen nicht.
- Der direkte Vergleich von drei oder mehr Mannschaften ist eine kleine Tabelle nur aus ihren Begegnungen.
- Auf- und Abstieg rechnet Apollon nicht.
- „Mehr als zweimal nicht angetreten“ zählt je Wettkampftag. Apollon weist darauf hin, streichen muss das Büro, weil die Ligaleitung entscheidet.
- Treten beide Mannschaften nicht an, bekommt keine Punkte.
- Den nächsten Spielplan gibt es erst, wenn der Tag davor vollständig amtlich ist.
- Das Büro sieht beim Erfassen die Werte vom Tablet. Einen blinden Vergleich wie bei den Turnieren gibt es nicht.
- Eine amtliche Begegnung lässt sich nur mit Begründung ändern. Das Protokoll nennt Startnummern, keine Namen.
- Schützennamen kommen immer aus dem Stamm, auch bei abgeschlossenen Ligen. Heißt jemand später anders, steht der neue Name auch in alten Aufstellungen.
- Die Tabelle gibt es als HTML zum Herunterladen, sie wird nicht von selbst hochgeladen.

**M17**

- Das Programm bleibt hell, auch wenn der Rechner dunkel eingestellt ist. Listen, Zettel und der Turniertag in der Halle sind so am besten lesbar.
- Alle Seiten eines Turniers haben links die acht Stationen, in einem schmalen Fenster unten. Die blaue Kopfleiste ist weg, jede andere Seite führt selbst zur Startseite.
- Die Übersicht eines Turniers zeigt den nächsten Schritt und die Einstellungen. Die Stationen stehen nur noch in der Leiste.
- Die gemeinsamen Klassen in `styles.css` haben das neue Aussehen bekommen. Deshalb steckt der größte Teil im ersten Commit, die Commits je Seite sind klein.
- Rot ist nur noch, was löscht oder verwirft. Vorher waren auch „Ändern“ und „Abbrechen“ rot.

**M18**

- Die Hilfe öffnet sich in einem neuen Fenster. So geht keine angefangene Eingabe verloren.
- Die Texte liegen als Markdown in `apollon-web/public/anleitung` (nicht in `src/assets/hilfe` wie in 07 vorgeschlagen, den Ordner gibt es im Projekt nicht). Die Anleitung zur KI bleibt `docs/12_KI_Anbindung.md`.
- Am Tablet zeigt die Hilfe nur „Ergebnisse am Tablet eingeben“. Gesperrt ist das in der Oberfläche, die Texte selbst enthalten nichts Geheimes.
- Der „?“-Knopf steht einmal je Seite und je Frage der Wizards, im Abschluss auch an vier Abschnitten.
- „Über Apollon“ nennt je Bibliothek die Lizenz, die sie selbst angibt. Die Lizenztexte aller Bibliotheken des Servers sind nicht beigelegt, einige bringen keinen mit. Vor einer Weitergabe an andere Vereine sollte das jemand prüfen.

**Zweiter Probelauf**

- Ist ein Finale zu Ende geschossen und die Startgruppe fertig, bleibt der Monitor beim Finalbaum stehen. 07 C1 sagt dazu nichts. In Station 5 lässt sich „Ergebnisse“ fest einstellen.
- Die Masse der Ergebnisse, Zettel und Matches kam über die Schnittstelle. Im Browser bedient: Stechen, Los, Finalbäume, Einlesen der Meldung, Seiten der Liga.

## Schlussbericht (27.12.2026)

**Fertig:** P4, M9, M10, M11, M14, M16, M17, M18 mit J1, M20, M21, zweiter Probelauf, Doku, Installationspaket.

**Nicht fertig, weil Dateien fehlen:** alte Namentabelle (M5). Der Abgleich der Liga mit der Ausschreibung des RSB ist mit M24 erledigt.

**Ungeprüft:**

- echtes Tablet, echter Fernseher und Drucker, Person ohne Vorwissen
- altes Apollon mit einem echten Ordner `Archivfiles`
- Hochladen auf einen echten Webserver, KI mit echtem Schlüssel
- Urkunden auf Vordruckpapier
- Installationsskript mit Kopieren, Verknüpfungen und Firewall. Es lehnte wie vorgesehen ab, weil Apollon auf Port 8080 lief. Das Programm aus dem Paket wurde direkt gestartet und geprüft

**Annahmen:** oben je Aufgabe.

**Offen für den Anwender:** Soll `phase-l` nach `main` zusammengeführt werden?
