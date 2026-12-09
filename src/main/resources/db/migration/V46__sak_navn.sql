-- Brukerens navn fra PDL, slik at forsiden i meldekortet kan hilse på bruker med navn.
-- Navnet hentes og lagres første gang bruker åpner meldekortet etter at saken er opprettet, og oppdateres foreløpig ikke.
-- Kolonnene er null til navnet er hentet.
ALTER TABLE sak
    ADD COLUMN fornavn    VARCHAR NULL,
    ADD COLUMN mellomnavn VARCHAR NULL,
    ADD COLUMN etternavn  VARCHAR NULL,
    ADD CONSTRAINT sak_fornavn_og_etternavn_settes_sammen CHECK ((fornavn IS NULL) = (etternavn IS NULL));
