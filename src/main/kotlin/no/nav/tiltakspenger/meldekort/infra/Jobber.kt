package no.nav.tiltakspenger.meldekort.infra

import io.github.oshai.kotlinlogging.KotlinLogging
import no.nav.tiltakspenger.libs.jobber.TaskResultat
import no.nav.tiltakspenger.libs.ktor.common.oppstart.Task
import no.nav.tiltakspenger.meldekort.jobb.JobbResultat
import no.nav.tiltakspenger.meldekort.jobb.målVarighet
import no.nav.tiltakspenger.meldekort.microfrontend.MicrofrontendJobbResultat

fun jobber(applicationContext: ApplicationContext): List<Task> {
    return listOf(
        tidsmåltTask("send-meldekort-jobb") {
            applicationContext.sendMeldekortJobb.sendMeldekort().tilTaskResultat()
        },
        tidsmåltTask("journalfør-meldekort-jobb") {
            applicationContext.journalførMeldekortService.journalførNyeMeldekort().tilTaskResultat()
        },
        tidsmåltTask("varsel-jobber") {
            applicationContext.varselJobber.kjørAlle().tilTaskResultat()
        },
        tidsmåltTask("oppdater-arena-meldekort-status-jobb") {
            applicationContext.arenaMeldekortStatusService.oppdaterArenaMeldekortStatusForSaker().tilTaskResultat()
        },
        tidsmåltTask("aktiver-microfrontend-jobb") {
            applicationContext.aktiverMicrofrontendJob.aktiverMicrofrontendForBrukere().tilTaskResultat()
        },
        tidsmåltTask("inaktiver-microfrontend-jobb") {
            applicationContext.inaktiverMicrofrontendJob.inaktiverMicrofrontendForBrukere().tilTaskResultat()
        },
    )
}

private val logger = KotlinLogging.logger {}

/**
 * Lager en [Task] som logger på debug-nivå hvor lang tid hver kjøring brukte.
 */
private fun tidsmåltTask(
    navn: String,
    utfør: suspend () -> TaskResultat,
): Task = Task(
    navn = navn,
    utfør = { målVarighet(navn, logger) { utfør() } },
)

/**
 * Mapper domenets [JobbResultat] til scheduler-bibliotekets [TaskResultat].
 */
private fun JobbResultat.tilTaskResultat(): TaskResultat = when (this) {
    JobbResultat.IngenArbeid -> TaskResultat.IngenArbeid
    JobbResultat.UtførteArbeid -> TaskResultat.Ferdig
    JobbResultat.Feilet -> TaskResultat.Feilet
}

/**
 * En microfrontend-jobb feilet dersom den ikke fikk hentet saker, og hadde arbeid dersom den forsøkte å håndtere minst én sak (uavhengig av om forsøket lyktes).
 */
private fun MicrofrontendJobbResultat.tilTaskResultat(): TaskResultat = when {
    kunneIkkeHenteSaker -> TaskResultat.Feilet
    vellykkede.isEmpty() && feilede.isEmpty() -> TaskResultat.IngenArbeid
    else -> TaskResultat.Ferdig
}
