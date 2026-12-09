package no.nav.tiltakspenger.meldekort.person.infra

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.left
import io.github.oshai.kotlinlogging.KotlinLogging
import io.github.oshai.kotlinlogging.Level
import no.nav.tiltakspenger.libs.common.personopplysning.Fnr
import no.nav.tiltakspenger.libs.httpklient.infra.kall.AuthTokenProvider
import no.nav.tiltakspenger.libs.httpklient.loggFeil
import no.nav.tiltakspenger.libs.json.deserialize
import no.nav.tiltakspenger.libs.json.serialize
import no.nav.tiltakspenger.libs.logging.Sikkerlogg
import no.nav.tiltakspenger.libs.personklient.infra.pdl.FellesPersonklient
import no.nav.tiltakspenger.libs.personklient.infra.pdl.FellesPersonklientError
import no.nav.tiltakspenger.libs.personklient.infra.pdl.GraphqlQuery
import no.nav.tiltakspenger.libs.personklient.infra.pdl.dto.PdlPerson
import no.nav.tiltakspenger.libs.personklient.infra.pdl.dto.avklarNavn
import no.nav.tiltakspenger.meldekort.person.BrukerNavn
import no.nav.tiltakspenger.meldekort.person.KunneIkkeHenteNavn
import no.nav.tiltakspenger.meldekort.person.PersonClient
import org.intellij.lang.annotations.Language
import java.time.Clock
import kotlin.time.Duration.Companion.seconds

private const val OPERASJON = "henting av navn fra PDL"

/**
 * Klient mot PDL (persondataløsningen) for å hente brukerens navn, via personklienten i tiltakspenger-libs.
 *
 * Kildekode: https://github.com/navikt/pdl
 * Dokumentasjon: https://pdl-docs.ansatt.nav.no/
 * API-spec: https://github.com/navikt/pdl/blob/master/apps/api/src/main/resources/schemas/pdl.graphqls og https://pdl-playground.dev.intern.nav.no/
 * Slack: #pdl
 * Teamkatalog: https://teamkatalogen.nav.no/team/034cbcd2-ac28-4e2e-88c8-345945933f70
 *
 * Navnet hentes mens bruker venter på forsiden, så timeouten er kortere enn personklientens standard.
 * Feil logges som advarsler, siden forsiden fungerer uten navn.
 */
class PdlPersonHttpClient(
    endepunkt: String,
    clock: Clock,
    private val authTokenProvider: AuthTokenProvider,
    private val sikkerlogg: Sikkerlogg,
) : PersonClient {
    private val log = KotlinLogging.logger {}

    private val personklient = FellesPersonklient.create(
        endepunkt = endepunkt,
        clock = clock,
        connectTimeout = 2.seconds,
        timeout = 5.seconds,
    )

    override suspend fun hentNavn(fnr: Fnr): Either<KunneIkkeHenteNavn, BrukerNavn> {
        val request = serialize(GraphqlQuery(query = HENT_NAVN, variables = mapOf("ident" to fnr.verdi)))

        return Either.catch {
            personklient.graphqlRequest(token = authTokenProvider.hentToken(skipCache = false), jsonRequestBody = request)
        }.mapLeft {
            log.warn(it) { "Ukjent feil ved $OPERASJON." }
            KunneIkkeHenteNavn
        }.flatMap { respons ->
            respons.flatMap { it.tilNavn() }.mapLeft { feil ->
                feil.logg()
                KunneIkkeHenteNavn
            }
        }
    }

    private fun FellesPersonklientError.logg() {
        when (this) {
            is FellesPersonklientError.Kallfeil -> httpKlientError.loggFeil(
                logger = log,
                operasjon = OPERASJON,
                // Oppslaget skjer på fnr, som aldri kan i vanlig logg.
                kontekst = "Ingen domenekontekst tilgjengelig",
                sikkerlogg = sikkerlogg,
                level = Level.WARN,
            )

            // Feilmeldingene fra PDL kan inneholde identer, så de går bare til sikkerlogg.
            is FellesPersonklientError.UkjentFeil -> {
                log.warn { "Feil ved $OPERASJON: UkjentFeil. ${sikkerlogg.seSikkerlogg}" }
                sikkerlogg.warn { "Feil ved $OPERASJON: $this" }
            }

            else -> log.warn { "Feil ved $OPERASJON: ${this::class.simpleName}" }
        }
    }
}

private data class PdlHentNavnRespons(
    val hentPerson: PdlPerson?,
)

/**
 * Tolker `data`-delen av svaret fra PDL og velger gjeldende navn med [avklarNavn].
 */
fun String.tilNavn(): Either<FellesPersonklientError, BrukerNavn> {
    val person = Either.catch { deserialize<PdlHentNavnRespons>(this).hentPerson }
        .getOrNull()
        ?: return FellesPersonklientError.ResponsManglerData.left()

    return avklarNavn(person.navn).map {
        BrukerNavn(
            fornavn = it.fornavn,
            mellomnavn = it.mellomnavn,
            etternavn = it.etternavn,
        )
    }
}

@Language("GraphQL")
private const val HENT_NAVN = """
query(${'$'}ident: ID!) {
    hentPerson(ident: ${'$'}ident) {
        navn(historikk: false) {
            fornavn
            mellomnavn
            etternavn
            folkeregistermetadata {
                aarsak
                ajourholdstidspunkt
                gyldighetstidspunkt
                kilde
                opphoerstidspunkt
                sekvens
            }
            metadata {
                endringer {
                    kilde
                    registrert
                    registrertAv
                    systemkilde
                    type
                }
                master
            }
        }
    }
}
"""
