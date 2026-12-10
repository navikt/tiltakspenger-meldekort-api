package no.nav.tiltakspenger.meldekort.meldekort.korrigering

import arrow.core.left
import io.kotest.matchers.shouldBe
import no.nav.tiltakspenger.lagreSak
import no.nav.tiltakspenger.libs.common.MeldekortId
import no.nav.tiltakspenger.libs.common.nå
import no.nav.tiltakspenger.libs.persistering.domene.TransactionContext
import no.nav.tiltakspenger.meldekort.infra.routes.withTestApplicationContext
import no.nav.tiltakspenger.meldekort.meldekort.BrukersMeldekort
import no.nav.tiltakspenger.meldekort.meldekort.FeilVedKorrigeringAvMeldekort
import no.nav.tiltakspenger.meldekort.meldekort.KorrigerMeldekortCommand
import no.nav.tiltakspenger.meldekort.meldekort.MeldekortDagStatus
import no.nav.tiltakspenger.meldekort.meldekort.MeldekortRepo
import no.nav.tiltakspenger.objectmothers.ObjectMother
import no.nav.tiltakspenger.objectmothers.ObjectMother.tikkendeKlokke1mars2025
import no.nav.tiltakspenger.objectmothers.lagMeldekort
import org.junit.jupiter.api.Test
import java.time.LocalDate

class KorrigerMeldekortServiceTest {
    private val gyldigPeriode = ObjectMother.periode(LocalDate.of(2025, 1, 1))

    @Test
    fun `Korrigering flagger sak for varselvurdering`() {
        withTestApplicationContext(clock = tikkendeKlokke1mars2025()) { tac ->
            val korrigerMeldekortService = tac.korrigerMeldekortService
            val meldeperiode = ObjectMother.meldeperiode(periode = gyldigPeriode, opprettet = nå(tac.clock))
            tac.lagreSak(
                ObjectMother.sak(
                    id = meldeperiode.sakId,
                    saksnummer = meldeperiode.saksnummer,
                    fnr = meldeperiode.fnr,
                    meldeperioder = listOf(meldeperiode),
                ),
            )
            val innsendtMeldekort = tac.lagMeldekort(meldeperiode = meldeperiode, mottatt = nå(tac.clock))

            val korrigerteDager = innsendtMeldekort.dager.mapIndexed { index, dag ->
                if (index == 0) {
                    dag.copy(status = MeldekortDagStatus.FRAVÆR_SYK)
                } else {
                    dag
                }
            }

            korrigerMeldekortService.korriger(
                KorrigerMeldekortCommand(
                    meldekortId = innsendtMeldekort.id,
                    fnr = innsendtMeldekort.fnr,
                    korrigerteDager = korrigerteDager,
                    locale = "nb",
                ),
            )

            tac.sakVarselRepo.hentSakerSomSkalVurdereVarsel().map { it.sakId } shouldBe listOf(meldeperiode.sakId)
        }
    }

    @Test
    fun `Returnerer IkkeSisteMeldekortIKjeden og flagger ikke sak dersom en samtidig korrigering kom i forkjøpet`() {
        withTestApplicationContext(clock = tikkendeKlokke1mars2025()) { tac ->
            val meldeperiode = ObjectMother.meldeperiode(periode = gyldigPeriode, opprettet = nå(tac.clock))
            tac.lagreSak(
                ObjectMother.sak(
                    id = meldeperiode.sakId,
                    saksnummer = meldeperiode.saksnummer,
                    fnr = meldeperiode.fnr,
                    meldeperioder = listOf(meldeperiode),
                ),
            )
            val innsendtMeldekort = tac.lagMeldekort(meldeperiode = meldeperiode, mottatt = nå(tac.clock))

            val racendeMeldekortRepo = object : MeldekortRepo by tac.meldekortRepo {
                override fun lagreKorrigertMeldekort(
                    meldekort: BrukersMeldekort,
                    korrigererMeldekortId: MeldekortId,
                    transactionContext: TransactionContext?,
                ): Int = 0
            }
            val service = KorrigerMeldekortService(
                meldekortRepo = racendeMeldekortRepo,
                meldeperiodeRepo = tac.meldeperiodeRepo,
                brukerSakRepo = tac.brukerSakRepo,
                sakVarselRepo = tac.sakVarselRepo,
                sessionFactory = tac.sessionFactory,
                clock = tac.clock,
            )

            val korrigerteDager = innsendtMeldekort.dager.mapIndexed { index, dag ->
                if (index == 0) dag.copy(status = MeldekortDagStatus.FRAVÆR_SYK) else dag
            }

            val resultat = service.korriger(
                KorrigerMeldekortCommand(
                    meldekortId = innsendtMeldekort.id,
                    fnr = innsendtMeldekort.fnr,
                    korrigerteDager = korrigerteDager,
                    locale = "nb",
                ),
            )

            resultat shouldBe FeilVedKorrigeringAvMeldekort.IkkeSisteMeldekortIKjeden.left()
            tac.sakVarselRepo.hentSakerSomSkalVurdereVarsel() shouldBe emptyList()
        }
    }
}
