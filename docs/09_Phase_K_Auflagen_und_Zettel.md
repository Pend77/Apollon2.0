# Phase K: Auflagen je Scheibenhälfte und Zettelkontrolle ohne Tablet (Anweisungen für Claude Code)

Stand 05.12.2026. Nachtrag des Anwenders nach Phase I. Code-Stand Flyway V37.
Es gelten die Regeln aus `CLAUDE.md`, `06_Umsetzung_Review.md` und der Abschnitt „Regeln für alle Aufgaben“ in `07_Neue_Anforderungen.md`.
Phase K kommt **vor** Phase H, weil beide Punkte den Turniertag blockieren.

Entscheidungen des Anwenders vom 05.12.2026 (in `04_Offene_Fragen.md` als Nr. 56 bis 58 eintragen):

| Nr. | Frage | Entscheidung |
|---|---|---|
| 56 | Mischen von Auflagen auf einer Scheibe | Je Scheibenhälfte eine Auflage. AB (links) und CD (rechts) dürfen sich unterscheiden, A und B nicht untereinander. |
| 57 | Unterschriften bei der Zettelerfassung | Eigenes Tastaturfeld je Zeile, keine Haken oder Schalter. |
| 58 | Was wird vom Zettel ohne Tablet abgetippt | Summe und die Zähler des Regelwerks (z. B. 10er und X). Pfeil für Pfeil nur bei Bedarf. |

---

## Aufgabe K1: Belegung der Scheibe mit Auflagen (Fachkern)

**Heute:** `Scheibenplan` bildet „Einheiten“ aus gleicher Entfernung und gleicher Auflage (`Auflagen.einheit`). Jede Einheit beginnt auf einer neuen Scheibe. Damit kann eine Scheibe nur eine Auflagenart tragen. Das ist falsch.

**Fachlich richtig (Anwender):**
- Im Freien schießen mehrere Schützen auf **eine** große Auflage (z. B. 122 cm). In der Halle gilt das genauso für große Auflagen (z. B. 80 cm).
- Bei kleinen Auflagen wird die Scheibe in **zwei Hälften** geteilt. **A und B schießen auf die linke Hälfte, C und D auf die rechte.**
- Erlaubte Kombinationen einer Scheibe sind zum Beispiel:
  - links 2 × 40er, rechts 2 × Spot (oder umgekehrt)
  - links eine 60er für A und B, rechts 2 × Spot oder 2 × 40er
  - ganze Scheibe eine große Auflage für alle (80 cm Halle, 122 cm im Freien, 80er im Freien)
- Je Hälfte genau eine Auflagenart (Nr. 56).

**Umsetzung:**
1. Neuer Begriff im Fachkern `domain/planung/Scheibenbelegung` mit `Haelfte` (`LINKS` für A und B, `RECHTS` für C und D) und `Auflagenbild` je Hälfte bzw. für die ganze Scheibe.
2. Je `Wettkampfvorgabe.Auflage` eine Eigenschaft `Platzbedarf`:
   - `GANZE_SCHEIBE`: eine Auflage für alle Schützen der Scheibe (z. B. `CM122`, `CM80`, `CM80_6RING`, `CM80_SPOTS`).
   - `HAELFTE_GETEILT`: eine Auflage für beide Schützen einer Hälfte (z. B. `CM60`).
   - `HAELFTE_EINZELN`: jeder Schütze der Hälfte hat eine eigene Auflage (z. B. `CM40`, `DREIFACH_VERTIKAL`, Las Vegas).
   Die Zuordnung ist ein Vorschlag. Vor dem Bau jede Auflage gegen die Darstellungen der Sportordnung und WA Book 3 prüfen und die Tabelle mit Fundstelle in `05_SpO_Regeln.md` bzw. `08_Regelwerke.md` eintragen. **Die SpO als PDF liegt nicht im Ordner `Regelwerke`.** Den Anwender danach fragen, bevor geraten wird. Unklare Fälle (z. B. `CM60_SPOT`, IFAA-Spots, `CM80` bei Schülern mit nur 2 Schützen) als Frage in `04_Offene_Fragen.md`.
3. Regeln für eine Scheibe, geprüft im Fachkern (`Scheibenbelegung.pruefe`):
   - Eine Scheibe hat eine Entfernung (Annahme, vom Anwender bestätigen lassen).
   - `GANZE_SCHEIBE` verträgt sich mit keiner anderen Auflage auf derselben Scheibe.
   - A und B haben dieselbe Auflage, C und D haben dieselbe Auflage.
   - Ist eine Hälfte leer, bleibt sie leer (keine Meldung als Fehler, nur als Hinweis in W3).
4. `Scheibenplan.erstelle` und `ergaenze` arbeiten mit Hälften statt mit ganzen Scheiben:
   - Eine Einheit (Entfernung und Auflage) belegt Hälften (Paare AB bzw. CD).
   - Zwei Hälften mit **unterschiedlicher** kleiner Auflage, aber gleicher Entfernung, dürfen eine Scheibe teilen. Die Automatik füllt zuerst Scheiben mit einer Einheit und legt Reste zweier Einheiten auf eine gemeinsame Scheibe, damit möglichst wenige Scheiben gebraucht werden.
   - Vereinsregel und Verteilung (`Verteilung`) bleiben wie bisher.
   - Klassen bleiben zusammen, so weit das ohne zusätzliche Scheibe geht.
   - `proScheibe` 2 bedeutet weiterhin nur A und B. Dann gibt es nur die linke Hälfte. Prüfen, wie das Regelwerk das bei 2 Schützen je Scheibe vorsieht (A links, B rechts?). Bis zur Klärung nicht ändern.
5. Javadoc mit Fundstellen aus SpO und WA.

**Tests (Fachkern):**
- 2 × 40er (A, B) und 2 × Spot (C, D) auf einer Scheibe ist gültig.
- 60er für A und B, C und D 40er ist gültig.
- A 40er und B Spot ist ungültig (Nr. 56).
- 122 cm zusammen mit einer 40er auf einer Scheibe ist ungültig.
- 6 Schützen 40er und 2 Schützen Spot, alle 18 m, 4 je Scheibe: 2 Scheiben statt 3.
- Unterschiedliche Entfernung auf einer Scheibe ist ungültig.

## Aufgabe K2: Scheibenplan W3 und Nachmeldungen

1. `ScheibenplanService` nutzt die neue Belegung. Ein manuelles Umsetzen in W3 wird mit `Scheibenbelegung.pruefe` geprüft. Die Meldung nennt den Grund in Klartext, z. B. „Auf der linken Hälfte von Scheibe 4 schießt A auf die 40er, B auf den Spot. A und B brauchen dieselbe Auflage.“
2. Die Seite W3 zeigt je Scheibe die Hälften mit Auflage (kleines Schema wie in K3, nur kompakter).
3. Migration nur, wenn ein neues Feld gebraucht wird. Vorhandene Pläne bleiben gültig, eine Scheibe mit nur einer Auflage ist ein Sonderfall der neuen Regel.
4. Monitor-Vorlauf (C1) und Startlisten nennen die Position wie bisher (A bis D), keine Änderung nötig. Prüfen.

**Tests (Server):** Umsetzen eines Spot-Schützen auf Position B neben einen 40er-Schützen auf A wird mit 400 und Klartext abgewiesen. Umsetzen auf C einer freien rechten Hälfte klappt.

## Aufgabe K3: Auflagenplan für die Helfer mit Schema

Das Dokument `AUFLAGENPLAN` („Auflagenplan für die Helfer“) gibt es schon. Es wird so umgebaut, dass die Helfer beim Aufbau ohne Nachfragen wissen, was wo hängt.

1. **Je Scheibe ein Schema** (SVG in der Oberfläche, gezeichnet mit OpenPDF im PDF, keine neue Bibliothek):
   - Scheibe als Rechteck, Trennlinie zwischen linker und rechter Hälfte.
   - Darauf die Auflagen maßstäblich zueinander in ihrer Anordnung (z. B. zwei 40er übereinander oder nebeneinander, Dreifachspot senkrecht). **Die Anordnung kommt aus den Darstellungen der Sportordnung**, nicht erfunden. Ist sie dort nicht eindeutig, den Anwender fragen.
   - Je Auflage die Buchstaben der Schützen (A, B, C, D), die darauf schießen.
   - Über der Scheibe Nummer und Entfernung.
2. **Zusammenfassung oben:** Wie viele Auflagen jeder Art insgesamt gebraucht werden, je Startgruppe und als Höchstwert über alle Startgruppen (für den Einkauf und das Bereitlegen).
3. **Umbau zwischen Startgruppen:** Ändert sich die Belegung einer Scheibe zwischen zwei Startgruppen, wird das markiert („Scheibe 7: nach der 1. Startgruppe rechts 2 × Spot gegen 2 × 40er tauschen“).
4. Layout im Querformat, mehrere Scheiben je Seite in Reihenfolge der Scheibennummer, gut lesbar aus einem Meter Abstand.
5. Auch als Ansicht in W3 und im Turniertag am Laptop erreichbar (nicht am Tablet).

**Tests:** PDF entsteht für eine Startgruppe mit gemischter Belegung. Die Zusammenfassung zählt 2 Scheiben mit 4 × 40er und 2 × Spot richtig. Oberfläche: Komponente zeichnet für „links 60er AB, rechts 2 × Spot CD“ eine 60er und zwei Spots mit den richtigen Buchstaben.

---

## Aufgabe K4: Zettelkontrolle ohne Tablet am Laptop

**Fehlerbild des Anwenders:** Am Laptop lässt sich ein Schießzettel nicht kontrollieren bzw. erfassen, die Anzeige ist grau.

**Ursache im Code (vor dem Bau im Browser nachstellen und bestätigen):**
- `ZettelService.uebersicht` baut die Zettel (Blätter) nur aus vorhandenen `Ergebnis`-Zeilen. Ohne Tablet-Eingabe gibt es keine Ergebnisse, also keine Kacheln.
- `ZettelService.speichern` weist jede Zeile ohne Ergebnis ab mit „Am Tablet ist noch nichts erfasst. Ohne Tablet den Zettel über die Eingabe mit "Nur Summen" erfassen.“
- `zettel-seite.ts` lässt nur Zeilen mit Status `VORLAEUFIG` speichern (`abzutippen`).
- Damit ist 07 D1 Punkt 8 („Ohne Tablets ist der Papierzettel die einzige Quelle“) nicht erfüllt.
- Welches Element genau grau ist (Kachel, Station der Ablaufleiste oder Knopf), mit dem Anwender oder im Browser klären und im Fortschritt notieren.

**Neu:**
1. Die Blätter kommen aus dem **Scheibenplan**: jeder Teilnehmer mit Scheibe und ohne Abmeldung, je Startgruppe, Scheibe und Distanz bzw. Durchgang. Ein Blatt ohne jedes Ergebnis hat den Status `OFFEN` („Zettel fehlt“).
2. Speichern ohne Tablet-Ergebnis legt das Ergebnis aus dem Zettel an. Status `ZETTEL_ERFASST`, mit beiden Unterschriften `AMTLICH`. Ohne Tablet gibt es keinen Vergleich, die Zeile zeigt „ohne Tablet erfasst“. Protokoll (A2) wie bei jeder Zettelerfassung.
3. Kommt später doch ein Tablet-Wert für einen schon erfassten Zettel, gilt weiter der Zettel. Der Tablet-Wert wird nur zum Vergleich gezeigt (wie heute nach der Erfassung).
4. Gilt für alle Eingabearten (Ringe, Feld, Wald und 3D mit „Treffer nach Pfeil“) und für Mannschaften. Bei „Treffer nach Pfeil“ wird ohne Tablet die Summe mit den Zählern des Regelwerks erfasst (Nr. 58).
5. Nur am Laptop (Route `nurLaptop`, API wie die übrigen Zettel-Endpunkte). Das ist der Abgleich der schriftlichen mit den elektronischen Ergebnissen.
6. Der Hinweis auf „Nur Summen“ in der Fehlermeldung entfällt.

**Tests (Server):**
- Turnier ohne jede Tablet-Eingabe: Übersicht zeigt alle Blätter aus dem Scheibenplan mit `OFFEN`.
- Zettel erfassen ohne Tablet mit Summe 285, Zählern und beiden Unterschriften ergibt `AMTLICH` mit 285.
- Ohne Unterschrift `ZETTEL_ERFASST`, W6 lässt kein Stechen zu (wie D1).
- Später eingehender Tablet-Wert 287 ändert das amtliche Ergebnis 285 nicht.

## Aufgabe K5: Zettelerfassung nur mit Tastatur

Ziel: Ein Zettel mit vier Schützen ist in wenigen Sekunden abgetippt. **Keine Haken, keine Schalter, keine Maus nötig.**

1. **Feldreihenfolge je Zeile:** Summe, die Zähler des Regelwerks (aus `zaehlerFelder`), Unterschrift. Danach die nächste Zeile. Tab und Enter springen beide ins nächste Feld, Umschalt+Tab zurück.
2. **Unterschrift als eigenes Feld** (Nr. 57), ein Zeichen:
   - `2` oder `J`: Schütze und Schreiber haben unterschrieben
   - `S`: nur der Schütze
   - `R`: nur der Schreiber
   - `0` oder `N`: keine Unterschrift
   Klein- und Großschreibung egal. Neben dem Feld steht klein, was das Zeichen bedeutet („beide unterschrieben“). Die Legende steht einmal über der Tabelle. Leer beim Speichern ist ein Fehler der Zeile („Unterschrift fehlt in der Eingabe“).
3. Die beiden Checkboxen „Schütze hat unterschrieben“ und „Schreiber hat unterschrieben“ entfallen, auch bei schon erfassten Zetteln. Dort wird die Unterschrift im selben Feld nachgetragen und mit Enter gespeichert.
4. Das Feld „Pfeile vom Zettel“ ist **nicht** in der Tab-Reihenfolge. Es öffnet sich je Zeile mit einer Taste (z. B. `P` im Summenfeld oder Alt+P), wenn die Summe auf dem Zettel nicht stimmt.
5. Nach dem letzten Feld des Zettels speichert Enter und öffnet sofort den nächsten offenen Zettel in Scheibenreihenfolge, der Cursor steht im ersten Feld. Escape schließt ohne Speichern (mit Rückfrage, wenn schon etwas eingetippt ist).
6. Plausibilität beim Tippen, ohne den Sprung zu blockieren: Summe über dem Höchstwert der Runde, Zähler größer als die Pfeilzahl, X mehr als 10er usw. färben das Feld rot mit kurzem Text. Speichern geht erst, wenn alles plausibel ist.
7. Eine Zeile wie eine Tabelle: Position, Name, Klasse, dann die Felder in einer Reihe. Feste Breiten, damit die Felder untereinander stehen.
8. `confirm()` bleibt nur für „Zettel neu erfassen“ und „beanstanden“.

**Tests (Oberfläche):**
- Eingabe „285 Tab 20 Tab 8 Tab 2 Enter“ für vier Zeilen speichert vier Einträge mit beiden Unterschriften.
- `S` setzt nur die Unterschrift des Schützen, leeres Unterschriftenfeld verhindert das Speichern mit Meldung.
- Das Pfeilfeld ist nicht in der Tab-Reihenfolge.
- Nach dem Speichern steht der Fokus im ersten Feld des nächsten offenen Zettels.

---

## Nach Phase K

- `CLAUDE.md`, `01_Funktionslandkarte.md`, `README.md` (Todo) und `fortschritt.md` nachziehen.
- Im Browser am Laptop durchklicken: ein Turnier ohne Tablets von W3 über den Auflagenplan bis zur amtlichen Ergebnisliste. Das Ergebnis im Fortschritt festhalten.
- Danach weiter mit Phase H (H1, H2), dann J1, dann G2. H3 wartet auf die Ligaordnungen (04_Offene_Fragen Nr. 30).

---

## Aufgabe K6: Entfernungen im Freien zur Schießleitung hin sortiert (Nachtrag 06.12.2026)

**Anforderung des Anwenders:** Im Freien muss die Schießleitung (Ampel) das ganze Feld einsehen können. Sie steht entweder links bei der ersten Scheibe oder rechts bei der letzten Scheibe. Deshalb liegen die Entfernungen sortiert auf der Scheibenreihe, und **die größte Entfernung liegt auf der Seite der Schießleitung**.

**Heute:** `ScheibenplanService` sortiert die Schützen nach Klassennummer (`getKlasse().getNummer()`), die Entfernung spielt für die Reihenfolge der Scheiben keine Rolle.

**Umsetzung:**
1. Turniereinstellung `schiessleitung` mit den Werten `LINKS` (bei Scheibe 1) und `RECHTS` (bei der letzten Scheibe). Gefragt in W1 bei Runden im Freien mit Scheibenreihe, Vorschlag `LINKS`. Bei Feld, Wald, 3D und Parcours nicht gefragt. In der Halle nicht gefragt (Entscheidung unten).
2. Fachkern `Scheibenplan`: Die Einheiten werden vor der Vergabe nach Entfernung sortiert.
   - `LINKS`: Scheibe 1 hat die größte Entfernung, danach absteigend.
   - `RECHTS`: Scheibe 1 hat die kleinste Entfernung, danach aufsteigend, die letzte Scheibe hat die größte.
   - Innerhalb gleicher Entfernung bleibt die bisherige Reihenfolge (Klassennummer, Hälftenregel aus K1, Vereinsregel).
   - Je Startgruppe für sich.
3. Nachmeldungen (`ergaenze`, Verteilung `NUR_NEUE`): Ein Schütze kommt bevorzugt auf eine freie Hälfte gleicher Entfernung. Muss eine neue Scheibe angehängt werden und bricht das die Sortierung, zeigt W3 eine Warnung mit dem Angebot „Scheibenplan neu sortieren“. Keine stille Umsortierung, weil Startkarten und Zettel schon gedruckt sein können.
4. Umsetzen von Hand in W3 ist weiter erlaubt. Bricht es die Sortierung, zeigt W3 eine Warnung (kein Fehler).
5. W3, Auflagenplan (K3) und Monitor-Vorlauf (C1) zeigen ein Symbol oder den Text „Schießleitung“ an der richtigen Seite der Scheibenreihe, damit Helfer und Büro die Richtung erkennen.
   Seit 31.12.2026 (13 B8) steht bei Schießleitung rechts die letzte Scheibe im Scheibenplan und im Auflagenplan oben rechts neben dem Hinweis auf die Schießleitung. Die Nummern der Scheiben bleiben.
6. Die Einstellung geht in Vorlagen (G1) mit.
7. Javadoc mit Fundstelle, falls SpO oder WA (Book 3, Aufbau des Feldes) dazu etwas sagen. Steht dort nichts, als Anforderung des Anwenders kennzeichnen.

**(Entscheidung)** vor dem Bau den Anwender fragen und in `04_Offene_Fragen.md` als Nr. 60 eintragen: Gilt die Sortierung auch in der Halle (dort meist 18 m, Schüler 10 m bzw. andere Entfernung auf eigener Scheibe)? Vorschlag: in der Halle wählbar, Vorschlag aus.

**Tests (Fachkern):**
- 70 m, 60 m, 50 m und 30 m gemischt, `LINKS`: Scheibe 1 hat 70 m, die Entfernungen fallen über die Scheiben nie wieder an.
- Dieselben Schützen mit `RECHTS`: die letzte Scheibe hat 70 m, die Entfernungen steigen.
- Gleiche Entfernung, zwei Auflagen: die Hälftenregel aus K1 gilt weiter, die Zahl der Scheiben ändert sich nicht.
- Zwei Startgruppen werden je für sich sortiert.

**Tests (Server):** Nachmeldung mit neuer Entfernung, die nur hinten angehängt werden kann, erzeugt eine Warnung. „Neu sortieren“ stellt die Sortierung wieder her und protokolliert die Änderung (A2).
