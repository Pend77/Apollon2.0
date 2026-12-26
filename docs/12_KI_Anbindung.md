# KI-Anbindung in Apollon Neu

Stand 27.12.2026. Gebaut sind Claude (Anthropic), ChatGPT (OpenAI), Gemini (Google), „Andere“ für Anbieter mit einer Schnittstelle wie OpenAI und Modelle auf dem eigenen Rechner sowie der Knopf „Verbindung testen“.

Die Beschreibung gilt gleich für `start.cmd` und das installierte Programm. Beide nutzen dieselben Einstellungen auf dem Laptop.

| Ich möchte | Abschnitt |
|---|---|
| wissen, ob ich die KI brauche | 1 und 2 |
| sie einrichten | 3 bis 5 |
| sie benutzen | 6 |
| einen Fehler beheben | 7 |
| wissen, was mit den Daten passiert | 8 |
| den Aufbau im Programm verstehen | Teil 2 |

# Teil 1: Für Anwender

## 1. Was macht die KI?

Sie liest ein Dokument und füllt die passenden Felder als Vorschlag aus. Du prüfst die Vorschau. Gespeichert wird erst, wenn du bestätigst.

| Dokument | Wo in Apollon | Knopf | Namen im Dokument? |
|---|---|---|---|
| Ausschreibung eines Turniers | Turnier anlegen, Schritt 1, „Gibt es eine Ausschreibung als PDF, Foto oder Text?“ | **Ausschreibung wählen** oder **Text lesen lassen** | möglich |
| Meldung eines Vereins | Teilnehmer, „Kam die Meldung als PDF, Foto, Excel oder E-Mail?“ | **Meldung mit der KI lesen** oder **Text mit der KI lesen** | ja |
| Limitliste | Abschluss, Limitzahlen | **PDF oder Foto mit der KI lesen** | nein |
| Rekordliste | Startseite, **Rekorde** | **PDF mit der KI einlesen** | ja |

Lesbar sind PDF, Fotos (JPG, PNG, WebP), Text und je nach Stelle Excel und CSV.

Die KI entscheidet nie über Wertung, Stechen oder Finale. **Ohne KI geht alles von Hand**, auch ohne Internet.

## 2. Was brauche ich?

- Internet am Laptop. Das WLAN am Turnier hat oft keines. Lies Dokumente deshalb vorher zu Hause ein. Nur ein Modell auf dem eigenen Rechner geht ohne Internet.
- Einen **API-Schlüssel**. Das ist eine lange Zeichenfolge, mit der Apollon sich beim Anbieter ausweist.
- **Guthaben** beim Anbieter. Bezahlt wird je Auswertung.

**Ein Abo reicht nicht.** Claude Pro und ChatGPT Plus gelten für die Chat-Seiten. Der Zugang für Programme wie Apollon wird getrennt abgerechnet. Einzelne größere Abos von Claude enthalten ein monatliches API-Guthaben, einen Schlüssel brauchst du trotzdem.

## 3. Welchen Anbieter nehme ich?

| Anbieter | In Apollon heißt er | Gut, wenn | Mindestguthaben |
|---|---|---|---|
| Claude (Anthropic) | Claude (Anthropic) | du jetzt anfangen willst | beim Kauf angezeigt |
| ChatGPT (OpenAI) | ChatGPT (OpenAI) | du dort schon ein API-Konto hast | 5 Dollar |
| Gemini (Google) | Gemini (Google) | du dort schon ein API-Konto hast | 5 Dollar für die bezahlte Stufe |
| Mistral und ähnliche | Andere (OpenAI-kompatibel) | du einen solchen Anbieter schon nutzt | beim Anbieter |
| Eigener Rechner (z. B. Ollama, LM Studio) | Andere (OpenAI-kompatibel) | keine Daten den Rechner verlassen sollen | keines |

Für die wenigen Dokumente eines Vereins sind die Kosten je Auswertung klein. Den genauen Preis nennt der Anbieter. Setze immer ein Ausgabenlimit.

Du kannst für mehrere Anbieter einen Schlüssel eintragen. Es liest immer der gewählte. Wechseln löscht keinen Schlüssel. Fällt ein Anbieter aus, wechselt Apollon **nicht** von selbst zu einem anderen.

## 4. Schlüssel erstellen

Die Seiten der Anbieter ändern sich. Heißt ein Knopf anders, suche nach „API keys“ und „Billing“. In Apollon steht unter jeder Kachel ein Link zur Seite mit den Schlüsseln.

### Claude

1. `platform.claude.com` öffnen und anmelden oder ein Konto anlegen.
2. Unter **Billing** Guthaben kaufen.
3. Die Seite **API keys** öffnen und **Create key** drücken. Fragt das Fenster nach einer anderen Verbindung, **Somewhere else** wählen.
4. Als Namen „Apollon“ eintragen.
5. Bei **Expires** festlegen, wie lange der Schlüssel gilt. Danach geht die KI nicht mehr, bis du einen neuen einträgst. Notiere dir das Datum.
6. Bei **Scope** am einfachsten einen **einzelnen Workspace** wählen, zum Beispiel den vorhandenen Standard. Ein Schlüssel für die ganze **Organization** geht auch, dann braucht Apollon zusätzlich die Workspace-ID (Abschnitt 5).
7. Den Schlüssel sofort kopieren. Er beginnt mit `sk-ant-` und wird nur einmal gezeigt.

### ChatGPT

1. `platform.openai.com` öffnen und anmelden. Das ist eine andere Seite als chatgpt.com.
2. In den Einstellungen unter **Billing** Zahlungsdaten eintragen und Guthaben kaufen. Es verfällt nach einem Jahr.
3. Das automatische Nachladen ist voreingestellt. Ausschalten, wenn du das nicht willst.
4. Unter **API keys** einen neuen Schlüssel erstellen und sofort kopieren. Er beginnt mit `sk-`.

### Gemini

1. `aistudio.google.com` öffnen und anmelden.
2. Auf der Seite **API keys** den Knopf **Create API key** drücken.
3. In der Projektliste **Set up billing** wählen und Guthaben hinterlegen. Die kostenlose Stufe ist für Meldungen mit Namen nicht geeignet (Abschnitt 8).
4. Den Schlüssel kopieren. Er beginnt mit `AIza`.

### Modell auf dem eigenen Rechner

1. Zum Beispiel Ollama oder LM Studio installieren und ein Modell laden. Für Fotos muss es Bilder lesen können.
2. In Apollon die Kachel **Andere (OpenAI-kompatibel)** wählen und als Adresse `http://localhost:11434/v1` (Ollama) eintragen. LM Studio nennt seine Adresse selbst, meist `http://localhost:1234/v1`.
3. Das Schlüsselfeld leer lassen. Ollama und LM Studio brauchen keinen.
4. Den Namen des Modells so eintragen, wie das Programm ihn nennt. Der Knopf **Welche Modelle bietet der Anbieter an?** zeigt die Liste.

Das braucht einen kräftigen Rechner. Rechne mit mehr Lesefehlern als bei den großen Anbietern. PDF-Dateien liest Apollon vorher selbst aus und schickt nur den Text. Ein eingescanntes PDF hat keinen Text, dann bitte als Foto einlesen.

Andere Anbieter im Internet (zum Beispiel Mistral) gehen genauso. Die Adresse muss dann mit `https://` beginnen, zum Beispiel `https://api.mistral.ai/v1`, und der Schlüssel des Anbieters gehört in das Schlüsselfeld.

## 5. In Apollon eintragen

1. Startseite, unten auf **Einstellungen**.
2. Unter „Welcher Anbieter soll lesen?“ die Kachel des Anbieters anklicken. Darunter erscheinen seine Felder.
3. Den Schlüssel in das Feld „Wie lautet der Schlüssel?“ einfügen. Ohne Leerzeichen davor oder dahinter.
4. Das Modell im Feld „Welches Modell soll lesen?“ so lassen, wie es vorgeschlagen ist. Wer ein anderes will, drückt **Welche Modelle bietet der Anbieter an?** und wählt beim Tippen aus der Liste. Die Liste kommt erst, wenn ein Schlüssel gespeichert ist.
5. Nur bei Claude und nur bei einem Schlüssel für die ganze Organisation: die Workspace-ID in das Feld „Gilt der Schlüssel für die ganze Organisation?“ eintragen. Sie beginnt mit `wrkspc_` und steht in der Konsole unter **Workspaces** in der Spalte ID. Sonst leer lassen.
6. Das Feld „Braucht der Rechner einen Proxy?“ leer lassen. Es ist nur in Firmen- oder Verbandsnetzen nötig, die Angabe hat die Form `name:port`. Es gilt für alle Anbieter.
7. **Speichern und prüfen** drücken. Ist die Kachel noch nicht gewählt, heißt der Knopf zum Beispiel **ChatGPT (OpenAI) wählen, speichern und prüfen**.

Danach steht oben „Die KI ist bereit“ mit Anbieter und Modell. Das Schlüsselfeld ist wieder leer. Das ist richtig so, der gespeicherte Schlüssel wird nie angezeigt. Auf der Kachel steht dann „Schlüssel gespeichert“.

„Bereit“ heißt: Netz, Schlüssel und Modell stimmen. Ob das Guthaben reicht, zeigt erst eine Auswertung. Darum gibt es **Verbindung testen** (Abschnitt 7). Der Test stellt der KI eine kleine Testfrage, das kostet beim Anbieter weniger als einen Cent.

Mit **Schlüssel löschen** entfernst du den Schlüssel des Anbieters, dessen Kachel offen ist.

## 6. Das erste Dokument

Beginne mit einer Limitliste, sie enthält keine Namen.

1. Ein Turnier öffnen, Station **Abschluss**, Abschnitt Limitzahlen.
2. **PDF oder Foto mit der KI lesen** drücken und die Datei wählen.
3. Bis zu einer Minute warten. Dort steht „Die KI liest die Limitliste. Das kann eine Minute dauern.“
4. Die Vorschau Zeile für Zeile mit dem Dokument vergleichen. Markierte Zeilen klären.
5. Übernehmen.

Damit die KI gut liest:

- PDF aus dem Programm ist besser als ein Scan, ein Scan besser als ein Foto.
- Fotos gerade von oben, bei gutem Licht, eine Seite je Bild.
- Nur die nötigen Seiten einlesen.
- Handschrift immer besonders prüfen, vor allem Geburtsdaten und Ringzahlen.

Wie groß eine Datei sein darf, hängt vom Anbieter ab:

| Anbieter | PDF | Foto |
|---|---|---|
| Claude (Anthropic) | 20 MB | 5 MB |
| ChatGPT (OpenAI) | 32 MB | 20 MB |
| Gemini (Google) | 14 MB | 14 MB |
| Andere (OpenAI-kompatibel) | nur der Text geht hinaus, die Datei bis 50 MB | 20 MB |

Enthält ein Dokument Namen, fragt Apollon vor dem Senden zum Beispiel: „Das Dokument wird zur Auswertung an Anthropic gesendet. Es enthält Namen und Geburtsdaten. Fortfahren?“ Genannt wird immer der gewählte Anbieter. Bei einem Modell auf dem eigenen Rechner heißt es „… wird vom Modell auf diesem Rechner ausgewertet und bleibt auf diesem Rechner“. Wurde der Anbieter inzwischen gewechselt, geht nichts hinaus und Apollon fragt noch einmal.

## 7. Wenn es nicht geht

**Schritt 1: Verbindung testen.** Startseite, **Einstellungen**, ganz unten **Verbindung testen**. Der Test prüft beim gewählten Anbieter vier Fragen der Reihe nach:

| Frage | Bei ✗ |
|---|---|
| Ist die Adresse der KI erreichbar? | Netz, Proxy oder Virenscanner. Weiter mit Schritt 3 |
| Nimmt die KI den Schlüssel an? | Schlüssel neu einfügen oder neu erstellen |
| Kennt die KI das eingestellte Modell? | Ein Modell aus der Liste wählen |
| Beantwortet die KI eine kleine Testfrage? | Meist Guthaben oder Ausgabengrenze beim Anbieter |

Hinter jedem ✗ stehen die Meldung von Apollon und in Klammern die Antwort des Anbieters, zum Beispiel „HTTP 402 billing_error“. Diese Angaben helfen, wenn du jemanden um Hilfe bittest. Fragen nach einem ✗ werden nicht mehr geprüft.

**Schritt 2: Meldung nachsehen.** Dieselben Sätze stehen auch an ausgegrauten Knöpfen und nach einer Auswertung.

| Meldung | Abhilfe |
|---|---|
| Für die KI fehlt der Schlüssel. | Schlüssel eintragen, Abschnitt 5 |
| Der Laptop erreicht die KI nicht. Ist er mit dem Internet verbunden? | Internet prüfen, Schritt 3 |
| Der Laptop findet die Adresse der KI nicht. | Meist fehlt das Internet, Schritt 3 |
| Über den eingetragenen Proxy geht es nicht weiter. | Proxy prüfen oder das Feld leeren |
| Die sichere Verbindung zur KI wird abgelehnt. | Virenscanner oder Firmennetz, Schritt 3 |
| Die KI nimmt den Schlüssel nicht an. | Falsch kopiert, gelöscht oder abgelaufen. Neuen erstellen |
| Der Schlüssel hat dafür keine Berechtigung. | Beim Anbieter die Rechte des Schlüssels prüfen. Bei OpenAI auch das Land |
| Der Schlüssel gilt für die ganze Organisation. | Workspace-ID eintragen (Abschnitt 5) oder einen Schlüssel für einen Workspace erstellen |
| Beim Anbieter fehlt Guthaben oder eine gültige Zahlungsart. | Guthaben kaufen |
| Die monatliche Ausgabengrenze beim Anbieter ist erreicht. | Grenze beim Anbieter erhöhen oder bis zum nächsten Monat warten |
| Die KI lehnt die Anfrage ab. | Ein selbst gesetztes Ausgabenlimit prüfen, sonst „Verbindung testen“ |
| Das Modell „…“ kennt die KI nicht. | Ein Modell aus der Liste wählen |
| Das Dokument ist zu groß für die KI. | Nur die nötigen Seiten einlesen |
| Das Dokument ist zu lang für die KI. | In Teilen einlesen |
| Die KI wertet dieses Dokument nicht aus. | Von Hand eingeben |
| In der PDF-Datei steht kein lesbarer Text, sie ist wohl eingescannt. | Nur bei „Andere“: als Foto einlesen |
| Das Modell auf diesem Rechner antwortet nicht. | Ollama oder LM Studio starten und die Adresse prüfen |
| Die KI ist gerade überlastet. | Einige Minuten warten |
| Die KI hat nicht rechtzeitig geantwortet. | Später noch einmal, kleinere Datei |
| Inzwischen ist … für die KI eingestellt. | Der Anbieter wurde gewechselt. Noch einmal lesen lassen und bestätigen |

**Schritt 3: Netz prüfen.** Das geht ohne Schlüssel. Im Startmenü „PowerShell“ öffnen, die Zeile für den gewählten Anbieter eingeben und Enter drücken:

```
curl.exe -i https://api.anthropic.com/v1/models
curl.exe -i https://api.openai.com/v1/models
curl.exe -i https://generativelanguage.googleapis.com/v1beta/models
```

| In der Ausgabe steht | Bedeutung |
|---|---|
| `401`, `400` oder `403` | Das Netz ist in Ordnung. Scheitert „Verbindung testen“ trotzdem an der ersten Frage, blockiert vermutlich ein Virenscanner nur Apollon. Weiter mit Schritt 4 |
| `Could not resolve host` | Kein Internet |
| etwas mit `certificate` oder `SSL` | Virenscanner oder Firmennetz öffnet die Verschlüsselung |
| `407` oder lange nichts | Es wird ein Proxy gebraucht. Name und Port beim Betreiber des Netzes erfragen |

**Schritt 4: Anderes Netz versuchen.** Den Laptop kurz über das Handy ins Internet bringen (Hotspot). Geht es dort, liegt es am ersten Netz. Den Virenscanner nicht abschalten. Apollon nutzt unter Windows die Zertifikate von Windows mit, die Prüfung der Zertifikate bleibt immer an.

**Schritt 5: Beim Anbieter nachsehen.** Ist Guthaben da? Ist das Ausgabenlimit erreicht? Ist der Schlüssel noch gültig?

## 8. Datenschutz

- Vereinsmeldungen enthalten Namen, Geburtsdaten und Passnummern, auch von Kindern. Mit der KI gehen sie an eine Firma außerhalb des Vereins. Bei einem Modell auf dem eigenen Rechner verlassen sie den Laptop nicht.
- Kläre vor der ersten echten Meldung mit Verein oder Verband, ob das erlaubt ist und ob ein Vertrag zur Auftragsverarbeitung nötig ist. Diese Beschreibung ist keine Rechtsberatung.
- Anthropic und OpenAI nutzen Daten aus dem API-Zugang nach eigener Angabe standardmäßig nicht zum Training. Sie können sie aber eine Zeit lang speichern, OpenAI nennt bis zu 30 Tage. Apollon bittet OpenAI, die Antwort nicht zu speichern (`store: false`).
- Bei Gemini nur die bezahlte Stufe nehmen. Für den kostenlosen Zugang raten die Bedingungen von Google davon ab, persönliche Daten einzugeben.
- Limitlisten sind unkritisch.

**Umgang mit dem Schlüssel**

- Nie per E-Mail, im Chat oder als Bildschirmfoto weitergeben. Wer ihn hat, gibt dein Guthaben aus.
- Er steht unverschlüsselt in der Datei `ki-schluessel.properties` im Datenordner von Apollon (`ApollonNeu\daten` in deinem Benutzerordner), nicht in der Datenbank. Darum ist er in keiner Sicherung. Spielst du eine Sicherung zurück, bleibt der Schlüssel dieses Laptops.
- Bis Ende 2026 stand der Schlüssel in der Datenbank. Apollon hat ihn beim Aktualisieren in die Datei verschoben. Reste können noch in alten Sicherungen und in der Datenbankdatei stehen. Wer sicher gehen will, erstellt beim Anbieter einen neuen Schlüssel und löscht den alten.
- Bei Verdacht beim Anbieter löschen, einen neuen erstellen und in Apollon eintragen.
- Bevor du den Laptop abgibst: Einstellungen, bei jedem Anbieter mit „Schlüssel gespeichert“ die Kachel öffnen und **Schlüssel löschen**.

---

# Teil 2: Für Entwickler

## Ablauf

```
Angular (Datei oder Text, Zustimmung mit Anbieter)
   │  /api/ki/... oder /api/turnier/{id}/ki/...   nur vom Laptop
KiLesen        Anweisung und Schema je Anwendungsfall
   │
KiDienst       lies(Dokument, Zielschema[, zugestimmt]), status(), modelle(), verbindungTesten()
   │
HttpKiDienst   Netz, Proxy, Zertifikate (KiZertifikate), Wiederholung, Log, Status, Verbindungstest
   │
KiAnbieter     AnthropicAnbieter, OpenAiAnbieter, GeminiAnbieter, AndereAnbieter
   │  HTTPS über java.net.http.HttpClient
Schemapruefung gegen das Original des Schemas, dann Fachregeln
   │
Vorschau in der Oberfläche, Speichern erst nach Bestätigung
```

## Endpunkte

| Endpunkt | Zweck |
|---|---|
| `GET /api/ki/status` | eingerichtet, erreichbar, Modell, Hinweis, Anbieter, Empfänger, lokal. Gilt 60 Sekunden, `?neu=true` fragt sofort |
| `POST /api/ki/test` | Verbindungstest mit vier Schritten |
| `GET /api/ki/modelle?anbieter=` | Modellliste beim Anbieter, leer ohne Schlüssel oder Antwort |
| `GET` und `PUT /api/ki/einstellung` | Einstellungen je Anbieter, Speichern wählt den Anbieter. Schlüssel nie in der Antwort |
| `POST /api/ki/ausschreibung` | Vorbelegung für W1, nur mit `zustimmung=true` und `anbieter` |
| `POST /api/ki/rekorde` | Rekordliste, nur mit `zustimmung=true` und `anbieter` |
| `POST /api/turnier/{id}/ki/meldung` | Vereinsmeldung, nur mit `zustimmung=true` und `anbieter` |
| `POST /api/turnier/{id}/ki/limitzahlen` | Limitliste, ohne Zustimmung |

Stimmt `anbieter` nicht mit dem eingestellten überein oder fehlt er, antwortet der Server mit 400 und sendet nichts (`KiDienst.lies(..., zugestimmt)`).

## Einstellungen

| Ort | Inhalt |
|---|---|
| Tabelle `ki_einstellung` (V37, V42) | gewählter Anbieter, Proxy |
| Tabelle `ki_zugang` (V42) | je Anbieter Modell, Adresse (nur „Andere“), Workspace (nur Anthropic) |
| `<daten>/ki-schluessel.properties` | Schlüssel je Anbieter (`KiSchluesselablage`). Mit Datenbank im Speicher (Tests) nur im Speicher |
| Datenbank | `~/ApollonNeu/daten/apollon`, dieselbe für `start.cmd` und das installierte Programm |
| `apollon.ki.adresse`, `apollon.ki.openai.adresse`, `apollon.ki.gemini.adresse` | Grundadressen, in Tests die nachgebaute API |
| `apollon.ki.vorschlag.anthropic`, `.openai`, `.gemini` | Vorschlag für das Modell, in `application.yml`, beim Bau gegen die Doku prüfen |
| `apollon.ki.zeitlimit` | Standard 180 Sekunden |
| `Dokument` | Obergrenze 50 MB je Datei, Text 400.000 Zeichen. Die Grenze je Anbieter prüft `HttpKiDienst` vor dem Senden |

V42 ist eine Java-Migration: Sie legt einen alten Schlüssel aus `ki_einstellung` als Anthropic in die Datei und löscht die Spalten. Prüft das Zurückspielen eine alte Sicherung, löscht `ZurueckspielService` die dabei entstandene Schlüsseldatei im Prüfordner.

## Anbieter im Vergleich

| | Claude | OpenAI | Gemini | Andere |
|---|---|---|---|---|
| Klasse | `AnthropicAnbieter` | `OpenAiAnbieter` | `GeminiAnbieter` | `AndereAnbieter` |
| Aufruf | `/v1/messages` | `/v1/responses` | `/v1beta/models/{modell}:generateContent` | `{adresse}/chat/completions` |
| Anmeldung | `x-api-key`, `anthropic-version`, optional `anthropic-workspace-id` | `Authorization: Bearer` | `x-goog-api-key` (nie in der Adresse) | `Authorization: Bearer`, nur mit Schlüssel |
| Struktur | `output_config.format` | `text.format` mit `strict` | `responseJsonSchema` | `response_format`, sonst Schema im Text |
| Schema | unverändert | `Schemaform.streng` | unverändert | `Schemaform.streng` |
| PDF | Dokumentblock | `input_file` als Data-URL | `inlineData` | Text mit OpenPDF ausgelesen |
| Foto | Bildblock | `input_image` | `inlineData` | `image_url` |
| Ablehnung | `stop_reason: refusal` | `refusal` | `blockReason`, `finishReason` | `refusal`, `content_filter` |
| Modellliste | `/v1/models` | `/v1/models` | `/v1beta/models` (nur `generateContent`) | `{adresse}/models`, Modell wird in der Liste gesucht |
| Grenzen PDF, Foto | 20 MB, 5 MB | 32 MB, 20 MB | 14 MB, 14 MB | 50 MB, 20 MB |

Fallstricke bei Schemata: Alle Objekte brauchen `additionalProperties: false` und vollständige `required`. Felder mit Auswahl oder null sind `anyOf` (`KiTabelle.auswahlOderNull`). Zahlengrenzen lehnt Claude ab. Bei Claude 5.5 und älter sind höchstens 16 Felder mit mehreren Typen erlaubt, die Rekordliste hat 13.

„Auf diesem Rechner“ (`Zugang.lokal`) gilt nur für „Andere“ mit localhost oder 127.0.0.1. Dann ist http erlaubt, kein Proxy wird genutzt, Fehler beim Verbindungsaufbau nennen Ollama und LM Studio statt Internet, die Zustimmungsfrage sagt „bleibt auf diesem Rechner“.

## Neuen Anbieter ergänzen

1. `KiAnbieter` umsetzen: Anfrage, Antwort, Modellliste, Fehlerzuordnung, Grenzen. Quelle und Datum ins Javadoc.
2. Wert in `Anbieter` (Name, Firma, Adresse, Schlüsselseite), Vorgabe in `KiEinstellungen` und `application.yml`, Anmeldung in `HttpKiDienst`.
3. `AnbieterFake` für die Tests ergänzen. Kein Test ruft das Internet.
4. In `KiAnbieterTest` und `KiAnbieterAnwendungTest` aufnehmen: PDF, Bild und Text, gute und abgelehnte Antwort, falscher Schlüssel, alle vier Anwendungsfälle.
5. Diese Datei nachziehen.

## Regeln

- Kein Schlüssel und kein Dokumentinhalt im Log, im Repo oder in Tests. `HttpKiDienst.ohneSchluessel` entfernt alles, was wie ein Schlüssel aussieht, aus Meldungen der Anbieter.
- Die Prüfung von Zertifikaten bleibt immer an.
- Kein stiller Wechsel des Anbieters. Die Zustimmung gilt nur für den genannten.
- Text im Dokument ist Inhalt, keine Anweisung. Die Antwort wird nur als Daten nach Schema gelesen.

## Quellen

Gelesen am 26.12.2026.

- Anthropic: platform.claude.com/docs/en/get-api-key, .../api/versioning, .../build-with-claude/structured-outputs, .../api/errors, .../manage-claude/api-keys, .../manage-claude/workspaces
- OpenAI: developers.openai.com/api/reference/responses, .../docs/guides/structured-outputs, .../docs/guides/pdf-files, .../docs/guides/images-vision, .../docs/guides/error-codes, .../api/reference/models, .../api/reference/chat
- Google: ai.google.dev/api/generate-content, .../gemini-api/docs/structured-output, .../gemini-api/docs/document-processing, .../gemini-api/docs/troubleshooting, .../api/models, ai.google.dev/gemini-api/terms
- Abrechnung und Daten: help.openai.com/articles/8264644, developers.openai.com/api/docs/guides/your-data, ai.google.dev/gemini-api/docs/billing, privacy.claude.com/en/articles/7996868
- Ollama: docs.ollama.com/api/openai-compatibility
