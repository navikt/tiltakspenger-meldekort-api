-- Hvilken utfyllingsflyt i meldekort-frontend bruker fylte ut meldekortet i (V1 eller V2).
-- Brukes for å velge riktig versjon av brevet ved journalføring.
-- Null for meldekort som ikke er sendt inn, og for meldekort sendt inn før kolonnen fantes (som alle er fylt ut i gammel flyt).
ALTER TABLE meldekort_bruker
    ADD COLUMN utfyllingsflyt TEXT NULL;
