package no.nav.tiltakspenger.meldekort.person

import arrow.core.Either
import no.nav.tiltakspenger.libs.common.personopplysning.Fnr

interface PersonClient {
    /**
     * Klienten logger selv detaljene om feilen, siden den er den eneste som kjenner feiltypene fra PDL.
     */
    suspend fun hentNavn(fnr: Fnr): Either<KunneIkkeHenteNavn, BrukerNavn>
}

data object KunneIkkeHenteNavn
