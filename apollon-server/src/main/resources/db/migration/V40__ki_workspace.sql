-- Workspace für Claude (11 Aufgabe L4 Punkt 7). Schlüssel, die für die ganze Organisation gelten, brauchen bei
-- jeder Anfrage den Header anthropic-workspace-id (platform.claude.com/docs/en/manage-claude/api-keys, Select a
-- workspace, gelesen am 26.12.2026). Leer: Header wird nicht geschickt, wie bisher.
ALTER TABLE ki_einstellung ADD COLUMN workspace VARCHAR(100);
