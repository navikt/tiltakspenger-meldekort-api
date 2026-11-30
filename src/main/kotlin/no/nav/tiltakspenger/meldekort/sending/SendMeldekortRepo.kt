package no.nav.tiltakspenger.meldekort.sending

import no.nav.tiltakspenger.libs.common.MeldekortId
import no.nav.tiltakspenger.libs.persistering.domene.SessionContext
import no.nav.tiltakspenger.meldekort.meldekort.BrukersMeldekort
import java.time.LocalDateTime

interface SendMeldekortRepo {
    /**
     * Henter journalførte meldekort som ikke er sendt til saksbehandling, sortert med eldste mottatt først.
     * Et meldekort hentes ikke så lenge et eldre mottatt meldekort på samme sak ikke er sendt.
     * Saksbehandling-api behandler meldekortene automatisk i den rekkefølgen de kommer inn, så de må sendes i den rekkefølgen bruker sendte dem inn.
     */
    fun hentMeldekortForSendingTilSaksbehandling(sessionContext: SessionContext? = null): List<BrukersMeldekort>

    fun markerSendtTilSaksbehandling(
        id: MeldekortId,
        sendtTidspunkt: LocalDateTime,
        sessionContext: SessionContext? = null,
    )
}
