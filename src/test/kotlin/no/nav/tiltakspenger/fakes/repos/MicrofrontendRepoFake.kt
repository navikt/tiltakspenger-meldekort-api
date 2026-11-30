package no.nav.tiltakspenger.fakes.repos

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import no.nav.tiltakspenger.libs.common.SakId
import no.nav.tiltakspenger.libs.common.personopplysning.Fnr
import no.nav.tiltakspenger.libs.persistering.domene.SessionContext
import no.nav.tiltakspenger.meldekort.microfrontend.MicrofrontendFeil
import no.nav.tiltakspenger.meldekort.microfrontend.MicrofrontendMeldekortInfo
import no.nav.tiltakspenger.meldekort.microfrontend.MicrofrontendRepo
import no.nav.tiltakspenger.meldekort.microfrontend.MicrofrontendSak
import java.time.Instant

/**
 * Test-double for in-memory-kontekst (uten ekte Postgres): skrivingene er no-op, og lesespørringene returnerer [MicrofrontendFeil.DatabaseFeil] slik at feilhåndteringen i lagene over kan testes uten en ekte databasefeil.
 * De faktiske spørringene dekkes av tester mot ekte Postgres.
 */
class MicrofrontendRepoFake : MicrofrontendRepo {
    override fun oppdaterStatusForMicrofrontend(sakId: SakId, aktiv: Boolean, sessionContext: SessionContext?): Either<MicrofrontendFeil, Unit> {
        // no-op: ingen lesere av microfrontend-status i fakes.
        return Unit.right()
    }

    override fun flaggForMicrofrontendvurdering(sakId: SakId, sessionContext: SessionContext?) {
        // no-op: ingen lesere av flagget i fakes.
    }

    override fun hentSakerSomSkalVurdereMicrofrontend(limit: Int, sessionContext: SessionContext?): Either<MicrofrontendFeil, List<MicrofrontendSak>> =
        ikkeStøttet()

    override fun harKjedeSomManglerInnsending(sakId: SakId, sessionContext: SessionContext?): Either<MicrofrontendFeil, Boolean> =
        ikkeStøttet()

    override fun markerMicrofrontendVurdert(
        sakId: SakId,
        sistFlaggetTidspunktVedLesing: Instant?,
        sessionContext: SessionContext?,
    ): Either<MicrofrontendFeil, Unit> = ikkeStøttet()

    /** In-memory returnerer en feil slik at route-laget sin feilhåndtering (500) kan dekkes uten en ekte databasefeil. */
    override fun hentMeldekortInfo(fnr: Fnr, sessionContext: SessionContext?): Either<MicrofrontendFeil, MicrofrontendMeldekortInfo> =
        ikkeStøttet()

    private fun <T> ikkeStøttet(): Either<MicrofrontendFeil, T> =
        MicrofrontendFeil.DatabaseFeil(NotImplementedError("Microfrontend-spørringene testes mot ekte Postgres, ikke in-memory.")).left()
}
