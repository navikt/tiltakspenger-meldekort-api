package no.nav.tiltakspenger.meldekort.journalføring.infra

import arrow.core.Either
import no.nav.tiltakspenger.libs.httpklient.HttpKlientError
import no.nav.tiltakspenger.libs.httpklient.infra.HttpKlient
import no.nav.tiltakspenger.libs.httpklient.infra.HttpKlientConfig
import no.nav.tiltakspenger.libs.httpklient.infra.kall.NavHeadere
import no.nav.tiltakspenger.libs.httpklient.infra.kall.SerialisertJson
import no.nav.tiltakspenger.libs.httpklient.infra.kall.Statusregel
import no.nav.tiltakspenger.libs.httpklient.infra.retry.Retry
import no.nav.tiltakspenger.libs.httpklient.infra.transport.HttpTransport
import no.nav.tiltakspenger.libs.httpklient.infra.transport.JavaHttpTransport
import no.nav.tiltakspenger.meldekort.infra.Configuration
import no.nav.tiltakspenger.meldekort.journalføring.PdfA
import no.nav.tiltakspenger.meldekort.journalføring.PdfOgJson
import no.nav.tiltakspenger.meldekort.journalføring.PdfgenrsClient
import no.nav.tiltakspenger.meldekort.meldekort.BrukersMeldekort
import no.nav.tiltakspenger.meldekort.meldekort.Utfyllingsflyt
import java.net.URI
import java.time.Clock
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

const val PDFGENRS_PATH = "api/v1/genpdf/tpts"

/**
 * Konverterer domene til JSON som sendes til pdfgenrs for å generere PDF.
 *
 * Kildekode: https://github.com/navikt/tiltakspenger-pdfgenrs
 * Dokumentasjon: README-en i kildekode-repoet
 * API-spec: -
 * Slack: #tiltakspenger-værsågod (eget team)
 * Teamkatalog: https://teamkatalogen.nav.no/team/15bca3d2-2584-4167-85ba-faab1f1cfb53
 *
 * pdfgenrs har ingen autentisering, derfor ingen auth i klienten.
 * Retryen replikerer den gamle ktor-klienten (`httpClientWithRetry`): fire forsøk totalt med konstant 100 ms delay.
 *
 * @param transport Transporten som gjør nettverkskallet; default er produksjonstransporten, tester sender inn `FakeHttpTransport` slik at hele den reelle pipelinen kjører.
 */
class PdfgenrsClientImpl(
    private val baseUrl: String = Configuration.pdfgenrsUrl,
    clock: Clock,
    connectTimeout: Duration = 5.seconds,
    timeout: Duration = 10.seconds,
    transport: HttpTransport = JavaHttpTransport(connectTimeout = connectTimeout),
) : PdfgenrsClient {
    private val httpKlient: HttpKlient = HttpKlient(
        clock = clock,
        config = HttpKlientConfig(
            timeout = timeout,
            retry = Retry.Fast(maksForsøk = 4, delay = 100.milliseconds, retryIkkeIdempotente = true),
        ),
        transport = transport,
    )

    override suspend fun genererMeldekortPdf(
        meldekort: BrukersMeldekort,
    ): Either<HttpKlientError, PdfOgJson> {
        return when (meldekort.utfyllingsflyt) {
            Utfyllingsflyt.V2 -> generer(meldekort, path = "meldekort-v2", jsonPayload = meldekort.toV2DTO())
            Utfyllingsflyt.V1, null -> generer(meldekort, path = "meldekort", jsonPayload = meldekort.toDTO())
        }
    }

    override suspend fun genererKorrigertMeldekortPdf(
        meldekort: BrukersMeldekort,
    ): Either<HttpKlientError, PdfOgJson> {
        return generer(meldekort, path = "meldekort-korrigert", jsonPayload = meldekort.toDTO())
    }

    private suspend fun generer(
        meldekort: BrukersMeldekort,
        path: String,
        jsonPayload: String,
    ): Either<HttpKlientError, PdfOgJson> {
        val språksuffiks = if (meldekort.locale == "en") "-en" else ""
        val uri = URI.create("$baseUrl/$PDFGENRS_PATH/$path$språksuffiks")

        return pdfgenrsRequest(uri = uri, jsonPayload = jsonPayload)
    }

    private suspend fun pdfgenrsRequest(
        uri: URI,
        jsonPayload: String,
    ): Either<HttpKlientError, PdfOgJson> {
        return httpKlient.postJsonMotPdf(
            uri = uri,
            body = SerialisertJson(jsonPayload),
            headere = listOf(NavHeadere.xCorrelationId(UUID.randomUUID().toString())),
            godta = Statusregel.Eksakt(200),
        ).map { PdfOgJson(PdfA(it.body), jsonPayload) }
    }
}
