package no.nav.tiltakspenger.objectmothers

import no.nav.tiltakspenger.TestApplicationContext
import no.nav.tiltakspenger.lagreMeldeperiode
import no.nav.tiltakspenger.lagreSak
import no.nav.tiltakspenger.libs.common.MeldekortId
import no.nav.tiltakspenger.libs.common.SakId
import no.nav.tiltakspenger.libs.common.fixedClock
import no.nav.tiltakspenger.libs.common.nå
import no.nav.tiltakspenger.libs.common.personopplysning.Fnr
import no.nav.tiltakspenger.libs.common.random
import no.nav.tiltakspenger.libs.periode.Periode
import no.nav.tiltakspenger.meldekort.meldekort.BrukersMeldekort
import no.nav.tiltakspenger.meldekort.meldekort.LagreMeldekortFraBrukerKommando
import no.nav.tiltakspenger.meldekort.meldekort.MeldekortDag
import no.nav.tiltakspenger.meldekort.meldekort.MeldekortDagStatus
import no.nav.tiltakspenger.meldekort.meldekort.Utfyllingsflyt
import no.nav.tiltakspenger.meldekort.meldeperiode.Meldeperiode
import java.time.LocalDate
import java.time.LocalDateTime

interface MeldekortMother {

    fun meldekortAlleDagerGirRett(
        periode: Periode = ObjectMother.periode(),
        mottatt: LocalDateTime? = nå(fixedClock),
        deaktivert: LocalDateTime? = null,
        fnr: Fnr = Fnr.random(),
        sakId: SakId = sakIdForFnr(fnr),
        saksnummer: String = saksnummerForSakId(sakId),
        statusMap: Map<LocalDate, MeldekortDagStatus> = emptyMap(),
        maksAntallDagerForPeriode: Int = 10,
        opprettet: LocalDateTime = nå(fixedClock),
    ): BrukersMeldekort {
        return meldekort(
            periode = periode,
            mottatt = mottatt,
            deaktivert = deaktivert,
            saksnummer = saksnummer,
            sakId = sakId,
            statusMap = statusMap,
            fnr = fnr,
            meldeperiode = ObjectMother.meldeperiode(
                periode = periode,
                saksnummer = saksnummer,
                sakId = sakId,
                fnr = fnr,
                girRett = periode.tilDager().associateWith { true },
                antallDagerForPeriode = maksAntallDagerForPeriode,
                opprettet = opprettet,
            ),
        )
    }

    fun meldekort(
        periode: Periode = ObjectMother.periode(),
        mottatt: LocalDateTime? = nå(fixedClock),
        deaktivert: LocalDateTime? = null,
        fnr: Fnr = Fnr.random(),
        sakId: SakId = sakIdForFnr(fnr),
        saksnummer: String = saksnummerForSakId(sakId),
        statusMap: Map<LocalDate, MeldekortDagStatus> = emptyMap(),
        opprettet: LocalDateTime = nå(fixedClock),
        meldeperiode: Meldeperiode = ObjectMother.meldeperiode(
            periode = periode,
            saksnummer = saksnummer,
            sakId = sakId,
            fnr = fnr,
            opprettet = opprettet,
        ),
        korrigering: Boolean = false,
        locale: String? = null,
        utfyllingsflyt: Utfyllingsflyt? = if (mottatt != null) Utfyllingsflyt.V1 else null,
    ): BrukersMeldekort {
        val dager = meldeperiode.girRett.map { (dag, girRett) ->
            MeldekortDag(
                dag = dag,
                status = statusMap[dag] ?: if (girRett) {
                    MeldekortDagStatus.IKKE_BESVART
                } else {
                    MeldekortDagStatus.IKKE_RETT_TIL_TILTAKSPENGER
                },
            )
        }

        val meldekortId = MeldekortId.random()

        return BrukersMeldekort(
            id = meldekortId,
            mottatt = mottatt,
            meldeperiode = meldeperiode,
            dager = dager,
            journalpostId = null,
            journalføringstidspunkt = null,
            deaktivert = deaktivert,
            korrigering = korrigering,
            locale = locale,
            utfyllingsflyt = utfyllingsflyt,
        )
    }

    fun lagreMeldekortFraBrukerKommando(
        meldeperiode: Meldeperiode,
        meldekortId: MeldekortId = MeldekortId.random(),
        mottatt: LocalDateTime = nå(fixedClock),
        dager: List<MeldekortDag> = meldeperiode.girRett.map { (dag, _) ->
            MeldekortDag(
                dag = dag,
                status = if (meldeperiode.girRett[dag] == true) MeldekortDagStatus.DELTATT_UTEN_LØNN_I_TILTAKET else MeldekortDagStatus.IKKE_RETT_TIL_TILTAKSPENGER,
            )
        },
        locale: String? = null,
        utfyllingsflyt: Utfyllingsflyt = Utfyllingsflyt.V1,
    ): LagreMeldekortFraBrukerKommando {
        return LagreMeldekortFraBrukerKommando(
            id = meldekortId,
            fnr = meldeperiode.fnr,
            dager = dager,
            locale = locale,
            utfyllingsflyt = utfyllingsflyt,
        )
    }
}

fun TestApplicationContext.lagMeldekort(
    meldeperiode: Meldeperiode,
    mottatt: LocalDateTime? = null,
    locale: String? = null,
): BrukersMeldekort {
    val meldekort = ObjectMother.meldekort(
        meldeperiode = meldeperiode,
        mottatt = mottatt,
        fnr = meldeperiode.fnr,
        periode = meldeperiode.periode,
        sakId = meldeperiode.sakId,
        saksnummer = meldeperiode.saksnummer,
        locale = locale,
    )

    if (sakRepo.hent(meldekort.sakId) == null) {
        lagreSak(
            ObjectMother.sak(
                id = meldekort.sakId,
                saksnummer = meldekort.saksnummer,
                fnr = meldekort.fnr,
            ),
        )
    }
    lagreMeldeperiode(meldekort.meldeperiode)
    meldekortRepo.lagre(meldekort)

    return meldekort
}

fun lagMeldekortFraBrukerKommando(
    meldekort: BrukersMeldekort,
    fnr: Fnr = meldekort.fnr,
): LagreMeldekortFraBrukerKommando {
    return LagreMeldekortFraBrukerKommando(
        id = meldekort.id,
        fnr = fnr,
        dager = meldekort.dager.map {
            MeldekortDag(
                dag = it.dag,
                status = if (meldekort.meldeperiode.girRett[it.dag] == true) MeldekortDagStatus.DELTATT_UTEN_LØNN_I_TILTAKET else MeldekortDagStatus.IKKE_RETT_TIL_TILTAKSPENGER,
            )
        },
        locale = meldekort.locale,
        utfyllingsflyt = meldekort.utfyllingsflyt ?: Utfyllingsflyt.V1,
    )
}
