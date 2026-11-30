package no.nav.tiltakspenger.meldekort.microfrontend

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.right
import arrow.core.separateEither
import io.github.oshai.kotlinlogging.KLogger
import no.nav.tiltakspenger.libs.common.SakId
import no.nav.tiltakspenger.libs.common.personopplysning.Fnr

/**
 * Skrur meldekort-kortet på «Min side» av eller på for saker som er flagget for vurdering.
 *
 * Saker flagges med [MicrofrontendRepo.flaggForMicrofrontendvurdering] i samme transaksjon som hendelsene som kan endre om kortet skal vises.
 * Jobben melder kun til Team Min Side når ønsket status avviker fra den vi sist meldte, og fjerner deretter flagget.
 * Feiler vurderingen av en sak, flagges den på nytt slik at den havner bakerst i køen og prøves igjen ved en senere jobbkjøring.
 * Dermed kan ikke saker som feiler vedvarende blokkere de andre.
 */
class VurderMicrofrontendJobb(
    private val microfrontendRepo: MicrofrontendRepo,
    private val tmsMikrofrontendClient: TmsMikrofrontendClient,
    private val log: KLogger,
) {
    fun vurderMicrofrontendForFlaggedeSaker(): MicrofrontendJobbResultat {
        return microfrontendRepo.hentSakerSomSkalVurdereMicrofrontend().fold(
            ifLeft = { feil ->
                log.error(feil.throwable) { "Kunne ikke hente saker for vurdering av microfrontend. Prøver igjen ved neste jobbkjøring." }
                MicrofrontendJobbResultat.henteFeil
            },
            ifRight = { saker -> vurder(saker) },
        )
    }

    fun aktiverMicrofrontendForBruker(fnr: Fnr, sakId: SakId): Either<MicrofrontendFeil, Unit> =
        tmsMikrofrontendClient.aktiverMicrofrontendForBruker(fnr, sakId)
            .flatMap { microfrontendRepo.oppdaterStatusForMicrofrontend(sakId = sakId, aktiv = true) }

    fun inaktiverMicrofrontendForBruker(fnr: Fnr, sakId: SakId): Either<MicrofrontendFeil, Unit> =
        tmsMikrofrontendClient.inaktiverMicrofrontendForBruker(fnr, sakId)
            .flatMap { microfrontendRepo.oppdaterStatusForMicrofrontend(sakId = sakId, aktiv = false) }

    private fun vurder(saker: List<MicrofrontendSak>): MicrofrontendJobbResultat {
        val (feilede, vellykkede) = saker
            .map { sak -> vurder(sak).map { sak.sakId to it }.mapLeft { sak.sakId to it } }
            .separateEither()

        feilede.firstOrNull()?.let { (_, førsteFeil) ->
            log.error(førsteFeil.throwable) {
                "Kunne ikke vurdere microfrontend for ${feilede.size} av ${saker.size} sak(er): " +
                    "${feilede.map { it.first }}. Prøver igjen ved en senere jobbkjøring."
            }
        }
        if (vellykkede.isNotEmpty()) {
            log.info {
                "Vurderte microfrontend for ${vellykkede.size} sak(er): " +
                    "${vellykkede.count { it.second == Endring.AKTIVERT }} aktivert og " +
                    "${vellykkede.count { it.second == Endring.INAKTIVERT }} inaktivert."
            }
        }

        return MicrofrontendJobbResultat(
            vellykkede = vellykkede.map { it.first },
            feilede = feilede.map { it.first },
            kunneIkkeHenteSaker = false,
        )
    }

    private fun vurder(sak: MicrofrontendSak): Either<MicrofrontendFeil, Endring> =
        microfrontendRepo.harKjedeSomManglerInnsending(sak.sakId)
            .flatMap { skalVises -> meldEndring(sak, skalVises) }
            .flatMap { endring ->
                microfrontendRepo.markerMicrofrontendVurdert(sak.sakId, sak.sistFlaggetTidspunkt).map { endring }
            }
            .onLeft { stillBakerstIKøen(sak.sakId) }

    /**
     * Et nytt flaggetidspunkt flytter saken bakerst i køen.
     * Feiler også dette, er feilen allerede logget for saken, og den blir stående der den er i køen til neste jobbkjøring.
     */
    private fun stillBakerstIKøen(sakId: SakId) {
        Either.catch { microfrontendRepo.flaggForMicrofrontendvurdering(sakId) }
    }

    private fun meldEndring(sak: MicrofrontendSak, skalVises: Boolean): Either<MicrofrontendFeil, Endring> = when {
        sak.aktiv == skalVises -> Endring.UENDRET.right()
        skalVises -> aktiverMicrofrontendForBruker(sak.fnr, sak.sakId).map { Endring.AKTIVERT }
        else -> inaktiverMicrofrontendForBruker(sak.fnr, sak.sakId).map { Endring.INAKTIVERT }
    }

    private enum class Endring {
        AKTIVERT,
        INAKTIVERT,
        UENDRET,
    }
}
