package no.nav.tiltakspenger.meldekort.mottak

import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import no.nav.tiltakspenger.Loggfanger
import no.nav.tiltakspenger.fakes.SakVarselRepoFake
import no.nav.tiltakspenger.fakes.repos.MeldekortRepoFake
import no.nav.tiltakspenger.fakes.repos.MeldekortvedtakRepoFake
import no.nav.tiltakspenger.fakes.repos.MeldeperiodeRepoFake
import no.nav.tiltakspenger.fakes.repos.MicrofrontendRepoFake
import no.nav.tiltakspenger.fakes.repos.MottakRepoFake
import no.nav.tiltakspenger.fakes.repos.SakRepoFake
import no.nav.tiltakspenger.libs.common.VedtakId
import no.nav.tiltakspenger.libs.common.fixedClock
import no.nav.tiltakspenger.libs.common.nå
import no.nav.tiltakspenger.libs.persistering.domene.TransactionContext
import no.nav.tiltakspenger.libs.persistering.test.common.TestSessionFactory
import no.nav.tiltakspenger.meldekort.meldekort.MeldekortDagStatus
import no.nav.tiltakspenger.meldekort.meldekortvedtak.Meldekortvedtak
import no.nav.tiltakspenger.meldekort.meldekortvedtak.Meldeperiodebehandling
import no.nav.tiltakspenger.meldekort.meldekortvedtak.MeldeperiodebehandlingDag
import no.nav.tiltakspenger.meldekort.meldekortvedtak.Reduksjon
import no.nav.tiltakspenger.meldekort.sak.Sak
import no.nav.tiltakspenger.objectmothers.ObjectMother
import no.nav.tiltakspenger.tilMottattSak
import org.junit.jupiter.api.Test

/**
 * Enhetstester med fakes for de defensive feilgrenene der en write inne i transaksjonen kaster (rethrow → ytre Either.catch → [FeilVedMottakAvSak.LagringFeilet]).
 *
 * Disse to grenene (sak-lagring og meldekortvedtak-lagring kaster) er ikke realistisk reproduserbare mot en ekte base via det naturlige mottaks-flytet, og dekkes derfor med fakes som kaster.
 * Den ene grenen som *er* reproduserbar mot ekte Postgres (databasekonstraint-brudd ved meldeperiode-insert) dekkes som ende-til-ende-test i [no.nav.tiltakspenger.meldekort.mottak.infra.routes.MottakFraSaksbehandlingEndToEndTest].
 *
 * TODO: Når servicen ryddes opp (fjerne de indre defensive catch-ene), kan denne testen fjernes.
 */
class MottakFraSaksbehandlingServiceUnitTest {

    private fun nyService(mottakRepo: MottakRepo): MottakFraSaksbehandlingService {
        val meldeperiodeRepo = MeldeperiodeRepoFake()
        val meldekortvedtakRepo = MeldekortvedtakRepoFake()
        val sakRepo = SakRepoFake(meldeperiodeRepo, meldekortvedtakRepo)
        return MottakFraSaksbehandlingService(
            sakRepo = sakRepo,
            meldeperiodeRepo = meldeperiodeRepo,
            meldekortRepo = MeldekortRepoFake(fixedClock, meldekortvedtakRepo),
            sakVarselRepo = SakVarselRepoFake(sakRepo),
            microfrontendRepo = MicrofrontendRepoFake(),
            mottakRepo = mottakRepo,
            sessionFactory = TestSessionFactory(),
            logger = Loggfanger("MottakFraSaksbehandlingServiceUnitTest"),
        )
    }

    private fun nyMottakRepoFake(): MottakRepoFake {
        val meldeperiodeRepo = MeldeperiodeRepoFake()
        val meldekortvedtakRepo = MeldekortvedtakRepoFake()
        val sakRepo = SakRepoFake(meldeperiodeRepo, meldekortvedtakRepo)
        return MottakRepoFake(sakRepo, meldeperiodeRepo, meldekortvedtakRepo)
    }

    private fun lagMeldekortvedtak(sak: Sak): Meldekortvedtak {
        val periode = sak.meldeperioder.first().periode
        return Meldekortvedtak(
            id = VedtakId.random(),
            sakId = sak.id,
            opprettet = nå(fixedClock),
            erKorrigering = false,
            erAutomatiskBehandlet = true,
            meldeperiodebehandlinger = listOf(
                Meldeperiodebehandling(
                    meldeperiodeId = sak.meldeperioder.first().id,
                    meldeperiodeKjedeId = sak.meldeperioder.first().kjedeId,
                    brukersMeldekortId = null,
                    periode = periode,
                    dager = listOf(
                        MeldeperiodebehandlingDag(
                            dato = periode.fraOgMed,
                            status = MeldekortDagStatus.DELTATT_UTEN_LØNN_I_TILTAKET,
                            reduksjon = Reduksjon.INGEN_REDUKSJON,
                            beløp = 100,
                            beløpBarnetillegg = 0,
                        ),
                    ),
                ),
            ),
        )
    }

    @Test
    fun `returnerer LagringFeilet når sakRepo_lagre kaster`() {
        val mottakRepo = object : MottakRepo by nyMottakRepoFake() {
            override fun lagreSak(sak: MottattSak, transactionContext: TransactionContext) {
                throw RuntimeException("DB feilet")
            }
        }
        val service = nyService(mottakRepo)

        val sak = ObjectMother.sak(meldeperioder = emptyList())

        val resultat = service.lagre(sak.tilMottattSak())

        resultat.isLeft() shouldBe true
        resultat.leftOrNull() shouldBe FeilVedMottakAvSak.LagringFeilet
    }

    @Test
    fun `returnerer LagringFeilet når meldekortvedtakRepo_lagre kaster`() {
        val mottakRepo = object : MottakRepo by nyMottakRepoFake() {
            override fun lagreMeldekortvedtak(meldekortvedtak: Meldekortvedtak, transactionContext: TransactionContext) {
                throw RuntimeException("Vedtak-lagring feilet")
            }
        }
        val service = nyService(mottakRepo)

        val meldeperiode = ObjectMother.meldeperiode(opprettet = nå(fixedClock))
        val sakUtenVedtak = ObjectMother.sak(
            id = meldeperiode.sakId,
            saksnummer = meldeperiode.saksnummer,
            fnr = meldeperiode.fnr,
            meldeperioder = emptyList(),
        )
        val vedtak = lagMeldekortvedtak(ObjectMother.sak(meldeperioder = listOf(meldeperiode)))
        val sak = sakUtenVedtak.copy(meldekortvedtak = listOf(vedtak))

        val resultat = service.lagre(sak.tilMottattSak())

        resultat.leftOrNull().shouldBeInstanceOf<FeilVedMottakAvSak>() shouldBe FeilVedMottakAvSak.LagringFeilet
    }
}
