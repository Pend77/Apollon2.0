-- Mixed-Teams aus zwei Vereinen (04 Nr. 89): Name und Verein nennen beide, ein Vereinsname darf 150 Zeichen haben.
ALTER TABLE mannschaft ALTER COLUMN name SET DATA TYPE VARCHAR(400);
ALTER TABLE mannschaft ALTER COLUMN fest_verein SET DATA TYPE VARCHAR(400);
-- Der Text einer Auslosung nennt alle beteiligten Teams
ALTER TABLE auslosung ALTER COLUMN ergebnis SET DATA TYPE VARCHAR(8000);
