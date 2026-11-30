package no.nav.tiltakspenger.meldekort.journalføring.infra

import kotliquery.queryOf
import no.nav.tiltakspenger.libs.common.MeldekortId
import no.nav.tiltakspenger.libs.persistering.domene.SessionContext
import no.nav.tiltakspenger.libs.persistering.infra.PostgresSessionFactory
import no.nav.tiltakspenger.meldekort.journalføring.JournalføringRepo
import no.nav.tiltakspenger.meldekort.journalføring.JournalpostId
import no.nav.tiltakspenger.meldekort.meldekort.BrukersMeldekort
import no.nav.tiltakspenger.meldekort.meldekort.infra.brukersMeldekortFromRow
import java.time.LocalDateTime

class JournalføringPostgresRepo(
    private val sessionFactory: PostgresSessionFactory,
) : JournalføringRepo {
    override fun hentDeSomSkalJournalføres(limit: Int, sessionContext: SessionContext?): List<BrukersMeldekort> =
        sessionFactory.withSession(sessionContext) { session ->
            session.run(
                queryOf(
                    //language=sql
                    """
                    select mk.*
                    from meldekort_bruker mk
                    where mk.journalpost_id is null
                      and mk.mottatt is not null
                      and not exists (
                        select 1
                        from meldekort_bruker eldre
                        where eldre.sak_id = mk.sak_id
                          and eldre.journalpost_id is null
                          and eldre.mottatt is not null
                          and (eldre.mottatt, eldre.id) < (mk.mottatt, mk.id)
                      )
                    order by mk.mottatt, mk.id
                    limit :limit
                    """.trimIndent(),
                    mapOf("limit" to limit),
                ).map { row ->
                    brukersMeldekortFromRow(row, session)
                }.asList,
            )
        }

    override fun markerJournalført(
        meldekortId: MeldekortId,
        journalpostId: JournalpostId,
        tidspunkt: LocalDateTime,
        sessionContext: SessionContext?,
    ) {
        sessionFactory.withSession(sessionContext) { session ->
            session.run(
                queryOf(
                    //language=sql
                    """
                      update meldekort_bruker
                      set journalpost_id = :journalpost_id,
                          journalføringstidspunkt = :tidspunkt
                      where id = :id
                    """.trimIndent(),
                    mapOf(
                        "id" to meldekortId.toString(),
                        "journalpost_id" to journalpostId.toString(),
                        "tidspunkt" to tidspunkt,
                    ),
                ).asUpdate,
            )
        }
    }
}
