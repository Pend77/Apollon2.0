-- 09 K6: Wo steht die Schießleitung an der Scheibenreihe? LINKS (bei Scheibe 1), RECHTS (bei der letzten Scheibe)
-- oder KEINE (nur Halle, nicht sortieren). NULL bei Feld, Wald und 3D und bei älteren Turnieren: nicht sortieren.
ALTER TABLE turnier ADD COLUMN schiessleitung VARCHAR(10);
