package no.nav.tiltakspenger.meldekort.bruker

import no.nav.tiltakspenger.libs.common.personopplysning.Fnr
import no.nav.tiltakspenger.meldekort.arena.ArenaMeldekortStatus
import no.nav.tiltakspenger.meldekort.meldekort.BrukersMeldekort
import no.nav.tiltakspenger.meldekort.person.BrukerNavn

sealed interface Bruker {
    /**
     * @property navn Null dersom navnet ikke er lagret på saken og ikke kunne hentes fra PDL.
     */
    data class MedSak(
        val sak: SakForBruker,
        val nesteMeldekort: BrukersMeldekort?,
        val sisteMeldekort: BrukersMeldekort?,
        val harSoknadUnderBehandling: Boolean,
        val kanSendeInnHelgForMeldekort: Boolean,
        val navn: BrukerNavn?,
    ) : Bruker

    data class UtenSak(
        val fnr: Fnr,
        val arenaMeldekortStatus: ArenaMeldekortStatus,
    ) : Bruker
}
