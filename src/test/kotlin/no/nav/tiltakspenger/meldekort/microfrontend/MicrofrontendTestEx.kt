package no.nav.tiltakspenger.meldekort.microfrontend

import kotliquery.queryOf
import no.nav.tiltakspenger.TestApplicationContextMedPostgres
import no.nav.tiltakspenger.libs.common.SakId
import no.nav.tiltakspenger.libs.common.getOrFail
import no.nav.tiltakspenger.meldekort.microfrontend.infra.repo.MicrofrontendStatusDb
import java.time.Instant

data class MicrofrontendTilstand(
    val status: MicrofrontendStatusDb,
    val skalVurderes: Boolean,
    val sistFlaggetTidspunkt: Instant?,
)

fun TestApplicationContextMedPostgres.hentMicrofrontendTilstand(sakId: SakId): MicrofrontendTilstand =
    sessionFactory.withSession { session ->
        session.run(
            queryOf(
                "select microfrontend_status, skal_vurdere_microfrontend, microfrontend_sist_flagget_tidspunkt from sak where id = :id",
                mapOf("id" to sakId.toString()),
            ).map { row ->
                MicrofrontendTilstand(
                    status = MicrofrontendStatusDb.valueOf(row.string("microfrontend_status")),
                    skalVurderes = row.boolean("skal_vurdere_microfrontend"),
                    sistFlaggetTidspunkt = row.instantOrNull("microfrontend_sist_flagget_tidspunkt"),
                )
            }.asSingle,
        )!!
    }

/**
 * Setter saken i tilstanden migreringen etterlot den i: flagget, men uten flaggetidspunkt.
 */
fun TestApplicationContextMedPostgres.flaggSomEtterMigrering(sakId: SakId) {
    sessionFactory.withSession { session ->
        session.run(
            queryOf(
                "update sak set skal_vurdere_microfrontend = true, microfrontend_sist_flagget_tidspunkt = null where id = :id",
                mapOf("id" to sakId.toString()),
            ).asUpdate,
        )
    }
}

/**
 * Fjerner flagget, slik at en test kan verifisere at en senere hendelse flagger saken på nytt.
 */
fun TestApplicationContextMedPostgres.fjernMicrofrontendflagg(sakId: SakId) {
    microfrontendRepo.markerMicrofrontendVurdert(sakId, hentMicrofrontendTilstand(sakId).sistFlaggetTidspunkt).getOrFail()
}
