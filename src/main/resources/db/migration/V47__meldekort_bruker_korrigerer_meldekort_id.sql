-- Referanse til det innsendte meldekortet som ble korrigert.
-- Unik-begrensningen sikrer i databasen at det samme meldekortet ikke kan korrigeres mer enn én gang ved samtidige kall.
-- Null for førstegangsinnsendinger og historiske korrigeringer opprettet før kolonnen fantes.
ALTER TABLE meldekort_bruker
    ADD COLUMN korrigerer_meldekort_id varchar REFERENCES meldekort_bruker (id),
    ADD CONSTRAINT meldekort_bruker_korrigerer_meldekort_id_unique UNIQUE (korrigerer_meldekort_id);
