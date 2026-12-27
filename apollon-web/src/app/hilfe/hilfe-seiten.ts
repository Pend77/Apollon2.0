export type HilfeSeite = { id: string; titel: string; text: string; datei?: string; helfer?: boolean };
export type HilfeGruppe = { titel: string; seiten: HilfeSeite[] };

/** Inhaltsverzeichnis der Hilfe (07 J1). Die Texte liegen als Markdown in public/anleitung. */
export const HILFE: HilfeGruppe[] = [
  { titel: 'Erste Schritte', seiten: [
    { id: 'schnellstart', titel: 'In zehn Minuten zum ersten Turnier', text: 'Der ganze Ablauf auf einer Seite' },
    { id: 'tablets', titel: 'Ergebnisse am Tablet eingeben', text: 'Für die Helfer an der Scheibe', helfer: true },
    { id: 'laptop-ausfall', titel: 'Was tun, wenn der Laptop ausfällt?', text: 'Checkliste zum Ausdrucken, vor dem Turnier bereitlegen' },
    { id: 'fragen', titel: 'Fragen und Antworten', text: 'Tablet findet nichts, Nachmeldungen, falsche Klasse' },
  ] },
  { titel: 'Die acht Stationen', seiten: [
    { id: 'turnier', titel: '1. Turnier anlegen', text: 'Regeln, Tag, Ablauf, Klassen' },
    { id: 'teilnehmer', titel: '2. Teilnehmer', text: 'Eintragen, einlesen, Mannschaften' },
    { id: 'scheibenplan', titel: '3. Scheibenplan', text: 'Auslosen, tauschen, Material' },
    { id: 'drucken', titel: '4. Drucken', text: 'Startliste, Schießzettel, QR-Codes' },
    { id: 'turniertag', titel: '5. Turniertag', text: 'Tablets, Zettel, Aushang, Monitor' },
    { id: 'gleichstaende', titel: '6. Gleichstände', text: 'Stechen, Los, Finalgröße' },
    { id: 'finale', titel: '7. Finale', text: 'Finalbaum, Zettel, Unterschriften' },
    { id: 'abschluss', titel: '8. Abschluss', text: 'Urkunden, Veröffentlichen, Weitermelden' },
  ] },
  { titel: 'Außerdem', seiten: [
    { id: 'liga', titel: 'Liga', text: 'Mannschaften, Wettkampftage, Tabelle' },
    { id: 'stammdaten', titel: 'Schützen, Vereine und alles, was bleibt', text: 'Rekorde, Vorlagen, Logos, Urkunden' },
    { id: 'sicherung', titel: 'Sichern und zurückspielen', text: 'USB-Stick, anderer Laptop' },
    { id: 'regelwerke', titel: 'Regelwerke kurz erklärt', text: 'DSB, World Archery, DBSV, IFAA' },
    { id: 'ki', titel: 'KI einrichten und benutzen', text: 'Freiwillig, liest Dokumente ein', datei: '12_KI_Anbindung.md' },
  ] },
];

export const HILFE_SEITEN: HilfeSeite[] = HILFE.flatMap((g) => g.seiten);
