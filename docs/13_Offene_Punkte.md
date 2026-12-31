# Was noch offen ist

Stand 31.12.2026. Alle Phasen A bis M, die Liga (M24), das Finale mit Freilosen, der eigene Stil, die Mixed-Teams auf Antrag und die Punkte B1 bis B11 der früheren Liste sind gebaut. Was wann erledigt wurde, steht in `fortschritt.md`. Diese Liste nennt nur, was fehlt.

## A. Gebaut, aber nicht mit echten Daten geprüft

| Nr. | Punkt | Was dafür nötig ist |
|---|---|---|
| A4 | Altes Apollon einlesen | ein echter Ordner `Archivfiles`, siehe `15_Import_mdb.md` |
| A5 | Alte Namentabelle `Namen_v10_1.xlsx` einlesen. Dafür ist noch nichts gebaut | ein Muster der Datei |
| A6 | Ergebnisse hochladen | der eigene Webserver. Nur FTPS und FTP, kein SFTP |
| A9 | Foto des Papierzettels mit der Kamera eines echten Tablets oder Handys (B9) | ein Tablet beim nächsten Turnier |

Vom Anwender geprüft und in Ordnung (31.12.2026): Ausgabe auf Tablet, Fernseher und Drucker (A1, A3), eine Person ohne Vorwissen (A2), KI mit echtem Schlüssel und lokale KI (A7), Installation (A8). Die Funktionen aus B1 bis B11 kamen erst danach dazu.

## B. Vom Anwender bestätigte Annahmen (31.12.2026)

Die Ordnungen regeln diese Stellen nicht. So ist es gebaut und bestätigt, hier ist nichts mehr zu tun:

| Nr. | Stelle | Annahme |
|---|---|---|
| 04 Nr. 92 | DBSV, Finale aller Bogenklassen: völlig Gleiche | An der Grenze des Finalfelds stechen sie wie im Match, innerhalb des Felds entscheidet das Los über die Setzposition |
| 04 Nr. 93 | DBSV, Wildcard: wer „die beiden Besten“ sind | Die mit der höchsten Vorleistung. Verzichtet einer, rückt niemand nach |
| 04 Nr. 94 | World Archery Feld und 3D: Mannschaftsrekord | Zählt in der Rekordklasse „Alle Bogenarten“ |
| 04 Nr. 95 | Foto des Papierzettels | Nur ein Beleg. Tablets laden hoch, ansehen und löschen darf nur das Büro |

## C. Aufräumen im Code, ohne Wirkung für Anwender

- Die Spalten `klasse.bogenart` und `klasse.altersklasse` sind veraltet. Entfernen nur nach Rückfrage.
- `Turniertyp` ist nicht als veraltet markiert, weil die Grundform der Runde (`turnier.typ`) und die DSB-Regeln ihn brauchen.
- `POST /api/plausibilitaet` und `EingabeApi.pruefen` benutzt die Oberfläche nicht mehr, sie fragt `/eingabe/pruefen`.

## D. Anbindung bogenfax.de

Das Muster der Datei kommt erst nach dem Test bei einem Kaderlehrgang. Vorher ist das Format unklar.

## Empfohlene Reihenfolge

1. Test beim Kaderlehrgang, dabei A9
2. D: Anbindung bogenfax.de nach dem Muster
3. A4 und A6: ein echtes Archiv des alten Apollon, der eigene Webserver
