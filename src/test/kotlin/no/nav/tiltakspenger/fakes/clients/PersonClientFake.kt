package no.nav.tiltakspenger.fakes.clients

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import no.nav.tiltakspenger.libs.common.personopplysning.Fnr
import no.nav.tiltakspenger.meldekort.person.BrukerNavn
import no.nav.tiltakspenger.meldekort.person.KunneIkkeHenteNavn
import no.nav.tiltakspenger.meldekort.person.PersonClient
import no.nav.tiltakspenger.objectmothers.ObjectMother
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Returnerer [ObjectMother.navn] for alle brukere, med mindre testen har lagt inn et annet navn eller en feil.
 */
class PersonClientFake : PersonClient {
    private val navn = ConcurrentHashMap<String, BrukerNavn>()
    private val feil = ConcurrentHashMap.newKeySet<String>()
    private val antallKall = AtomicInteger(0)

    fun leggTilNavn(fnr: Fnr, navn: BrukerNavn) {
        this.navn[fnr.verdi] = navn
    }

    /** Gjør at [hentNavn] returnerer [KunneIkkeHenteNavn] for denne brukeren. */
    fun leggTilFeil(fnr: Fnr) {
        feil.add(fnr.verdi)
    }

    fun antallKall(): Int = antallKall.get()

    override suspend fun hentNavn(fnr: Fnr): Either<KunneIkkeHenteNavn, BrukerNavn> {
        antallKall.incrementAndGet()
        if (fnr.verdi in feil) return KunneIkkeHenteNavn.left()
        return (navn[fnr.verdi] ?: ObjectMother.navn()).right()
    }
}
