-- Microfrontend-jobbene skannet tidligere alle saker hvert 10. sekund for å finne saker der kortet på «Min side» skulle skrus av eller på.
-- Om kortet skal vises endrer seg kun når saken mottar meldeperioder eller meldekortvedtak, eller når bruker sender inn et meldekort.
-- Disse hendelsene flagger nå saken, og jobben vurderer kun flaggede saker (samme mønster som skal_vurdere_varsel).
-- Default true gjør at alle eksisterende saker vurderes én gang etter migreringen, i batcher.
-- microfrontend_sist_flagget_tidspunkt brukes som optimistisk lås, slik at et flagg satt mens jobben vurderer saken ikke fjernes.
ALTER TABLE sak
    ADD COLUMN skal_vurdere_microfrontend BOOLEAN NOT NULL DEFAULT true,
    ADD COLUMN microfrontend_sist_flagget_tidspunkt TIMESTAMPTZ NULL;

-- Køindeks for hentSakerSomSkalVurdereMicrofrontend, som sorterer på flaggetidspunkt NULLS FIRST med id som tiebreaker.
CREATE INDEX idx_sak_skal_vurdere_microfrontend_kø
    ON sak (microfrontend_sist_flagget_tidspunkt NULLS FIRST, id)
    WHERE skal_vurdere_microfrontend = true;
