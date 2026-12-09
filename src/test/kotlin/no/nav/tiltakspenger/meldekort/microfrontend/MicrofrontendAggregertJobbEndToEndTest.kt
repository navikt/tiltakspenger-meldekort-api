package no.nav.tiltakspenger.meldekort.microfrontend

import arrow.core.Either
import arrow.core.left
import io.github.oshai.kotlinlogging.Level
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import io.ktor.server.testing.ApplicationTestBuilder
import no.nav.tiltakspenger.Loggfanger
import no.nav.tiltakspenger.TestApplicationContextMedPostgres
import no.nav.tiltakspenger.db.IsolatedDatabaseTest
import no.nav.tiltakspenger.fakes.clients.TmsMikrofrontendClientFake
import no.nav.tiltakspenger.fakes.clients.TmsMikrofrontendClientFake.MicrofrontendBruker
import no.nav.tiltakspenger.libs.common.SakId
import no.nav.tiltakspenger.libs.common.getOrFail
import no.nav.tiltakspenger.libs.common.personopplysning.Fnr
import no.nav.tiltakspenger.libs.dato.april
import no.nav.tiltakspenger.libs.periode.Periode
import no.nav.tiltakspenger.libs.persistering.domene.SessionContext
import no.nav.tiltakspenger.meldekort.infra.routes.withTestApplicationContextAndPostgres
import no.nav.tiltakspenger.meldekort.meldekort.infra.routes.sendInnNesteMeldekort
import no.nav.tiltakspenger.meldekort.microfrontend.infra.repo.MicrofrontendStatusDb
import no.nav.tiltakspenger.meldekort.mottak.infra.routes.mottaSakRequest
import no.nav.tiltakspenger.meldekort.sak.Sak
import no.nav.tiltakspenger.objectmothers.ObjectMother
import no.nav.tiltakspenger.objectmothers.ObjectMother.meldeperiodeDto
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * EndToEnd-tester for [VurderMicrofrontendJobb.vurderMicrofrontendForFlaggedeSaker] og feilhåndteringen dens.
 *
 * Disse kjører isolert ([withTestApplicationContextAndPostgres] med `runIsolated = true`) fordi jobben vurderer alle flaggede saker i basen samtidig.
 *
 * Utfallet sjekkes mot [MicrofrontendJobbResultat], recording-faken og lagret tilstand.
 * Per-sak-oppførsel (én bruker) og flaggingen testes uten isolasjon i [MicrofrontendEndToEndTest].
 * All seeding går via [mottaSakRequest] (ytterste nivå, slik som i prod).
 */
class MicrofrontendAggregertJobbEndToEndTest {

    private val periode: Periode = ObjectMother.periode(tilSisteSøndagEtter = 13.april(2025))
    private val opprettet: LocalDateTime = 15.april(2025).atTime(10, 0)

    @Test
    @IsolatedDatabaseTest
    fun `aktiverer og inaktiverer flaggede saker og fjerner flagget`() {
        // Aggregert spørring på tvers av saker.
        withTestApplicationContextAndPostgres(runIsolated = true) { tac ->
            val medRett = mottaSak(tac)
            val utenRett = mottaSakUtenRett(tac)

            val resultat = tac.vurderMicrofrontendJobb.vurderMicrofrontendForFlaggedeSaker()

            resultat.vellykkede shouldContainExactlyInAnyOrder listOf(medRett.id, utenRett.id)
            resultat.feilede shouldBe emptyList()
            tac.tmsMikrofrontendClient.aktiverte() shouldBe listOf(MicrofrontendBruker(medRett.fnr, medRett.id))
            tac.tmsMikrofrontendClient.inaktiverte() shouldBe listOf(MicrofrontendBruker(utenRett.fnr, utenRett.id))
            tac.hentMicrofrontendTilstand(medRett.id).status shouldBe MicrofrontendStatusDb.AKTIV
            tac.hentMicrofrontendTilstand(utenRett.id).status shouldBe MicrofrontendStatusDb.INAKTIV
            tac.microfrontendRepo.hentSakerSomSkalVurdereMicrofrontend().getOrFail() shouldBe emptyList()
        }
    }

    @Test
    @IsolatedDatabaseTest
    fun `melder ikke til Min side når status allerede stemmer`() {
        // Aggregert spørring på tvers av saker.
        withTestApplicationContextAndPostgres(runIsolated = true) { tac ->
            val medRett = mottaSak(tac)
            val utenRett = mottaSakUtenRett(tac)
            tac.vurderMicrofrontendJobb.vurderMicrofrontendForFlaggedeSaker()
            tac.microfrontendRepo.flaggForMicrofrontendvurdering(medRett.id)
            tac.microfrontendRepo.flaggForMicrofrontendvurdering(utenRett.id)

            val resultat = tac.vurderMicrofrontendJobb.vurderMicrofrontendForFlaggedeSaker()

            resultat.vellykkede shouldContainExactlyInAnyOrder listOf(medRett.id, utenRett.id)
            tac.tmsMikrofrontendClient.aktiverte().size shouldBe 1
            tac.tmsMikrofrontendClient.inaktiverte().size shouldBe 1
            tac.microfrontendRepo.hentSakerSomSkalVurdereMicrofrontend().getOrFail() shouldBe emptyList()
        }
    }

    @Test
    @IsolatedDatabaseTest
    fun `inaktiverer kortet ved neste kjøring etter at bruker har sendt inn`() {
        // Aggregert spørring på tvers av saker.
        withTestApplicationContextAndPostgres(runIsolated = true) { tac ->
            val sak = mottaSak(tac)
            tac.vurderMicrofrontendJobb.vurderMicrofrontendForFlaggedeSaker()

            sendInnNesteMeldekort(tac = tac, fnr = sak.fnr.verdi, runJobs = false)
            val resultat = tac.vurderMicrofrontendJobb.vurderMicrofrontendForFlaggedeSaker()

            resultat.vellykkede shouldBe listOf(sak.id)
            tac.tmsMikrofrontendClient.inaktiverte() shouldBe listOf(MicrofrontendBruker(sak.fnr, sak.id))
            tac.hentMicrofrontendTilstand(sak.id).status shouldBe MicrofrontendStatusDb.INAKTIV
        }
    }

    @Test
    @IsolatedDatabaseTest
    fun `beholder flagget for saker der meldingen til Min side feiler`() {
        // Aggregert spørring på tvers av saker.
        withTestApplicationContextAndPostgres(runIsolated = true) { tac ->
            val vellykket = mottaSak(tac)
            val feilet = mottaSak(tac)
            tac.flaggSomEtterMigrering(feilet.id)
            tac.tmsMikrofrontendClient.kastFeilFor(feilet.id)

            val resultat = tac.vurderMicrofrontendJobb.vurderMicrofrontendForFlaggedeSaker()

            resultat.vellykkede shouldBe listOf(vellykket.id)
            resultat.feilede shouldBe listOf(feilet.id)
            tac.hentMicrofrontendTilstand(feilet.id).let {
                it.status shouldBe MicrofrontendStatusDb.UBEHANDLET
                it.skalVurderes shouldBe true
                // Uten tidspunkt stod saken først i køen; det nye tidspunktet flytter den bakerst.
                it.sistFlaggetTidspunkt shouldNotBe null
            }
            tac.vurderMicrofrontendLoggfanger.linjerPå(Level.ERROR).single().melding shouldContain "Prøver igjen ved en senere jobbkjøring."
        }
    }

    @Test
    @IsolatedDatabaseTest
    fun `henter saken som har vært flagget lengst først og respekterer limit`() {
        // Aggregert spørring på tvers av saker.
        withTestApplicationContextAndPostgres(runIsolated = true) { tac ->
            val først = mottaSak(tac)
            val sist = mottaSak(tac)
            tac.microfrontendRepo.flaggForMicrofrontendvurdering(først.id)

            tac.microfrontendRepo.hentSakerSomSkalVurdereMicrofrontend(limit = 1).getOrFail().map { it.sakId } shouldBe listOf(sist.id)

            // Saker flagget av migreringen har ikke noe tidspunkt, og kommer før alle andre.
            tac.flaggSomEtterMigrering(først.id)
            tac.microfrontendRepo.hentSakerSomSkalVurdereMicrofrontend(limit = 1).getOrFail().map { it.sakId } shouldBe listOf(først.id)
        }
    }

    @Test
    fun `gir henteFeil-resultat dersom henting av saker feiler`() {
        val loggfanger = Loggfanger(VurderMicrofrontendJobb::class.java.name)
        val jobb = VurderMicrofrontendJobb(FeilendeMicrofrontendRepo, TmsMikrofrontendClientFake(), loggfanger)

        jobb.vurderMicrofrontendForFlaggedeSaker() shouldBe MicrofrontendJobbResultat.henteFeil

        // Jobben svelger feilen med vilje, så logglinja er det eneste som skiller «håndtert» fra «forsvant».
        loggfanger.linjerPå(Level.ERROR).single().also {
            it.melding shouldContain "Prøver igjen ved neste jobbkjøring."
            it.årsakskjede() shouldContain "simulert databasefeil"
        }
    }

    private suspend fun ApplicationTestBuilder.mottaSak(
        tac: TestApplicationContextMedPostgres,
        girRett: Map<LocalDate, Boolean> = periode.tilDager().associateWith { it.dayOfWeek < DayOfWeek.SATURDAY },
    ): Sak = mottaSakRequest(
        tac = tac,
        meldeperioder = listOf(meldeperiodeDto(periode = periode, opprettet = opprettet, girRett = girRett)),
        runJobs = false,
    )

    /** En sak uten en åpen oppgave: siste versjon gir ikke rett på noen dag (opphør/ingen rett). */
    private suspend fun ApplicationTestBuilder.mottaSakUtenRett(tac: TestApplicationContextMedPostgres): Sak =
        mottaSak(tac, girRett = periode.tilDager().associateWith { false })

    /** Repo som returnerer [MicrofrontendFeil.DatabaseFeil] ved henting, for å teste at jobben håndterer feil uten å kaste. */
    private object FeilendeMicrofrontendRepo : MicrofrontendRepo {
        override fun oppdaterStatusForMicrofrontend(sakId: SakId, aktiv: Boolean, sessionContext: SessionContext?) =
            error("skal ikke kalles")

        override fun flaggForMicrofrontendvurdering(sakId: SakId, sessionContext: SessionContext?) =
            error("skal ikke kalles")

        override fun hentSakerSomSkalVurdereMicrofrontend(limit: Int, sessionContext: SessionContext?): Either<MicrofrontendFeil, List<MicrofrontendSak>> =
            MicrofrontendFeil.DatabaseFeil(RuntimeException("simulert databasefeil")).left()

        override fun harKjedeSomManglerInnsending(sakId: SakId, sessionContext: SessionContext?) =
            error("skal ikke kalles")

        override fun markerMicrofrontendVurdert(sakId: SakId, sistFlaggetTidspunktVedLesing: Instant?, sessionContext: SessionContext?) =
            error("skal ikke kalles")

        override fun hentMeldekortInfo(fnr: Fnr, sessionContext: SessionContext?) =
            error("skal ikke kalles")
    }
}
