package no.nav.tiltakspenger.meldekort.meldekort.infra

import kotliquery.Row
import kotliquery.Session
import no.nav.tiltakspenger.libs.common.MeldekortId
import no.nav.tiltakspenger.libs.common.nå
import no.nav.tiltakspenger.libs.common.personopplysning.Fnr
import no.nav.tiltakspenger.libs.meldekort.MeldeperiodeKjedeId
import no.nav.tiltakspenger.libs.persistering.domene.SessionContext
import no.nav.tiltakspenger.libs.persistering.domene.TransactionContext
import no.nav.tiltakspenger.libs.persistering.infra.PostgresSessionFactory
import no.nav.tiltakspenger.libs.persistering.infra.sqlQuery
import no.nav.tiltakspenger.meldekort.journalføring.JournalpostId
import no.nav.tiltakspenger.meldekort.meldekort.BrukersMeldekort
import no.nav.tiltakspenger.meldekort.meldekort.MeldekortForKjede
import no.nav.tiltakspenger.meldekort.meldekort.MeldekortMedSisteMeldeperiode
import no.nav.tiltakspenger.meldekort.meldekort.MeldekortRepo
import no.nav.tiltakspenger.meldekort.meldekort.Utfyllingsflyt
import no.nav.tiltakspenger.meldekort.meldeperiode.infra.MeldeperiodePostgresRepo
import java.time.Clock

class MeldekortPostgresRepo(
    private val sessionFactory: PostgresSessionFactory,
    private val clock: Clock,
) : MeldekortRepo {

    override fun lagre(meldekort: BrukersMeldekort, sessionContext: SessionContext?) {
        sessionFactory.withSession(sessionContext) { session ->
            session.run(
                sqlQuery(
                    """
                    insert into meldekort_bruker (
                        id,
                        meldeperiode_id,
                        sak_id,
                        mottatt,
                        dager,
                        journalpost_id,
                        journalføringstidspunkt,
                        korrigering,
                        locale,
                        utfyllingsflyt
                    ) values (
                        :id,
                        :meldeperiode_id,
                        :sak_id,
                        :mottatt,
                        :dager::jsonb,
                        :journalpost_id,
                        :journalforingstidspunkt,
                        :korrigering,
                        :locale,
                        :utfyllingsflyt
                    )
                    on conflict (id) do update set
                        meldeperiode_id = :meldeperiode_id,
                        sak_id = :sak_id,
                        mottatt = :mottatt,
                        dager = :dager::jsonb,
                        journalpost_id = :journalpost_id,
                        journalføringstidspunkt = :journalforingstidspunkt,
                        korrigering = :korrigering,
                        locale = :locale,
                        utfyllingsflyt = :utfyllingsflyt
                """,
                    "id" to meldekort.id.toString(),
                    "meldeperiode_id" to meldekort.meldeperiode.id.toString(),
                    "sak_id" to meldekort.sakId.toString(),
                    "mottatt" to meldekort.mottatt,
                    "dager" to meldekort.dager.tilMeldekortDagDbJson(),
                    "journalpost_id" to meldekort.journalpostId?.toString(),
                    "journalforingstidspunkt" to meldekort.journalføringstidspunkt,
                    "korrigering" to meldekort.korrigering,
                    "locale" to meldekort.locale,
                    "utfyllingsflyt" to meldekort.utfyllingsflyt?.name,
                ).asUpdate,
            )
        }
    }

    override fun lagreInnsendtMeldekortFraBruker(meldekort: BrukersMeldekort, sessionContext: SessionContext?): Int {
        return sessionFactory.withSession(sessionContext) { session ->
            session.run(
                sqlQuery(
                    """
                    update meldekort_bruker set
                        mottatt = :mottatt,
                        dager = :dager::jsonb,
                        locale = :locale,
                        utfyllingsflyt = :utfyllingsflyt
                    where id = :id
                        and mottatt is null
                        and deaktivert is null
                    """,
                    "id" to meldekort.id.toString(),
                    "mottatt" to meldekort.mottatt,
                    "dager" to meldekort.dager.tilMeldekortDagDbJson(),
                    "locale" to meldekort.locale,
                    "utfyllingsflyt" to meldekort.utfyllingsflyt?.name,
                ).asUpdate,
            )
        }
    }

    override fun lagreKorrigertMeldekort(
        meldekort: BrukersMeldekort,
        korrigererMeldekortId: MeldekortId,
        transactionContext: TransactionContext?,
    ): Int {
        return sessionFactory.withTransaction(transactionContext) { tx ->
            // Låser meldekortet som korrigeres ut transaksjonen slik at samtidige korrigeringer på tvers av update- og insert-grenen serialiseres uten 23505 på update.
            tx.run(
                sqlQuery(
                    "select 1 from meldekort_bruker where id = :id for update",
                    "id" to korrigererMeldekortId.toString(),
                ).map { 1 }.asSingle,
            )

            val oppdaterteRader = tx.run(
                sqlQuery(
                    """
                    update meldekort_bruker set
                        meldeperiode_id = :meldeperiode_id,
                        mottatt = :mottatt,
                        dager = :dager::jsonb,
                        korrigering = :korrigering,
                        locale = :locale,
                        utfyllingsflyt = :utfyllingsflyt,
                        korrigerer_meldekort_id = :korrigerer_meldekort_id
                    where id = :id
                        and mottatt is null
                        and deaktivert is null
                        and not exists (
                            select 1 from meldekort_bruker
                            where korrigerer_meldekort_id = :korrigerer_meldekort_id
                        )
                    """,
                    "id" to meldekort.id.toString(),
                    "meldeperiode_id" to meldekort.meldeperiode.id.toString(),
                    "mottatt" to meldekort.mottatt,
                    "dager" to meldekort.dager.tilMeldekortDagDbJson(),
                    "korrigering" to meldekort.korrigering,
                    "locale" to meldekort.locale,
                    "utfyllingsflyt" to meldekort.utfyllingsflyt?.name,
                    "korrigerer_meldekort_id" to korrigererMeldekortId.toString(),
                ).asUpdate,
            )
            if (oppdaterteRader > 0) {
                return@withTransaction oppdaterteRader
            }

            tx.run(
                sqlQuery(
                    """
                    insert into meldekort_bruker (
                        id,
                        meldeperiode_id,
                        sak_id,
                        mottatt,
                        dager,
                        journalpost_id,
                        journalføringstidspunkt,
                        korrigering,
                        locale,
                        utfyllingsflyt,
                        korrigerer_meldekort_id
                    ) values (
                        :id,
                        :meldeperiode_id,
                        :sak_id,
                        :mottatt,
                        :dager::jsonb,
                        :journalpost_id,
                        :journalforingstidspunkt,
                        :korrigering,
                        :locale,
                        :utfyllingsflyt,
                        :korrigerer_meldekort_id
                    )
                    on conflict do nothing
                    """,
                    "id" to meldekort.id.toString(),
                    "meldeperiode_id" to meldekort.meldeperiode.id.toString(),
                    "sak_id" to meldekort.sakId.toString(),
                    "mottatt" to meldekort.mottatt,
                    "dager" to meldekort.dager.tilMeldekortDagDbJson(),
                    "journalpost_id" to meldekort.journalpostId?.toString(),
                    "journalforingstidspunkt" to meldekort.journalføringstidspunkt,
                    "korrigering" to meldekort.korrigering,
                    "locale" to meldekort.locale,
                    "utfyllingsflyt" to meldekort.utfyllingsflyt?.name,
                    "korrigerer_meldekort_id" to korrigererMeldekortId.toString(),
                ).asUpdate,
            )
        }
    }

    override fun deaktiver(meldekortId: MeldekortId, sessionContext: SessionContext?) {
        sessionFactory.withSession(sessionContext) { session ->
            session.run(
                sqlQuery(
                    """
                    update meldekort_bruker set
                        deaktivert = :deaktivert
                    where id = :id
                    """,
                    "id" to meldekortId.toString(),
                    "deaktivert" to nå(clock),
                ).asUpdate,
            )
        }
    }

    override fun hentMeldekortForKjedeId(
        kjedeId: MeldeperiodeKjedeId,
        fnr: Fnr,
        sessionContext: SessionContext?,
    ): MeldekortForKjede {
        return sessionFactory.withSession(sessionContext) { session ->
            session.run(
                sqlQuery(
                    """
                    select
                        mk.*
                    from meldekort_bruker mk
                    join meldeperiode mp on mk.meldeperiode_id = mp.id
                    join sak s on s.id = mp.sak_id
                    where mp.kjede_id = :kjede_id
                        and s.fnr = :fnr
                    order by mp.versjon, mk.mottatt
                    """,
                    "kjede_id" to kjedeId.verdi,
                    "fnr" to fnr.verdi,
                ).map { row ->
                    fromRow(row, session)
                }.asList,
            ).let { MeldekortForKjede(it) }
        }
    }

    override fun hentForMeldekortId(
        meldekortId: MeldekortId,
        fnr: Fnr,
        sessionContext: SessionContext?,
    ): BrukersMeldekort? {
        return sessionFactory.withSession(sessionContext) { session ->
            session.run(
                sqlQuery(
                    """
                    select
                        mk.*
                    from meldekort_bruker mk
                    join meldeperiode mp on mp.id = mk.meldeperiode_id
                    join sak s on s.id = mp.sak_id
                    where mk.id = :id 
                    and s.fnr = :fnr
                    """,
                    "id" to meldekortId.toString(),
                    "fnr" to fnr.verdi,
                ).map { row ->
                    fromRow(row, session)
                }.asSingle,
            )
        }
    }

    /** Henter siste meldekort er utfylt av bruker */
    override fun hentSisteUtfylteMeldekort(fnr: Fnr, sessionContext: SessionContext?): BrukersMeldekort? {
        return sessionFactory.withSession(sessionContext) { session ->
            session.run(
                sqlQuery(
                    """
                        select
                            mk.*
                        from meldekort_bruker mk
                        join meldeperiode mp on mp.id = mk.meldeperiode_id
                        join sak s on s.id = mp.sak_id
                        where s.fnr = :fnr
                            and mk.mottatt is not null
                        order by mottatt desc
                        limit 1
                    """,
                    "fnr" to fnr.verdi,
                ).map { row -> fromRow(row, session) }.asSingle,
            )
        }
    }

    /**
     * Henter neste meldekort som kan utfylles av bruker.
     *
     * Et meldekort regnes ikke som manglende innsending dersom det finnes et meldekortvedtak for kjeden (f.eks. papirmeldekort behandlet i saksbehandling-api).
     * Da skal ikke bruker måtte fylle det ut på nytt.
     */
    override fun hentNesteMeldekortTilUtfylling(fnr: Fnr, sessionContext: SessionContext?): BrukersMeldekort? {
        return sessionFactory.withSession(sessionContext) { session ->
            session.run(
                sqlQuery(
                    """
                        select
                            mk.*
                        from meldekort_bruker mk
                        join meldeperiode mp on mp.id = mk.meldeperiode_id
                        join sak s on s.id = mp.sak_id
                        where s.fnr = :fnr
                            and mk.mottatt is null
                            and mk.deaktivert is null
                            and not exists (
                                select 1
                                from meldeperiodebehandling mb
                                where mb.sak_id = mp.sak_id
                                  and mb.meldeperiode_kjede_id = mp.kjede_id
                            )
                        order by mp.fra_og_med, mp.versjon desc
                        limit 1
                    """,
                    "fnr" to fnr.verdi,
                ).map { row -> fromRow(row, session) }.asSingle,
            )
        }
    }

    /**
     * OBS! Denne dupliserer logikken som finnes for [BrukersMeldekort.klarTilInnsending].
     * Om den ene endres så burde begge endres.
     *
     * Et meldekort regnes ikke som klart til innsending dersom det finnes et meldekortvedtak for kjeden (f.eks. papirmeldekort behandlet i saksbehandling-api).
     * Da skal ikke bruker måtte fylle det ut på nytt.
     */
    override fun hentAlleMeldekortKlarTilInnsending(fnr: Fnr, sessionContext: SessionContext?): List<BrukersMeldekort> {
        return sessionFactory.withSession(sessionContext) { session ->
            session.run(
                sqlQuery(
                    """
                        SELECT mb.*
                        FROM meldekort_bruker mb
                        JOIN meldeperiode mp ON mp.id = mb.meldeperiode_id
                        JOIN sak s ON s.id = mp.sak_id
                        WHERE s.fnr = :fnr
                          AND mb.mottatt IS NULL
                          AND mb.deaktivert IS NULL
                          AND mp.kan_fylles_ut_fra_og_med <= :tidsgrense
                          AND NOT EXISTS (
                              SELECT 1
                              FROM meldeperiodebehandling mb_vedtak
                              WHERE mb_vedtak.sak_id = mp.sak_id
                                AND mb_vedtak.meldeperiode_kjede_id = mp.kjede_id
                          )
                        ORDER BY mp.fra_og_med;
                    """,
                    "fnr" to fnr.verdi,
                    "tidsgrense" to nå(clock),
                ).map { row ->
                    fromRow(row, session)
                }.asList,
            )
        }
    }

    override fun hentInnsendteMeldekortForBruker(
        fnr: Fnr,
        sessionContext: SessionContext?,
    ): List<MeldekortMedSisteMeldeperiode> {
        return sessionFactory.withSession(sessionContext) { session ->
            session.run(
                sqlQuery(
                    """
                        select
                            mk.*,
                            mp.id as "mp.id",
                            mp.kjede_id as "mp.kjede_id",
                            mp.versjon as "mp.versjon",
                            mp.sak_id as "mp.sak_id",
                             s.fnr as "mp.fnr",
                            mp.opprettet as "mp.opprettet",
                            mp.fra_og_med as "mp.fra_og_med",
                            mp.til_og_med as "mp.til_og_med",
                            mp.maks_antall_dager_for_periode as "mp.maks_antall_dager_for_periode",
                            mp.gir_rett as "mp.gir_rett",
                             s.saksnummer as "mp.saksnummer",
                            mp.kan_fylles_ut_fra_og_med as "mp.kan_fylles_ut_fra_og_med",
                            siste_mp.id as "siste_mp.id",
                            siste_mp.kjede_id as "siste_mp.kjede_id",
                            siste_mp.versjon as "siste_mp.versjon",
                            siste_mp.sak_id as "siste_mp.sak_id",
                             siste_s.fnr as "siste_mp.fnr",
                            siste_mp.opprettet as "siste_mp.opprettet",
                            siste_mp.fra_og_med as "siste_mp.fra_og_med",
                            siste_mp.til_og_med as "siste_mp.til_og_med",
                            siste_mp.maks_antall_dager_for_periode as "siste_mp.maks_antall_dager_for_periode",
                            siste_mp.gir_rett as "siste_mp.gir_rett",
                             siste_s.saksnummer as "siste_mp.saksnummer",
                            siste_mp.kan_fylles_ut_fra_og_med as "siste_mp.kan_fylles_ut_fra_og_med"
                        from meldekort_bruker mk
                                 join meldeperiode mp on mp.id = mk.meldeperiode_id
                                  join sak s on s.id = mp.sak_id
                                 left join lateral (
                            select *
                            from meldeperiode siste_mp
                            where siste_mp.sak_id = mk.sak_id
                              and siste_mp.kjede_id = mp.kjede_id
                            order by siste_mp.versjon desc
                            limit 1
                            ) siste_mp on true
                                  left join sak siste_s on siste_s.id = siste_mp.sak_id
                        where mk.deaktivert is null
                          and mk.mottatt is not null
                          and s.fnr = :fnr
                        order by mp.fra_og_med desc, mp.versjon desc
                    """,
                    "fnr" to fnr.verdi,
                ).map { row -> meldekortMedSisteMeldeperiodeFromRow(row) }.asList,
            )
        }
    }

    override fun hentSisteMeldekortForKjedeId(
        kjedeId: MeldeperiodeKjedeId,
        fnr: Fnr,
        sessionContext: SessionContext?,
    ): BrukersMeldekort? {
        return sessionFactory.withSession(sessionContext) { session ->
            session.run(
                sqlQuery(
                    """
                    select
                        mk.*
                    from meldekort_bruker mk
                    join meldeperiode mp on mp.id = mk.meldeperiode_id
                    join sak s on s.id = mp.sak_id
                    where mp.kjede_id = :kjede_id
                        and s.fnr = :fnr
                    order by mp.versjon desc
                    limit 1
                    """,
                    "kjede_id" to kjedeId.verdi,
                    "fnr" to fnr.verdi,
                ).map { row -> fromRow(row, session) }.asSingle,
            )
        }
    }

    private fun fromRow(
        row: Row,
        session: Session,
    ): BrukersMeldekort = brukersMeldekortFromRow(row, session)

    private fun meldekortMedSisteMeldeperiodeFromRow(
        row: Row,
    ): MeldekortMedSisteMeldeperiode {
        val id = MeldekortId.fromString(row.string("id"))

        return MeldekortMedSisteMeldeperiode(
            meldekort = BrukersMeldekort(
                id = id,
                meldeperiode = MeldeperiodePostgresRepo.fromRow(row, alias = "mp"),
                mottatt = row.localDateTimeOrNull("mottatt"),
                deaktivert = row.localDateTimeOrNull("deaktivert"),
                dager = row.string("dager").toMeldekortDager(),
                journalpostId = row.stringOrNull("journalpost_id")?.let { JournalpostId(it) },
                journalføringstidspunkt = row.localDateTimeOrNull("journalføringstidspunkt"),
                korrigering = row.boolean("korrigering"),
                locale = row.stringOrNull("locale"),
                utfyllingsflyt = row.stringOrNull("utfyllingsflyt")?.let { Utfyllingsflyt.valueOf(it) },
            ),
            sisteMeldeperiode = MeldeperiodePostgresRepo.fromRow(row, alias = "siste_mp"),
        )
    }
}
