package no.nav.tiltakspenger.meldekort.bruker

import no.nav.tiltakspenger.libs.common.SakId
import no.nav.tiltakspenger.libs.common.personopplysning.Fnr
import no.nav.tiltakspenger.meldekort.arena.ArenaMeldekortStatus
import no.nav.tiltakspenger.meldekort.person.BrukerNavn

/**
 * Read-modell for sak-data som bruker-pakka trenger.
 *
 * Inneholder bevisst kun feltene som faktisk konsumeres av brukerflyten — vi unngår å dele
 * `Sak` (det fulle aggregatet) for å forhindre antagelser om relaterte data
 * (f.eks. at `meldeperioder = emptyList()` betyr "ingen meldeperioder" vs. "ikke hentet").
 *
 * @property navn Null til navnet er hentet fra PDL og lagret på saken.
 */
data class SakForBruker(
    val id: SakId,
    val fnr: Fnr,
    val arenaMeldekortStatus: ArenaMeldekortStatus,
    val harSoknadUnderBehandling: Boolean,
    val kanSendeInnHelgForMeldekort: Boolean,
    val navn: BrukerNavn?,
)
