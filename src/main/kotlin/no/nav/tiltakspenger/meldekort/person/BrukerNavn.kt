package no.nav.tiltakspenger.meldekort.person

/**
 * Brukerens navn slik det er registrert i PDL.
 */
data class BrukerNavn(
    val fornavn: String,
    val mellomnavn: String?,
    val etternavn: String,
)
