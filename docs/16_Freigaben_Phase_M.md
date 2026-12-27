# 16 Vorlagen zur Freigabe (Phase M)

Stand 27.12.2026. **Alle Vorschläge sind am 27.12.2026 freigegeben** (04 Nr. 74 bis 77 und 79 bis 81). Zu jeder steht hier der Befund und ein Vorschlag. M9 (Meldekette) steht in `02_Wizards.md`, M15 (altes Apollon einlesen) in `15_Import_mdb.md`.

## Übersicht der Fragen

| Nr. | Aufgabe | Frage | Vorschlag |
|---|---|---|---|
| 74 | M9 | Passt der Ablauf der Meldekette in beiden Beispielen? | Ja, die meldende Stufe legt die Klasse der nächsten Meisterschaft fest |
| 75 | M10 | In welcher Reihenfolge kommen die Drucksachen? | Wie in der Liste unten |
| 76 | M11 | Welche Klassen bilden zusammen eine Vereinsmannschaft? | Gruppen wie in der Datei der DM 2026, änderbar |
| 77 | M14 | Welche Urkunden werden gebraucht? | „Schlicht“, „Vordruck“ und eigene Vorlagen |
| 78 | M15 | Passt die Zuordnung, und gibt es ein Archiv zum Testen? | Zuordnung freigegeben und gebaut (27.12.2026). Ein Archiv fehlt noch |
| 79 | M16 | Wie wird der Ländervergleich gerechnet? | Beste n je Klasse und Verband |
| 80 | M16 | Darf für den Upload Apache Commons Net eingebunden werden? | Ja, sonst geht das Passwort unverschlüsselt über das Netz |
| 81 | M20 | Kleine Lösung für die zweite Runde oder Umbau auf Bausteine? | Kleine Lösung |

## M10: Drucksachen

| Platz | Drucksache | Heute | Altes Apollon | Bemerkung |
|---|---|---|---|---|
| 1 | Schießzettel | Browser | ja | zählt am Turniertag |
| 2 | Startliste je Startgruppe | Browser | ja, 19.9 | jede Startgruppe auf neuer Seite |
| 3 | Startliste alphabetisch | Browser | ja, 19.7 | mit Startgruppe, Tag und Uhrzeit |
| 4 | Vereinsliste und Mannschaftsliste | Browser | ja | |
| 5 | QR-Codes für die Scheiben | Browser | nein | |
| 6 | Startkarten | Browser | ja, 19.8, sechs Layouts | je Verein eine Datei |
| 7 | Vereinseinladung | fehlt | ja, 19.11 | Texte, Bankverbindung, Klassen mit Startgeld und Limit |
| 8 | Startgeld je Verein | Browser | ja, 19.13 | |
| 9 | Verbandsliste | fehlt | ja, 19.10 | je Landesverband eine Datei |
| 10 | Abrechnung mit dem Landesverband | fehlt | ja, 19.12 | Starter und Mannschaften mit Startgeld und Summe |
| 11 | Liste für die Siegerehrung | Browser | ja, 13.1 | |

Danach das Paket: ein Knopf in W4 erzeugt alles als ZIP. Dateinamen wie im alten Apollon, z. B. `RH_3124_startkarte.pdf` und `RH_verbandsliste.pdf`.

Fehlt einem Verein die Nummer oder der Landesverband, nennt W4 seinen Namen. Das alte Apollon hat dann gar nichts gedruckt. Vorschlag: Die Dateien kommen trotzdem, statt der Nummer steht der Vereinsname im Dateinamen.

Ergebnisliste, Änderungsprotokoll, Finalzettel, Gemeldetenliste, Rekordliste und Auflagenplan gibt es schon als PDF aus dem Server.

## M11: Vereinsmannschaften und Start in höherer Klasse

**Was in der SpO 2027 steht**

- 0.7.2.2: Eine Mannschaft besteht aus Schützen desselben Vereins und **derselben Wettkampfklasse**, Ausnahme durch Ausschreibung als offene Klasse. Drei Schützen, nur komplette Mannschaften werden gewertet.
- 0.7.1.1: „Starten Schützen in Mannschaftswettbewerben in leistungsstärkeren Wettkampfklassen, so werden ihre Einzelergebnisse in den Wettkampfklassen gewertet, denen sie tatsächlich angehören.“
- 0.7.1.1: Schüler- und Jugendklassen sind festgeschrieben, Jugend nur dann nicht, wenn für sie kein Wettbewerb ausgeschrieben ist. Den Start in der Mannschaft einer höheren Klasse meldet der Verein.

**Was das alte Apollon macht** (Handbuch 3.7, Tabelle `verein_mann_klasse` der DM 2026)

| Mannschaft | Nimmt Schützen aus | Größe |
|---|---|---|
| Recurve Herren | Herren, Junioren | 3 |
| Recurve Damen | Damen, Junioren weiblich | 3 |
| Recurve Master männlich, Recurve Master weiblich | je nur die eigene Klasse | 3 |
| Recurve Senioren | Senioren männlich und weiblich | 3 |
| Compound Herren | Herren, Junioren, Master, Senioren | 3 |
| Compound Damen | Damen, Junioren weiblich, Master weiblich, Senioren weiblich | 3 |
| Blankbogen Herren | Herren, Junioren, Master | 3 |
| Blankbogen Damen | Damen, Junioren weiblich, Master weiblich | 3 |

**Heute in Apollon Neu:** Vereinsmannschaften werden je Bogen über alle Klassen gebildet. Kinder und Erwachsene landen dann in einer Mannschaft, obwohl sie auf andere Entfernungen schießen.

**Vorschlag**

1. W1 Schritt 6 fragt „Welche Klassen schießen zusammen in einer Mannschaft?“. Vorausgefüllt sind die Gruppen aus der Tabelle oben, dazu je Bogen Jugend und Schüler getrennt. Alles ist änderbar.
2. Bei „Nach Sportordnung“ darf eine Gruppe nur Klassen enthalten, die nach 0.7.1.1 in die Mannschaftsklasse aufsteigen dürfen. Recurve Senioren männlich und weiblich zusammen gibt es nur als offene Klasse, W1 weist darauf hin.
3. Das Einzelergebnis zählt immer in der eigenen Klasse, das Mannschaftsergebnis in der Klasse der Mannschaft. Das gilt auch für Mannschaften, die in W2 von Hand gemeldet werden.
4. Schießen Klassen einer Gruppe auf andere Entfernungen oder Auflagen, steht ein Hinweis in W1. Gesperrt wird nichts.
5. Die Tabelle `vereinsmannschaft_regel` aus V1 passt fast: Mannschaftsklasse, erlaubte Klasse, Anzahl. Die Anzahl hängt dort an jeder Zeile statt an der Mannschaft. Eine neue Migration trennt das, die Tabelle ist bisher leer.

## M14: Urkunden

Die 18 Berichte der alten Datei ließen sich lesen, neun für Einzel und neun für Mannschaften: DSB, DSB Blanko, RH, Bayern (ab 2017), Württemberg, Druckbereich 12 × 17 cm und drei Vorlagen. Die Mannschaftsurkunden habe ich mit erfundenen Namen als PDF ausgegeben. Die Einzelurkunden kenne ich nur aus dem Layout, ihre Ausgabe scheiterte.

**Aufbau.** Fast alle haben denselben Text, zentriert:

> Bei der vom 6. bis 8. März 2026 in Berlin ausgetragenen
> **Deutschen Meisterschaft**
> im Wettbewerb
> **Bogenschießen WA in der Halle**
> belegte
> **Name** und **Verein** (bei Mannschaften Verein und Schützen)
> in der Klasse **Recurve Damen**
> mit **571 Ringen** den **1. Platz**
> zwei Unterzeichner

**Unterschiede**

| Urkunde | Besonderheit |
|---|---|
| DSB, RH, Vorlagen, Druckbereich | Nur Text für Vordrucke. Der Text beginnt je nach Vorlage bei etwa 11 oder 17 cm |
| DSB Blanko, Württemberg | Enthalten eingescannte Unterschriften |
| Württemberg | Linksbündig, Platz vor den Ringen |

**Vorschlag**

1. Zwei Vorlagen werden mitgeliefert: „Schlicht“ (wie heute) und „Vordruck“ mit dem Text oben. Abstand von oben, Breite und Schriftgröße sind in Millimetern und Punkt einstellbar.
2. Eigene Vorlagen legt man als Kopie an: Texte mit Platzhaltern, Hintergrundbild, zwei Unterzeichner mit Funktion.
3. **Unterschriften und Logos aus der alten Datei übernehme ich nicht.** Es sind Unterschriften echter Personen. Wer eine braucht, lädt sie selbst hoch.
4. Meistertitel nach SpO 0.14 und Rekordkürzel wie in `14` beschrieben.

## M16: Ländervergleich und Upload

**Regel im Handbuch 13.1:** „Bei der Funktion ‚Ländervergleich‘ werden dann die Teilnehmer je Klasse und Land aufaddiert und daraus dann eine Ergebnisliste angezeigt.“ Gedacht ist sie für Vergleichswettkämpfe, bei denen „von jedem Verband idealerweise die gleich Anzahl Teilnehmer vorhanden sein sollte“. Bei ungleicher Zahl gewinnt, wer mehr Schützen schickt. In der Datei gibt es dazu eine zweite Abfrage „Landesbeste“, die Verbände erst ab einer Mindestzahl an Schützen wertet.

**Vorschlag:** W8 fragt „Wie viele Schützen je Klasse zählen?“. Die besten n je Klasse und Verband werden addiert, die Voreinstellung ist die kleinste gemeinsame Zahl. „Alle“ rechnet wie das alte Apollon. Wer weniger als n hat, steht ohne Platz am Ende. Bei internationalen Turnieren zählt die Nation statt des Landesverbands. Bei gleicher Summe entscheiden die Zähler, danach geteilter Platz.

**Upload (Nr. 70 ist entschieden):** Java kann von Haus aus nur unverschlüsseltes FTP. Benutzername und Passwort gehen dann lesbar über das Netz, viele Anbieter lehnen das ab. Für verschlüsseltes FTP (FTPS) braucht es Apache Commons Net 3.11.1, Apache-Lizenz 2.0, 0,3 MB, ohne weitere Abhängigkeiten. SFTP kann es nicht, dafür wäre eine andere Bibliothek nötig. Das Passwort käme wie die KI-Schlüssel in eine eigene Datei, nicht in die Datenbank und nicht in die Sicherung.

## M20: Zweite Runde

Gebraucht wird sie nur für den DBSV 3D (Wald und Jagd) und für Feld an zwei Tagen (Nr. 52).

| | Kleine Lösung: zwei verbundene Turniere | Umbau auf Bausteine |
|---|---|---|
| Idee | In W8 „Zweite Runde anlegen“. Es entsteht ein zweites Turnier mit denselben Teilnehmern und einem Verweis auf das erste. Die Gesamtliste rechnet beide zusammen | Ein Turnier ist eine Folge von Bausteinen wie im Entwurf in `02` |
| Was sich ändert | Eine Spalte `turnier.erste_runde_id`, Übernahme der Teilnehmer wie bei „wie letztes Jahr“, eine Gesamtliste mit eigener Gleichstandsregel (DBSV 10.7.4) | Neue Tabelle, Ergebnisse und Scheibenplan je Baustein. Die Runde wird heute an 133 Stellen in 31 Dateien des Servers gelesen. Dazu Ablaufleiste, W1, Vorlagen und Export |
| Vorhandene Turniere | bleiben unberührt | müssen alle übersetzt werden, auch mit Ergebnissen |
| Umfang | etwa wie M7 oder M8 | ein Vielfaches davon, größer als jede Aufgabe bisher in Phase M |
| Risiko | gering, zwei Einträge in der Turnierliste | hoch, jede Auswertung ist betroffen |
| Nachteil | Zwei Abläufe, Nachmeldungen am zweiten Tag müssen in beide | keiner für den Anwender |

**Empfehlung:** kleine Lösung. Der Umbau lohnt sich erst, wenn weitere Turnierarten mit mehreren Runden dazukommen, zum Beispiel die Liga.
