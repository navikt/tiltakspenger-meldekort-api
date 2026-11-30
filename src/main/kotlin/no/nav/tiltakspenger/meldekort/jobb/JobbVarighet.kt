package no.nav.tiltakspenger.meldekort.jobb

import io.github.oshai.kotlinlogging.KLogger
import kotlin.time.TimeSource

/**
 * Kjører [block] og logger på debug-nivå hvor lang tid jobben [jobbnavn] brukte.
 * Varigheten logges også når jobben kaster, slik at trege kjøringer som feiler synes i loggen.
 * Bruker monoton tid, så målingen påvirkes ikke av at systemklokka justeres.
 */
inline fun <T> målVarighet(
    jobbnavn: String,
    logger: KLogger,
    block: () -> T,
): T {
    val start = TimeSource.Monotonic.markNow()
    try {
        return block()
    } finally {
        val varighet = start.elapsedNow()
        logger.debug { "Jobben $jobbnavn brukte ${varighet.inWholeMilliseconds} ms" }
    }
}
