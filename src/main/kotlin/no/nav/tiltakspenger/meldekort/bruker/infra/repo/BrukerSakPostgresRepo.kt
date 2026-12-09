package no.nav.tiltakspenger.meldekort.bruker.infra.repo

import no.nav.tiltakspenger.libs.common.SakId
import no.nav.tiltakspenger.libs.common.personopplysning.Fnr
import no.nav.tiltakspenger.libs.persistering.domene.SessionContext
import no.nav.tiltakspenger.libs.persistering.infra.PostgresSessionFactory
import no.nav.tiltakspenger.libs.persistering.infra.sqlQuery
import no.nav.tiltakspenger.meldekort.arena.infra.tilArenaMeldekortStatus
import no.nav.tiltakspenger.meldekort.bruker.BrukerSakRepo
import no.nav.tiltakspenger.meldekort.bruker.SakForBruker
import no.nav.tiltakspenger.meldekort.person.BrukerNavn

class BrukerSakPostgresRepo(
    private val sessionFactory: PostgresSessionFactory,
) : BrukerSakRepo {

    /**
     * Henter kun feltene som trengs av brukerflyten — ingen meldeperioder eller meldekortvedtak joines inn.
     * Slik unngår vi at konsumenter feiltolker `emptyList()` som "ingen data finnes".
     */
    override fun hentForBruker(
        fnr: Fnr,
        sessionContext: SessionContext?,
    ): SakForBruker? {
        return sessionFactory.withSession(sessionContext) { session ->
            session.run(
                sqlQuery(
                    """
                    select
                        id,
                        fnr,
                        arena_meldekort_status,
                        har_soknad_under_behandling,
                        kan_sende_inn_helg_for_meldekort,
                        fornavn,
                        mellomnavn,
                        etternavn
                    from sak
                    where fnr = :fnr
                    """,
                    "fnr" to fnr.verdi,
                ).map { row ->
                    SakForBruker(
                        id = SakId.fromString(row.string("id")),
                        fnr = Fnr.fromString(row.string("fnr")),
                        arenaMeldekortStatus = row.string("arena_meldekort_status").tilArenaMeldekortStatus(),
                        harSoknadUnderBehandling = row.boolean("har_soknad_under_behandling"),
                        kanSendeInnHelgForMeldekort = row.boolean("kan_sende_inn_helg_for_meldekort"),
                        navn = row.stringOrNull("fornavn")?.let { fornavn ->
                            BrukerNavn(
                                fornavn = fornavn,
                                mellomnavn = row.stringOrNull("mellomnavn"),
                                etternavn = row.string("etternavn"),
                            )
                        },
                    )
                }.asSingle,
            )
        }
    }
}
