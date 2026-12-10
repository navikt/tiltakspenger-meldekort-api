package no.nav.tiltakspenger.meldekort.meldekort.infra

import no.nav.tiltakspenger.libs.common.MeldekortId
import no.nav.tiltakspenger.libs.common.personopplysning.Fnr
import no.nav.tiltakspenger.meldekort.meldekort.LagreMeldekortFraBrukerKommando
import no.nav.tiltakspenger.meldekort.meldekort.MeldekortDag
import no.nav.tiltakspenger.meldekort.meldekort.Utfyllingsflyt
import java.time.LocalDate

/**
 * @param flyt Hvilken utfyllingsflyt bruker fylte ut meldekortet i.
 *        Mangler fra frontend-versjoner som kun har gammel flyt, og tolkes da som [UtfyllingsflytDTO.V1].
 */
data class MeldekortFraBrukerDTO(
    val id: String,
    val dager: List<MeldekortDagFraBrukerDTO>,
    val locale: String?,
    val flyt: UtfyllingsflytDTO? = null,
) {
    fun tilLagreKommando(fnr: Fnr): LagreMeldekortFraBrukerKommando {
        return LagreMeldekortFraBrukerKommando(
            id = MeldekortId.fromString(id),
            fnr = fnr,
            dager = dager.map { it.tilMeldekortDag() },
            locale = locale,
            utfyllingsflyt = (flyt ?: UtfyllingsflytDTO.V1).tilUtfyllingsflyt(),
        )
    }
}

enum class UtfyllingsflytDTO {
    V1,
    V2,
    ;

    fun tilUtfyllingsflyt(): Utfyllingsflyt = when (this) {
        V1 -> Utfyllingsflyt.V1
        V2 -> Utfyllingsflyt.V2
    }
}

data class MeldekortDagFraBrukerDTO(
    val dag: LocalDate,
    val status: MeldekortDagStatusDTO,
) {
    fun tilMeldekortDag(): MeldekortDag = MeldekortDag(
        dag = dag,
        status = status.tilMeldekortDagStatus(),
    )
}
