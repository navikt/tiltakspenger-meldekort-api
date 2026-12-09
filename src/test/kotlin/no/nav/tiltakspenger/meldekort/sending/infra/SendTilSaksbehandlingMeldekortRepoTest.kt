package no.nav.tiltakspenger.meldekort.sending.infra

import io.kotest.matchers.shouldBe
import no.nav.tiltakspenger.db.IsolatedDatabaseTest
import no.nav.tiltakspenger.db.withMigratedDb
import no.nav.tiltakspenger.libs.common.fixedClock
import no.nav.tiltakspenger.libs.common.fixedClockAt
import no.nav.tiltakspenger.libs.common.nå
import no.nav.tiltakspenger.libs.common.personopplysning.Fnr
import no.nav.tiltakspenger.libs.common.random
import no.nav.tiltakspenger.libs.dato.januar
import no.nav.tiltakspenger.libs.dato.mars
import no.nav.tiltakspenger.libs.periode.Periode
import no.nav.tiltakspenger.meldekort.journalføring.JournalpostId
import no.nav.tiltakspenger.meldekort.meldekort.infra.lagreMeldekort
import no.nav.tiltakspenger.objectmothers.ObjectMother
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.temporal.ChronoUnit

class SendTilSaksbehandlingMeldekortRepoTest {

    @Nested
    inner class HentMeldekortForSendingTilSaksbehandling {
        @Test
        @IsolatedDatabaseTest
        fun `returnerer mottatte og journalførte meldekort som ikke er sendt`() {
            // Aggregert spørring på tvers av saker.
            withMigratedDb(runIsolated = true, clock = fixedClockAt(1.mars(2025))) { helper ->
                val sendRepo = helper.sendMeldekortPostgresRepo
                val journalføringRepo = helper.journalføringPostgresRepo
                val periode = Periode(fraOgMed = 6.januar(2025), tilOgMed = 19.januar(2025))
                val meldekort = ObjectMother.meldekort(
                    mottatt = nå(fixedClockAt(1.mars(2025))),
                    periode = periode,
                )

                lagreMeldekort(helper, meldekort)

                // Først journalfør meldekortet
                journalføringRepo.markerJournalført(
                    meldekort.id,
                    JournalpostId("jp-789"),
                    nå(fixedClock).truncatedTo(ChronoUnit.MICROS),
                )

                val result = sendRepo.hentMeldekortForSendingTilSaksbehandling()

                result.size shouldBe 1
                result[0].id shouldBe meldekort.id
            }
        }

        @Test
        @IsolatedDatabaseTest
        fun `returnerer eldste mottatte meldekort først`() {
            // Aggregert spørring på tvers av saker.
            withMigratedDb(runIsolated = true, clock = fixedClockAt(1.mars(2025))) { helper ->
                val sendRepo = helper.sendMeldekortPostgresRepo
                val journalføringRepo = helper.journalføringPostgresRepo
                val periode = Periode(fraOgMed = 6.januar(2025), tilOgMed = 19.januar(2025))
                val eldste = ObjectMother.meldekort(
                    mottatt = nå(fixedClockAt(1.mars(2025))),
                    periode = periode,
                )
                val nyeste = ObjectMother.meldekort(
                    mottatt = nå(fixedClockAt(2.mars(2025))),
                    periode = periode,
                )

                lagreMeldekort(helper, eldste, nyeste)
                journalføringRepo.markerJournalført(nyeste.id, JournalpostId("jp-1"), nå(fixedClock).truncatedTo(ChronoUnit.MICROS))
                journalføringRepo.markerJournalført(eldste.id, JournalpostId("jp-2"), nå(fixedClock).truncatedTo(ChronoUnit.MICROS))

                sendRepo.hentMeldekortForSendingTilSaksbehandling().map { it.id } shouldBe listOf(eldste.id, nyeste.id)
            }
        }

        @Test
        @IsolatedDatabaseTest
        fun `holder igjen nyere meldekort på samme sak til det eldre er sendt`() {
            // Aggregert spørring på tvers av saker.
            withMigratedDb(runIsolated = true, clock = fixedClockAt(1.mars(2025))) { helper ->
                val sendRepo = helper.sendMeldekortPostgresRepo
                val journalføringRepo = helper.journalføringPostgresRepo
                val periode = Periode(fraOgMed = 6.januar(2025), tilOgMed = 19.januar(2025))
                val eldste = ObjectMother.meldekort(
                    mottatt = nå(fixedClockAt(1.mars(2025))),
                    periode = periode,
                )
                val nyeste = ObjectMother.meldekort(
                    mottatt = nå(fixedClockAt(2.mars(2025))),
                    fnr = eldste.fnr,
                    meldeperiode = eldste.meldeperiode,
                    korrigering = true,
                )

                lagreMeldekort(helper, eldste, nyeste)
                journalføringRepo.markerJournalført(nyeste.id, JournalpostId("jp-1"), nå(fixedClock).truncatedTo(ChronoUnit.MICROS))

                // Det eldste er ikke journalført ennå, og holder igjen det nyeste.
                sendRepo.hentMeldekortForSendingTilSaksbehandling() shouldBe emptyList()

                journalføringRepo.markerJournalført(eldste.id, JournalpostId("jp-2"), nå(fixedClock).truncatedTo(ChronoUnit.MICROS))
                sendRepo.hentMeldekortForSendingTilSaksbehandling().map { it.id } shouldBe listOf(eldste.id)

                sendRepo.markerSendtTilSaksbehandling(eldste.id, nå(fixedClock).truncatedTo(ChronoUnit.MICROS))
                sendRepo.hentMeldekortForSendingTilSaksbehandling().map { it.id } shouldBe listOf(nyeste.id)
            }
        }

        @Test
        @IsolatedDatabaseTest
        fun `ekskluderer meldekort uten journalpostId`() {
            // Aggregert spørring på tvers av saker.
            withMigratedDb(runIsolated = true, clock = fixedClockAt(1.mars(2025))) { helper ->
                val sendRepo = helper.sendMeldekortPostgresRepo
                val periode = Periode(fraOgMed = 6.januar(2025), tilOgMed = 19.januar(2025))
                val meldekort = ObjectMother.meldekort(
                    mottatt = nå(fixedClockAt(1.mars(2025))),
                    periode = periode,
                )

                lagreMeldekort(helper, meldekort)

                // Ikke journalfør — journalpost_id er null
                val result = sendRepo.hentMeldekortForSendingTilSaksbehandling()
                result shouldBe emptyList()
            }
        }

        @Test
        @IsolatedDatabaseTest
        fun `ekskluderer ikke-mottatte meldekort`() {
            // Aggregert spørring på tvers av saker.
            withMigratedDb(runIsolated = true, clock = fixedClockAt(1.mars(2025))) { helper ->
                val sendRepo = helper.sendMeldekortPostgresRepo
                val periode = Periode(fraOgMed = 6.januar(2025), tilOgMed = 19.januar(2025))
                val meldekort = ObjectMother.meldekort(
                    mottatt = null,
                    periode = periode,
                )

                lagreMeldekort(helper, meldekort)

                val result = sendRepo.hentMeldekortForSendingTilSaksbehandling()
                result shouldBe emptyList()
            }
        }
    }

    @Nested
    inner class MarkerSendtTilSaksbehandling {
        @Test
        @IsolatedDatabaseTest
        fun `meldekort forsvinner fra hentMeldekortForSendingTilSaksbehandling etter markering`() {
            // Aggregert spørring på tvers av saker.
            withMigratedDb(runIsolated = true, clock = fixedClockAt(1.mars(2025))) { helper ->
                val sendRepo = helper.sendMeldekortPostgresRepo
                val journalføringRepo = helper.journalføringPostgresRepo
                val periode = Periode(fraOgMed = 6.januar(2025), tilOgMed = 19.januar(2025))
                val meldekort = ObjectMother.meldekort(
                    mottatt = nå(fixedClockAt(1.mars(2025))),
                    periode = periode,
                )

                lagreMeldekort(helper, meldekort)
                journalføringRepo.markerJournalført(
                    meldekort.id,
                    JournalpostId("jp-101"),
                    nå(fixedClock).truncatedTo(ChronoUnit.MICROS),
                )

                // Verifiser at meldekortet dukker opp før markering
                sendRepo.hentMeldekortForSendingTilSaksbehandling().size shouldBe 1

                val sendtTidspunkt = nå(fixedClock).truncatedTo(ChronoUnit.MICROS)
                sendRepo.markerSendtTilSaksbehandling(meldekort.id, sendtTidspunkt)

                // Verifiser at meldekortet ikke lenger dukker opp
                sendRepo.hentMeldekortForSendingTilSaksbehandling() shouldBe emptyList()
            }
        }

        @Test
        @IsolatedDatabaseTest
        fun `markerer kun spesifikt meldekort som sendt`() {
            // Aggregert spørring på tvers av saker.
            withMigratedDb(runIsolated = true, clock = fixedClockAt(1.mars(2025))) { helper ->
                val sendRepo = helper.sendMeldekortPostgresRepo
                val journalføringRepo = helper.journalføringPostgresRepo
                val førstePeriode = Periode(fraOgMed = 6.januar(2025), tilOgMed = 19.januar(2025))

                val meldekort1 = ObjectMother.meldekort(
                    fnr = Fnr.random(),
                    mottatt = nå(fixedClockAt(1.mars(2025))),
                    periode = førstePeriode,
                )
                val meldekort2 = ObjectMother.meldekort(
                    fnr = Fnr.random(),
                    mottatt = nå(fixedClockAt(1.mars(2025))),
                    periode = Periode(
                        fraOgMed = førstePeriode.fraOgMed.plusWeeks(2),
                        tilOgMed = førstePeriode.tilOgMed.plusWeeks(2),
                    ),
                )

                lagreMeldekort(helper, meldekort1, meldekort2)

                journalføringRepo.markerJournalført(
                    meldekort1.id,
                    JournalpostId("jp-201"),
                    nå(fixedClock).truncatedTo(ChronoUnit.MICROS),
                )
                journalføringRepo.markerJournalført(
                    meldekort2.id,
                    JournalpostId("jp-202"),
                    nå(fixedClock).truncatedTo(ChronoUnit.MICROS),
                )

                sendRepo.markerSendtTilSaksbehandling(
                    meldekort1.id,
                    nå(fixedClock).truncatedTo(ChronoUnit.MICROS),
                )

                val result = sendRepo.hentMeldekortForSendingTilSaksbehandling()
                result.size shouldBe 1
                result[0].id shouldBe meldekort2.id
            }
        }
    }
}
