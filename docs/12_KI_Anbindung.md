# KI-Anbindung in Apollon Neu

Stand 26.12.2026. Heute geht nur Claude. ChatGPT, Gemini, eigene Adressen und der Verbindungstest sind mit **geplant** gekennzeichnet und kommen mit Phase L (`11_Phase_L_Scheiben_Finale_Ausschreibung_KI.md`).

# Teil 1: Für Anwender

## Wofür ist die KI da?

Sie liest Dokumente und schlägt Werte vor. Gespeichert wird erst nach deiner Bestätigung.

| Dokument | Wo in Apollon | Personen im Dokument? |
|---|---|---|
| Ausschreibung eines Turniers | Turnier anlegen, Schritt 1 | möglich |
| Meldung eines Vereins | Teilnehmer, Import | ja |
| Limitliste | Abschluss, Limitzahlen | nein |
| Rekordliste | Startseite, Rekorde | ja |

Apollon läuft vollständig ohne KI. Wertung, Stechen und Finale nutzen sie nie.

## Was brauche ich?

1. Internet an dem Laptop, auf dem Apollon läuft.
2. Einen **API-Schlüssel** des Anbieters.
3. Guthaben oder eine Zahlungsart beim Anbieter.

**Ein Abo reicht nicht automatisch.** Claude Pro oder ChatGPT Plus und die API werden getrennt abgerechnet. Einzelne Abos von Claude enthalten ein monatliches API-Guthaben. Einen API-Schlüssel brauchst du trotzdem.

| Anbieter | Schlüssel erstellen unter | Stand in Apollon |
|---|---|---|
| Claude (Anthropic) | platform.claude.com | vorhanden |
| ChatGPT (OpenAI) | platform.openai.com | geplant |
| Gemini (Google) | aistudio.google.com | geplant |
| Andere mit eigener Adresse, auch auf dem eigenen Rechner | beim jeweiligen Anbieter | geplant |

## Einrichten

1. Beim Anbieter anmelden, Zahlungsart oder Guthaben hinterlegen und am besten ein Ausgabenlimit setzen.
2. Einen neuen Schlüssel nur für Apollon erstellen und kopieren. Er wird meist nur einmal angezeigt.
3. In Apollon auf der Startseite „Einstellungen“ öffnen.
4. Anbieter wählen (geplant), Schlüssel einfügen, Modell lassen wie vorgeschlagen.
5. „Speichern und prüfen“ drücken. Erscheint „Die KI ist bereit“, ist der Schlüssel gültig.
6. Mit einer Limitliste ausprobieren. Sie enthält keine Namen.

Den Schlüssel nie per E-Mail oder im Chat weitergeben. Ist er bekannt geworden, beim Anbieter löschen und einen neuen erstellen.

## Wenn es nicht geht

**Schnelltest ohne Schlüssel.** PowerShell öffnen und eingeben:

```
curl.exe -i https://api.anthropic.com/v1/models
```

| Ergebnis | Bedeutung |
|---|---|
| `401` | Das Netz ist in Ordnung. Es liegt am Schlüssel, am Guthaben, am Modell oder an Apollon |
| `Could not resolve host` | Kein Internet oder Namensauflösung gestört. Das WLAN der Fritzbox am Turnier hat oft kein Internet |
| Fehler mit Zertifikat | Virenscanner oder Firmennetz bricht die Verschlüsselung auf |
| Zeitüberschreitung oder `407` | Proxy nötig. Name und Port in den Einstellungen eintragen |

Geht der Test mit `401`, Apollon zeigt aber „Braucht Internet“, liegt es vermutlich am Zertifikat. Windows kennt es, Java nicht. Das behebt L4.

| Meldung in Apollon | Was tun |
|---|---|
| Für die KI fehlt der Schlüssel | Schlüssel eintragen |
| Die KI nimmt den Schlüssel nicht an | Schlüssel neu kopieren, ohne Leerzeichen. Es muss ein API-Schlüssel sein |
| Das Modell kennt die KI nicht | Anderes Modell wählen |
| Braucht Internet | Schnelltest oben machen |
| Die KI kann dieses Dokument nicht lesen | Kann heute auch am Ausgabenlimit liegen. Beim Anbieter nachsehen |
| Die KI hat nicht geantwortet | Kann heute auch fehlendes Guthaben sein. Beim Anbieter nachsehen, sonst später noch einmal |
| Die KI ist gerade überlastet | Etwas warten |

Nach einer Änderung bis zu einer Minute warten. Apollon merkt sich den Status so lange.

## Datenschutz

- Meldungen enthalten Namen, Geburtsdaten und Passnummern, auch von Kindern. Mit der KI gehen sie an einen Anbieter außerhalb des Vereins. Apollon fragt deshalb jedes Mal.
- Vor dem ersten Einsatz mit echten Meldungen mit dem Verein oder Verband klären, ob das erlaubt ist und ob ein Vertrag zur Auftragsverarbeitung nötig ist. Diese Beschreibung ersetzt keine Rechtsberatung.
- Bei Gemini keinen kostenlosen Zugang für Personendaten nehmen. Die Bedingungen von Google raten davon ab, dort persönliche Daten einzugeben.
- Am wenigsten heikel sind Limitlisten.
- Mit einem Modell auf dem eigenen Rechner (geplant) verlässt nichts den Laptop. Es braucht aber einen starken Rechner und liest oft schlechter.
- Der Schlüssel liegt unverschlüsselt in der Datenbank auf dem Laptop. Er steckt damit auch in der Vollsicherung. Die Sicherungsdatei deshalb nicht weitergeben.

---

# Teil 2: Für Entwickler

## Ablauf

```
Angular (Datei oder Text, Zustimmung)
   │  /api/ki/... oder /api/turnier/{id}/ki/...   nur vom Laptop
KiLesen        Anweisung und Schema je Anwendungsfall
   │
KiDienst       lies(Dokument, Zielschema), status()
   │
Anbieter       heute ClaudeKiDienst, geplant je Anbieter eine Umsetzung von KiAnbieter
   │  HTTPS über java.net.http.HttpClient, Proxy aus den Einstellungen
Schemapruefung und Fachregeln
   │
Vorschau in der Oberfläche, Speichern erst nach Bestätigung
```

## Endpunkte

| Endpunkt | Zweck |
|---|---|
| `GET /api/ki/status` | eingerichtet, erreichbar, Modell, Hinweis. Gilt 60 Sekunden |
| `GET` und `PUT /api/ki/einstellung` | Einstellungen. Der Schlüssel wird nie ausgeliefert |
| `POST /api/ki/ausschreibung` | Vorbelegung für W1, nur mit `zustimmung=true` |
| `POST /api/ki/rekorde` | Rekordliste, nur mit `zustimmung=true` |
| `POST /api/turnier/{id}/ki/meldung` | Vereinsmeldung, nur mit `zustimmung=true` |
| `POST /api/turnier/{id}/ki/limitzahlen` | Limitliste, ohne Zustimmung |

## Einstellungen

| Ort | Inhalt |
|---|---|
| Tabelle `ki_einstellung` (V37) | Schlüssel, Modell, Proxy |
| `apollon.ki.adresse` | Adresse der API, Standard `https://api.anthropic.com` |
| `apollon.ki.zeitlimit` | Standard 180 Sekunden |
| Grenzen in `Dokument` | PDF 20 MB, Bild 5 MB, Text 400.000 Zeichen |

## Anbieter im Vergleich

| | Claude | OpenAI (geplant) | Gemini (geplant) | OpenAI-kompatibel (geplant) |
|---|---|---|---|---|
| Aufruf | `/v1/messages` | `/v1/responses` | `/v1beta/models/{modell}:generateContent` | `{adresse}/chat/completions` |
| Anmeldung | `x-api-key`, `anthropic-version` | `Authorization: Bearer` | `x-goog-api-key` | `Authorization: Bearer` |
| Struktur | `output_config.format` | `text.format` | JSON-Schema in der Konfiguration | `response_format`, wenn unterstützt |
| PDF | Dokumentblock | `input_file` | `inline_data` | vorher Text auslesen |
| Modellliste | `/v1/models` | `/v1/models` | `/v1beta/models` | `{adresse}/models` |

Fallstricke bei Schemata: Alle Objekte brauchen `additionalProperties: false` und vollständige `required`. Zahlengrenzen lehnt Claude ab. Bei Claude 5.5 und älter sind höchstens 16 Felder mit mehreren Typen erlaubt, die Rekordliste hat 13.

## Neuen Anbieter ergänzen (nach L5)

1. `KiAnbieter` umsetzen: Anfrage, Antwort, Modellliste, Fehlerzuordnung.
2. Anbieter in Auswahl und Einstellungen aufnehmen, Name für die Zustimmungsfrage setzen.
3. Nachgebaute API für die Tests ergänzen. Kein Test ruft das Internet.
4. Alle vier Anwendungsfälle mit PDF, Bild und Text prüfen.
5. Diese Datei nachziehen.

## Regeln

- Kein Schlüssel und kein Dokumentinhalt im Log, im Repo oder in Tests.
- Die Prüfung von Zertifikaten bleibt immer an.
- Kein stiller Wechsel des Anbieters.
- Text im Dokument ist Inhalt, keine Anweisung. Die Antwort wird nur als Daten nach Schema gelesen.

## Quellen

- Anthropic: platform.claude.com/docs/en/api/versioning, .../build-with-claude/structured-outputs, .../api/errors
- OpenAI: developers.openai.com/api/docs/guides/file-inputs, .../structured-outputs
- Google: ai.google.dev/gemini-api/docs/generate-content/document-processing, .../structured-output, ai.google.dev/gemini-api/terms
