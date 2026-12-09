package no.nav.tiltakspenger.meldekort.bruker

import io.github.oshai.kotlinlogging.KotlinLogging
import no.nav.tiltakspenger.libs.common.personopplysning.Fnr
import no.nav.tiltakspenger.meldekort.arena.ArenaMeldekortStatusService
import no.nav.tiltakspenger.meldekort.meldekort.HentMeldekortService
import no.nav.tiltakspenger.meldekort.person.BrukerNavn
import no.nav.tiltakspenger.meldekort.person.PersonClient
import no.nav.tiltakspenger.meldekort.sak.SakRepo

class BrukerService(
    private val hentMeldekortService: HentMeldekortService,
    private val brukerSakRepo: BrukerSakRepo,
    private val sakRepo: SakRepo,
    private val personClient: PersonClient,
    private val arenaMeldekortStatusService: ArenaMeldekortStatusService,
) {
    private val log = KotlinLogging.logger {}

    suspend fun hentBruker(fnr: Fnr): Bruker {
        val sak = brukerSakRepo.hentForBruker(fnr)

        return if (sak != null) {
            hentBrukerMedSak(sak)
        } else {
            hentBrukerUtenSak(fnr)
        }
    }

    private suspend fun hentBrukerMedSak(sak: SakForBruker): Bruker.MedSak {
        val nesteMeldekort = hentMeldekortService.hentNesteMeldekortForUtfylling(sak.fnr)
        val sisteMeldekort = hentMeldekortService.hentSisteUtfylteMeldekort(sak.fnr)

        return Bruker.MedSak(
            sak = sak,
            nesteMeldekort = nesteMeldekort,
            sisteMeldekort = sisteMeldekort,
            harSoknadUnderBehandling = sak.harSoknadUnderBehandling,
            kanSendeInnHelgForMeldekort = sak.kanSendeInnHelgForMeldekort,
            navn = sak.navn ?: hentOgLagreNavn(sak),
        )
    }

    /**
     * Navnet hentes kun for brukere med sak, og kun til det er lagret på saken.
     * Feil stopper ikke visningen, siden forsiden fungerer uten navn, og et nytt forsøk gjøres neste gang bruker henter seg selv.
     */
    private suspend fun hentOgLagreNavn(sak: SakForBruker): BrukerNavn? {
        return personClient.hentNavn(sak.fnr).fold(
            ifLeft = {
                log.warn { "Kunne ikke hente navn til bruker. Fortsetter uten navn. SakId: ${sak.id}" }
                null
            },
            ifRight = { navn ->
                sakRepo.oppdaterNavn(sak.id, navn)
                log.info { "Hentet og lagret navn til bruker. SakId: ${sak.id}" }
                navn
            },
        )
    }

    private suspend fun hentBrukerUtenSak(fnr: Fnr): Bruker.UtenSak {
        val arenaMeldekortStatus = arenaMeldekortStatusService.hentArenaMeldekortStatus(fnr)

        return Bruker.UtenSak(
            fnr = fnr,
            arenaMeldekortStatus = arenaMeldekortStatus,
        )
    }
}
