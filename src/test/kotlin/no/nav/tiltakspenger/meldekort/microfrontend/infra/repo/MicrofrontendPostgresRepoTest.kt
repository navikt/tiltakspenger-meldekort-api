package no.nav.tiltakspenger.meldekort.microfrontend.infra.repo

import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import no.nav.tiltakspenger.TestApplicationContextMedPostgres
import no.nav.tiltakspenger.libs.common.SakId
import no.nav.tiltakspenger.libs.common.getOrFail
import no.nav.tiltakspenger.libs.dato.april
import no.nav.tiltakspenger.meldekort.infra.routes.withTestApplicationContextAndPostgres
import no.nav.tiltakspenger.meldekort.microfrontend.MicrofrontendSak
import no.nav.tiltakspenger.meldekort.microfrontend.flaggSomEtterMigrering
import no.nav.tiltakspenger.meldekort.microfrontend.hentMicrofrontendTilstand
import no.nav.tiltakspenger.meldekort.mottak.infra.routes.mottaSakRequest
import no.nav.tiltakspenger.objectmothers.ObjectMother
import no.nav.tiltakspenger.objectmothers.ObjectMother.meldeperiodeDto
import org.junit.jupiter.api.Test

/**
 * Fokuserte "happy case"-tester for [MicrofrontendPostgresRepo] – én per spørring/funksjon.
 *
 * Full dekning av kriteriet (gir rett, siste versjon, ingen oppgave igjen) ligger i [no.nav.tiltakspenger.meldekort.microfrontend.MicrofrontendEndToEndTest].
 *
 * All seeding går via [mottaSakRequest] (ytterste nivå), ikke direkte mot basen.
 */
class MicrofrontendPostgresRepoTest {

    @Test
    fun `oppdaterStatusForMicrofrontend setter aktiv og inaktiv status`() {
        withTestApplicationContextAndPostgres { tac ->
            val sak = mottaSakRequest(tac = tac, runJobs = false)

            tac.microfrontendRepo.oppdaterStatusForMicrofrontend(sak.id, aktiv = true).getOrFail()
            tac.hentMicrofrontendTilstand(sak.id).status shouldBe MicrofrontendStatusDb.AKTIV
            tac.hentFlaggetSak(sak.id).aktiv shouldBe true

            tac.microfrontendRepo.oppdaterStatusForMicrofrontend(sak.id, aktiv = false).getOrFail()
            tac.hentMicrofrontendTilstand(sak.id).status shouldBe MicrofrontendStatusDb.INAKTIV
            tac.hentFlaggetSak(sak.id).aktiv shouldBe false
        }
    }

    @Test
    fun `hentSakerSomSkalVurdereMicrofrontend returnerer flagget sak med status og flaggetidspunkt`() {
        withTestApplicationContextAndPostgres { tac ->
            val sak = mottaSakRequest(tac = tac, runJobs = false)
            val tilstand = tac.hentMicrofrontendTilstand(sak.id)

            tilstand.skalVurderes shouldBe true
            tilstand.sistFlaggetTidspunkt shouldNotBe null
            tac.hentFlaggetSak(sak.id) shouldBe MicrofrontendSak(
                sakId = sak.id,
                fnr = sak.fnr,
                aktiv = null,
                sistFlaggetTidspunkt = tilstand.sistFlaggetTidspunkt,
            )
        }
    }

    @Test
    fun `markerMicrofrontendVurdert fjerner ikke flagget dersom saken er flagget på nytt`() {
        withTestApplicationContextAndPostgres { tac ->
            val sak = mottaSakRequest(tac = tac, runJobs = false)
            val lestTidspunkt = tac.hentMicrofrontendTilstand(sak.id).sistFlaggetTidspunkt

            tac.microfrontendRepo.flaggForMicrofrontendvurdering(sak.id)
            tac.microfrontendRepo.markerMicrofrontendVurdert(sak.id, lestTidspunkt).getOrFail()

            val etterFørsteMarkering = tac.hentMicrofrontendTilstand(sak.id)
            etterFørsteMarkering.skalVurderes shouldBe true
            etterFørsteMarkering.sistFlaggetTidspunkt shouldNotBe lestTidspunkt

            tac.microfrontendRepo.markerMicrofrontendVurdert(sak.id, etterFørsteMarkering.sistFlaggetTidspunkt).getOrFail()

            tac.hentMicrofrontendTilstand(sak.id).skalVurderes shouldBe false
            tac.microfrontendRepo.hentSakerSomSkalVurdereMicrofrontend(limit = Int.MAX_VALUE).getOrFail().map { it.sakId } shouldNotContain sak.id
        }
    }

    @Test
    fun `markerMicrofrontendVurdert fjerner flagget fra migreringen, som mangler tidspunkt`() {
        withTestApplicationContextAndPostgres { tac ->
            val sak = mottaSakRequest(tac = tac, runJobs = false)
            tac.flaggSomEtterMigrering(sak.id)
            tac.hentFlaggetSak(sak.id).sistFlaggetTidspunkt shouldBe null

            tac.microfrontendRepo.markerMicrofrontendVurdert(sak.id, null).getOrFail()

            tac.hentMicrofrontendTilstand(sak.id).skalVurderes shouldBe false
        }
    }

    @Test
    fun `harKjedeSomManglerInnsending er sann for sak med meldeperiode som gir rett`() {
        withTestApplicationContextAndPostgres { tac ->
            val sak = mottaSakRequest(
                tac = tac,
                meldeperioder = listOf(
                    meldeperiodeDto(periode = ObjectMother.periode(tilSisteSøndagEtter = 13.april(2025)), opprettet = 15.april(2025).atTime(10, 0)),
                ),
                runJobs = false,
            )

            tac.microfrontendRepo.harKjedeSomManglerInnsending(sak.id).getOrFail() shouldBe true
        }
    }

    private fun TestApplicationContextMedPostgres.hentFlaggetSak(sakId: SakId): MicrofrontendSak =
        microfrontendRepo.hentSakerSomSkalVurdereMicrofrontend(limit = Int.MAX_VALUE).getOrFail().single { it.sakId == sakId }
}
