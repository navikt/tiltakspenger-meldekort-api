package no.nav.tiltakspenger.meldekort.journalføring

import no.nav.tiltakspenger.libs.common.MeldekortId
import no.nav.tiltakspenger.libs.persistering.domene.SessionContext
import no.nav.tiltakspenger.meldekort.meldekort.BrukersMeldekort
import java.time.LocalDateTime

interface JournalføringRepo {
    /**
     * Henter mottatte meldekort som ikke er journalført, sortert med eldste mottatt først.
     * Et meldekort hentes ikke så lenge et eldre mottatt meldekort på samme sak ikke er journalført.
     * Da journalføres meldekortene på en sak alltid i den rekkefølgen bruker sendte dem inn, også når journalføringen av et eldre meldekort feiler.
     */
    fun hentDeSomSkalJournalføres(limit: Int = 10, sessionContext: SessionContext? = null): List<BrukersMeldekort>

    fun markerJournalført(
        meldekortId: MeldekortId,
        journalpostId: JournalpostId,
        tidspunkt: LocalDateTime,
        sessionContext: SessionContext? = null,
    )
}
