package no.nav.tiltakspenger.meldekort.microfrontend

import arrow.core.Either
import no.nav.tiltakspenger.libs.common.SakId
import no.nav.tiltakspenger.libs.common.personopplysning.Fnr
import no.nav.tiltakspenger.libs.persistering.domene.SessionContext
import java.time.Instant

interface MicrofrontendRepo {
    fun oppdaterStatusForMicrofrontend(
        sakId: SakId,
        aktiv: Boolean,
        sessionContext: SessionContext? = null,
    ): Either<MicrofrontendFeil, Unit>

    /**
     * Flagger saken slik at [VurderMicrofrontendJobb] vurderer om kortet skal vises.
     * Skal kalles i samme transaksjon som endringen som kan påvirke vurderingen, og kaster ved feil slik at transaksjonen rulles tilbake.
     */
    fun flaggForMicrofrontendvurdering(sakId: SakId, sessionContext: SessionContext? = null)

    /**
     * Henter flaggede saker, med den som har ventet lengst først.
     */
    fun hentSakerSomSkalVurdereMicrofrontend(
        limit: Int = 100,
        sessionContext: SessionContext? = null,
    ): Either<MicrofrontendFeil, List<MicrofrontendSak>>

    /**
     * Om saken har minst én meldeperiodekjede som mangler innsending, altså om kortet skal vises.
     */
    fun harKjedeSomManglerInnsending(sakId: SakId, sessionContext: SessionContext? = null): Either<MicrofrontendFeil, Boolean>

    /**
     * Fjerner flagget, men bare dersom saken ikke er flagget på nytt siden [sistFlaggetTidspunktVedLesing].
     * Er den flagget på nytt, blir flagget stående og saken vurderes igjen ved neste jobbkjøring.
     */
    fun markerMicrofrontendVurdert(
        sakId: SakId,
        sistFlaggetTidspunktVedLesing: Instant?,
        sessionContext: SessionContext? = null,
    ): Either<MicrofrontendFeil, Unit>

    fun hentMeldekortInfo(fnr: Fnr, sessionContext: SessionContext? = null): Either<MicrofrontendFeil, MicrofrontendMeldekortInfo>
}
