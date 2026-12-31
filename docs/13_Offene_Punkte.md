# Was noch offen ist

Stand 31.12.2026. Alle Phasen A bis M, die Liga (M24), das Finale mit Freilosen, der eigene Stil und die Mixed-Teams auf Antrag sind gebaut. Was wann erledigt wurde, steht in `fortschritt.md`. Diese Liste nennt nur, was fehlt.

## A. Gebaut, aber nicht mit echten Geräten oder Daten geprüft

| Nr. | Punkt | Was dafür nötig ist |
|---|---|---|
| A1 | Eingabe auf einem echten Tablet, QR-Codes vom Papier scannen, Druck auf einem echten Drucker und auf Vordruckpapier | Checkliste `17_Checkliste_Probelauf.html` |
| A2 | Probelauf mit einer Person, die noch nie ein Turnier ausgewertet hat, dazu eine kleine Liga | Checkliste `17_Checkliste_Probelauf.html` |
| A3 | Monitor, Finalbaum und eigener Stil auf einem echten Fernseher | ein Fernseher mit Browser |
| A4 | Altes Apollon einlesen | ein echter Ordner `Archivfiles`, siehe `15_Import_mdb.md` |
| A5 | Alte Namentabelle `Namen_v10_1.xlsx` einlesen. Dafür ist noch nichts gebaut | ein Muster der Datei |
| A6 | Ergebnisse hochladen | der eigene Webserver. Nur FTPS und FTP, kein SFTP |
| A7 | KI mit echtem Schlüssel und echten Dokumenten. Warum die Verbindung beim Anwender gescheitert ist, ist nicht belegt | „Verbindung testen“ in den Einstellungen |
| A8 | `installieren.cmd` mit Verknüpfungen und Freigabe von Port 8080 | ein Laptop, auf dem es die Turnierleitung wirklich nutzt |

## B. Fehlt im Programm, nichts davon ist beauftragt

Gefunden beim Abgleich von `fortschritt.md` mit dem Code am 31.12.2026.

| Nr. | Punkt | Heute |
|---|---|---|
| B1 | Kürzel je Pfeil im Mannschafts- und Mixed-Finale | Der Finalzettel hat Felder für das Kürzel, Datenbank und Schnittstelle nehmen den Schützen je Pfeil an. Tablet und Büro fragen nicht danach |
| B2 | Name der Mannschaftswertung beim DBSV | In der Ergebnisliste steht die Klasse, zu der die Mannschaft gehört, auch wenn Damen und Herren zusammen schießen |
| B3 | Gleichstand an der Grenze des DBSV-Finales über alle Bogenklassen | Es zählt das gewichtete Ergebnis, dann das ungewichtete, dann die Zähler. Station 6 bietet dort kein Stechen an (Annahme) |
| B4 | Wildcard bei der Klasseneröffnung des DBSV | Nur ein Hinweis, das Büro setzt die zwei Besten in Station 2 um |
| B5 | Geplante Uhrzeit je Finalrunde | Der Finalzettel hat ein leeres Feld |
| B6 | Übernommener Rekord, dessen Ergebnis später korrigiert wird | Er bleibt im Stamm, das Büro löscht ihn auf der Seite Rekorde |
| B7 | Rekorde für Mannschaften aus verschiedenen Bogenarten und für Vereinsmannschaften, die Apollon selbst bildet | Werden nicht geprüft |
| B8 | Scheiben von rechts nach links zeigen, wenn die Schießleitung rechts steht | Raster und Auflagenplan laufen immer zeilenweise von links, die Richtung steht als Satz dabei |
| B9 | Foto des Papierzettels zum Ergebnis | Gibt es nicht |
| B10 | Änderungsprotokoll: der letzte Eintrag | Löscht ihn jemand direkt in der Datenbank, fällt das der Prüfung nicht auf |
| B11 | Name des Mixed-Finales am Tablet, in der Laufleiste und im Änderungsprotokoll | Dort steht „Recurve Herren, Mixed“, sonst überall „Recurve Mixed“ |

## C. Aufräumen im Code, ohne Wirkung für Anwender

- Die Spalten `klasse.bogenart` und `klasse.altersklasse` sind veraltet. Entfernen nur nach Rückfrage.
- `Turniertyp` ist nicht als veraltet markiert, weil die Grundform der Runde (`turnier.typ`) und die DSB-Regeln ihn brauchen.
- `POST /api/plausibilitaet` und `EingabeApi.pruefen` benutzt die Oberfläche nicht mehr, sie fragt `/eingabe/pruefen`.

## D. Fragen an die Verbände

- DSB: Gewinnt im Finale der Anwesende, wenn der Gegner nicht antritt? Die SpO nennt dazu nichts (04 Nr. 88). Für DBSV und DFBV ist es ebenfalls eine Annahme.
- DBSV: Von welchem Pflock schießt U10 im Feld?
- DFBV: Dürfen Vollscheibe und Spotscheibe auf einer Scheibe hängen (6.6.5.5)? Unklare Stellen zur Mixed Mannschaft stehen in `fortschritt.md` unter M19.
- bogenfax.de und Detlev Ahlers: Das Format für eine Anbindung ist unklar.

## Empfohlene Reihenfolge

1. A1 und A2: der Probelauf
2. A4: ein echtes Archiv des alten Apollon
3. A6 und A7: eigener Webserver und KI mit echtem Schlüssel
4. B1, wenn beim Probelauf jemand die Kürzel vermisst
