package no.nav.tiltakspenger.meldekort.sending.infra

import no.nav.tiltakspenger.libs.common.MeldekortId
import no.nav.tiltakspenger.libs.persistering.domene.SessionContext
import no.nav.tiltakspenger.libs.persistering.infra.PostgresSessionFactory
import no.nav.tiltakspenger.libs.persistering.infra.sqlQuery
import no.nav.tiltakspenger.meldekort.meldekort.BrukersMeldekort
import no.nav.tiltakspenger.meldekort.meldekort.infra.brukersMeldekortFromRow
import no.nav.tiltakspenger.meldekort.sending.SendMeldekortRepo
import java.time.LocalDateTime

class SendMeldekortPostgresRepo(
    private val sessionFactory: PostgresSessionFactory,
) : SendMeldekortRepo {
    override fun hentMeldekortForSendingTilSaksbehandling(sessionContext: SessionContext?): List<BrukersMeldekort> {
        return sessionFactory.withSession(sessionContext) { session ->
            session.run(
                sqlQuery(
                    """ 
                        select
                            mk.*
                        from meldekort_bruker mk
                        where mk.sendt_til_saksbehandling is null
                            and mk.journalpost_id is not null
                            and mk.mottatt is not null
                            and not exists (
                                select 1
                                from meldekort_bruker eldre
                                where eldre.sak_id = mk.sak_id
                                    and eldre.sendt_til_saksbehandling is null
                                    and eldre.mottatt is not null
                                    and (eldre.mottatt, eldre.id) < (mk.mottatt, mk.id)
                            )
                        order by mk.mottatt, mk.id
                    """,
                )
                    .map { row -> brukersMeldekortFromRow(row, session) }.asList,
            )
        }
    }

    override fun markerSendtTilSaksbehandling(
        id: MeldekortId,
        sendtTidspunkt: LocalDateTime,
        sessionContext: SessionContext?,
    ) {
        return sessionFactory.withSession(sessionContext) { session ->
            session.run(
                sqlQuery(
                    """ 
                        update meldekort_bruker set
                            sendt_til_saksbehandling = :sendtTidspunkt
                        where id = :id
                    """,
                    "id" to id.toString(),
                    "sendtTidspunkt" to sendtTidspunkt,
                ).asUpdate,
            )
        }
    }
}
