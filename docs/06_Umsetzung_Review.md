# Umsetzung Review gegen die SpO (Anweisungen)

Stand 03.12.2026, ergänzt am Abend um das zweite Review (Aufgaben 8 bis 12). Grundlage ist das Code-Review vom 03.12.2026 und die Vorgabe des Anwenders:
**Fachlich gilt immer die SpO** (`05_SpO_Regeln.md`), nicht das alte Apollon.

Die Aufgaben sind in der Reihenfolge der Umsetzung sortiert. Jede Aufgabe ist für sich baubar und testbar.
Nach jeder Aufgabe `mvnw clean verify` ausführen. Alle Tests müssen grün sein.

## Regeln für alle Aufgaben

- SpO-Regeln stehen nur in `apollon-domain`. Server und Angular fragen den Fachkern.
- Schemaänderungen nur über eine neue Flyway-Migration (`V11__...`, `V12__...`). Bestehende Migrationen nie ändern.
- Keine neuen Bibliotheken.
- Jede Regel bekommt einen Test im Fachkern. Die SpO-Fundstelle steht im Javadoc der Regel.
- Meldungen bleiben für Helfer verständlich formuliert.
- Nach jeder Aufgabe `CLAUDE.md` (Abschnitt Stand und fachliche Eckpunkte) und das Todo im `README.md` nachziehen.

---

## Aufgabe 1: Freie Mannschaft platzt nicht, solange 3 Ergebnisse da sind (Review 5)

**Regel.** Bei der freien Regel (2 bis 4 Schützen, beste 3 zählen) gehen nur die besten 3 in die Wertung.
Ein Schütze ohne Ergebnis wird wie ein Streichergebnis behandelt. Die Mannschaft platzt erst, wenn weniger
als 3 Ergebnisse vorliegen. Die Regel nach SpO 0.7.2.2 (3 Schützen, alle zählen, nur komplette Mannschaften)
bleibt unverändert wählbar.

**Änderung** in `mannschaft/Mannschaftswertung.werte`:

1. Mitglieder mit Ergebnis und ohne Ergebnis trennen.
2. Mit Ergebnis weniger als `regel.gewertet()` ergibt `GEPLATZT`.
3. Sonst die besten `gewertet` nach `schema.besteZuerst()` summieren. Alle übrigen, auch die ohne Ergebnis, kommen in `gestrichen`.

Für die SpO-Regel ändert sich dadurch nichts, weil dort `gewertet` gleich der Mannschaftsgröße ist.

**Entscheidung vorab nötig.** Eine Zweiermannschaft hat bei „beste 3 zählen“ nie 3 Ergebnisse und platzt
damit immer. Vorschlag: `Mannschaftsregel.APOLLON` auf mindestens 3 Schützen setzen (3 bis 4, beste 3 zählen)
und den Text in Wizard 1 Schritt 6 anpassen.

**Tests** in `MannschaftTest`:
- `fehlendesErgebnisLaesstMannschaftPlatzen` umbenennen und aufteilen:
  - SpO-Regel, ein Ergebnis fehlt: geplatzt.
  - Freie Regel, 4 Schützen, einer ohne Ergebnis: gewertet, Summe der 3 anderen, der Schütze ohne Ergebnis ist gestrichen.
  - Freie Regel, 4 Schützen, zwei ohne Ergebnis: geplatzt.

**Server:** In `ErgebnisService.mannschaftslisten` markiert die Ergebnisliste Schützen ohne Ergebnis als gestrichen. Prüfen, dass die Anzeige stimmt.

---

## Aufgabe 2: Las Vegas als eigene Auflage (Review 2)

**SpO 6.4.1.2.1:** Recurve Jugend und Senioren schießen in der Halle auf 40 cm **oder Las Vegas**
(Dreifachauflage im Dreieck). Die vertikale Dreifachauflage ist dort nicht vorgesehen.

**Änderung** in `planung/Wettkampfvorgabe`:

1. Neuer Enum-Wert `LAS_VEGAS("Las-Vegas-Dreifachauflage")`, Kurzname „Las Vegas“.
2. `CM40_ODER_LAS_VEGAS` entfernen. `halle()` liefert für Recurve Jugend und Senioren `CM40`.
3. `wahl()` liefert für Recurve Jugend und Senioren in der Halle `[CM40, LAS_VEGAS]`, auch bei Meisterschaften.
4. `einheit()` trennt damit 40er, Spot und Las Vegas automatisch.

**Migration `V11__las_vegas.sql`:** Teilnehmer in Hallenklassen Recurve Jugend oder Senioren, deren `auflage`
auf `DREIFACH_VERTIKAL` oder `CM40_ODER_LAS_VEGAS` steht, auf `NULL` setzen (zurück zum Vorschlag).
Spalten: `klasse.bogenart`, `klasse.altersklasse`, Turniertyp am Turnier.

**Prüfen:** Auflagenplan (`AUFLAGENPLAN`) und Wizard 3 zeigen den neuen Kurznamen.

**Tests** in `EinheitenTest` bzw. `PlanungTest`:
- Wahl Recurve Jugend Halle ist 40er oder Las Vegas, ohne Meisterschaft und mit.
- 40er und Las Vegas ergeben verschiedene Einheiten.

---

## Aufgabe 3: Rundenvorgabe je Klasse, Feld und 3D nach SpO, Pfeilwerte je Auflage (Review 1, 3, 8)

Diese Aufgabe löst drei Punkte auf einmal. Bisher hängen Pfeile je Distanz und erlaubte Pfeilwerte am
Turniertyp. Richtig ist: je Klasse und je Auflage.

### 3a Daten nach SpO

| Typ | Pfeile je Distanz | Distanzen | Pfeile je Passe | Erlaubte Werte | Quelle |
|---|---|---|---|---|---|
| Halle | 30 | 2 (Schüler C 1) | 3 | je Auflage, siehe 3b | 6.4.1.2.1 |
| Im Freien | 36 | 2 (Schüler C 1) | 6 | je Auflage, siehe 3b | 6.5.1.2.1 |
| Feld | 36 (12 Ziele zu 3 Pfeilen) | 2 (bekannt, unbekannt) | 3 | 6 bis 1, M | 6.6.2 |
| 3D | 24 (12 Ziele zu 2 Pfeilen) | 2 | 2 | 11, 10, 8, 5, M | 6.7.2 |

Feld ergibt damit 72 Pfeile (24 Ziele), 3D 48 Pfeile (24 Ziele), wie in der SpO.
Bisher rechnet `Turniertyp` mit 72 bzw. 48 Pfeilen **je Distanz**, also doppelt so viel.
Die Aufteilung von 3D in zwei Runden zu 12 Zielen ist eine Festlegung von Apollon. Die SpO nennt nur 24 Ziele.

### 3b Erlaubte Werte je Auflage

| Auflage | Werte |
|---|---|
| `CM40`, `CM60`, `CM80` (Halle) | 10 bis 1, M |
| `DREIFACH_VERTIKAL`, `LAS_VEGAS` | 10 bis 6, M |
| `CM60_SPOT`, `CM80_SPOTS`, `CM80_6RING` (6-Ring) | Halle 10 bis 5, M. Im Freien X, 10 bis 5, M |
| `CM122`, `CM80` (im Freien) | X, 10 bis 1, M |

Vor der Umsetzung die Ringe von `CM60_SPOT` gegen die Auflagenbeschreibung der SpO (Teil 6.3) prüfen und in
`05_SpO_Regeln.md` eintragen. Steht dort etwas anderes, gilt die SpO.

### 3c Umsetzung im Fachkern

1. Neuer Record `planung/Rundenvorgabe(int pfeileProDistanz, int distanzen, int pfeileProPasse, List<String> werte, Wertungsschema schema)`.
2. Fabrik `Rundenvorgabe.fuer(Turniertyp typ, int turnierDistanzen, Bogenart bogen, Altersklasse ak, boolean meisterschaft, Auflage auflage)`. Bei Feld und 3D ist `auflage` null.
3. `Turniertyp.pfeileProDistanz()` korrigieren (FELD 36, DREI_D 24) und als Vorgabe für die Fabrik behalten. Alle anderen Aufrufer auf `Rundenvorgabe` umstellen.
4. `Einheiten.distanzen` durch `Rundenvorgabe.distanzen()` ersetzen.
5. `Pfeilwertung.werte(Turniertyp)` ersetzen durch `Rundenvorgabe.werte()`. `Pfeilwertung.pruefe` bekommt die `Rundenvorgabe` statt Typ und Pfeilzahl. Die Meldung nennt die Auflage, z. B. „Auf dem Spot gibt es keine 3. Erlaubt: 10, 9, 8, 7, 6, M.“
6. `Plausibilitaet.pruefe` und `pruefeNurRinge` bekommen die Pfeilzahl aus der `Rundenvorgabe`.

### 3d Umsetzung im Server

- Neue Hilfe `Auflagen.rundenvorgabe(Teilnehmer)`. Sie nutzt `Auflagen.effektiv`.
- `EingabeService.speichern`: Pfeilzahl und Prüfung je Teilnehmer statt `t.getTyp().pfeileProDistanz()`.
- `EingabeService` Übersicht und Scheibendaten: `pfeilwerte`, `pfeileProDistanz`, `pfeileProPasse` je Schütze liefern. Auf einer Scheibe sind sie normalerweise gleich, nach Nachmeldungen oder Umsetzen aber nicht zwingend.
- `Auswertung.staende`: `fertig()` je Teilnehmer mit dessen Pfeilzahl prüfen, nicht mit der des ersten Teilnehmers.
- `ZettelService` und `PlausibilitaetController`: Pfeilzahl je Teilnehmer.
- `DruckService` (Schießzettel): Pfeile je Distanz und Passe aus der Rundenvorgabe der Schützen auf der Scheibe.

### 3e Umsetzung in Angular

- `pfeil-eingabe.ts`: Tastatur aus den Werten des gewählten Schützen statt aus `u().pfeilwerte`.
- `pfeile.ts` und Tests: Passengröße je Schütze.

### Tests

- Fachkern: Rundenvorgabe je Typ nach Tabelle 3a, Schüler C Halle 1 Distanz.
- Fachkern: Spot lehnt 5 und 3 ab, 40er nimmt 3 an, 6-Ring im Freien nimmt X und 5 an und lehnt 4 ab.
- Fachkern: Feld Plausibilität höchstens 216 Ringe je Distanz, 3D höchstens 264.
- Server: Eingabe einer 3 auf dem Spot wird abgewiesen. Feld-Distanz ist nach 36 Pfeilen vollständig.

Bestehende Feld- und 3D-Testturniere in der Entwicklungsdatenbank sind danach nicht mehr stimmig. Sie neu anlegen.

---

## Aufgabe 4: Stechen und Los an die Ringzahl binden (Review 4)

**Problem.** Wird nach Stechen oder Los ein Ergebnis korrigiert, bleibt der alte Wert stehen. `Rangliste.ohneLos`
sortiert nach dem Stechwert vor den Zählern, die Plätze und das Kennzeichen „S“ stimmen dann nicht.

**Änderung:**

1. Migration `V12__gleichstand_bezug.sql`: an `teilnehmer` die Spalten `gleichstand_ringe`, `gleichstand_zaehler1`, `gleichstand_zaehler2` (INT, NULL).
2. `GleichstandService.stechen` und `losen` speichern beim Setzen die aktuelle Summe des Teilnehmers in diese Spalten.
3. `GleichstandService.stand` prüft vor dem Aufbau der `Wertungseintrag`-Liste: Weicht die aktuelle Summe eines Teilnehmers mit `stechen > 0` oder `los > 0` vom gespeicherten Bezug ab, dann
   - werden `stechen`, `los` und Bezug **aller** Teilnehmer der Klasse zurückgesetzt,
   - wird `setzungVerworfen(k)` aufgerufen,
   - zeigt W6 den Hinweis „Ergebnis nach dem Stechen geändert. Bitte Stechen und Los neu klären.“
4. Hat das Finale der Klasse schon begonnen, wird nichts zurückgesetzt. W6 und W7 zeigen stattdessen eine Warnung. Die Entscheidung bleibt beim Büro.
5. Die Prüfung gehört in `GleichstandService`, damit sie für jeden Weg greift (Tablet, Zettelkontrolle, Import).

**Tests** in `GleichstandControllerTest`:
- Stechen setzen, Ergebnis eines Beteiligten korrigieren: Fall ist wieder offen, kein Kennzeichen „S“.
- Los setzen, Ergebnis eines Unbeteiligten ändern: Los bleibt.
- Finale begonnen, Ergebnis korrigiert: nichts zurückgesetzt, Warnung vorhanden.

---

## Aufgabe 5: Im Stechen entscheidet nur, wer ins Finale kommt (Review 6)

**SpO 6.4.3.1.1 und 6.5.3.1.1:** Um den letzten Finalplatz wird gestochen, alle Ergebnisgleichen unabhängig von
den Zählern. Danach gilt die normale Reihenfolge. Das Stechen legt also fest, **wer** weiterkommt, nicht die
Reihenfolge innerhalb der Gewinner oder der Verlierer.

Vor der Umsetzung den Wortlaut in der SpO 2027 nachlesen und in `05_SpO_Regeln.md` mit Seitenzahl eintragen.
Steht dort eine andere Reihenfolge, gilt die SpO.

**Änderung:**

1. `Gleichstandspruefung`: neue Methode `stechenWerte(List<String> beteiligte, Set<String> weiter)`. Wer weiterkommt, bekommt 2, alle anderen 1.
2. `Gleichstandsfall` bekommt die Zahl der freien Plätze (`plaetze`). `erledigt` ist wahr, wenn genau so viele Beteiligte den Wert 2 haben.
3. `GleichstandService.stechen` nimmt die Menge der Weitergekommenen statt einer vollständigen Reihenfolge. Die Prüfung verlangt genau `plaetze` Teilnehmer.
4. W6: Statt „Reihenfolge festlegen“ heißt es „Wer kommt weiter? (n Plätze frei)“ mit Haken je Beteiligtem.
5. `reihenfolgeZuWerten` bleibt für das Los.

`Rangliste.ohneLos` muss nicht geändert werden. Innerhalb der Gewinner und innerhalb der Verlierer entscheiden
danach die Zähler und, nur für die Setzposition, das Los.

**Tests** in `RanglisteTest`:
- 3 Schützen gleich auf Platz 8 bis 10, Finale 8: einer kommt weiter, die zwei anderen sind nach 10ern und 9ern sortiert.
- 4 Schützen gleich auf Platz 7 bis 10, Finale 8: zwei kommen weiter, beide untereinander nach Zählern sortiert.

---

## Aufgabe 6: Sportjahr und Höhermeldung nach SpO (Review 7)

**SpO 0.1.5 (Ausgabe 2021): Das Sportjahr entspricht dem Kalenderjahr.** Das alte Apollon beginnt das Sportjahr
im Oktober (Handbuch 18.1). Eine solche Ausnahme für die Hallensaison ist in der SpO des DSB bisher nicht gefunden.

Vor der Umsetzung SpO 2027 Teil 0 lesen: 0.1.5 (Sportjahr), 0.7.1 (Wettkampfklassen), 0.7.1.1 (Höhermeldung).
Ergebnis mit Seitenzahl in `05_SpO_Regeln.md` eintragen.

**Änderung, falls die SpO 2027 nichts anderes sagt:**

1. `Klassenermittlung.sportjahr(stichtag)` liefert das Kalenderjahr des Stichtags. Stichtag ist das Turnierdatum.
2. **Entscheidung des Anwenders nötig:** Hallenmeisterschaften der unteren Ebenen ab Oktober zählen oft schon zum Folgejahr (Meldekette zur DM). Vorschlag: Einstellung am Turnier „Klassen des folgenden Sportjahres“, Standard aus. Wizard 1 Schritt 4 schlägt sie bei Halle und Meisterschaft mit Datum ab Oktober vor.
3. Höhermeldung (0.7.1.1): gilt ein Sportjahr lang, getrennt nach Bogenart. Neue Stammdatentabelle `hoehermeldung(schuetze_id, sportjahr, bogenart, altersklasse)` über Migration. `Klassenermittlung` berücksichtigt sie vor der Altersregel. Wizard 2 zeigt „höher gemeldet“ an.

**Tests** in `KlassenermittlungTest`:
- Geburtsjahr 2012, Turnier am 15.11.2026: Sportjahr 2026, Alter 14, Schüler A.
- Dasselbe mit „Klassen des folgenden Sportjahres“: Sportjahr 2027, Alter 15, Jugend.
- Höhermeldung Jugend zu Junioren für 2027: Klasse Junioren nur in 2027.

---

## Aufgabe 7: Mannschafts- und Mixed-Finale (Review 9, 04_Offene_Fragen Nr. 15)

Größerer Baustein. Vor dem Bau als Entwurf in `02_Wizards.md` (W6 und W7) beschreiben und abstimmen.

**SpO:** Mannschaft Recurve 3 Schützen, Satz 6 Pfeile, max. 4 Sätze, Sieg bei 5. Mixed Frau und Mann, Satz
4 Pfeile (6.5.3.3). Compound 4 Passen kumulativ, Team 6 Pfeile, Mixed 4 Pfeile (6.5.3.3.5). Stechen: ein Pfeil
je Teammitglied, Summe, bei Gleichstand der Pfeil näher am Zentrum (6.5.3.3.8). Die Formate stehen schon in
`Matchformat`.

**Offene Punkte vor dem Bau:**
- Gilt das Mannschaftsfinale auch in der Halle? `05_SpO_Regeln.md` nennt nur 6.5.3.3 (im Freien). In der SpO 6.4.3.3 nachsehen.
- Wie wird die Mixed-Mannschaft gebildet? Nach SpO aus der besten Frau und dem besten Mann eines Vereins in der Qualifikation. Prüfen und eintragen.
- Finalgröße der Mannschaften und Setzliste nach Mannschaftsergebnis.

**Bausteine:**
1. Fachkern: Mannschaftsrangliste mit Stechen und Los wie bei Einzeln (Setzposition für die Finaltabelle).
2. Fachkern: Mixed-Bildung je Verein und Bogenart.
3. Server: `Finalmatch` bekommt alternativ eine Mannschaft statt Teilnehmer (Migration). Stechen je Mitglied erfassen.
4. Angular: W6 Gleichstände der Mannschaften, W7 Finalbaum Mannschaft und Mixed, Matchzettel.
5. Ergebnisliste: Endplätze Mannschaft wie Einzel (`Endplatzierung`).

---

# Zweites Review (03.12.2026 abends)

Die Aufgaben 1 bis 7 sind umgesetzt, Build und Tests sind grün. Die folgenden Aufgaben stammen aus dem
zweiten Review. Es gelten dieselben Regeln wie oben. Nächste freie Migration ist V15.

---

## Aufgabe 8: Mannschaftsfinale nur mit Teams aus 3 gewerteten Schützen

**Problem.** `Teamauswertung.Wettkampf.gewertet()` nimmt jedes Team mit Summe in Setzliste, Stechen und Los.
Bei der freien Regel ist das auch eine Zweiermannschaft mit 2 Ergebnissen. `Teamfinale.stechen` verlangt aber
3 Pfeile je Team. Außerdem steht eine Summe aus 2 Ergebnissen gegen Summen aus 3.

**SpO 6.5.3.3:** Eine Mannschaft im Finale besteht aus 3 Schützen, Mixed aus einer Frau und einem Mann.

**Regel.** Am Mannschaftsfinale nehmen nur Teams teil, bei denen genau `Teamfinale.mitglieder(w)` Ergebnisse
gewertet sind (Mannschaft 3, Mixed 2). In der Ergebnisliste der Mannschaften bleibt die Zweiermannschaft nach
der Entscheidung des Anwenders gewertet.

**Fachkern:**
1. `Teamfinale.finalfaehig(Wettbewerb w, int gewertet)` liefert `gewertet == mitglieder(w)`.
2. Test in `TeamfinaleTest`: Mannschaft mit 2 oder 4 gewerteten nicht finalfähig, mit 3 finalfähig. Mixed mit 2 finalfähig.

Bei 4 gemeldeten Schützen zählen die besten 3, das Team ist also finalfähig.

**Server:**
1. `Teamauswertung.summe` liefert das ganze `Mannschaftsergebnis` statt nur die Summe. `Team` bekommt das Feld `gewertet` (Zahl der gewerteten Schützen).
2. Neue Methode `Wettkampf.finalfaehig()`: Teams mit Summe und `Teamfinale.finalfaehig(w, gewertet)`.
3. Überall, wo es um das Finale geht, `finalfaehig()` statt `gewertet()` verwenden: `Teamauswertung.eintraege`, `GleichstandService.teamStand`, Stechen und Los der Teams, `FinaleService` (Setzliste und Größe über `Teamfinale.groesse`).
4. `ErgebnisService.mannschaftslisten` bleibt bei allen gewerteten Teams.
5. W6 zeigt je Wettbewerb einen Hinweis, wenn Teams nicht finalfähig sind: „2 Mannschaften haben keine 3 gewerteten Schützen und nehmen nicht am Finale teil.“

**Tests** in `TeamfinaleControllerTest`:
- Freie Regel, eine Zweiermannschaft: erscheint in der Ergebnisliste, nicht in der Setzliste und nicht im Stechen.
- Vier Teams mit 3 Schützen und ein Zweierteam: Finalfeld 4, nicht 8.

---

## Aufgabe 9: Höhermeldung absichern

**Problem.** `TeilnehmerService.hoehermeldungSetzen` verschiebt alle Starts des Schützen in die neue Klasse und
löscht den Startplatz. Es prüft weder vorhandene Ergebnisse noch ein begonnenes Finale noch die Mannschaft.

**SpO 0.7.1.1:** Die Höhermeldung wird zu Beginn des Sportjahres erklärt. Eine Änderung mitten im Turnier ist
fachlich nicht vorgesehen. **SpO 0.7.2.2:** Alle Schützen einer Mannschaft starten in derselben Klasse.

**Änderung** in `hoehermeldungSetzen`, vor jeder Änderung und für jeden betroffenen Start des Schützen:
1. Gibt es schon ein Ergebnis (auch einen Zwischenstand vom Tablet), dann Fehler: „Für {Name} sind schon Ergebnisse erfasst. Die Höhermeldung lässt sich nur vor dem ersten Ergebnis ändern.“
2. Hat das Finale der alten oder der neuen Klasse begonnen (Einzel, Mannschaft oder Mixed), dann Fehler mit Nennung der Klasse.
3. Steht der Start in einer Mannschaft, die nicht automatisch gebildet ist, und die Regel des Turniers verlangt dieselbe Klasse (`gleicheKlasse`), dann Fehler: „{Name} steht in der Mannschaft {Mannschaft}. Bitte zuerst aus der Mannschaft nehmen.“ Bei der freien Regel ist der Wechsel erlaubt.
4. Steht der Start in einem gebildeten Mixed-Team, dann Fehler wie bei 3. Mixed-Teams werden danach neu gebildet.
5. Beim Wechsel `stechen`, `los` und den Bezug des Starts auf 0 bzw. null setzen und `setzungVerworfen` für alte und neue Klasse aufrufen.
6. Alle Prüfungen laufen, bevor die Höhermeldung gespeichert wird. Schlägt eine fehl, bleibt alles unverändert (eine Transaktion).

Die Höhermeldung in den Stammdaten ohne laufendes Turnier (falls es dafür eine Oberfläche gibt) bleibt ohne diese Prüfungen.

**Tests** in `SportjahrTest`:
- Höhermeldung nach erstem Ergebnis wird abgewiesen, Klasse unverändert.
- Höhermeldung bei Mannschaft nach SpO-Regel wird abgewiesen. Bei der freien Regel ist sie erlaubt.
- Höhermeldung vor dem ersten Ergebnis: neue Klasse, Startplatz leer, Stechen und Los 0.

---

## Aufgabe 10: Höhermeldung gegen die Grafik in SpO 0.7.1.1 prüfen

**Anlass.** `Hoehermeldung.istHoeher` erlaubt den Aufstieg Schüler C, B, A, Jugend, Junioren, Herren und
Senioren, Master, Herren. In der SpO-Ausgabe 2025 beginnt 0.7.1.1 mit dem Satz, dass die Schüler- und
Jugendklassen festgeschrieben sind. Danach folgt eine Grafik mit den erlaubten Höhermeldungen.
Die Fachteile können Ausnahmen haben (0.7.1, Bogen in 6.1.2).

**Vorgehen:**
1. SpO 2027 Teil 0, 0.7.1.1 mit Grafik lesen. Außerdem Teil 6, 6.1.2.
2. Die erlaubten Wechsel als Tabelle mit Seitenzahl in `05_SpO_Regeln.md` eintragen (von Klasse, nach Klasse).
3. `Hoehermeldung` an diese Tabelle anpassen. Ist die Tabelle keine einfache Kette, die Listen `JUNGE` und `AELTERE` durch eine Map `von -> erlaubte Ziele` ersetzen.
4. `Klassenwahl.AUSWEICHEN` (Klasse nicht angeboten) gegen denselben Abschnitt prüfen. Das ist eine eigene Regel der SpO („nächsthöhere Wettkampfklasse“) und muss nicht gleich sein.

**Tests** in `KlassenermittlungTest`: je erlaubtem und je verbotenem Wechsel aus der Tabelle ein Fall.

---

## Aufgabe 11: Ebene der Meisterschaft am Turnier

**Problem.** `Klassenermittlung.folgendesSportjahrVorschlagen` schlägt „Klassen des folgenden Sportjahres“ bei
jeder Hallenmeisterschaft ab Oktober vor. SpO 0.1.5 erlaubt das nur für Meisterschaften **unterhalb der
Landesmeisterschaft** und nur bis zu drei Monate vor Beginn des Sportjahres. Apollon kennt die Ebene nicht.
Die Ebene wird auch für die Meldekette (04_Offene_Fragen Nr. 3) und für Rekorde (SpO 0.14) gebraucht.

**Fachkern:**
1. Neues Enum `model/Ebene`: `VEREIN`, `KREIS`, `BEZIRK`, `LAND`, `DEUTSCH`, mit Methode `unterhalbLand()`.
2. `folgendesSportjahrVorschlagen(Ebene ebene, LocalDate datum)`: wahr, wenn `ebene.unterhalbLand()` und das Datum im Oktober, November oder Dezember liegt. Unabhängig vom Turniertyp, denn 0.1.5 gilt für alle.
3. `folgendesSportjahrErlaubt(Ebene ebene, LocalDate datum)`: dieselbe Bedingung. Außerhalb davon darf die Einstellung nicht gesetzt werden.

**Server:**
1. Migration `V15__ebene.sql`: `turnier.ebene VARCHAR(10)`, NULL bei Turnieren ohne Meisterschaft. Vorhandene Meisterschaften bleiben NULL (unbekannt), W1 fragt beim nächsten Ändern.
2. `TurnierWizardController`: `ebene` im Anlegen. Bei Meisterschaft Pflicht. `/vorschlag/sportjahr` nimmt `ebene` statt `typ` und `meisterschaft`.
3. Beim Speichern: `folgendesSportjahr` nur, wenn `folgendesSportjahrErlaubt`. Sonst Fehler „Klassen des folgenden Sportjahres sind nur bei Meisterschaften unterhalb der Landesmeisterschaft von Oktober bis Dezember erlaubt (SpO 0.1.5).“

**Angular:** W1 Schritt 4 fragt bei Meisterschaft „Welche Ebene?“ (Verein, Kreis, Bezirk, Land, Deutsche Meisterschaft). Danach erst der Vorschlag zum Sportjahr.

**Tests:**
- Fachkern: Kreismeisterschaft am 15.11. Vorschlag ja. Landesmeisterschaft am 15.11. nein. Kreismeisterschaft am 15.09. nein.
- Server: Anlegen mit Landesmeisterschaft und `folgendesSportjahr = true` wird abgewiesen.

---

## Aufgabe 12: Kleinigkeiten

1. **Hinweistext** in `GleichstandService` (zwei Stellen, Einzel und Team) und der Kommentar in `FinaleService`: „Ergebnis nach dem Stechen geändert“ wird zu „Ein Ergebnis wurde nach Stechen oder Los geändert. Bitte neu klären.“ Test anpassen, falls er den Text prüft.
2. **Mixed-Teams nach Vereins-ID.** `Mixedbildung.Kandidat` bekommt `vereinId` (String) als Schlüssel für die Gruppierung und behält den Namen für die Anzeige. `Paar` bekommt ebenfalls `vereinId`. `GleichstandService.mixedBilden` übergibt `getSchuetze().getVerein().getId()`. Schützen ohne Verein bleiben außen vor. Test in `TeamfinaleTest` oder neuem `MixedbildungTest`: zwei Schützen mit Vereinsnamen „SV Musterstadt“ und „sv musterstadt“, aber derselben Vereins-ID ergeben ein Paar.
3. **Vereinsmannschaften** (`Vereinsmannschaften.bilde`) bei Gelegenheit genauso auf die Vereins-ID umstellen.

---

## Nicht Teil dieser Anweisung

- Pflockfarben je Klasse bei Feld und 3D (04_Offene_Fragen Nr. 10). Dafür zuerst die Tabelle aus SpO 6.6 und 6.7 in `05_SpO_Regeln.md` übernehmen.
- Sicherheit, Design mit Wappen, PDF, Urkunden, Import, Meldekette. Siehe Todo im `README.md`.
