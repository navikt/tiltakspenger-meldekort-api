package no.nav.tiltakspenger.objectmothers

import no.nav.tiltakspenger.libs.common.SakId
import no.nav.tiltakspenger.libs.common.personopplysning.Fnr
import no.nav.tiltakspenger.libs.common.random
import no.nav.tiltakspenger.libs.meldekort.SakTilMeldekortApiDTO
import no.nav.tiltakspenger.meldekort.arena.ArenaMeldekortStatus
import no.nav.tiltakspenger.meldekort.meldekortvedtak.Meldekortvedtak
import no.nav.tiltakspenger.meldekort.meldeperiode.Meldeperiode
import no.nav.tiltakspenger.meldekort.mottak.MottattSak
import no.nav.tiltakspenger.meldekort.person.BrukerNavn
import no.nav.tiltakspenger.meldekort.sak.Sak

interface SakMother {

    fun navn(
        fornavn: String = "Ola",
        mellomnavn: String? = null,
        etternavn: String = "Nordmann",
    ): BrukerNavn = BrukerNavn(
        fornavn = fornavn,
        mellomnavn = mellomnavn,
        etternavn = etternavn,
    )

    fun sak(
        id: SakId = SakId.random(),
        meldeperioder: List<Meldeperiode> = emptyList(),
        saksnummer: String = Math.random().toString(),
        fnr: Fnr = Fnr.random(),
        arenaMeldekortStatus: ArenaMeldekortStatus = ArenaMeldekortStatus.UKJENT,
        harSoknadUnderBehandling: Boolean = false,
        kanSendeInnHelgForMeldekort: Boolean = false,
    ): Sak {
        return Sak(
            id = id,
            saksnummer = saksnummer,
            fnr = fnr,
            meldeperioder = meldeperioder,
            arenaMeldekortStatus = arenaMeldekortStatus,
            harSoknadUnderBehandling = harSoknadUnderBehandling,
            kanSendeInnHelgForMeldekort = kanSendeInnHelgForMeldekort,
        )
    }

    fun mottattSak(
        id: SakId = SakId.random(),
        meldeperioder: List<Meldeperiode> = emptyList(),
        saksnummer: String = Math.random().toString(),
        fnr: Fnr = Fnr.random(),
        harSoknadUnderBehandling: Boolean = false,
        kanSendeInnHelgForMeldekort: Boolean = false,
        meldekortvedtak: List<Meldekortvedtak> = emptyList(),
    ): MottattSak {
        return MottattSak(
            id = id,
            saksnummer = saksnummer,
            fnr = fnr,
            meldeperioder = meldeperioder,
            harSoknadUnderBehandling = harSoknadUnderBehandling,
            kanSendeInnHelgForMeldekort = kanSendeInnHelgForMeldekort,
            meldekortvedtak = meldekortvedtak,
        )
    }

    fun sakDTO(
        sakId: String = SakId.random().toString(),
        saksnummer: String = Math.random().toString(),
        fnr: String = Fnr.random().verdi,
        meldeperioder: List<SakTilMeldekortApiDTO.MeldeperiodeDTO> = emptyList(),
        meldekortvedtak: List<SakTilMeldekortApiDTO.MeldekortvedtakDTO> = emptyList(),
        harSoknadUnderBehandling: Boolean = false,
        kanSendeInnHelgForMeldekort: Boolean = false,
    ): SakTilMeldekortApiDTO {
        return SakTilMeldekortApiDTO(
            fnr = fnr,
            sakId = sakId,
            saksnummer = saksnummer,
            meldeperioder = meldeperioder,
            harSoknadUnderBehandling = harSoknadUnderBehandling,
            kanSendeInnHelgForMeldekort = kanSendeInnHelgForMeldekort,
            meldekortvedtak = meldekortvedtak,
        )
    }
}
