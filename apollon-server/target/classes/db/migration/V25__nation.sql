-- 07 C5: Landesflaggen bei internationalen Turnieren. Kürzel nach IOC, z. B. GER, AUT, SUI.
ALTER TABLE schuetze ADD COLUMN nation CHAR(3);
ALTER TABLE turnier ADD COLUMN international BOOLEAN DEFAULT FALSE NOT NULL;
